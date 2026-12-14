package com.smbbrowser.app.data.smb

import kotlinx.coroutines.ensureActive
import java.io.OutputStream
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.CoroutineContext

/**
 * Bounded producer-consumer download pump with congestion-independent termination.
 *
 * Uses an explicit [AtomicBoolean] completion flag rather than relying on inserting a
 * sentinel into a full bounded queue, preventing the 5 MiB stall bug (N03) where
 * `dataQueue.offer(sentinel)` silently returned false when all buffer slots were full.
 */
object PipelinedDownloadPump {
    private class Chunk(val bytes: ByteArray, val length: Int)

    private class PumpState(
        val wakeSentinel: Chunk = Chunk(ByteArray(0), -1),
        val dataQueue: ArrayBlockingQueue<Chunk>,
        val poolQueue: ArrayBlockingQueue<ByteArray>,
        val readerFinished: AtomicBoolean = AtomicBoolean(false),
        val readerError: AtomicReference<Throwable?> = AtomicReference(null),
        val cancelled: AtomicBoolean = AtomicBoolean(false),
    )

    fun pump(
        fileSize: Long,
        startOffset: Long,
        output: OutputStream,
        ctx: CoroutineContext,
        chunkSize: Int = 1024 * 1024,
        pipelineDepth: Int = 4,
        progressIntervalMs: Long = 180L,
        readAt: (buffer: ByteArray, offset: Long, toRead: Int) -> Int,
        onProgress: (bytesTransferred: Long) -> Unit,
    ): Long {
        val slots = pipelineDepth + 1
        val state = PumpState(
            dataQueue = ArrayBlockingQueue(slots + 1),
            poolQueue = ArrayBlockingQueue(slots),
        )
        repeat(slots) { state.poolQueue.offer(ByteArray(chunkSize)) }

        val readerThread = startReader(state, fileSize, startOffset, readAt)
        try {
            val total = consumeChunks(state, startOffset, output, ctx, progressIntervalMs, onProgress)
            readerThread.join(3000L)
            state.readerError.get()?.let { throw it }
            return total
        } finally {
            state.cancelled.set(true)
            readerThread.interrupt()
        }
    }

    private fun startReader(
        state: PumpState,
        fileSize: Long,
        startOffset: Long,
        readAt: (buffer: ByteArray, offset: Long, toRead: Int) -> Int,
    ): Thread = Thread({
        var offset = startOffset
        try {
            while (offset < fileSize && !state.cancelled.get() && !Thread.currentThread().isInterrupted) {
                val buf = state.poolQueue.take()
                val toRead = minOf(buf.size.toLong(), fileSize - offset).toInt()
                val n = readAt(buf, offset, toRead)
                if (n <= 0) {
                    state.poolQueue.offer(buf)
                    break
                }
                offset += n
                state.dataQueue.put(Chunk(buf, n))
            }
        } catch (_: InterruptedException) {
            // Cancelled cleanly
        } catch (t: Throwable) {
            if (!state.cancelled.get()) state.readerError.set(t)
        } finally {
            state.readerFinished.set(true)
            state.dataQueue.offer(state.wakeSentinel)
        }
    }, "smb-download-reader").apply {
        isDaemon = true
        start()
    }

    private fun consumeChunks(
        state: PumpState,
        startOffset: Long,
        output: OutputStream,
        ctx: CoroutineContext,
        progressIntervalMs: Long,
        onProgress: (bytesTransferred: Long) -> Unit,
    ): Long {
        var total = startOffset
        var lastReport = 0L
        var done = false
        while (!done) {
            ctx.ensureActive()
            val chunk = state.dataQueue.poll(50L, TimeUnit.MILLISECONDS)
            if (chunk == null || chunk === state.wakeSentinel) {
                done = state.readerFinished.get() && state.dataQueue.isEmpty()
            } else {
                output.write(chunk.bytes, 0, chunk.length)
                total += chunk.length
                state.poolQueue.offer(chunk.bytes)
                val now = System.currentTimeMillis()
                if (now - lastReport >= progressIntervalMs) {
                    onProgress(total)
                    lastReport = now
                }
            }
        }
        return total
    }
}
