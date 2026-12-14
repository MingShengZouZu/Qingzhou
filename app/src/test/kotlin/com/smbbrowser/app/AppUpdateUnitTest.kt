package com.smbbrowser.app

import com.smbbrowser.app.data.crypto.Sha256Verifier
import com.smbbrowser.app.data.update.VersionComparator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateUnitTest {

    @Test
    fun versionComparator_comparesSemanticVersionsCorrectly() {
        assertTrue(VersionComparator.isNewer("v2.0.1", "2.0.0"))
        assertTrue(VersionComparator.isNewer("2.1.0", "2.0.9"))
        assertTrue(VersionComparator.isNewer("3.0", "2.9.9"))
        assertFalse(VersionComparator.isNewer("v2.0.0", "2.0.0"))
        assertFalse(VersionComparator.isNewer("1.9.9", "2.0.0"))
        assertFalse(VersionComparator.isNewer("2.0.0", "2.0.1"))
    }

    @Test
    fun versionComparator_detectsPreReleasesAndBoundSha256() {
        assertTrue(VersionComparator.isPreRelease("v2.1.0-beta.1"))
        assertTrue(VersionComparator.isPreRelease("2.1.0-RC1"))
        assertFalse(VersionComparator.isPreRelease("v2.1.0"))

        val validHash = "a".repeat(64)
        val notes = "| `Qingzhou-v2.0.1.apk` | 6.0 MB | `$validHash` |"
        assertEquals(validHash, Sha256Verifier.extractSha256ForFile(notes, "Qingzhou-v2.0.1.apk"))
        assertNull(Sha256Verifier.extractSha256ForFile(notes, "Other-file.apk"))
    }
}
