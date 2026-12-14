package com.smbbrowser.app.data.transfer

import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class DownloadDestinationFactoryTest {

    @Test
    fun `legacy destination writes file, disambiguates duplicates, and rollback removes file`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val baseDir = File(
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
            "Qingzhou",
        )
        baseDir.listFiles()?.forEach { it.delete() }

        val dest1 = DownloadDestinationFactory.open(context, customTreeUri = null, fileName = "report.pdf")
        dest1.outputStream.use { it.write("FIRST".toByteArray()) }
        dest1.commit()

        val dest2 = DownloadDestinationFactory.open(context, customTreeUri = null, fileName = "report.pdf")
        dest2.outputStream.use { it.write("SECOND".toByteArray()) }
        dest2.commit()

        val dest3 = DownloadDestinationFactory.open(context, customTreeUri = null, fileName = "report.pdf")
        dest3.outputStream.use { it.write("BROKEN".toByteArray()) }
        dest3.rollback()

        assertTrue(File(baseDir, "report.pdf").isFile)
        assertEquals("FIRST", File(baseDir, "report.pdf").readText())
        assertTrue(File(baseDir, "report (1).pdf").isFile)
        assertEquals("SECOND", File(baseDir, "report (1).pdf").readText())
        assertFalse("Rolled-back duplicate must be deleted", File(baseDir, "report (2).pdf").exists())
    }

    @Test
    @Config(sdk = [34], application = Application::class)
    fun `MediaStore destination sets IS_PENDING on insert, clears on commit, and deletes on rollback`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val provider = FakeDownloadsProvider(context.cacheDir)
        Robolectric.buildContentProvider(FakeDownloadsProvider::class.java)
            .create(MediaStore.AUTHORITY)
        org.robolectric.shadows.ShadowContentResolver.registerProviderInternal(MediaStore.AUTHORITY, provider)

        val dest = DownloadDestinationFactory.open(context, customTreeUri = null, fileName = "movie.mp4")
        assertEquals(1, provider.lastInsertValues?.getAsInteger(MediaStore.Downloads.IS_PENDING))
        dest.outputStream.use { it.write("VIDEO-BYTES".toByteArray()) }
        dest.commit()
        assertEquals(0, provider.lastUpdateValues?.getAsInteger(MediaStore.Downloads.IS_PENDING))

        val destFail = DownloadDestinationFactory.open(context, customTreeUri = null, fileName = "partial.mp4")
        destFail.outputStream.use { it.write("PARTIAL".toByteArray()) }
        destFail.rollback()
        assertEquals(1, provider.deleteCount)
    }

    class FakeDownloadsProvider(
        private val backingDir: File = File(System.getProperty("java.io.tmpdir") ?: "."),
    ) : ContentProvider() {
        var lastInsertValues: ContentValues? = null
        var lastUpdateValues: ContentValues? = null
        var deleteCount: Int = 0
        private var seq = 0

        override fun onCreate(): Boolean = true

        override fun insert(uri: Uri, values: ContentValues?): Uri {
            lastInsertValues = values
            seq += 1
            return Uri.withAppendedPath(uri, seq.toString())
        }

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
            val f = File(backingDir, "ms_${uri.lastPathSegment}.bin")
            f.parentFile?.mkdirs()
            if (!f.exists()) f.createNewFile()
            return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_WRITE or ParcelFileDescriptor.MODE_TRUNCATE)
        }

        override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int {
            lastUpdateValues = values
            return 1
        }

        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int {
            deleteCount += 1
            return 1
        }

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
        ): Cursor? = null

        override fun getType(uri: Uri): String? = null
    }
}
