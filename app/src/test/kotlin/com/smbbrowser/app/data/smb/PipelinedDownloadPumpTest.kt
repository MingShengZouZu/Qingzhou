package com.smbbrowser.app.data.smb

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.IOException

class PipelinedDownloadPumpTest {

    private fun runPumpWithSize(totalBytes: Int, chunkSize: Int, slowConsumerMs: Long = 0L) {
        val source = ByteArray(totalBytes) { i -> (i * 31 + 7).toByte() }
        val out = object : ByteArrayOutputStream() {
            override fun write(b: ByteArray, off: Int, len: Int) {
                if (slowConsumerMs > 0L) Thread.sleep(slowConsumerMs)
                super.write(b, off, len)
            }
        }
        val transferred = runBlocking {
            PipelinedDownloadPump.pump(
                fileSize = source.size.toLong(),
                startOffset = 0L,
                output = out,
                ctx = coroutineContext,
                chunkSize = chunkSize,
                pipelineDepth = 4,
                readAt = { buf, offset, toRead ->
                    val off = offset.toInt()
                    val n = minOf(toRead, source.size - off)
                    if (n <= 0) 0 else {
                        System.arraycopy(source, off, buf, 0, n)
                        n
                    }
                },
                onProgress = {},
            )
        }
        assertEquals(source.size.toLong(), transferred)
        assertArrayEquals(source, out.toByteArray())
    }

    @Test(timeout = 5000L)
    fun pump_exactFiveChunksWithSlowConsumerNeverStalls() {
        // Reproduces N03: 5 chunks fill all (pipelineDepth + 1) slots before consumer drains them
        val chunkSize = 64 * 1024
        runPumpWithSize(totalBytes = 5 * chunkSize, chunkSize = chunkSize, slowConsumerMs = 20L)
    }

    @Test(timeout = 5000L)
    fun pump_fourSixAndShortTailChunksCompleteCleanly() {
        val chunkSize = 32 * 1024
        runPumpWithSize(totalBytes = 4 * chunkSize, chunkSize = chunkSize)
        runPumpWithSize(totalBytes = 6 * chunkSize, chunkSize = chunkSize)
        runPumpWithSize(totalBytes = 5 * chunkSize + 137, chunkSize = chunkSize)
    }

    @Test(timeout = 5000L)
    fun pump_propagatesReaderExceptionCleanly() {
        val out = ByteArrayOutputStream()
        try {
            runBlocking {
                PipelinedDownloadPump.pump(
                    fileSize = 1024L * 1024L,
                    startOffset = 0L,
                    output = out,
                    ctx = coroutineContext,
                    chunkSize = 64 * 1024,
                    pipelineDepth = 4,
                    readAt = { _, offset, _ ->
                        if (offset >= 128 * 1024) throw IOException("simulated disconnect")
                        64 * 1024
                    },
                    onProgress = {},
                )
            }
            fail("Expected IOException to propagate from reader thread")
        } catch (e: IOException) {
            assertEquals("simulated disconnect", e.message)
        }
    }
}
