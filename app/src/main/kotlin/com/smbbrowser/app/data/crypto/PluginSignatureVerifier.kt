package com.smbbrowser.app.data.crypto

import java.io.File
import java.security.MessageDigest
import java.security.cert.Certificate
import java.util.Locale
import java.util.jar.JarEntry
import java.util.jar.JarFile

sealed interface PluginVerifyResult {
    data class Verified(
        val pluginId: String?,
        val signerSha256: String?,
    ) : PluginVerifyResult

    data class Rejected(val reason: String) : PluginVerifyResult
}

/**
 * Pure static JAR signature & manifest verifier for `.dex.jar` plugins.
 * Runs BEFORE `DexClassLoader` is ever instantiated, so untrusted or tampered
 * bytecode can never execute.
 */
object PluginSignatureVerifier {
    const val MANIFEST_PLUGIN_ID_ATTR = "Qingzhou-Plugin-Id"
    const val OFFICIAL_CERT_SHA256 = "3a55072363061538cd35c60a703d8fec8d3cdf1173b2d6f327a1e46ecf4c33ab"

    private const val READ_BUFFER_SIZE = 32 * 1024

    fun verifyPluginJar(
        file: File,
        trustedCertSha256: String = OFFICIAL_CERT_SHA256,
        requireSignature: Boolean = true,
    ): PluginVerifyResult {
        if (!file.isFile || file.length() <= 0L) {
            return PluginVerifyResult.Rejected("插件文件不存在或为空")
        }
        val expectedCert = Sha256Verifier.normalizeSha256(trustedCertSha256)
        if (requireSignature && expectedCert == null) {
            return PluginVerifyResult.Rejected("内置可信证书指纹配置无效")
        }
        return runCatching {
            verifyJarInternal(file, expectedCert, requireSignature)
        }.getOrElse { err ->
            val detail = if (err is SecurityException) "JAR 签名摘要校验不通过（文件可能已被篡改）" else (err.message ?: "无法解析插件包")
            PluginVerifyResult.Rejected("插件安全校验失败：$detail")
        }
    }

    private fun drainEntry(jar: JarFile, entry: JarEntry, buffer: ByteArray) {
        jar.getInputStream(entry).use { input ->
            while (input.read(buffer) > 0) {
                // Drain stream to trigger JAR signature digest verification
            }
        }
    }

    private fun verifyJarInternal(
        file: File,
        expectedCert: String?,
        requireSignature: Boolean,
    ): PluginVerifyResult {
        JarFile(file, true).use { jar ->
            var hasClassesDex = false
            var verifiedSigner: String? = null
            val buffer = ByteArray(READ_BUFFER_SIZE)

            val entries = jar.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (entry.isDirectory) continue
                drainEntry(jar, entry, buffer)
                if (entry.name.equals("classes.dex", ignoreCase = true)) {
                    hasClassesDex = true
                }
                if (!isMetaInfSignatureEntry(entry.name)) {
                    val entryCert = extractTrustedSigner(entry, expectedCert)
                    if (requireSignature && entryCert == null) {
                        return PluginVerifyResult.Rejected(
                            "正式版仅允许加载官方签名的轻舟插件包（条目 ${entry.name} 未通过官方验签）",
                        )
                    }
                    if (entryCert != null) verifiedSigner = entryCert
                }
            }

            if (!hasClassesDex) {
                return PluginVerifyResult.Rejected("无效的插件包：缺少 classes.dex")
            }
            if (requireSignature && verifiedSigner == null) {
                return PluginVerifyResult.Rejected("正式版仅允许加载官方签名的轻舟插件包")
            }

            val pluginId = jar.manifest?.mainAttributes?.getValue(MANIFEST_PLUGIN_ID_ATTR)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            return PluginVerifyResult.Verified(pluginId = pluginId, signerSha256 = verifiedSigner)
        }
    }

    private fun isMetaInfSignatureEntry(name: String): Boolean {
        val upper = name.uppercase(Locale.ROOT)
        return upper.startsWith("META-INF/")
    }

    private fun extractTrustedSigner(entry: JarEntry, expectedCert: String?): String? {
        val certs: Array<Certificate> = entry.certificates ?: return null
        if (certs.isEmpty()) return null
        for (cert in certs) {
            val digest = certSha256(cert)
            if (expectedCert == null || digest.equals(expectedCert, ignoreCase = true)) {
                return digest
            }
        }
        return null
    }

    fun certSha256(cert: Certificate): String {
        val md = MessageDigest.getInstance("SHA-256")
        return md.digest(cert.encoded).joinToString("") { "%02x".format(it) }
    }
}
