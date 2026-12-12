package com.smbbrowser.app.data.smb

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.concurrent.atomic.AtomicInteger

data class DiscoveredHost(
    val ip: String,
    val hostName: String?,
    val port: Int = 445,
) {
    val displayName: String
        get() = hostName?.takeIf { it.isNotBlank() && it != ip } ?: ip
}

sealed interface LanScanUpdate {
    data class Started(val subnetLabel: String) : LanScanUpdate
    data class Progress(val scanned: Int, val total: Int) : LanScanUpdate
    data class Found(val host: DiscoveredHost) : LanScanUpdate
    data class Error(val message: String) : LanScanUpdate
    data object Finished : LanScanUpdate
}

class LanScanner {
    fun scanSubnet(): Flow<LanScanUpdate> = channelFlow {
        val localIp = withContext(Dispatchers.IO) { findLocalPrivateIpv4() }
        if (localIp == null) {
            send(LanScanUpdate.Error("未检测到局域网 Wi-Fi 连接，请先连接到局域网后再扫描。"))
            send(LanScanUpdate.Finished)
            return@channelFlow
        }

        val prefix = localIp.substringBeforeLast('.')
        val selfOctet = localIp.substringAfterLast('.').toIntOrNull() ?: -1
        val targets = (1..254).filter { it != selfOctet }
        val total = targets.size

        send(LanScanUpdate.Started("$prefix.0/24"))

        val scannedCount = AtomicInteger(0)
        val semaphore = Semaphore(CONCURRENCY)

        withContext(Dispatchers.IO) {
            coroutineScope {
                targets.map { lastOctet ->
                    async {
                        semaphore.withPermit {
                            val ip = "$prefix.$lastOctet"
                            if (isPortOpen(ip, SMB_PORT, CONNECT_TIMEOUT_MS)) {
                                val resolvedName = resolveNetBiosName(ip) ?: resolveDnsHostName(ip)
                                send(
                                    LanScanUpdate.Found(
                                        DiscoveredHost(
                                            ip = ip,
                                            hostName = resolvedName,
                                            port = SMB_PORT,
                                        ),
                                    ),
                                )
                            }
                            val done = scannedCount.incrementAndGet()
                            if (done % 8 == 0 || done == total) {
                                send(LanScanUpdate.Progress(done, total))
                            }
                        }
                    }
                }.awaitAll()
            }
        }
        send(LanScanUpdate.Finished)
    }

    private fun findLocalPrivateIpv4(): String? {
        val interfaces = runCatching { NetworkInterface.getNetworkInterfaces()?.toList() }.getOrNull()
            ?: return null
        val candidates = mutableListOf<Pair<Int, String>>()
        for (iface in interfaces) {
            if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
            val name = iface.name.lowercase()
            val priority = when {
                name.startsWith("wlan") || name.startsWith("wifi") -> 0
                name.startsWith("eth") || name.startsWith("en") -> 1
                name.startsWith("ap") -> 2
                else -> 3
            }
            for (addr in iface.inetAddresses.toList()) {
                if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                    addr.hostAddress?.let { ip -> candidates.add(priority to ip) }
                }
            }
        }
        return candidates.minByOrNull { it.first }?.second
    }

    private fun isPortOpen(ip: String, port: Int, timeoutMs: Int): Boolean {
        return runCatching {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(ip, port), timeoutMs)
                true
            }
        }.getOrDefault(false)
    }

    private fun resolveDnsHostName(ip: String): String? {
        return runCatching {
            val host = InetAddress.getByName(ip).canonicalHostName
            host.takeIf { it.isNotBlank() && it != ip }?.substringBefore('.')
        }.getOrNull()
    }

    /**
     * Sends a standard NetBIOS Node Status (NBSTAT) UDP query to port 137 to retrieve
     * the real Windows / Samba computer name (e.g. DESKTOP-XXXX or MY-NAS).
     */
    private fun resolveNetBiosName(ip: String): String? {
        return runCatching {
            DatagramSocket().use { socket ->
                socket.soTimeout = NBSTAT_TIMEOUT_MS
                val address = InetAddress.getByName(ip)
                val request = DatagramPacket(NBSTAT_QUERY, NBSTAT_QUERY.size, address, 137)
                socket.send(request)

                val buffer = ByteArray(1024)
                val response = DatagramPacket(buffer, buffer.size)
                socket.receive(response)
                parseNetBiosResponse(buffer, response.length)
            }
        }.getOrNull()
    }

    companion object {
        private const val SMB_PORT = 445
        private const val CONCURRENCY = 48
        private const val CONNECT_TIMEOUT_MS = 320
        private const val NBSTAT_TIMEOUT_MS = 400

        // Standard NetBIOS Node Status Request ("*" wildcard name, type NBSTAT 0x0021, class IN 0x0001)
        private val NBSTAT_QUERY = byteArrayOf(
            0xA2.toByte(), 0x48, 0x00, 0x00, 0x00, 0x01, 0x00, 0x00,
            0x00, 0x00, 0x00, 0x00, 0x20, 0x43, 0x4B, 0x41,
            0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
            0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
            0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
            0x41, 0x41, 0x41, 0x41, 0x41, 0x00, 0x00, 0x21,
            0x00, 0x01,
        )

        internal fun parseNetBiosResponse(data: ByteArray, length: Int): String? {
            // Header (12) + Encoded Name (34) + Type/Class/TTL/DataLen (10) + NumberOfNames (1) = 57 bytes
            if (length < 57) return null
            val numNames = data[56].toInt() and 0xFF
            var offset = 57
            var fallback: String? = null
            for (i in 0 until numNames) {
                if (offset + 18 > length) break
                val rawName = String(data, offset, 15, Charsets.US_ASCII).trim()
                val suffix = data[offset + 15].toInt() and 0xFF
                val flags = ((data[offset + 16].toInt() and 0xFF) shl 8) or (data[offset + 17].toInt() and 0xFF)
                val isGroup = (flags and 0x8000) != 0
                if (rawName.isNotEmpty() && !isGroup) {
                    if (suffix == 0x20 || suffix == 0x00) {
                        return rawName
                    }
                    if (fallback == null) fallback = rawName
                }
                offset += 18
            }
            return fallback
        }
    }
}
