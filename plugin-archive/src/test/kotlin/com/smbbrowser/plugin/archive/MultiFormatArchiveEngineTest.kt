package com.smbbrowser.plugin.archive

import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.FileOutputStream

class MultiFormatArchiveEngineTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun detectFormatAndStripExtension_handlesCommonArchives() {
        assertEquals(ArchiveFormat.SEVEN_Z, MultiFormatArchiveEngine.detectFormat("backup.7z"))
        assertEquals(ArchiveFormat.TAR_GZ, MultiFormatArchiveEngine.detectFormat("logs.tar.gz"))
        assertEquals(ArchiveFormat.TAR_GZ, MultiFormatArchiveEngine.detectFormat("logs.tgz"))
        assertEquals(ArchiveFormat.TAR_BZ2, MultiFormatArchiveEngine.detectFormat("src.tar.bz2"))
        assertEquals(ArchiveFormat.TAR_XZ, MultiFormatArchiveEngine.detectFormat("pkg.tar.xz"))
        assertEquals(ArchiveFormat.TAR, MultiFormatArchiveEngine.detectFormat("raw.tar"))
        assertEquals(ArchiveFormat.RAR, MultiFormatArchiveEngine.detectFormat("docs.rar"))
        assertEquals("logs", MultiFormatArchiveEngine.stripArchiveExtension("logs.tar.gz"))
    }

    @Test
    fun sevenZ_listAndExtractSingle_roundTripsCleanly() {
        val szFile = tempFolder.newFile("sample.7z")
        val payload = "轻舟 7z 插件解压测试".toByteArray(Charsets.UTF_8)
        SevenZOutputFile(szFile).use { out ->
            val entry = out.createArchiveEntry(tempFolder.newFile("hello.txt"), "docs/hello.txt")
            out.putArchiveEntry(entry)
            out.write(payload)
            out.closeArchiveEntry()
        }

        val entries = MultiFormatArchiveEngine.listEntries(szFile, ArchiveFormat.SEVEN_Z)
        assertEquals(1, entries.size)
        assertEquals("docs/hello.txt", entries[0].path)

        val baos = ByteArrayOutputStream()
        val written = MultiFormatArchiveEngine.extractSingle(
            localFile = szFile,
            format = ArchiveFormat.SEVEN_Z,
            targetPath = "docs/hello.txt",
            output = baos,
            isCancelled = { false },
            onBytesWritten = {},
        )
        assertEquals(payload.size.toLong(), written)
        assertEquals("轻舟 7z 插件解压测试", baos.toString("UTF-8"))
    }

    @Test
    fun tarGz_listAndExtractSingle_roundTripsCleanly() {
        val tgzFile = tempFolder.newFile("bundle.tar.gz")
        val payload = "tar.gz plugin payload".toByteArray(Charsets.UTF_8)
        TarArchiveOutputStream(GzipCompressorOutputStream(FileOutputStream(tgzFile))).use { tos ->
            val entry = TarArchiveEntry("sub/readme.md")
            entry.size = payload.size.toLong()
            tos.putArchiveEntry(entry)
            tos.write(payload)
            tos.closeArchiveEntry()
        }

        val entries = MultiFormatArchiveEngine.listEntries(tgzFile, ArchiveFormat.TAR_GZ)
        assertTrue(entries.any { it.path == "sub/readme.md" && !it.isDirectory })

        val baos = ByteArrayOutputStream()
        val written = MultiFormatArchiveEngine.extractSingle(
            localFile = tgzFile,
            format = ArchiveFormat.TAR_GZ,
            targetPath = "sub/readme.md",
            output = baos,
            isCancelled = { false },
            onBytesWritten = {},
        )
        assertEquals(payload.size.toLong(), written)
        assertEquals("tar.gz plugin payload", baos.toString("UTF-8"))
    }
}
