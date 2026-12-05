package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Decodes user avatar photos cleanly (handling EXIF orientation on API 28+), supports
 * exact interactive square cropping, downsamples avatars to 256x256, and shares a
 * single in-memory ImageBitmap across composables.
 */
object ProfileAvatarStore {
    private const val FILE_NAME = "vynce_profile_avatar.png"
    private const val LEGACY_FILE_NAME = "vynce_profile_avatar.jpg"
    private const val AVATAR_OUTPUT_PX = 256
    private const val CROP_PREVIEW_MAX_PX = 1080

    internal data class CropBounds(
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int
    )

    private val _avatarBitmap = MutableStateFlow<ImageBitmap?>(null)
    val avatarBitmap = _avatarBitmap

    private val initMutex = Mutex()

    @Volatile
    private var initialized = false

    private fun avatarFile(context: Context): File =
        File(context.applicationContext.filesDir, FILE_NAME)

    private fun legacyAvatarFile(context: Context): File =
        File(context.applicationContext.filesDir, LEGACY_FILE_NAME)

    suspend fun ensureLoaded(context: Context) {
        if (initialized) return
        val appContext = context.applicationContext
        initMutex.withLock {
            if (initialized) return
            withContext(Dispatchers.IO) {
                val primary = avatarFile(appContext)
                val fileToRead = when {
                    primary.exists() -> primary
                    else -> legacyAvatarFile(appContext).takeIf { it.exists() }
                }
                if (fileToRead != null) {
                    _avatarBitmap.value = runCatching {
                        BitmapFactory.decodeFile(fileToRead.absolutePath)?.asImageBitmap()
                    }.getOrNull()
                }
                initialized = true
            }
        }
    }

    suspend fun decodePreviewFromUri(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int = CROP_PREVIEW_MAX_PX
    ): Bitmap? = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        decodeScaledBitmapFromUri(appContext, uri, maxDimensionPx)
    }

    suspend fun saveCroppedBitmap(
        context: Context,
        source: Bitmap,
        zoom: Float,
        panX: Float,
        panY: Float,
        viewportSizePx: Int
    ): Boolean = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        runCatching {
            val cropRect = computeCropRect(
                imageWidth = source.width,
                imageHeight = source.height,
                zoom = zoom,
                panX = panX,
                panY = panY,
                viewportSizePx = viewportSizePx
            )
            val output = Bitmap.createBitmap(
                AVATAR_OUTPUT_PX,
                AVATAR_OUTPUT_PX,
                Bitmap.Config.ARGB_8888
            )
            val canvas = Canvas(output)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(
                source,
                cropRect,
                Rect(0, 0, AVATAR_OUTPUT_PX, AVATAR_OUTPUT_PX),
                paint
            )
            persistAvatarBitmap(appContext, output)
            true
        }.getOrDefault(false)
    }

    suspend fun saveFromUri(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val decoded = decodeScaledBitmapFromUri(appContext, uri, CROP_PREVIEW_MAX_PX)
            ?: return@withContext false
        try {
            val saved = saveCroppedBitmap(
                context = appContext,
                source = decoded,
                zoom = 1f,
                panX = 0f,
                panY = 0f,
                viewportSizePx = AVATAR_OUTPUT_PX
            )
            saved
        } finally {
            decoded.recycle()
        }
    }

    fun clear(context: Context) {
        runCatching {
            val file = avatarFile(context)
            if (file.exists()) {
                file.delete()
            }
            val legacy = legacyAvatarFile(context)
            if (legacy.exists()) {
                legacy.delete()
            }
            _avatarBitmap.value = null
            initialized = true
        }
    }

    fun evictMemoryCache() {
        _avatarBitmap.value = null
        initialized = false
    }

    internal fun computeCropBounds(
        imageWidth: Int,
        imageHeight: Int,
        zoom: Float,
        panX: Float,
        panY: Float,
        viewportSizePx: Int
    ): CropBounds {
        val safeW = imageWidth.coerceAtLeast(1)
        val safeH = imageHeight.coerceAtLeast(1)
        val v = viewportSizePx.coerceAtLeast(1).toFloat()
        val safeZoom = zoom.coerceIn(1f, 6f)
        val baseScale = max(v / safeW.toFloat(), v / safeH.toFloat())
        val totalScale = baseScale * safeZoom

        val halfOverflowX = ((safeW * totalScale) - v).coerceAtLeast(0f) / 2f
        val halfOverflowY = ((safeH * totalScale) - v).coerceAtLeast(0f) / 2f
        val clampedPanX = panX.coerceIn(-halfOverflowX, halfOverflowX)
        val clampedPanY = panY.coerceIn(-halfOverflowY, halfOverflowY)

        val cropSizeF = (v / totalScale).coerceIn(1f, min(safeW, safeH).toFloat())
        val leftF = (safeW / 2f + (-v / 2f - clampedPanX) / totalScale)
            .coerceIn(0f, (safeW - cropSizeF).coerceAtLeast(0f))
        val topF = (safeH / 2f + (-v / 2f - clampedPanY) / totalScale)
            .coerceIn(0f, (safeH - cropSizeF).coerceAtLeast(0f))

        val left = leftF.roundToInt().coerceIn(0, (safeW - 1).coerceAtLeast(0))
        val top = topF.roundToInt().coerceIn(0, (safeH - 1).coerceAtLeast(0))
        val right = (leftF + cropSizeF).roundToInt().coerceIn(left + 1, safeW)
        val bottom = (topF + cropSizeF).roundToInt().coerceIn(top + 1, safeH)
        return CropBounds(left, top, right, bottom)
    }

    internal fun computeCropRect(
        imageWidth: Int,
        imageHeight: Int,
        zoom: Float,
        panX: Float,
        panY: Float,
        viewportSizePx: Int
    ): Rect {
        val bounds = computeCropBounds(
            imageWidth = imageWidth,
            imageHeight = imageHeight,
            zoom = zoom,
            panX = panX,
            panY = panY,
            viewportSizePx = viewportSizePx
        )
        return Rect(bounds.left, bounds.top, bounds.right, bounds.bottom)
    }

    private fun persistAvatarBitmap(context: Context, bitmap: Bitmap) {
        val file = avatarFile(context)
        file.parentFile?.let { if (!it.exists()) it.mkdirs() }
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val legacy = legacyAvatarFile(context)
        if (legacy.exists()) {
            legacy.delete()
        }
        _avatarBitmap.value = bitmap.asImageBitmap()
        initialized = true
    }

    private fun decodeScaledBitmapFromUri(
        appContext: Context,
        uri: Uri,
        maxDimensionPx: Int
    ): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val imageDecoderResult = runCatching {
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
            if (imageDecoderResult != null) {
                return imageDecoderResult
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

    internal fun computeInSampleSize(width: Int, height: Int, reqMaxPx: Int): Int {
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
fun rememberProfileAvatar(): ImageBitmap? {
    val appContext = LocalContext.current.applicationContext
    val avatar by ProfileAvatarStore.avatarBitmap.collectAsStateWithLifecycle()
    LaunchedEffect(appContext, avatar == null) {
        if (avatar == null) {
            ProfileAvatarStore.ensureLoaded(appContext)
        }
    }
    return avatar
}
