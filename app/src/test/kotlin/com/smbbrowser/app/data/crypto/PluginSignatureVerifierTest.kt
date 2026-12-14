package com.smbbrowser.app.data.crypto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.util.jar.Attributes
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import java.util.jar.Manifest

class PluginSignatureVerifierTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun buildUnsignedJar(name: String, includeDex: Boolean, pluginId: String?): File {
        val out = tempFolder.newFile(name)
        val manifest = Manifest().apply {
            mainAttributes[Attributes.Name.MANIFEST_VERSION] = "1.0"
            if (pluginId != null) {
                mainAttributes.putValue(PluginSignatureVerifier.MANIFEST_PLUGIN_ID_ATTR, pluginId)
            }
        }
        JarOutputStream(FileOutputStream(out), manifest).use { jos ->
            if (includeDex) {
                jos.putNextEntry(JarEntry("classes.dex"))
                jos.write("dex\n039\u0000fake-dex-payload".toByteArray(Charsets.UTF_8))
                jos.closeEntry()
            }
        }
        return out
    }

    @Test
    fun releaseMode_rejectsUnsignedLocalDexJarBeforeAnyExecution() {
        val unsigned = buildUnsignedJar("unsigned-office.dex.jar", includeDex = true, pluginId = "office")
        val result = PluginSignatureVerifier.verifyPluginJar(
            file = unsigned,
            requireSignature = true,
        )
        assertTrue(result is PluginVerifyResult.Rejected)
    }

    @Test
    fun debugMode_acceptsUnsignedJarAndExtractsStaticPluginId() {
        val unsigned = buildUnsignedJar("debug-office.dex.jar", includeDex = true, pluginId = "office")
        val result = PluginSignatureVerifier.verifyPluginJar(
            file = unsigned,
            requireSignature = false,
        )
        assertEquals(PluginVerifyResult.Verified(pluginId = "office", signerSha256 = null), result)
    }

    @Test
    fun missingClassesDex_isRejectedEvenInDebugMode() {
        val noDex = buildUnsignedJar("empty.dex.jar", includeDex = false, pluginId = "office")
        val result = PluginSignatureVerifier.verifyPluginJar(
            file = noDex,
            requireSignature = false,
        )
        assertTrue(result is PluginVerifyResult.Rejected)
    }
}
