package com.smbbrowser.app.data.smb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmbProtocolProbeTest {

    @Test
    fun buildPacket_hasValidNetBiosAndSmb2Header() {
        val pkt = SmbProtocolProbe.buildSmb2NegotiatePacket()
        val payloadLen = ((pkt[1].toInt() and 0xFF) shl 16) or
            ((pkt[2].toInt() and 0xFF) shl 8) or
            (pkt[3].toInt() and 0xFF)
        assertEquals(pkt.size - 4, payloadLen)
        assertEquals(0xFE.toByte(), pkt[4])
        assertEquals('S'.code.toByte(), pkt[5])
        assertEquals('M'.code.toByte(), pkt[6])
        assertEquals('B'.code.toByte(), pkt[7])
    }

    @Test
    fun parseNegotiatePayload_recognizesSmb2AndSmb3Dialects() {
        fun makeSmb2Resp(dialect: Int, ntStatus: Int = 0): ByteArray {
            val buf = ByteArray(72)
            buf[0] = 0xFE.toByte()
            buf[1] = 'S'.code.toByte()
            buf[2] = 'M'.code.toByte()
            buf[3] = 'B'.code.toByte()
            buf[8] = (ntStatus and 0xFF).toByte()
            buf[9] = ((ntStatus shr 8) and 0xFF).toByte()
            buf[10] = ((ntStatus shr 16) and 0xFF).toByte()
            buf[11] = ((ntStatus shr 24) and 0xFF).toByte()
            buf[68] = (dialect and 0xFF).toByte()
            buf[69] = ((dialect shr 8) and 0xFF).toByte()
            return buf
        }

        assertEquals(SmbProtocolStatus.Supported("SMB 3.1.1", "SMB 3"), SmbProtocolProbe.parseNegotiatePayload(makeSmb2Resp(0x0311)))
        assertEquals(SmbProtocolStatus.Supported("SMB 3.0.2", "SMB 3"), SmbProtocolProbe.parseNegotiatePayload(makeSmb2Resp(0x0302)))
        assertEquals(SmbProtocolStatus.Supported("SMB 3.0", "SMB 3"), SmbProtocolProbe.parseNegotiatePayload(makeSmb2Resp(0x0300)))
        assertEquals(SmbProtocolStatus.Supported("SMB 2.1", "SMB 2"), SmbProtocolProbe.parseNegotiatePayload(makeSmb2Resp(0x0210)))
        assertEquals(SmbProtocolStatus.Supported("SMB 2.0.2", "SMB 2"), SmbProtocolProbe.parseNegotiatePayload(makeSmb2Resp(0x0202)))
        assertEquals(SmbProtocolStatus.Unsupported, SmbProtocolProbe.parseNegotiatePayload(makeSmb2Resp(0x0311, ntStatus = 0xC00000BB.toInt())))
    }

    @Test
    fun parseNegotiatePayload_rejectsSmb1OnlyResponse() {
        val smb1 = byteArrayOf(0xFF.toByte(), 'S'.code.toByte(), 'M'.code.toByte(), 'B'.code.toByte(), 0x72, 0x00)
        assertEquals(SmbProtocolStatus.Unsupported, SmbProtocolProbe.parseNegotiatePayload(smb1))
        assertTrue(SmbProtocolStatus.Unsupported.isOnline)
    }
}
