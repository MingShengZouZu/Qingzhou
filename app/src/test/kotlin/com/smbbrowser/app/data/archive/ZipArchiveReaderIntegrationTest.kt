package com.smbbrowser.app.data.archive

import com.smbbrowser.app.data.model.FileCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ZipArchiveReaderIntegrationTest {

    @Test
    fun `parseCentralDirectoryFromSource parses nested UTF-8 entries, ignores __MACOSX, and strips Zip Slip`() {
        val zipBytes = buildZip(
            mapOf(
                "docs/轻舟设计规范.pdf" to "PDF-CONTENT".toByteArray(),
                "photos/sunset.jpg" to ByteArray(64) { 0x2A },
                "__MACOSX/._hidden.txt" to "MAC".toByteArray(),
                "../../evil/escape.txt" to "NOPE".toByteArray(),
            ),
        )

        val entries = ZipArchiveReader.parseCentralDirectoryFromSource(zipBytes.size.toLong()) { offset, dst, dstOff, len ->
            val avail = minOf(len, (zipBytes.size - offset).toInt())
            System.arraycopy(zipBytes, offset.toInt(), dst, dstOff, avail)
            avail
        }

        val paths = entries.map { it.path }.toSet()
        assertTrue(paths.contains("docs/轻舟设计规范.pdf"))
        assertTrue(paths.contains("photos/sunset.jpg"))
        assertFalse("__MACOSX metadata must be filtered out", paths.any { it.startsWith("__MACOSX") })
        assertTrue("Zip Slip '..' segments must be stripped", paths.contains("evil/escape.txt"))
        assertFalse(paths.any { it.contains("..") })

        val pdfEntry = entries.first { it.name == "轻舟设计规范.pdf" }
        assertEquals(FileCategory.DOCUMENT, pdfEntry.category)
        assertEquals(11L, pdfEntry.uncompressedSize)
    }

    @Test
    fun `parseCentralDirectoryFromSource decodes legacy GBK filenames cleanly`() {
        val gbk = Charset.forName("GBK")
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos, gbk).use { zos ->
            zos.putNextEntry(ZipEntry("中文目录/测试文档.txt"))
            zos.write("hello".toByteArray())
            zos.closeEntry()
        }
        val zipBytes = baos.toByteArray()

        val entries = ZipArchiveReader.parseCentralDirectoryFromSource(zipBytes.size.toLong()) { offset, dst, dstOff, len ->
            val avail = minOf(len, (zipBytes.size - offset).toInt())
            System.arraycopy(zipBytes, offset.toInt(), dst, dstOff, avail)
            avail
        }

        assertEquals(1, entries.size)
        assertEquals("中文目录/测试文档.txt", entries.single().path)
    }

    @Test(expected = IllegalStateException::class)
    fun `parseCentralDirectoryFromSource rejects files smaller than 22 bytes`() {
        val tiny = ByteArray(10)
        ZipArchiveReader.parseCentralDirectoryFromSource(tiny.size.toLong()) { _, _, _, _ -> 0 }
    }

    @Test(expected = IllegalStateException::class)
    fun `parseCentralDirectoryFromSource rejects non-ZIP garbage payload`() {
        val garbage = ByteArray(128) { 0x55 }
        ZipArchiveReader.parseCentralDirectoryFromSource(garbage.size.toLong()) { offset, dst, dstOff, len ->
            val avail = minOf(len, (garbage.size - offset).toInt())
            System.arraycopy(garbage, offset.toInt(), dst, dstOff, avail)
            avail
        }
    }

    @Test
    fun `progress fractions clamp cleanly across byte-based and file-based modes`() {
        assertEquals(0.5f, ZipExtractProgress(1, 4, "a.txt", bytesProcessed = 50L, totalBytes = 100L).fraction, 0.001f)
        assertEquals(0.25f, ZipExtractProgress(1, 4, "a.txt", bytesProcessed = 0L, totalBytes = -1L).fraction, 0.001f)
        assertEquals(0f, ZipExtractProgress(0, 0, "").fraction, 0.001f)
        assertEquals(1f, ArchiveCacheProgress(downloadedBytes = 200L, totalBytes = 100L).fraction, 0.001f)
        assertEquals(0f, ArchiveCacheProgress(downloadedBytes = 10L, totalBytes = 0L).fraction, 0.001f)
    }

    private fun buildZip(files: Map<String, ByteArray>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            for ((path, content) in files) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(content)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }
}
