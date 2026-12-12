package com.smbbrowser.app.data.transfer

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.smbbrowser.app.data.smb.SmbPathUtils
import java.io.File

/**
 * Unified helper to open any cached local file in an external Android app via FileProvider.
 */
object ExternalFileOpener {

    fun openLocalFile(
        context: Context,
        file: File,
        displayName: String = file.name,
        mimeType: String = SmbPathUtils.guessMimeType(displayName),
    ): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(viewIntent, "选择打开方式").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
