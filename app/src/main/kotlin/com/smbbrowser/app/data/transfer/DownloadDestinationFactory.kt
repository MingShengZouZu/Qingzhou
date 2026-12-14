package com.smbbrowser.app.data.transfer

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.smbbrowser.app.data.smb.SmbPathUtils
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

internal class DownloadDestination(
    val outputStream: OutputStream,
    val commit: () -> Unit,
    val rollback: () -> Unit,
)

/**
 * Unified atomic commit & rollback factory for SAF, MediaStore (API 29+), and legacy File outputs (N06 fix).
 */
internal object DownloadDestinationFactory {

    fun open(context: Context, customTreeUri: String?, fileName: String): DownloadDestination {
        if (!customTreeUri.isNullOrBlank()) {
            return openSafDestination(context, customTreeUri, fileName)
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            openMediaStoreDestination(context, fileName)
        } else {
            openLegacyFileDestination(context, fileName)
        }
    }

    private fun openSafDestination(context: Context, customTreeStr: String, fileName: String): DownloadDestination {
        val treeUri = Uri.parse(customTreeStr)
        val parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
        val createdUri = checkNotNull(
            DocumentsContract.createDocument(
                context.contentResolver,
                parentDocUri,
                SmbPathUtils.guessMimeType(fileName),
                fileName,
            ),
        ) { "无法在自定义下载目录创建文件，请重新授权下载目录" }
        val os = runCatching {
            checkNotNull(context.contentResolver.openOutputStream(createdUri)) { "无法打开自定义目录输出流" }
        }.getOrElse { t ->
            runCatching { DocumentsContract.deleteDocument(context.contentResolver, createdUri) }
            throw t
        }
        return DownloadDestination(
            outputStream = os,
            commit = {},
            rollback = { runCatching { DocumentsContract.deleteDocument(context.contentResolver, createdUri) } },
        )
    }

    private fun openMediaStoreDestination(context: Context, fileName: String): DownloadDestination {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, SmbPathUtils.guessMimeType(fileName))
            put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Qingzhou")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = checkNotNull(
            context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values),
        ) { "无法在系统下载目录创建文件" }
        val os = runCatching {
            checkNotNull(context.contentResolver.openOutputStream(uri)) { "无法打开下载输出流" }
        }.getOrElse { t ->
            runCatching { context.contentResolver.delete(uri, null, null) }
            throw t
        }
        return DownloadDestination(
            outputStream = os,
            commit = {
                val doneValues = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                val updated = context.contentResolver.update(uri, doneValues, null, null)
                check(updated > 0) { "系统下载目录提交发布失败" }
            },
            rollback = { runCatching { context.contentResolver.delete(uri, null, null) } },
        )
    }

    private fun openLegacyFileDestination(context: Context, fileName: String): DownloadDestination {
        val dir = File(
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
            "Qingzhou",
        ).apply { mkdirs() }
        val outFile = uniqueFile(dir, fileName)
        return DownloadDestination(
            outputStream = FileOutputStream(outFile),
            commit = {},
            rollback = { runCatching { outFile.delete() } },
        )
    }

    private fun uniqueFile(dir: File, fileName: String): File {
        var candidate = File(dir, fileName)
        if (!candidate.exists()) return candidate
        val base = fileName.substringBeforeLast('.', fileName)
        val ext = fileName.substringAfterLast('.', "")
        var idx = 1
        while (candidate.exists()) {
            val name = if (ext.isNotEmpty() && base != fileName) "$base ($idx).$ext" else "$fileName ($idx)"
            candidate = File(dir, name)
            idx++
        }
        return candidate
    }
}
