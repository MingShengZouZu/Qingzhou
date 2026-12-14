package com.smbbrowser.app.data.smb

import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.msfscc.FileAttributes
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2CreateOptions
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.mssmb2.SMBApiException
import com.hierynomus.security.bc.BCSecurityProvider
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.SmbConfig
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.connection.Connection
import com.hierynomus.smbj.session.Session
import com.hierynomus.smbj.share.DiskShare
import com.hierynomus.smbj.share.File as SmbRemoteFile
import com.rapid7.client.dcerpc.mssrvs.ServerService
import com.rapid7.client.dcerpc.transport.SMBTransportFactories
import com.smbbrowser.app.data.model.SmbFileItem
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.transfer.RemoteFileIdentity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.InputStream
import java.io.OutputStream
import java.util.EnumSet
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

data class SmbShareEntry(
    val name: String,
    val remark: String = "",
)

data class ParsedCredentials(
    val username: String,
    val domain: String?,
)

class SmbSeekableHandle(
    private val connection: Connection,
    private val session: Session,
    private val share: DiskShare,
    private val remoteFile: SmbRemoteFile,
    val fileSize: Long,
) : Closeable {
    fun readAt(fileOffset: Long, buffer: ByteArray, offset: Int, length: Int): Int {
        if (fileOffset >= fileSize || length <= 0) return -1
        return remoteFile.read(buffer, fileOffset, offset, length)
    }

    override fun close() {
        runCatching { remoteFile.close() }
        runCatching { share.close() }
        runCatching { session.close() }
        runCatching { connection.close() }
    }
}

object SmbAuthHelper {
    fun parseCredentials(rawUsername: String, rawDomain: String): ParsedCredentials {
        val trimmedUser = rawUsername.trim()
        val trimmedDomain = rawDomain.trim()
        if (trimmedDomain.isNotEmpty()) {
            return ParsedCredentials(
                username = trimmedUser.substringAfter('\\'),
                domain = trimmedDomain,
            )
        }
        val slashIdx = trimmedUser.indexOf('\\')
        if (slashIdx > 0 && slashIdx < trimmedUser.lastIndex) {
            val prefix = trimmedUser.substring(0, slashIdx).trim()
            val user = trimmedUser.substring(slashIdx + 1).trim()
            val domain = if (prefix == ".") null else prefix
            return ParsedCredentials(username = user, domain = domain)
        }
        return ParsedCredentials(username = trimmedUser, domain = null)
    }

    fun buildAuthCandidates(server: SmbServer): List<AuthenticationContext> {
        if (server.isGuest || server.username.isBlank()) {
            return listOf(
                AuthenticationContext.guest(),
                AuthenticationContext.anonymous(),
            )
        }

        val parsed = parseCredentials(server.username, server.domain)
        val passChars = server.password.toCharArray()
        val domainsToTry = linkedSetOf<String?>()

        if (parsed.domain != null) {
            domainsToTry.add(parsed.domain)
        } else {
            domainsToTry.add("")
            domainsToTry.add(null)
            if (parsed.username.contains('@')) {
                domainsToTry.add("MicrosoftAccount")
            }
            domainsToTry.add("WORKGROUP")
        }

        return domainsToTry.map { dom ->
            AuthenticationContext(parsed.username, passChars, dom)
        }
    }

    fun friendlyErrorMessage(throwable: Throwable): String {
        val root = generateSequence(throwable) { it.cause }.lastOrNull() ?: throwable
        val msg = (throwable.message ?: "") + " " + (root.message ?: "")
        val upper = msg.uppercase()

        return when {
            upper.contains("STATUS_LOGON_FAILURE") || upper.contains("0XC000006D") -> {
                "凭据被拒绝（STATUS_LOGON_FAILURE）：请检查用户名和密码。" +
                    "若连接 Windows 微软账号，请使用微软账号密码（非开机 PIN），用户名可填邮箱或 MicrosoftAccount\\邮箱。"
            }
            upper.contains("STATUS_BAD_NETWORK_NAME") || upper.contains("0XC00000CC") -> {
                "共享目录不存在（STATUS_BAD_NETWORK_NAME）：登录已通过，但未找到该共享名称，请检查共享名拼写。"
            }
            upper.contains("STATUS_ACCESS_DENIED") || upper.contains("0XC0000022") -> {
                "权限不足（STATUS_ACCESS_DENIED）：当前账号无权访问此共享目录，请在电脑共享权限中授予该用户读写权限。"
            }
            upper.contains("STATUS_ACCOUNT_LOCKED_OUT") -> {
                "账号已被暂时锁定（STATUS_ACCOUNT_LOCKED_OUT），请稍后再试或检查电脑账户状态。"
            }
            upper.contains("STATUS_ACCOUNT_RESTRICTION") -> {
                "Windows 账户策略限制（STATUS_ACCOUNT_RESTRICTION）：Windows 默认禁止空密码远程登录，请为该账户设置密码或开启访客共享。"
            }
            upper.contains("EHOSTUNREACH") || upper.contains("ENETUNREACH") -> {
                "无法访问目标主机，请确认手机与电脑处于同一局域网 Wi-Fi 下。"
            }
            upper.contains("ECONNREFUSED") -> {
                "连接被拒绝（端口 445 未开放），请确认电脑已开启文件共享且防火墙放行 SMB。"
            }
            upper.contains("ECONNRESET") || upper.contains("BROKEN PIPE") || upper.contains("CONNECTION CLOSED") || upper.contains("DISCONNECTED") -> {
                "局域网连接已中断，已自动尝试重连但仍未恢复，请检查 Wi-Fi 或目标设备是否休眠。"
            }
            upper.contains("TIMED OUT") || upper.contains("TIMEOUT") -> {
                "连接超时，请检查 IP 地址是否正确以及目标设备是否在线。"
            }
            else -> throwable.localizedMessage ?: "连接失败"
        }
    }

    /**
     * Classifies whether an SMB/network failure is transient (e.g., stale TCP socket after Wi-Fi
     * switch or NAS wakeup) and therefore safe to retry once on a fresh connection.
     */
    fun isTransientTransportError(throwable: Throwable): Boolean {
        val chain = generateSequence(throwable) { it.cause }.toList()
        val combinedUpper = chain.joinToString(" ") {
            "${it::class.java.simpleName} ${it.message.orEmpty()}"
        }.uppercase()

        if (combinedUpper.contains("STATUS_LOGON_FAILURE") ||
            combinedUpper.contains("STATUS_ACCESS_DENIED") ||
            combinedUpper.contains("STATUS_ACCOUNT_LOCKED_OUT") ||
            combinedUpper.contains("STATUS_ACCOUNT_RESTRICTION") ||
            combinedUpper.contains("STATUS_BAD_NETWORK_NAME") ||
            combinedUpper.contains("STATUS_OBJECT_NAME_NOT_FOUND") ||
            combinedUpper.contains("STATUS_OBJECT_PATH_NOT_FOUND")
        ) {
            return false
        }

        return combinedUpper.contains("SOCKETEXCEPTION") ||
            combinedUpper.contains("SOCKETTIMEOUTEXCEPTION") ||
            combinedUpper.contains("EOFEXCEPTION") ||
            combinedUpper.contains("TRANSPORTEXCEPTION") ||
            combinedUpper.contains("ECONNRESET") ||
            combinedUpper.contains("EPIPE") ||
            combinedUpper.contains("BROKEN PIPE") ||
            combinedUpper.contains("CONNECTION CLOSED") ||
            combinedUpper.contains("STATUS_USER_SESSION_DELETED") ||
            combinedUpper.contains("STATUS_NETWORK_NAME_DELETED") ||
            combinedUpper.contains("STATUS_CONNECTION_DISCONNECTED")
    }
}

class SmbClientManager {
    private val config: SmbConfig = SmbConfig.builder()
        .withTimeout(15, TimeUnit.SECONDS)
        .withSoTimeout(25, TimeUnit.SECONDS)
        .withReadBufferSize(SMB_BUFFER_SIZE)
        .withWriteBufferSize(SMB_BUFFER_SIZE)
        .withTransactBufferSize(SMB_BUFFER_SIZE)
        .withMultiProtocolNegotiate(true)
        .withSecurityProvider(BCSecurityProvider())
        .build()

    // A10 fix: isolate SMBClient per endpoint (host:port) so one failing NAS never disrupts another
    private val hostClients = ConcurrentHashMap<String, SMBClient>()

    private fun endpointKey(host: String, port: Int): String = "${host.lowercase()}:$port"

    private fun clientFor(host: String, port: Int): SMBClient =
        hostClients.computeIfAbsent(endpointKey(host, port)) { SMBClient(config) }

    private fun resetClientFor(host: String, port: Int) {
        // Replace entry for future connections without forcibly closing in-flight handles on other hosts
        hostClients[endpointKey(host, port)] = SMBClient(config)
    }

    private fun <T> executeWithReconnect(
        host: String,
        port: Int,
        maxAttempts: Int = 2,
        block: (SMBClient) -> T,
    ): T {
        var attempt = 0
        var lastError: Throwable? = null
        while (attempt < maxAttempts) {
            try {
                return block(clientFor(host, port))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                lastError = e
                attempt++
                if (attempt >= maxAttempts || !SmbAuthHelper.isTransientTransportError(e)) {
                    throw e
                }
                resetClientFor(host, port)
                runCatching { Thread.sleep(220L) }
            }
        }
        error(lastError?.message ?: "连接失败")
    }

    private fun rethrowFriendly(e: Throwable): Nothing {
        val mapped = if (e is CancellationException) e else IllegalStateException(SmbAuthHelper.friendlyErrorMessage(e), e)
        throw mapped
    }

    private fun authenticateWithFallback(connection: Connection, server: SmbServer): Session {
        val candidates = SmbAuthHelper.buildAuthCandidates(server)
        var lastError: Throwable? = null
        for (auth in candidates) {
            try {
                return connection.authenticate(auth)
            } catch (e: SMBApiException) {
                lastError = e
                val code = e.status?.name.orEmpty()
                if (code != "STATUS_LOGON_FAILURE" && code != "STATUS_ACCESS_DENIED") {
                    throw e
                }
            } catch (e: Throwable) {
                lastError = e
                throw e
            }
        }
        throw lastError ?: IllegalStateException("认证失败")
    }

    private fun <T> withDiskShare(
        server: SmbServer,
        maxAttempts: Int = 2,
        block: (DiskShare) -> T,
    ): T {
        val cleanHost = server.host.trim()
        val cleanShare = server.shareName.trim().trim('/', '\\')
        require(cleanHost.isNotEmpty()) { "主机地址不能为空" }
        require(cleanShare.isNotEmpty()) { "共享目录名不能为空" }

        try {
            return executeWithReconnect(cleanHost, server.port, maxAttempts = maxAttempts) { endpointClient ->
                endpointClient.connect(cleanHost, server.port).use { connection ->
                    authenticateWithFallback(connection, server).use { session ->
                        val rawShare = session.connectShare(cleanShare)
                        val diskShare = requireNotNull(rawShare as? DiskShare) { "共享 \"$cleanShare\" 不是磁盘共享" }
                        diskShare.use { share ->
                            block(share)
                        }
                    }
                }
            }
        } catch (e: Throwable) {
            rethrowFriendly(e)
        }
    }

    private fun enumerateSharesOnSession(session: Session): List<SmbShareEntry> {
        val transport = SMBTransportFactories.SRVSVC.getTransport(session)
        val serverService = ServerService(transport)
        val entries = runCatching {
            serverService.shares1.mapNotNull { info ->
                val name = info.netName?.trim().orEmpty()
                val baseType = info.type and 0x0FFFFFFF
                // STYPE_DISKTREE == 0; hide admin/hidden shares ending with '$'
                if (name.isEmpty() || name.endsWith("$") || baseType != 0) {
                    null
                } else {
                    SmbShareEntry(name = name, remark = info.remark?.trim().orEmpty())
                }
            }
        }.getOrElse {
            serverService.shares0.mapNotNull { info ->
                val name = info.netName?.trim().orEmpty()
                if (name.isEmpty() || name.endsWith("$")) null else SmbShareEntry(name = name)
            }
        }
        return entries.sortedBy { it.name.lowercase() }
    }

    suspend fun listShares(server: SmbServer): Result<List<SmbShareEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanHost = server.host.trim()
            require(cleanHost.isNotEmpty()) { "主机地址不能为空" }
            try {
                executeWithReconnect(cleanHost, server.port) { endpointClient ->
                    endpointClient.connect(cleanHost, server.port).use { connection ->
                        authenticateWithFallback(connection, server).use { session ->
                            enumerateSharesOnSession(session)
                        }
                    }
                }
            } catch (e: Throwable) {
                rethrowFriendly(e)
            }
        }
    }

    suspend fun testConnection(server: SmbServer): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanHost = server.host.trim()
            val cleanShare = server.shareName.trim().trim('/', '\\')
            require(cleanHost.isNotEmpty()) { "请输入服务器 IP 或主机名" }

            try {
                clientFor(cleanHost, server.port).connect(cleanHost, server.port).use { connection ->
                    val dialect = connection.negotiatedProtocol.dialect.name
                    authenticateWithFallback(connection, server).use { session ->
                        if (cleanShare.isEmpty()) {
                            val shares = runCatching { enumerateSharesOnSession(session) }.getOrDefault(emptyList())
                            if (shares.isNotEmpty()) {
                                "连接成功（$dialect，发现 ${shares.size} 个共享目录）"
                            } else {
                                "连接成功（$dialect，登录验证通过）"
                            }
                        } else {
                            val share = session.connectShare(cleanShare) as? DiskShare
                                ?: throw IllegalStateException("目标不是可浏览的磁盘共享")
                            share.use {
                                val count = it.list("").count { info ->
                                    info.fileName != "." && info.fileName != ".."
                                }
                                "连接成功（$dialect，根目录共 $count 项）"
                            }
                        }
                    }
                }
            } catch (e: Throwable) {
                throw IllegalStateException(SmbAuthHelper.friendlyErrorMessage(e), e)
            }
        }
    }

    suspend fun listDirectory(
        server: SmbServer,
        relativePath: String,
    ): Result<List<SmbFileItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanPath = SmbPathUtils.normalize(relativePath)
            withDiskShare(server) { share ->
                share.list(cleanPath)
                    .asSequence()
                    .filter { info -> info.fileName != "." && info.fileName != ".." }
                    .map { info ->
                        val isDir = (info.fileAttributes and FileAttributes.FILE_ATTRIBUTE_DIRECTORY.value) != 0L
                        val itemPath = SmbPathUtils.join(cleanPath, info.fileName)
                        SmbFileItem(
                            name = info.fileName,
                            path = itemPath,
                            isDirectory = isDir,
                            size = if (isDir) 0L else info.endOfFile,
                            lastModifiedMillis = info.lastWriteTime.toEpochMillis(),
                        )
                    }
                    .toList()
            }
        }
    }

    suspend fun readFileBytes(
        server: SmbServer,
        remotePath: String,
        maxBytes: Int = 25 * 1024 * 1024,
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        runCatching {
            val ctx = coroutineContext
            withDiskShare(server) { share ->
                share.openFile(
                    SmbPathUtils.normalize(remotePath),
                    EnumSet.of(AccessMask.GENERIC_READ),
                    null,
                    SMB2ShareAccess.ALL,
                    SMB2CreateDisposition.FILE_OPEN,
                    null,
                ).use { remoteFile ->
                    remoteFile.inputStream.use { input ->
                        val out = ByteArrayOutputStream()
                        val buf = ByteArray(BUFFER_SIZE)
                        var total = 0
                        while (true) {
                            ctx.ensureActive()
                            val read = input.read(buf)
                            if (read == -1) break
                            total += read
                            if (total > maxBytes) {
                                throw IllegalStateException("图片体积超过 ${maxBytes / (1024 * 1024)} MB，请下载后查看")
                            }
                            out.write(buf, 0, read)
                        }
                        out.toByteArray()
                    }
                }
            }
        }
    }

    /**
     * Opens a seekable SMB file handle for Media3 ExoPlayer streaming playback.
     * Caller owns and must close() the returned SmbSeekableHandle.
     */
    fun openSeekableFile(server: SmbServer, remotePath: String): SmbSeekableHandle {
        val cleanHost = server.host.trim()
        val cleanShare = server.shareName.trim().trim('/', '\\')
        val connection = clientFor(cleanHost, server.port).connect(cleanHost, server.port)
        try {
            val session = authenticateWithFallback(connection, server)
            try {
                val share = session.connectShare(cleanShare) as? DiskShare
                    ?: throw IllegalStateException("共享 \"$cleanShare\" 不是磁盘共享")
                try {
                    val file = share.openFile(
                        SmbPathUtils.normalize(remotePath),
                        EnumSet.of(AccessMask.GENERIC_READ),
                        null,
                        SMB2ShareAccess.ALL,
                        SMB2CreateDisposition.FILE_OPEN,
                        null,
                    )
                    val fileSize = file.fileInformation.standardInformation.endOfFile
                    return SmbSeekableHandle(connection, session, share, file, fileSize)
                } catch (e: Throwable) {
                    runCatching { share.close() }
                    throw e
                }
            } catch (e: Throwable) {
                runCatching { session.close() }
                throw e
            }
        } catch (e: Throwable) {
            runCatching { connection.close() }
            throw IllegalStateException(SmbAuthHelper.friendlyErrorMessage(e), e)
        }
    }

    suspend fun createDirectory(
        server: SmbServer,
        parentPath: String,
        folderName: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val validationError = SmbPathUtils.validateEntryName(folderName)
            if (validationError != null) throw IllegalArgumentException(validationError)
            val targetPath = SmbPathUtils.join(parentPath, folderName.trim())
            withDiskShare(server) { share ->
                if (share.folderExists(targetPath) || share.fileExists(targetPath)) {
                    throw IllegalStateException("同名文件或文件夹已存在")
                }
                share.mkdir(targetPath)
            }
        }
    }

    suspend fun rename(
        server: SmbServer,
        item: SmbFileItem,
        newName: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val validationError = SmbPathUtils.validateEntryName(newName)
            if (validationError != null) throw IllegalArgumentException(validationError)
            val parent = SmbPathUtils.parentOf(item.path)
            val newPath = SmbPathUtils.join(parent, newName.trim())
            if (newPath == SmbPathUtils.normalize(item.path)) return@runCatching

            withDiskShare(server) { share ->
                if (item.isDirectory) {
                    share.openDirectory(
                        item.path,
                        EnumSet.of(AccessMask.DELETE, AccessMask.GENERIC_WRITE),
                        null,
                        SMB2ShareAccess.ALL,
                        SMB2CreateDisposition.FILE_OPEN,
                        null,
                    ).use { dir ->
                        dir.rename(newPath, false)
                    }
                } else {
                    share.openFile(
                        item.path,
                        EnumSet.of(AccessMask.DELETE, AccessMask.GENERIC_WRITE),
                        null,
                        SMB2ShareAccess.ALL,
                        SMB2CreateDisposition.FILE_OPEN,
                        null,
                    ).use { file ->
                        file.rename(newPath, false)
                    }
                }
            }
        }
    }

    suspend fun moveItem(
        server: SmbServer,
        item: SmbFileItem,
        targetDirPath: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val srcNorm = SmbPathUtils.normalize(item.path)
            val dstNorm = SmbPathUtils.join(targetDirPath, item.name)
            if (srcNorm.equals(dstNorm, ignoreCase = true)) return@runCatching
            if (item.isDirectory && dstNorm.startsWith("$srcNorm\\", ignoreCase = true)) {
                throw IllegalArgumentException("不能将文件夹移动到自身子目录中")
            }

            withDiskShare(server) { share ->
                if (item.isDirectory) {
                    share.openDirectory(
                        srcNorm,
                        EnumSet.of(AccessMask.DELETE, AccessMask.GENERIC_WRITE),
                        null,
                        SMB2ShareAccess.ALL,
                        SMB2CreateDisposition.FILE_OPEN,
                        null,
                    ).use { dir ->
                        dir.rename(dstNorm, false)
                    }
                } else {
                    share.openFile(
                        srcNorm,
                        EnumSet.of(AccessMask.DELETE, AccessMask.GENERIC_WRITE),
                        null,
                        SMB2ShareAccess.ALL,
                        SMB2CreateDisposition.FILE_OPEN,
                        null,
                    ).use { file ->
                        file.rename(dstNorm, false)
                    }
                }
            }
        }
    }

    suspend fun copyItem(
        sourceServer: SmbServer,
        item: SmbFileItem,
        targetServer: SmbServer,
        targetDirPath: String,
        deleteVerifiedSource: Boolean = false,
        onProgress: (bytesCopied: Long) -> Unit = {},
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val ctx = coroutineContext
            val srcNorm = SmbPathUtils.normalize(item.path)
            val sameShare = sourceServer.id == targetServer.id &&
                sourceServer.shareName.equals(targetServer.shareName, ignoreCase = true)
            val targetName = if (sameShare && SmbPathUtils.join(targetDirPath, item.name).equals(srcNorm, ignoreCase = true)) {
                buildCopyFileName(item.name, item.isDirectory)
            } else {
                item.name
            }
            val dstNorm = SmbPathUtils.join(targetDirPath, targetName)
            if (sameShare && item.isDirectory && dstNorm.startsWith("$srcNorm\\", ignoreCase = true)) {
                throw IllegalArgumentException("不能将文件夹复制到自身子目录中")
            }

            if (item.isDirectory) {
                copyDirectoryRecursive(
                    sourceServer = sourceServer,
                    srcDirPath = srcNorm,
                    targetServer = targetServer,
                    dstDirPath = dstNorm,
                    deleteVerifiedSource = deleteVerifiedSource,
                    ctx = ctx,
                    onProgress = onProgress,
                )
            } else {
                copySingleFile(
                    sourceServer = sourceServer,
                    srcPath = srcNorm,
                    targetServer = targetServer,
                    dstPath = dstNorm,
                    deleteVerifiedSource = deleteVerifiedSource,
                    ctx = ctx,
                    onProgress = onProgress,
                )
            }
        }
    }

    private suspend fun copyDirectoryRecursive(
        sourceServer: SmbServer,
        srcDirPath: String,
        targetServer: SmbServer,
        dstDirPath: String,
        deleteVerifiedSource: Boolean,
        ctx: kotlin.coroutines.CoroutineContext,
        onProgress: (bytesCopied: Long) -> Unit,
    ) {
        ctx.ensureActive()
        withDiskShare(targetServer) { share ->
            if (!share.folderExists(dstDirPath)) {
                share.mkdir(dstDirPath)
            }
        }
        val children = listDirectory(sourceServer, srcDirPath).getOrThrow()
        for (child in children) {
            ctx.ensureActive()
            val childDst = SmbPathUtils.join(dstDirPath, child.name)
            if (child.isDirectory) {
                copyDirectoryRecursive(
                    sourceServer = sourceServer,
                    srcDirPath = child.path,
                    targetServer = targetServer,
                    dstDirPath = childDst,
                    deleteVerifiedSource = deleteVerifiedSource,
                    ctx = ctx,
                    onProgress = onProgress,
                )
            } else {
                copySingleFile(
                    sourceServer = sourceServer,
                    srcPath = child.path,
                    targetServer = targetServer,
                    dstPath = childDst,
                    deleteVerifiedSource = deleteVerifiedSource,
                    ctx = ctx,
                    onProgress = onProgress,
                )
            }
        }
        // N01 fix: never blindly rmdir(srcDirPath, true)! Only remove source directory if it is genuinely empty.
        if (deleteVerifiedSource) {
            runCatching {
                withDiskShare(sourceServer, maxAttempts = 1) { srcShare ->
                    srcShare.rmdir(srcDirPath, false)
                }
            }
        }
    }

    private fun copySingleFile(
        sourceServer: SmbServer,
        srcPath: String,
        targetServer: SmbServer,
        dstPath: String,
        deleteVerifiedSource: Boolean,
        ctx: kotlin.coroutines.CoroutineContext,
        onProgress: (bytesCopied: Long) -> Unit,
    ) {
        val dstParent = SmbPathUtils.parentOf(dstPath)
        val tempDstPath = SmbPathUtils.join(dstParent, ".qingzhou_cp_${UUID.randomUUID().toString().take(8)}.tmp")
        var snapshotSize = -1L
        var snapshotMtime = -1L

        withDiskShare(sourceServer, maxAttempts = 1) { srcShare ->
            srcShare.openFile(
                srcPath,
                EnumSet.of(AccessMask.GENERIC_READ),
                null,
                SMB2ShareAccess.ALL,
                SMB2CreateDisposition.FILE_OPEN,
                null,
            ).use { remoteIn ->
                val info = remoteIn.fileInformation
                snapshotSize = info.standardInformation.endOfFile
                snapshotMtime = info.basicInformation.lastWriteTime.toEpochMillis()

                withDiskShare(targetServer, maxAttempts = 1) { dstShare ->
                    try {
                        writeCopyToTempAndCommit(remoteIn, dstShare, tempDstPath, dstPath, snapshotSize, ctx, onProgress)
                    } catch (t: Throwable) {
                        runCatching { dstShare.rm(tempDstPath) }
                        throw t
                    }
                }
            }
        }

        // N01 fix: delete individual source file ONLY if its live identity still matches what was verified & copied
        if (deleteVerifiedSource) {
            withDiskShare(sourceServer, maxAttempts = 1) { srcShare ->
                val stillUnchanged = runCatching {
                    srcShare.openFile(
                        srcPath,
                        EnumSet.of(AccessMask.FILE_READ_ATTRIBUTES),
                        null,
                        SMB2ShareAccess.ALL,
                        SMB2CreateDisposition.FILE_OPEN,
                        null,
                    ).use { f ->
                        val cur = f.fileInformation
                        cur.standardInformation.endOfFile == snapshotSize &&
                            cur.basicInformation.lastWriteTime.toEpochMillis() == snapshotMtime
                    }
                }.getOrDefault(false)
                if (stillUnchanged) {
                    srcShare.rm(srcPath)
                }
            }
        }
    }

    private fun writeCopyToTempAndCommit(
        remoteIn: SmbRemoteFile,
        dstShare: DiskShare,
        tempDstPath: String,
        finalDstPath: String,
        expectedSize: Long,
        ctx: kotlin.coroutines.CoroutineContext,
        onProgress: (bytesCopied: Long) -> Unit,
    ) {
        dstShare.openFile(
            tempDstPath,
            EnumSet.of(AccessMask.GENERIC_WRITE, AccessMask.GENERIC_READ, AccessMask.DELETE),
            EnumSet.of(FileAttributes.FILE_ATTRIBUTE_NORMAL),
            SMB2ShareAccess.ALL,
            SMB2CreateDisposition.FILE_OVERWRITE_IF,
            EnumSet.of(SMB2CreateOptions.FILE_NON_DIRECTORY_FILE),
        ).use { remoteOut ->
            val buffer = ByteArray(BUFFER_SIZE)
            var offset = 0L
            var lastReport = 0L
            remoteOut.outputStream.use { out ->
                while (true) {
                    ctx.ensureActive()
                    val n = remoteIn.read(buffer, offset, 0, buffer.size)
                    if (n <= 0) break
                    out.write(buffer, 0, n)
                    offset += n
                    val now = System.currentTimeMillis()
                    if (now - lastReport >= PROGRESS_INTERVAL_MS) {
                        onProgress(offset)
                        lastReport = now
                    }
                }
                out.flush()
            }
            check(expectedSize < 0L || offset == expectedSize) {
                "文件复制不完整（已复制 $offset 字节，预期 $expectedSize 字节）"
            }
            onProgress(offset)
            remoteOut.rename(finalDstPath, true)
        }
    }

    private fun buildCopyFileName(name: String, isDirectory: Boolean): String {
        if (isDirectory) return "$name (副本)"
        val dot = name.lastIndexOf('.')
        return if (dot > 0) {
            "${name.substring(0, dot)} (副本)${name.substring(dot)}"
        } else {
            "$name (副本)"
        }
    }

    suspend fun delete(
        server: SmbServer,
        item: SmbFileItem,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            withDiskShare(server) { share ->
                if (item.isDirectory) {
                    share.rmdir(item.path, true)
                } else {
                    share.rm(item.path)
                }
            }
        }
    }

    suspend fun statRemoteFile(
        server: SmbServer,
        remotePath: String,
    ): Result<RemoteFileIdentity> = withContext(Dispatchers.IO) {
        runCatching {
            withDiskShare(server) { share ->
                share.openFile(
                    SmbPathUtils.normalize(remotePath),
                    EnumSet.of(AccessMask.FILE_READ_ATTRIBUTES),
                    null,
                    SMB2ShareAccess.ALL,
                    SMB2CreateDisposition.FILE_OPEN,
                    null,
                ).use { remoteFile ->
                    val info = remoteFile.fileInformation
                    RemoteFileIdentity(
                        size = info.standardInformation.endOfFile,
                        lastModifiedMillis = info.basicInformation.lastWriteTime.toEpochMillis(),
                    )
                }
            }
        }
    }

    suspend fun downloadToStream(
        server: SmbServer,
        remotePath: String,
        outputStream: OutputStream,
        startOffset: Long = 0L,
        onProgress: (bytesTransferred: Long) -> Unit,
    ): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val ctx = coroutineContext
            val safeStart = startOffset.coerceAtLeast(0L)
            // N02 fix: never auto-retry a streaming download onto an already-written OutputStream
            withDiskShare(server, maxAttempts = 1) { share ->
                share.openFile(
                    SmbPathUtils.normalize(remotePath),
                    EnumSet.of(AccessMask.GENERIC_READ),
                    null,
                    SMB2ShareAccess.ALL,
                    SMB2CreateDisposition.FILE_OPEN,
                    null,
                ).use { remoteFile ->
                    val bufferedOut = if (outputStream is BufferedOutputStream) {
                        outputStream
                    } else {
                        BufferedOutputStream(outputStream, BUFFER_SIZE)
                    }
                    val fileSize = runCatching {
                        remoteFile.fileInformation.standardInformation.endOfFile
                    }.getOrDefault(-1L)

                    if (fileSize > 0L && safeStart >= fileSize) {
                        onProgress(fileSize)
                        return@withDiskShare fileSize
                    }

                    val total = if (fileSize > PIPELINE_CHUNK_SIZE) {
                        downloadBufferedPipelined(remoteFile, fileSize, safeStart, bufferedOut, ctx, onProgress)
                    } else if (safeStart > 0L) {
                        val buffer = ByteArray(BUFFER_SIZE)
                        var offset = safeStart
                        var lastReport = 0L
                        while (true) {
                            ctx.ensureActive()
                            val n = remoteFile.read(buffer, offset, 0, buffer.size)
                            if (n <= 0) break
                            bufferedOut.write(buffer, 0, n)
                            offset += n
                            val now = System.currentTimeMillis()
                            if (now - lastReport >= PROGRESS_INTERVAL_MS) {
                                onProgress(offset)
                                lastReport = now
                            }
                        }
                        offset
                    } else {
                        remoteFile.inputStream.use { input ->
                            val buffer = ByteArray(BUFFER_SIZE)
                            var copied = 0L
                            var lastReport = 0L
                            while (true) {
                                ctx.ensureActive()
                                val read = input.read(buffer)
                                if (read == -1) break
                                bufferedOut.write(buffer, 0, read)
                                copied += read
                                val now = System.currentTimeMillis()
                                if (now - lastReport >= PROGRESS_INTERVAL_MS) {
                                    onProgress(copied)
                                    lastReport = now
                                }
                            }
                            copied
                        }
                    }
                    bufferedOut.flush()
                    onProgress(total)
                    total
                }
            }
        }
    }


    /**
     * Decouples 1MB SMB2 network reads from local MediaStore/SAF disk writes via a bounded
     * buffer pool queue so network I/O and flash storage I/O overlap in parallel.
     */
    private fun downloadBufferedPipelined(
        remoteFile: SmbRemoteFile,
        fileSize: Long,
        startOffset: Long,
        output: OutputStream,
        ctx: kotlin.coroutines.CoroutineContext,
        onProgress: (bytesTransferred: Long) -> Unit,
    ): Long {
        return PipelinedDownloadPump.pump(
            fileSize = fileSize,
            startOffset = startOffset,
            output = output,
            ctx = ctx,
            chunkSize = PIPELINE_CHUNK_SIZE,
            pipelineDepth = PIPELINE_DEPTH,
            progressIntervalMs = PROGRESS_INTERVAL_MS,
            readAt = { buf, offset, toRead -> remoteFile.read(buf, offset, 0, toRead) },
            onProgress = onProgress,
        )
    }

    /**
     * Safe atomic upload (N02 fix):
     * - Never auto-retries a partially consumed non-replayable InputStream (`maxAttempts = 1`).
     * - Streams into a unique temporary file first, verifies expected length, then atomically
     *   replaces target; on any failure cleans up the temp file leaving any existing file intact.
     */
    suspend fun uploadFromStream(
        server: SmbServer,
        remoteDirPath: String,
        fileName: String,
        inputStream: InputStream,
        expectedSizeBytes: Long = -1L,
        onProgress: (bytesTransferred: Long) -> Unit,
    ): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val validationError = SmbPathUtils.validateEntryName(fileName)
            if (validationError != null) throw IllegalArgumentException(validationError)
            val targetPath = SmbPathUtils.join(remoteDirPath, fileName.trim())
            val tempPath = SmbPathUtils.join(
                remoteDirPath,
                ".qingzhou_up_${UUID.randomUUID().toString().take(8)}.tmp",
            )
            val ctx = coroutineContext

            withDiskShare(server, maxAttempts = 1) { share ->
                try {
                    share.openFile(
                        tempPath,
                        EnumSet.of(AccessMask.GENERIC_WRITE, AccessMask.FILE_WRITE_DATA, AccessMask.DELETE),
                        EnumSet.of(FileAttributes.FILE_ATTRIBUTE_NORMAL),
                        SMB2ShareAccess.ALL,
                        SMB2CreateDisposition.FILE_OVERWRITE_IF,
                        EnumSet.of(SMB2CreateOptions.FILE_NON_DIRECTORY_FILE),
                    ).use { remoteFile ->
                        val bufferedIn = if (inputStream is BufferedInputStream) {
                            inputStream
                        } else {
                            BufferedInputStream(inputStream, BUFFER_SIZE)
                        }
                        var total = 0L
                        remoteFile.outputStream.use { output ->
                            val buffer = ByteArray(BUFFER_SIZE)
                            var lastReport = 0L
                            while (true) {
                                ctx.ensureActive()
                                val read = bufferedIn.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                total += read
                                val now = System.currentTimeMillis()
                                if (now - lastReport >= PROGRESS_INTERVAL_MS) {
                                    onProgress(total)
                                    lastReport = now
                                }
                            }
                            output.flush()
                        }
                        check(expectedSizeBytes < 0L || total == expectedSizeBytes) {
                            "上传不完整（已写入 $total 字节，预期 $expectedSizeBytes 字节）"
                        }
                        remoteFile.rename(targetPath, true)
                        onProgress(total)
                        total
                    }
                } catch (t: Throwable) {
                    runCatching { share.rm(tempPath) }
                    throw t
                }
            }
        }
    }

    companion object {
        private const val SMB_BUFFER_SIZE = 1024 * 1024
        private const val BUFFER_SIZE = 512 * 1024
        private const val PIPELINE_CHUNK_SIZE = 1024 * 1024
        private const val PIPELINE_DEPTH = 4
        private const val PROGRESS_INTERVAL_MS = 180L
    }
}
