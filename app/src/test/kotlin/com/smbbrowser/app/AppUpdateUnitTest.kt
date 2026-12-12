package com.smbbrowser.app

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
    fun versionComparator_detectsPreReleasesAndSha256() {
        assertTrue(VersionComparator.isPreRelease("v2.1.0-beta.1"))
        assertTrue(VersionComparator.isPreRelease("2.1.0-RC1"))
        assertFalse(VersionComparator.isPreRelease("v2.1.0"))

        val validHash = "a".repeat(64)
        assertEquals(validHash, VersionComparator.extractSha256("Release notes\nSHA-256: $validHash\nDone"))
        assertNull(VersionComparator.extractSha256("No checksum here"))
    }
}
