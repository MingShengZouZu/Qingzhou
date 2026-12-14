package com.smbbrowser.app.data.crypto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.security.KeyStore
import java.util.jar.Attributes
import java.util.jar.JarEntry
import java.util.jar.JarFile
import java.util.jar.JarOutputStream
import java.util.jar.Manifest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PluginSignatureVerifierTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun jdkTool(name: String): String {
        val bin = File(System.getProperty("java.home"), "bin")
        val exe = File(bin, "$name.exe")
        return if (exe.isFile) exe.absolutePath else File(bin, name).absolutePath
    }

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

    private fun createSignedTestJar(jarName: String, pluginId: String): Pair<File, String> {
        val ksFile = File(tempFolder.root, "test-${System.nanoTime()}.p12")
        val pass = "testpass123"
        val alias = "testplugin"
        val keytoolProc = ProcessBuilder(
            jdkTool("keytool"),
            "-genkeypair",
            "-alias", alias,
            "-keyalg", "RSA",
            "-keysize", "2048",
            "-validity", "30",
            "-dname", "CN=QingzhouTest",
            "-storetype", "PKCS12",
            "-keystore", ksFile.absolutePath,
            "-storepass", pass,
            "-keypass", pass,
        ).redirectErrorStream(true).start()
        val keytoolOut = keytoolProc.inputStream.bufferedReader().readText()
        assertEquals("keytool failed: $keytoolOut", 0, keytoolProc.waitFor())

        val ks = KeyStore.getInstance("PKCS12").apply {
            ksFile.inputStream().use { load(it, pass.toCharArray()) }
        }
        val certSha256 = PluginSignatureVerifier.certSha256(ks.getCertificate(alias))

        val jarFile = buildUnsignedJar(jarName, includeDex = true, pluginId = pluginId)
        val signProc = ProcessBuilder(
            jdkTool("jarsigner"),
            "-keystore", ksFile.absolutePath,
            "-storetype", "PKCS12",
            "-storepass", pass,
            "-keypass", pass,
            "-digestalg", "SHA-256",
            jarFile.absolutePath,
            alias,
        ).redirectErrorStream(true).start()
        val signOut = signProc.inputStream.bufferedReader().readText()
        assertEquals("jarsigner failed: $signOut", 0, signProc.waitFor())

        return jarFile to certSha256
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

    @Test
    fun releaseMode_verifiesRealSignedJarAndRejectsWrongAnchorOrTamperedBytes() {
        // A03 regression: real PKCS12 test cert + jarsigner verification matrix
        val (signedJar, testCertSha) = createSignedTestJar("signed-office.dex.jar", pluginId = "office")

        // 1. Matching trusted cert anchor -> Verified
        val ok = PluginSignatureVerifier.verifyPluginJar(
            file = signedJar,
            trustedCertSha256 = testCertSha,
            requireSignature = true,
        )
        assertEquals(PluginVerifyResult.Verified(pluginId = "office", signerSha256 = testCertSha), ok)

        // 2. Wrong trusted cert anchor -> Rejected
        val wrongAnchor = PluginSignatureVerifier.verifyPluginJar(
            file = signedJar,
            trustedCertSha256 = "0".repeat(64),
            requireSignature = true,
        )
        assertTrue(wrongAnchor is PluginVerifyResult.Rejected)

        // 3. Tamper 1 byte of signed classes.dex -> Rejected via JarFile SecurityException
        val tampered = tempFolder.newFile("tampered-office.dex.jar")
        JarFile(signedJar, false).use { src ->
            ZipOutputStream(FileOutputStream(tampered)).use { zos ->
                val entries = src.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    zos.putNextEntry(ZipEntry(entry.name))
                    val bytes = src.getInputStream(entry).readBytes()
                    if (entry.name == "classes.dex" && bytes.isNotEmpty()) {
                        bytes[bytes.lastIndex] = (bytes[bytes.lastIndex].toInt() xor 0xFF).toByte()
                    }
                    zos.write(bytes)
                    zos.closeEntry()
                }
            }
        }
        val tamperedRes = PluginSignatureVerifier.verifyPluginJar(
            file = tampered,
            trustedCertSha256 = testCertSha,
            requireSignature = true,
        )
        assertTrue(tamperedRes is PluginVerifyResult.Rejected)
    }
}
