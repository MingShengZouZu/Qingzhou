package com.smbbrowser.app.data.crypto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class Sha256VerifierTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun parseSha256Sums_handlesStandardAndBinaryMarkers() {
        val apkHash = "4509f62bed75ffa7a265e95a7a4102213f8552ef25cc0b396da51d8234ae13e0"
        val officeHash = "26cf2e79304020902b1f6f7ff2f761d0dd342e109c103274696eaa19be8cf774"
        val archiveHash = "6d1a07eab0bff398d74d5c980cd20c3a44baede48d220098174038939c6027a4"

        val payload = """
            # Qingzhou v2.0.0 checksums
            ${apkHash.uppercase()}  Qingzhou-v2.0.0.apk
            $officeHash *dist/Qingzhou-plugin-office.dex.jar
            $archiveHash  Qingzhou-plugin-archive.dex.jar
            invalid-line-ignored
        """.trimIndent()

        val sums = Sha256Verifier.parseSha256Sums(payload)
        assertEquals(apkHash, Sha256Verifier.lookupChecksum(sums, "Qingzhou-v2.0.0.apk"))
        assertEquals(officeHash, Sha256Verifier.lookupChecksum(sums, "Qingzhou-plugin-office.dex.jar"))
        assertEquals(archiveHash, Sha256Verifier.lookupChecksum(sums, "Qingzhou-plugin-archive.dex.jar"))
        assertNull(Sha256Verifier.lookupChecksum(sums, "unknown.apk"))
    }

    @Test
    fun normalizeSha256_acceptsGitHubDigestPrefixAndRejectsMalformed() {
        val valid = "4509f62bed75ffa7a265e95a7a4102213f8552ef25cc0b396da51d8234ae13e0"
        assertEquals(valid, Sha256Verifier.normalizeSha256("sha256:${valid.uppercase()}"))
        assertEquals(valid, Sha256Verifier.normalizeSha256("  $valid  "))
        assertNull(Sha256Verifier.normalizeSha256(null))
        assertNull(Sha256Verifier.normalizeSha256(""))
        assertNull(Sha256Verifier.normalizeSha256("sha256:123456"))
        assertNull(Sha256Verifier.normalizeSha256("z".repeat(64)))
    }

    @Test
    fun extractSha256ForFile_matchesExactTableRowWithoutCrossFileLeak() {
        val apkHash = "4509f62bed75ffa7a265e95a7a4102213f8552ef25cc0b396da51d8234ae13e0"
        val officeHash = "26cf2e79304020902b1f6f7ff2f761d0dd342e109c103274696eaa19be8cf774"
        val notes = """
            | 文件 | 大小 | SHA-256 |
            | :--- | ---: | :--- |
            | `Qingzhou-v2.0.0.apk` | 5.95 MB | `$apkHash` |
            | `Qingzhou-plugin-office.dex.jar` | 44.3 KB | `$officeHash` |
        """.trimIndent()

        assertEquals(apkHash, Sha256Verifier.extractSha256ForFile(notes, "Qingzhou-v2.0.0.apk"))
        assertEquals(officeHash, Sha256Verifier.extractSha256ForFile(notes, "Qingzhou-plugin-office.dex.jar"))
        assertNull(Sha256Verifier.extractSha256ForFile(notes, "Qingzhou-plugin-archive.dex.jar"))

        // N09 regression: shorter filename must not match longer filename containing it as substring
        val similarNotes = "| `Qingzhou-v2.0.0.apk.bak` | 5.95 MB | `$apkHash` |"
        assertNull(Sha256Verifier.extractSha256ForFile(similarNotes, "Qingzhou-v2.0.0.apk"))
    }

    @Test
    fun verifyFile_passesOnExactMatchAndFailsClosedOnMissingOrTampered() {
        val file = tempFolder.newFile("plugin.dex.jar")
        file.writeBytes("Qingzhou-official-plugin-bytes".toByteArray(Charsets.UTF_8))
        val officialHash = Sha256Verifier.computeFileSha256(file)

        // 1. Exact official digest -> Valid
        val ok = Sha256Verifier.verifyFile(file, "sha256:$officialHash")
        assertEquals(Sha256VerifyResult.Valid(officialHash), ok)

        // 2. Missing or malformed checksum -> Fail-Closed (never silently pass)
        assertEquals(Sha256VerifyResult.MissingChecksum, Sha256Verifier.verifyFile(file, null))
        assertEquals(Sha256VerifyResult.MissingChecksum, Sha256Verifier.verifyFile(file, ""))
        assertEquals(Sha256VerifyResult.MissingChecksum, Sha256Verifier.verifyFile(file, "not-a-hash"))

        // 3. Single-byte tamper -> Mismatch
        file.writeBytes("Qingzhou-official-plugin-byteX".toByteArray(Charsets.UTF_8))
        val tampered = Sha256Verifier.verifyFile(file, officialHash)
        assertTrue(tampered is Sha256VerifyResult.Mismatch)
        val mismatch = tampered as Sha256VerifyResult.Mismatch
        assertEquals(officialHash, mismatch.expected)
        assertTrue(mismatch.actual.length == 64 && mismatch.actual != officialHash)
    }
}
