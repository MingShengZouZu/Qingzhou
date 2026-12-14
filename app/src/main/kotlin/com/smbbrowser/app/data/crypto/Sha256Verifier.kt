package com.smbbrowser.app.data.crypto

import java.io.File
import java.security.MessageDigest
import java.util.Locale

sealed interface Sha256VerifyResult {
    data class Valid(val sha256: String) : Sha256VerifyResult
    data object MissingChecksum : Sha256VerifyResult
    data class Mismatch(val expected: String, val actual: String) : Sha256VerifyResult
}

/**
 * Fail-closed SHA-256 checksum parser & verifier shared by in-app APK updater
 * and online `.dex.jar` plugin installer.
 */
object Sha256Verifier {
    private val HEX_64_REGEX = Regex("^[0-9a-f]{64}$")
    private val SUMS_LINE_REGEX = Regex("^([0-9a-fA-F]{64})\\s+[*]?(.+)$")
    private val INLINE_HEX_64_REGEX = Regex("(?i)\\b([0-9a-f]{64})\\b")

    /**
     * Normalizes a raw SHA-256 digest (accepts optional `sha256:` prefix) and
     * returns lowercase 64-char hex, or null if invalid.
     */
    fun normalizeSha256(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim()
            .removePrefix("sha256:")
            .removePrefix("SHA256:")
            .trim()
            .lowercase(Locale.ROOT)
        return cleaned.takeIf { HEX_64_REGEX.matches(it) }
    }

    /**
     * Parses a standard `SHA256SUMS.txt` payload (`<64hex>  <filename>`) into a
     * map of lowercase basename -> lowercase 64-char SHA-256.
     */
    fun parseSha256Sums(content: String): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        content.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEach
            val match = SUMS_LINE_REGEX.matchEntire(line) ?: return@forEach
            val digest = match.groupValues[1].lowercase(Locale.ROOT)
            val fileToken = match.groupValues[2].trim().trim('"', '\'')
            val baseName = fileToken.substringAfterLast('/').substringAfterLast('\\')
            if (baseName.isNotEmpty()) {
                result[baseName.lowercase(Locale.ROOT)] = digest
            }
        }
        return result
    }

    /**
     * Looks up the expected SHA-256 for [fileName] from parsed `SHA256SUMS.txt`.
     */
    fun lookupChecksum(sums: Map<String, String>, fileName: String): String? {
        val key = fileName.trim().substringAfterLast('/').substringAfterLast('\\').lowercase(Locale.ROOT)
        return normalizeSha256(sums[key])
    }

    /**
     * Extracts a 64-char SHA-256 from release notes specifically on a line that
     * mentions [fileName] (e.g. Markdown checksum table row), preventing cross-file mismatch.
     */
    fun extractSha256ForFile(releaseNotes: String, fileName: String): String? {
        val target = fileName.trim()
        if (target.isEmpty()) return null
        // N09 fix: exact filename token boundary prevents "app.apk" from matching "app.apk.bak"
        val exactToken = Regex("(?i)(?<![A-Za-z0-9._-])${Regex.escape(target)}(?![A-Za-z0-9._-])")
        releaseNotes.lineSequence().forEach { line ->
            if (exactToken.containsMatchIn(line)) {
                val hex = INLINE_HEX_64_REGEX.find(line)?.groupValues?.getOrNull(1)
                val normalized = normalizeSha256(hex)
                if (normalized != null) return normalized
            }
        }
        return null
    }

    /**
     * Streams [file] and computes its 64-char lowercase SHA-256 digest.
     */
    fun computeFileSha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(64 * 1024)
        file.inputStream().use { input ->
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                md.update(buf, 0, read)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /**
     * Strictly verifies [file] against [expectedSha256] using fail-closed semantics:
     * missing or malformed checksums are rejected instead of silently skipped.
     */
    fun verifyFile(file: File, expectedSha256: String?): Sha256VerifyResult {
        val expected = normalizeSha256(expectedSha256) ?: return Sha256VerifyResult.MissingChecksum
        if (!file.isFile) return Sha256VerifyResult.Mismatch(expected = expected, actual = "")
        val actual = computeFileSha256(file)
        return if (actual.equals(expected, ignoreCase = true)) {
            Sha256VerifyResult.Valid(actual)
        } else {
            Sha256VerifyResult.Mismatch(expected = expected, actual = actual)
        }
    }
}
