package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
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
import kotlin.math.roundToInt

/**
 * Downsamples user avatar photos to 256px max before decoding & persists a single shared
 * in-memory ImageBitmap across composables to minimize RAM and I/O overhead.
 */
object ProfileAvatarStore {
    private const val FILE_NAME = "vynce_profile_avatar.jpg"
    private const val MAX_DIMENSION_PX = 256

    private val _avatarBitmap = MutableStateFlow<ImageBitmap?>(null)
    val avatarBitmap = _avatarBitmap

    private val initMutex = Mutex()

    @Volatile
    private var initialized = false

    private fun avatarFile(context: Context): File =
        File(context.applicationContext.filesDir, FILE_NAME)

    suspend fun ensureLoaded(context: Context) {
        if (initialized) return
        val appContext = context.applicationContext
        initMutex.withLock {
            if (initialized) return
            withContext(Dispatchers.IO) {
                val file = avatarFile(appContext)
                if (file.exists()) {
                    _avatarBitmap.value = runCatching {
                        BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                    }.getOrNull()
                }
                initialized = true
            }
        }
    }

    suspend fun saveFromUri(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            } ?: return@withContext false

            val sampleSize = computeInSampleSize(
                boundsOpts.outWidth,
                boundsOpts.outHeight,
                MAX_DIMENSION_PX
            )
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val sampled = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext false

            val maxSide = max(sampled.width, sampled.height).coerceAtLeast(1)
            val scaled = if (maxSide > MAX_DIMENSION_PX) {
                val ratio = MAX_DIMENSION_PX.toFloat() / maxSide.toFloat()
                Bitmap.createScaledBitmap(
                    sampled,
                    (sampled.width * ratio).roundToInt().coerceAtLeast(1),
                    (sampled.height * ratio).roundToInt().coerceAtLeast(1),
                    true
                )
            } else {
                sampled
            }

            FileOutputStream(avatarFile(context)).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            if (scaled !== sampled) {
                sampled.recycle()
            }
            _avatarBitmap.value = scaled.asImageBitmap()
            initialized = true
            true
        }.getOrDefault(false)
    }

    fun clear(context: Context) {
        runCatching {
            val file = avatarFile(context)
            if (file.exists()) {
                file.delete()
            }
            _avatarBitmap.value = null
            initialized = true
        }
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
fun rememberProfileAvatar(): ImageBitmap? {
    val appContext = LocalContext.current.applicationContext
    val avatar by ProfileAvatarStore.avatarBitmap.collectAsStateWithLifecycle()
    LaunchedEffect(appContext) {
        ProfileAvatarStore.ensureLoaded(appContext)
    }
    return avatar
}
