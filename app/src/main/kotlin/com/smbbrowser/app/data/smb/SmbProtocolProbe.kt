package com.smbbrowser.app.data.smb

import java.io.DataInputStream
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Result of probing an SMB server's TCP reachability and SMB2/SMB3 dialect support.
 */
sealed interface SmbProtocolStatus {
    data class Supported(
        val dialectLabel: String,
        val shortLabel: String = SmbProtocolProbe.toShortLabel(dialectLabel),
    ) : SmbProtocolStatus

    data object Unsupported : SmbProtocolStatus
    data object Offline : SmbProtocolStatus

    val isOnline: Boolean
        get() = this is Supported || this is Unsupported
}

/**
 * Lightweight, zero-auth SMB2/SMB3 dialect probe (MS-SMB2 §2.2.3).
 * Connects via TCP, sends a standards-compliant SMB2/SMB3.1.1 Negotiate request
 * (including SMB2_PREAUTH_INTEGRITY_CAPABILITIES negotiate context) and inspects
 * the server's Negotiate response:
 *  - \xFE'S''M''B' + STATUS_SUCCESS -> Supported (exact negotiated dialect + major shortLabel)
 *  - \xFF'S''M''B' or SMB2 rejection/close -> Unsupported (e.g. SMB1-only device)
 *  - TCP timeout / refused -> Offline
 */
object SmbProtocolProbe {

    private val SMB2_MAGIC = byteArrayOf(0xFE.toByte(), 'S'.code.toByte(), 'M'.code.toByte(), 'B'.code.toByte())
    private val SMB1_MAGIC = byteArrayOf(0xFF.toByte(), 'S'.code.toByte(), 'M'.code.toByte(), 'B'.code.toByte())

    fun toShortLabel(dialectLabel: String): String = when {
        dialectLabel.startsWith("SMB 3") -> "SMB 3"
        dialectLabel.startsWith("SMB 2") -> "SMB 2"
        else -> dialectLabel
    }

    fun probe(host: String, port: Int, connectTimeoutMs: Int = 550, readTimeoutMs: Int = 650): SmbProtocolStatus {
        val primary = probeOnce(host, port, buildSmb2NegotiatePacket(includeSmb311 = true), connectTimeoutMs, readTimeoutMs)
        if (primary is SmbProtocolStatus.Supported || primary is SmbProtocolStatus.Offline) {
            return primary
        }
        // Fallback for older NAS/Samba stacks that reject SMB 3.1.1 NegotiateContexts.
        return probeOnce(host, port, buildSmb2NegotiatePacket(includeSmb311 = false), connectTimeoutMs, readTimeoutMs)
    }

    private fun probeOnce(
        host: String,
        port: Int,
        requestPacket: ByteArray,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
    ): SmbProtocolStatus {
        return runCatching {
            Socket().use { sock ->
                sock.connect(InetSocketAddress(host, port), connectTimeoutMs)
                sock.soTimeout = readTimeoutMs
                val out = sock.getOutputStream()
                out.write(requestPacket)
                out.flush()

                val input = DataInputStream(sock.getInputStream())
                val nbHeader = ByteArray(4)
                val readHeader = runCatching {
                    input.readFully(nbHeader)
                    true
                }.getOrDefault(false)
                if (!readHeader) {
                    return SmbProtocolStatus.Unsupported
                }
                val payloadLen = ((nbHeader[1].toInt() and 0xFF) shl 16) or
                    ((nbHeader[2].toInt() and 0xFF) shl 8) or
                    (nbHeader[3].toInt() and 0xFF)
                if (payloadLen < 4 || payloadLen > 65536) {
                    return SmbProtocolStatus.Unsupported
                }
                val toRead = payloadLen.coerceAtMost(256)
                val payload = ByteArray(toRead)
                val readBody = runCatching {
                    input.readFully(payload)
                    true
                }.getOrDefault(false)
                if (!readBody) {
                    return SmbProtocolStatus.Unsupported
                }
                parseNegotiatePayload(payload)
            }
        }.getOrElse {
            SmbProtocolStatus.Offline
        }
    }

    internal fun buildSmb2NegotiatePacket(includeSmb311: Boolean = true): ByteArray {
        val dialects = if (includeSmb311) {
            intArrayOf(0x0202, 0x0210, 0x0300, 0x0302, 0x0311)
        } else {
            intArrayOf(0x0202, 0x0210, 0x0300, 0x0302)
        }
        val bodyBeforeContexts = 36 + dialects.size * 2
        val headerAndBody = 64 + bodyBeforeContexts
        val contextPadding = if (includeSmb311) (8 - (headerAndBody % 8)) % 8 else 0
        // SMB2_PREAUTH_INTEGRITY_CAPABILITIES context: 8-byte header + 38-byte body (SHA-512 + 32-byte salt)
        val contextLen = if (includeSmb311) 8 + 38 else 0
        val smbLen = headerAndBody + contextPadding + contextLen
        val packet = ByteArray(4 + smbLen)

        // NetBIOS Session Service 4-byte length prefix
        packet[0] = 0x00
        packet[1] = ((smbLen shr 16) and 0xFF).toByte()
        packet[2] = ((smbLen shr 8) and 0xFF).toByte()
        packet[3] = (smbLen and 0xFF).toByte()

        // SMB2 Header (64 bytes starting at offset 4)
        val h = 4
        packet[h + 0] = SMB2_MAGIC[0]
        packet[h + 1] = SMB2_MAGIC[1]
        packet[h + 2] = SMB2_MAGIC[2]
        packet[h + 3] = SMB2_MAGIC[3]
        // StructureSize = 64 (LE)
        packet[h + 4] = 64
        packet[h + 5] = 0
        // Command = 0x0000 (SMB2 NEGOTIATE), CreditRequest = 1
        packet[h + 14] = 1

        // SMB2 NEGOTIATE Request Body (starting at offset 68)
        val b = h + 64
        // StructureSize = 36 (LE)
        packet[b + 0] = 36
        packet[b + 1] = 0
        // DialectCount
        packet[b + 2] = dialects.size.toByte()
        packet[b + 3] = 0
        // SecurityMode = 1 (Signing enabled)
        packet[b + 4] = 1
        packet[b + 5] = 0
        // ClientGuid (16 non-zero bytes starting at b + 12)
        for (i in 0 until 16) {
            packet[b + 12 + i] = (0x51 + i).toByte()
        }
        if (includeSmb311) {
            val ctxOffsetFromSmbHeader = headerAndBody + contextPadding
            packet[b + 28] = (ctxOffsetFromSmbHeader and 0xFF).toByte()
            packet[b + 29] = ((ctxOffsetFromSmbHeader shr 8) and 0xFF).toByte()
            packet[b + 30] = ((ctxOffsetFromSmbHeader shr 16) and 0xFF).toByte()
            packet[b + 31] = ((ctxOffsetFromSmbHeader shr 24) and 0xFF).toByte()
            // NegotiateContextCount = 1
            packet[b + 32] = 1
            packet[b + 33] = 0
        }
        // Dialects start at body offset 36
        var off = b + 36
        for (d in dialects) {
            packet[off] = (d and 0xFF).toByte()
            packet[off + 1] = ((d shr 8) and 0xFF).toByte()
            off += 2
        }
        if (includeSmb311) {
            val c = h + headerAndBody + contextPadding
            // ContextType = 0x0001 (SMB2_PREAUTH_INTEGRITY_CAPABILITIES)
            packet[c + 0] = 0x01
            packet[c + 1] = 0x00
            // DataLength = 38
            packet[c + 2] = 38
            packet[c + 3] = 0
            // HashAlgorithmCount = 1
            packet[c + 8] = 0x01
            packet[c + 9] = 0x00
            // SaltLength = 32
            packet[c + 10] = 32
            packet[c + 11] = 0
            // HashAlgorithms[0] = 0x0001 (SHA-512)
            packet[c + 12] = 0x01
            packet[c + 13] = 0x00
            // 32-byte Salt
            for (i in 0 until 32) {
                packet[c + 14 + i] = ((i * 7 + 19) and 0xFF).toByte()
            }
        }
        return packet
    }

    internal fun parseNegotiatePayload(payload: ByteArray): SmbProtocolStatus {
        if (payload.size < 4) return SmbProtocolStatus.Unsupported
        val isSmb2 = payload[0] == SMB2_MAGIC[0] &&
            payload[1] == SMB2_MAGIC[1] &&
            payload[2] == SMB2_MAGIC[2] &&
            payload[3] == SMB2_MAGIC[3]
        if (isSmb2) {
            // Check NTStatus in SMB2 header (offset 8..11) — 0 means STATUS_SUCCESS
            if (payload.size >= 70) {
                val ntStatus = (payload[8].toInt() and 0xFF) or
                    ((payload[9].toInt() and 0xFF) shl 8) or
                    ((payload[10].toInt() and 0xFF) shl 16) or
                    ((payload[11].toInt() and 0xFF) shl 24)
                if (ntStatus != 0) {
                    return SmbProtocolStatus.Unsupported
                }
                val dialect = (payload[68].toInt() and 0xFF) or
                    ((payload[69].toInt() and 0xFF) shl 8)
                val label = when (dialect) {
                    0x0202 -> "SMB 2.0.2"
                    0x0210 -> "SMB 2.1"
                    0x0300 -> "SMB 3.0"
                    0x0302 -> "SMB 3.0.2"
                    0x0311 -> "SMB 3.1.1"
                    0x02FF -> "SMB 2/3"
                    else -> "SMB 2/3"
                }
                return SmbProtocolStatus.Supported(label)
            }
            return SmbProtocolStatus.Supported("SMB 2/3")
        }
        val isSmb1 = payload[0] == SMB1_MAGIC[0] &&
            payload[1] == SMB1_MAGIC[1] &&
            payload[2] == SMB1_MAGIC[2] &&
            payload[3] == SMB1_MAGIC[3]
        if (isSmb1) return SmbProtocolStatus.Unsupported
        return SmbProtocolStatus.Unsupported
    }
}
