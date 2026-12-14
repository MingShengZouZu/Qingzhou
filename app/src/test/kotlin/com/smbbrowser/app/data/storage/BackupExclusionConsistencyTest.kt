package com.smbbrowser.app.data.storage

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Cross-checks that AndroidManifest.xml, backup_rules.xml, data_extraction_rules.xml,
 * and ServerRepository.kt stay strictly aligned on the credential SharedPreferences filename.
 */
class BackupExclusionConsistencyTest {

    private fun resolveAppMainDir(): File {
        val candidates = listOf(
            File("src/main"),
            File("app/src/main"),
        )
        return candidates.first { it.isDirectory }
    }

    @Test
    fun manifestAndBackupRulesExcludeActualServerCredentialPrefs() {
        val mainDir = resolveAppMainDir()
        val manifest = File(mainDir, "AndroidManifest.xml").readText(Charsets.UTF_8)
        val backupRules = File(mainDir, "res/xml/backup_rules.xml").readText(Charsets.UTF_8)
        val extractionRules = File(mainDir, "res/xml/data_extraction_rules.xml").readText(Charsets.UTF_8)
        val repoSource = File(mainDir, "kotlin/com/smbbrowser/app/data/storage/ServerRepository.kt")
            .readText(Charsets.UTF_8)

        val prefsMatch = Regex("""PREFS_NAME\s*=\s*"([^"]+)"""").find(repoSource)
        assertTrue("ServerRepository.kt must declare PREFS_NAME", prefsMatch != null)
        val prefsXmlName = "${prefsMatch!!.groupValues[1]}.xml"

        assertTrue(
            "AndroidManifest.xml must bind android:fullBackupContent=\"@xml/backup_rules\"",
            manifest.contains("""android:fullBackupContent="@xml/backup_rules""""),
        )
        assertTrue(
            "AndroidManifest.xml must bind android:dataExtractionRules=\"@xml/data_extraction_rules\"",
            manifest.contains("""android:dataExtractionRules="@xml/data_extraction_rules""""),
        )
        assertTrue(
            "backup_rules.xml must exclude $prefsXmlName",
            backupRules.contains("""<exclude domain="sharedpref" path="$prefsXmlName" />"""),
        )
        assertTrue(
            "data_extraction_rules.xml must exclude $prefsXmlName in cloud-backup and device-transfer",
            extractionRules.split("""path="$prefsXmlName"""").size - 1 >= 2,
        )
    }
}
