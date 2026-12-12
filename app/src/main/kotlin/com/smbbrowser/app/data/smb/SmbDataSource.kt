package com.smbbrowser.app.data.smb

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import com.smbbrowser.app.data.model.SmbServer
import java.io.IOException

@OptIn(UnstableApi::class)
class SmbDataSource(
    private val server: SmbServer,
    private val remotePath: String,
    private val smbClient: SmbClientManager,
) : BaseDataSource(/* isNetwork = */ true) {

    private var handle: SmbSeekableHandle? = null
    private var currentUri: Uri? = null
    private var position: Long = 0L
    private var bytesRemaining: Long = 0L
    private var opened: Boolean = false

    override fun open(dataSpec: DataSpec): Long {
        currentUri = dataSpec.uri
        transferInitializing(dataSpec)
        try {
            val seekable = smbClient.openSeekableFile(server, remotePath)
            handle = seekable
            val fileSize = seekable.fileSize
            position = dataSpec.position.coerceAtLeast(0L)
            if (position > fileSize) {
                throw IOException("Requested position $position exceeds file size $fileSize")
            }
            val remainingInFile = fileSize - position
            bytesRemaining = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
                minOf(dataSpec.length, remainingInFile)
            } else {
                remainingInFile
            }
            opened = true
            transferStarted(dataSpec)
            return bytesRemaining
        } catch (e: IOException) {
            close()
            throw e
        } catch (e: Throwable) {
            close()
            throw IOException("SMB 打开视频流失败：${e.localizedMessage}", e)
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT
        val activeHandle = handle ?: return C.RESULT_END_OF_INPUT

        val toRead = minOf(length.toLong(), bytesRemaining).toInt()
        return try {
            val read = activeHandle.readAt(position, buffer, offset, toRead)
            if (read <= 0) {
                C.RESULT_END_OF_INPUT
            } else {
                position += read
                bytesRemaining -= read
                bytesTransferred(read)
                read
            }
        } catch (e: Throwable) {
            throw IOException("SMB 读取视频流失败：${e.localizedMessage}", e)
        }
    }

    override fun getUri(): Uri? = currentUri

    override fun close() {
        currentUri = null
        handle?.close()
        handle = null
        if (opened) {
            opened = false
            transferEnded()
        }
    }

    class Factory(
        private val server: SmbServer,
        private val remotePath: String,
        private val smbClient: SmbClientManager,
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource = SmbDataSource(server, remotePath, smbClient)
    }
}
