package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Downsamples user-picked bank / e-wallet card artwork, automatically trims solid
 * Pinterest/Google padding backgrounds to tightly frame the card, and caches
 * decoded bitmaps in a bounded LRU cache so memory stays controlled.
 */
object CardArtworkStore {
    private const val DIR_NAME = "card_artwork"
    private const val MAX_DIMENSION_PX = 1280
    private const val CARD_OUTPUT_WIDTH_PX = 960
    private const val CARD_OUTPUT_HEIGHT_PX = 600
    private const val MAX_CACHED_BITMAPS = 14

    internal data class CropBounds(
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int
    )

    private val bitmapCache = object : LruCache<String, ImageBitmap>(MAX_CACHED_BITMAPS) {}

    private fun artworkDir(context: Context): File =
        File(context.applicationContext.filesDir, DIR_NAME)

    suspend fun decodePreviewFromUri(
        context: Context,
        uri: Uri,
        autoTrimBorder: Boolean = true
    ): Bitmap? = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val decoded = decodeScaledBitmapFromUri(appContext, uri, MAX_DIMENSION_PX) ?: return@withContext null
        if (!autoTrimBorder) return@withContext decoded
        val trimmed = trimAndFitCardBitmap(decoded)
        if (trimmed !== decoded) {
            decoded.recycle()
        }
        trimmed
    }

    suspend fun saveCroppedBitmap(
        context: Context,
        source: Bitmap,
        zoom: Float,
        panX: Float,
        panY: Float,
        viewportWidthPx: Int,
        viewportHeightPx: Int
    ): String? = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        runCatching {
            val cropBounds = computeCropBounds(
                imageWidth = source.width,
                imageHeight = source.height,
                zoom = zoom,
                panX = panX,
                panY = panY,
                viewportWidthPx = viewportWidthPx,
                viewportHeightPx = viewportHeightPx
            )
            val cropRect = android.graphics.Rect(
                cropBounds.left,
                cropBounds.top,
                cropBounds.right,
                cropBounds.bottom
            )
            val output = Bitmap.createBitmap(
                CARD_OUTPUT_WIDTH_PX,
                CARD_OUTPUT_HEIGHT_PX,
                Bitmap.Config.ARGB_8888
            )
            val canvas = android.graphics.Canvas(output)
            val paint = android.graphics.Paint(
                android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG
            )
            canvas.drawBitmap(
                source,
                cropRect,
                android.graphics.Rect(0, 0, CARD_OUTPUT_WIDTH_PX, CARD_OUTPUT_HEIGHT_PX),
                paint
            )
            persistCardBitmap(appContext, output)
        }.getOrNull()
    }

    suspend fun saveFromUri(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        runCatching {
            val scaled = decodeScaledBitmapFromUri(appContext, uri, MAX_DIMENSION_PX)
                ?: return@runCatching null

            val processed = trimAndFitCardBitmap(scaled)
            if (processed !== scaled) {
                scaled.recycle()
            }
            persistCardBitmap(appContext, processed)
        }.getOrNull()
    }

    private fun persistCardBitmap(appContext: Context, bitmap: Bitmap): String {
        val dir = artworkDir(appContext)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        val fileName = "card_${UUID.randomUUID().toString().take(12)}.png"
        val targetFile = File(dir, fileName)
        FileOutputStream(targetFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val path = targetFile.absolutePath
        bitmapCache.put(path, bitmap.asImageBitmap())
        return path
    }

    internal fun computeCropBounds(
        imageWidth: Int,
        imageHeight: Int,
        zoom: Float,
        panX: Float,
        panY: Float,
        viewportWidthPx: Int,
        viewportHeightPx: Int
    ): CropBounds {
        val safeW = imageWidth.coerceAtLeast(1)
        val safeH = imageHeight.coerceAtLeast(1)
        val vw = viewportWidthPx.coerceAtLeast(1).toFloat()
        val vh = viewportHeightPx.coerceAtLeast(1).toFloat()
        val safeZoom = zoom.coerceIn(1f, 6f)
        val baseScale = max(vw / safeW.toFloat(), vh / safeH.toFloat())
        val totalScale = baseScale * safeZoom

        val halfOverflowX = ((safeW * totalScale) - vw).coerceAtLeast(0f) / 2f
        val halfOverflowY = ((safeH * totalScale) - vh).coerceAtLeast(0f) / 2f
        val clampedPanX = panX.coerceIn(-halfOverflowX, halfOverflowX)
        val clampedPanY = panY.coerceIn(-halfOverflowY, halfOverflowY)

        val cropWF = (vw / totalScale).coerceIn(1f, safeW.toFloat())
        val cropHF = (vh / totalScale).coerceIn(1f, safeH.toFloat())
        val leftF = (safeW / 2f + (-vw / 2f - clampedPanX) / totalScale)
            .coerceIn(0f, (safeW - cropWF).coerceAtLeast(0f))
        val topF = (safeH / 2f + (-vh / 2f - clampedPanY) / totalScale)
            .coerceIn(0f, (safeH - cropHF).coerceAtLeast(0f))

        val left = leftF.roundToInt().coerceIn(0, (safeW - 1).coerceAtLeast(0))
        val top = topF.roundToInt().coerceIn(0, (safeH - 1).coerceAtLeast(0))
        val right = (leftF + cropWF).roundToInt().coerceIn(left + 1, safeW)
        val bottom = (topF + cropHF).roundToInt().coerceIn(top + 1, safeH)
        return CropBounds(left, top, right, bottom)
    }

    private fun decodeScaledBitmapFromUri(
        appContext: Context,
        uri: Uri,
        maxDimensionPx: Int
    ): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decoded = runCatching {
                val source = ImageDecoder.createSource(appContext.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val srcW = info.size.width.coerceAtLeast(1)
                    val srcH = info.size.height.coerceAtLeast(1)
                    val maxSide = max(srcW, srcH)
                    if (maxSide > maxDimensionPx) {
                        val ratio = maxDimensionPx.toFloat() / maxSide.toFloat()
                        decoder.setTargetSize(
                            (srcW * ratio).roundToInt().coerceAtLeast(1),
                            (srcH * ratio).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            }.getOrNull()
            if (decoded != null) {
                return decoded
            }
        }

        return runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val openedBounds = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
                true
            } ?: false
            if (!openedBounds || boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
                return@runCatching null
            }

            val sampleSize = computeInSampleSize(
                boundsOpts.outWidth,
                boundsOpts.outHeight,
                maxDimensionPx
            )
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val sampled = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@runCatching null

            val maxSide = max(sampled.width, sampled.height).coerceAtLeast(1)
            if (maxSide > maxDimensionPx) {
                val ratio = maxDimensionPx.toFloat() / maxSide.toFloat()
                val scaled = Bitmap.createScaledBitmap(
                    sampled,
                    (sampled.width * ratio).roundToInt().coerceAtLeast(1),
                    (sampled.height * ratio).roundToInt().coerceAtLeast(1),
                    true
                )
                if (scaled !== sampled) {
                    sampled.recycle()
                }
                scaled
            } else {
                sampled
            }
        }.getOrNull()
    }

    fun peekCached(path: String): ImageBitmap? =
        if (path.isBlank()) null else bitmapCache.get(path)

    suspend fun loadBitmap(path: String): ImageBitmap? {
        if (path.isBlank()) return null
        bitmapCache.get(path)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val file = File(path)
                if (!file.exists()) return@runCatching null
                BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()?.also { bmp ->
                    bitmapCache.put(path, bmp)
                }
            }.getOrNull()
        }
    }

    fun deletePath(path: String) {
        if (path.isBlank()) return
        bitmapCache.remove(path)
        runCatching {
            val file = File(path)
            if (file.exists()) {
                file.delete()
            }
        }
    }

    fun clearAll(context: Context) {
        bitmapCache.evictAll()
        runCatching {
            artworkDir(context).deleteRecursively()
        }
    }

    private fun trimAndFitCardBitmap(source: Bitmap): Bitmap {
        val softwareSource = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            source.config == Bitmap.Config.HARDWARE
        ) {
            runCatching { source.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull() ?: return source
        } else {
            source
        }
        val w = softwareSource.width
        val h = softwareSource.height
        if (w < 24 || h < 24) return softwareSource

        return runCatching {
            val pixels = IntArray(w * h)
            softwareSource.getPixels(pixels, 0, w, 0, 0, w, h)

            val result = computeForegroundBoundsAndMask(pixels, w, h)
                ?: return@runCatching softwareSource

            val cropW = (result.right - result.left + 1).coerceAtLeast(1)
            val cropH = (result.bottom - result.top + 1).coerceAtLeast(1)

            val mutable = Bitmap.createBitmap(cropW, cropH, Bitmap.Config.ARGB_8888)
            mutable.setPixels(
                result.pixels,
                result.top * w + result.left,
                w,
                0,
                0,
                cropW,
                cropH
            )
            if (softwareSource !== source) {
                softwareSource.recycle()
            }
            mutable
        }.getOrDefault(softwareSource)
    }

    internal data class TrimmedPixelsResult(
        val pixels: IntArray,
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int
    )

    /**
     * Pure-JVM background detection & border flood-trimmer for downloaded bank/e-wallet images.
     * Detects uniform border margins (e.g., white/cream/gray/black Pinterest or Google backgrounds),
     * flood-fills connected uniform exterior pixels to transparent, and tightly crops to the card.
     */
    internal fun computeForegroundBoundsAndMask(
        inputPixels: IntArray,
        width: Int,
        height: Int
    ): TrimmedPixelsResult? {
        if (width < 12 || height < 12 || inputPixels.size != width * height) return null

        val cornerSamples = intArrayOf(
            inputPixels[0],
            inputPixels[width - 1],
            inputPixels[(height - 1) * width],
            inputPixels[(height - 1) * width + (width - 1)]
        )

        // Check if corners already contain mostly transparent pixels
        val transparentCorners = cornerSamples.count { ((it ushr 24) and 0xFF) < 28 }
        if (transparentCorners >= 3) {
            return cropOpaqueBounds(inputPixels, width, height)
        }

        // Estimate dominant outer border color by checking corner & edge pixels
        val borderSamples = ArrayList<Int>(64)
        val stepX = max(1, width / 16)
        val stepY = max(1, height / 16)
        for (x in 0 until width step stepX) {
            borderSamples.add(inputPixels[x])
            borderSamples.add(inputPixels[(height - 1) * width + x])
        }
        for (y in 0 until height step stepY) {
            borderSamples.add(inputPixels[y * width])
            borderSamples.add(inputPixels[y * width + (width - 1)])
        }

        val reference = cornerSamples[0]
        val matchingBorderCount = borderSamples.count { colorsClose(it, reference, tolerance = 34) }
        val borderUniformRatio = matchingBorderCount.toFloat() / borderSamples.size.coerceAtLeast(1)
        if (borderUniformRatio < 0.62f) {
            // Image is likely already full-bleed artwork with no solid outer margin
            return null
        }

        // Flood-fill only border-connected background pixels so interior white logos/text on cards stay untouched
        val out = inputPixels.copyOf()
        val visited = BooleanArray(width * height)
        val queue = IntArray(width * height)
        var head = 0
        var tail = 0

        fun enqueueIfBackground(idx: Int) {
            if (visited[idx]) return
            val px = out[idx]
            val alpha = (px ushr 24) and 0xFF
            if (alpha < 28 || colorsClose(px, reference, tolerance = 36)) {
                visited[idx] = true
                out[idx] = 0x00000000
                queue[tail++] = idx
            }
        }

        for (x in 0 until width) {
            enqueueIfBackground(x)
            enqueueIfBackground((height - 1) * width + x)
        }
        for (y in 1 until height - 1) {
            enqueueIfBackground(y * width)
            enqueueIfBackground(y * width + (width - 1))
        }

        while (head < tail) {
            val idx = queue[head++]
            val x = idx % width
            val y = idx / width
            if (x > 0) enqueueIfBackground(idx - 1)
            if (x < width - 1) enqueueIfBackground(idx + 1)
            if (y > 0) enqueueIfBackground(idx - width)
            if (y < height - 1) enqueueIfBackground(idx + width)
        }

        val cropped = cropOpaqueBounds(out, width, height) ?: return null
        val cropW = cropped.right - cropped.left + 1
        val cropH = cropped.bottom - cropped.top + 1
        // Safety guard: never crop down to tiny artifacts if subject vanished
        if (cropW < width * 0.25f || cropH < height * 0.20f) {
            return null
        }
        return cropped
    }

    private fun cropOpaqueBounds(
        pixels: IntArray,
        width: Int,
        height: Int
    ): TrimmedPixelsResult? {
        var left = width
        var top = height
        var right = -1
        var bottom = -1

        for (y in 0 until height) {
            val rowOffset = y * width
            for (x in 0 until width) {
                val alpha = (pixels[rowOffset + x] ushr 24) and 0xFF
                if (alpha >= 28) {
                    if (x < left) left = x
                    if (x > right) right = x
                    if (y < top) top = y
                    if (y > bottom) bottom = y
                }
            }
        }

        if (right < left || bottom < top) return null
        return TrimmedPixelsResult(
            pixels = pixels,
            left = left,
            top = top,
            right = right,
            bottom = bottom
        )
    }

    private fun colorsClose(c1: Int, c2: Int, tolerance: Int): Boolean {
        val r1 = (c1 ushr 16) and 0xFF
        val g1 = (c1 ushr 8) and 0xFF
        val b1 = c1 and 0xFF
        val r2 = (c2 ushr 16) and 0xFF
        val g2 = (c2 ushr 8) and 0xFF
        val b2 = c2 and 0xFF
        return abs(r1 - r2) <= tolerance &&
            abs(g1 - g2) <= tolerance &&
            abs(b1 - b2) <= tolerance
    }

    private fun computeInSampleSize(width: Int, height: Int, reqMaxPx: Int): Int {
        var sample = 1
        val maxDim = max(width, height)
        if (maxDim > reqMaxPx) {
            while ((maxDim / (sample * 2)) >= reqMaxPx) {
                sample *= 2
            }
        }
        return sample
    }
}

@Composable
fun rememberCardArtwork(path: String): ImageBitmap? {
    val context = LocalContext.current.applicationContext
    var bitmap by remember(path) { mutableStateOf(CardArtworkStore.peekCached(path)) }
    LaunchedEffect(context, path) {
        bitmap = if (path.isBlank()) null else CardArtworkStore.loadBitmap(path)
    }
    return bitmap
}
