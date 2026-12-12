package com.smbbrowser.app.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.media.MediaDataSource
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.LruCache
import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.smbbrowser.app.data.model.FileCategory
import com.smbbrowser.app.data.model.SmbFileItem
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.smb.SmbClientManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

data class AudioTechInfo(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val mimeType: String? = null,
    val bitrateKbps: Int? = null,
    val sampleRateHz: Int? = null,
    val durationMs: Long? = null,
)

@Stable
class ThumbnailLoader(
    context: Context,
    private val smbClient: SmbClientManager,
) {
    private val diskDir = File(context.cacheDir, "thumbnails").apply { mkdirs() }
    private val memoryCache = LruCache<String, ImageBitmap>(140)
    private val audioInfoCache = LruCache<String, AudioTechInfo>(80)
    private val imageSemaphore = Semaphore(4)
    private val videoSemaphore = Semaphore(2)

    fun getFromMemory(server: SmbServer, item: SmbFileItem): ImageBitmap? {
        return memoryCache.get(cacheKey(server, item))
    }

    fun getAudioTechInfoFromMemory(server: SmbServer, item: SmbFileItem): AudioTechInfo? {
        return audioInfoCache.get(cacheKey(server, item))
    }

    suspend fun loadThumbnail(server: SmbServer, item: SmbFileItem): ImageBitmap? {
        if (!item.supportsThumbnail || item.size <= 0L) return null
        val key = cacheKey(server, item)
        memoryCache.get(key)?.let { return it }

        return withContext(Dispatchers.IO) {
            val diskFile = File(diskDir, "$key.jpg")
            if (diskFile.exists() && diskFile.length() > 0L) {
                val cached = runCatching {
                    BitmapFactory.decodeFile(diskFile.absolutePath)?.asImageBitmap()
                }.getOrNull()
                if (cached != null) {
                    memoryCache.put(key, cached)
                    return@withContext cached
                }
            }

            val bitmap = when (item.category) {
                FileCategory.IMAGE -> {
                    if (item.size > MAX_IMAGE_SOURCE_BYTES) return@withContext null
                    imageSemaphore.withPermit {
                        memoryCache.get(key)?.let { return@withContext it }
                        val bytes = smbClient.readFileBytes(
                            server = server,
                            remotePath = item.path,
                            maxBytes = MAX_IMAGE_SOURCE_BYTES.toInt(),
                        ).getOrNull() ?: return@withPermit null
                        decodeImageBitmap(bytes, TARGET_SIZE_PX)
                    }
                }
                FileCategory.VIDEO -> {
                    videoSemaphore.withPermit {
                        memoryCache.get(key)?.let { return@withContext it }
                        extractVideoThumbnail(server, item)
                    }
                }
                FileCategory.AUDIO -> {
                    videoSemaphore.withPermit {
                        memoryCache.get(key)?.let { return@withContext it }
                        extractAudioCover(server, item)
                    }
                }
                else -> null
            } ?: return@withContext null

            runCatching {
                FileOutputStream(diskFile).use { fos ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 82, fos)
                }
            }
            val imageBitmap = bitmap.asImageBitmap()
            memoryCache.put(key, imageBitmap)
            imageBitmap
        }
    }

    fun clearMemory() {
        memoryCache.evictAll()
    }

    /**
     * Loads a compact center-cropped rounded [Bitmap] of an audio track's embedded cover art,
     * suitable for notification RemoteViews (small memory/Binder footprint).
     */
    suspend fun loadRoundedCoverBitmap(
        server: SmbServer,
        item: SmbFileItem,
        sizePx: Int = 128,
        radiusPx: Float = 28f,
    ): Bitmap? {
        if (item.category != FileCategory.AUDIO || item.size <= 0L) return null
        val key = cacheKey(server, item)
        return withContext(Dispatchers.IO) {
            val diskFile = File(diskDir, "$key.jpg")
            var source: Bitmap? = if (diskFile.exists() && diskFile.length() > 0L) {
                runCatching { BitmapFactory.decodeFile(diskFile.absolutePath) }.getOrNull()
            } else {
                null
            }
            if (source == null) {
                source = videoSemaphore.withPermit {
                    if (diskFile.exists() && diskFile.length() > 0L) {
                        runCatching { BitmapFactory.decodeFile(diskFile.absolutePath) }.getOrNull()
                    } else {
                        extractAudioCover(server, item)?.also { bmp ->
                            runCatching {
                                FileOutputStream(diskFile).use { fos ->
                                    bmp.compress(Bitmap.CompressFormat.JPEG, 82, fos)
                                }
                            }
                            memoryCache.put(key, bmp.asImageBitmap())
                        }
                    }
                }
            }
            source?.let { centerCropRounded(it, sizePx, radiusPx) }
        }
    }

    private fun centerCropRounded(src: Bitmap, sizePx: Int, radiusPx: Float): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val scale = maxOf(sizePx.toFloat() / src.width.toFloat(), sizePx.toFloat() / src.height.toFloat())
        val dx = (sizePx - src.width * scale) / 2f
        val dy = (sizePx - src.height * scale) / 2f
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(dx, dy)
        }
        shader.setLocalMatrix(matrix)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            isFilterBitmap = true
            this.shader = shader
        }
        val rect = RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat())
        canvas.drawRoundRect(rect, radiusPx, radiusPx, paint)
        return out
    }

    private fun extractVideoThumbnail(server: SmbServer, item: SmbFileItem): Bitmap? {
        val handle = runCatching { smbClient.openSeekableFile(server, item.path) }.getOrNull() ?: return null
        val retriever = MediaMetadataRetriever()
        return try {
            val source = object : MediaDataSource() {
                override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
                    if (position >= handle.fileSize) return -1
                    return try {
                        handle.readAt(position, buffer, offset, size)
                    } catch (_: Throwable) {
                        -1
                    }
                }

                override fun getSize(): Long = handle.fileSize
                override fun close() = Unit
            }
            retriever.setDataSource(source)
            val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    1_000_000L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    TARGET_SIZE_PX,
                    TARGET_SIZE_PX,
                ) ?: retriever.getScaledFrameAtTime(
                    0L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    TARGET_SIZE_PX,
                    TARGET_SIZE_PX,
                )
            } else {
                retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }
            frame?.let { scaleDown(it, TARGET_SIZE_PX) }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
            runCatching { handle.close() }
        }
    }

    private fun extractAudioCover(server: SmbServer, item: SmbFileItem): Bitmap? {
        val handle = runCatching { smbClient.openSeekableFile(server, item.path) }.getOrNull() ?: return null
        val retriever = MediaMetadataRetriever()
        return try {
            val source = object : MediaDataSource() {
                override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
                    if (position >= handle.fileSize) return -1
                    return try {
                        handle.readAt(position, buffer, offset, size)
                    } catch (_: Throwable) {
                        -1
                    }
                }

                override fun getSize(): Long = handle.fileSize
                override fun close() = Unit
            }
            retriever.setDataSource(source)
            // Cache audio tech metadata during the same SMB retriever session
            val key = cacheKey(server, item)
            if (audioInfoCache.get(key) == null) {
                audioInfoCache.put(key, extractMetadataFromRetriever(retriever))
            }
            val embedded = retriever.embeddedPicture ?: return null
            decodeImageBitmap(embedded, TARGET_SIZE_PX)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
            runCatching { handle.close() }
        }
    }

    suspend fun loadAudioTechInfo(server: SmbServer, item: SmbFileItem): AudioTechInfo {
        val key = cacheKey(server, item)
        audioInfoCache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            audioInfoCache.get(key)?.let { return@withContext it }
            val handle = runCatching { smbClient.openSeekableFile(server, item.path) }.getOrNull()
                ?: return@withContext AudioTechInfo()
            val retriever = MediaMetadataRetriever()
            try {
                val source = object : MediaDataSource() {
                    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
                        if (position >= handle.fileSize) return -1
                        return try {
                            handle.readAt(position, buffer, offset, size)
                        } catch (_: Throwable) {
                            -1
                        }
                    }

                    override fun getSize(): Long = handle.fileSize
                    override fun close() = Unit
                }
                retriever.setDataSource(source)
                val info = extractMetadataFromRetriever(retriever)
                audioInfoCache.put(key, info)
                // Opportunistically cache embedded cover art if not yet in memory
                if (memoryCache.get(key) == null) {
                    retriever.embeddedPicture?.let { bytes ->
                        decodeImageBitmap(bytes, TARGET_SIZE_PX)?.let { bmp ->
                            memoryCache.put(key, bmp.asImageBitmap())
                        }
                    }
                }
                info
            } catch (_: Throwable) {
                AudioTechInfo()
            } finally {
                runCatching { retriever.release() }
                runCatching { handle.close() }
            }
        }
    }

    private fun extractMetadataFromRetriever(retriever: MediaMetadataRetriever): AudioTechInfo {
        val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }
        val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }
        val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() }
        val mime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)?.takeIf { it.isNotBlank() }
        val bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
            ?.toLongOrNull()?.let { (it / 1000L).toInt() }
        val sampleRate = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull()
        } else {
            null
        }
        val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        return AudioTechInfo(
            title = title,
            artist = artist,
            album = album,
            mimeType = mime,
            bitrateKbps = bitrate,
            sampleRateHz = sampleRate,
            durationMs = duration,
        )
    }

    private fun cacheKey(server: SmbServer, item: SmbFileItem): String {
        val raw = "${server.id}|${server.shareName}|${item.path}|${item.size}|${item.lastModifiedMillis}"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return digest.take(16).joinToString("") { "%02x".format(it) }
    }

    private fun decodeImageBitmap(bytes: ByteArray, targetSize: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        while (maxDim / (sampleSize * 2) >= targetSize) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
        return scaleDown(decoded, targetSize)
    }

    private fun scaleDown(bitmap: Bitmap, targetSize: Int): Bitmap {
        val largest = maxOf(bitmap.width, bitmap.height)
        if (largest <= targetSize) return bitmap
        val ratio = targetSize.toFloat() / largest.toFloat()
        val w = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val h = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, w, h, true).also {
            if (it !== bitmap) bitmap.recycle()
        }
    }

    companion object {
        private const val TARGET_SIZE_PX = 320
        private const val MAX_IMAGE_SOURCE_BYTES = 15L * 1024L * 1024L
    }
}
