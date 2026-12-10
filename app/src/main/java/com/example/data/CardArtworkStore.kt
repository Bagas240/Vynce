package com.example.data

import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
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
import com.example.model.CardColorKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

enum class BankCardPreset(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val defaultCardTitle: String,
    val bgStartHex: Int,
    val bgEndHex: Int,
    val accentHex: Int,
    val lightChip: Boolean,
    val colorKey: CardColorKey,
    val customColorHex: String,
    val networkLabel: String,
    val logoUrls: List<String>
) {
    BCA(
        id = "bca",
        displayName = "BCA",
        subtitle = "Paspor BCA",
        defaultCardTitle = "BCA",
        bgStartHex = 0xFF0057B8.toInt(),
        bgEndHex = 0xFF00285E.toInt(),
        accentHex = 0xFF38BDF8.toInt(),
        lightChip = false,
        colorKey = CardColorKey.CARD_FOREST,
        customColorHex = "#0057B8",
        networkLabel = "DEBIT BCA",
        logoUrls = listOf(
            "https://commons.wikimedia.org/wiki/Special:FilePath/Bank_Central_Asia.svg?width=480"
        )
    ),
    BLU_BCA(
        id = "blu_bca",
        displayName = "blu BCA",
        subtitle = "bluDebit",
        defaultCardTitle = "blu by BCA",
        bgStartHex = 0xFF00B4CC.toInt(),
        bgEndHex = 0xFF006B93.toInt(),
        accentHex = 0xFF67E8F9.toInt(),
        lightChip = true,
        colorKey = CardColorKey.CARD_MINT,
        customColorHex = "#00A8C6",
        networkLabel = "mastercard",
        logoUrls = listOf(
            "https://commons.wikimedia.org/wiki/Special:FilePath/BCA_Digital.png?width=480",
            "https://commons.wikimedia.org/wiki/Special:FilePath/BCA_Digital_logo.svg?width=480"
        )
    ),
    BANK_JAGO(
        id = "bank_jago",
        displayName = "Bank Jago",
        subtitle = "Jago Debit",
        defaultCardTitle = "Bank Jago",
        bgStartHex = 0xFFF59E0B.toInt(),
        bgEndHex = 0xFFB45309.toInt(),
        accentHex = 0xFF7C3AED.toInt(),
        lightChip = false,
        colorKey = CardColorKey.CARD_PLUM,
        customColorHex = "#D97706",
        networkLabel = "VISA",
        logoUrls = listOf(
            "https://commons.wikimedia.org/wiki/Special:FilePath/Bank_Jago_2026.svg?width=480",
            "https://commons.wikimedia.org/wiki/Special:FilePath/Logo-jago.svg?width=480"
        )
    ),
    SEABANK(
        id = "seabank",
        displayName = "SeaBank",
        subtitle = "SeaBank ID",
        defaultCardTitle = "SeaBank",
        bgStartHex = 0xFFFF5A1F.toInt(),
        bgEndHex = 0xFFC2320A.toInt(),
        accentHex = 0xFFFDBA74.toInt(),
        lightChip = true,
        colorKey = CardColorKey.CARD_SAND,
        customColorHex = "#EA580C",
        networkLabel = "GPN · DEBIT",
        logoUrls = listOf(
            "https://commons.wikimedia.org/wiki/Special:FilePath/SeaBank.svg?width=480"
        )
    ),
    MANDIRI(
        id = "mandiri",
        displayName = "Mandiri",
        subtitle = "Livin' Debit",
        defaultCardTitle = "Bank Mandiri",
        bgStartHex = 0xFF003D79.toInt(),
        bgEndHex = 0xFF001C3D.toInt(),
        accentHex = 0xFFFBBF24.toInt(),
        lightChip = false,
        colorKey = CardColorKey.CARD_SLATE,
        customColorHex = "#003D79",
        networkLabel = "mandiri debit",
        logoUrls = listOf(
            "https://commons.wikimedia.org/wiki/Special:FilePath/Bank_Mandiri_logo_2016.svg?width=480"
        )
    ),
    BRI(
        id = "bri",
        displayName = "Bank BRI",
        subtitle = "BritAma",
        defaultCardTitle = "Bank BRI",
        bgStartHex = 0xFF00529C.toInt(),
        bgEndHex = 0xFF002B54.toInt(),
        accentHex = 0xFF93C5FD.toInt(),
        lightChip = false,
        colorKey = CardColorKey.CARD_FOREST,
        customColorHex = "#00529C",
        networkLabel = "BRI Debit",
        logoUrls = listOf(
            "https://commons.wikimedia.org/wiki/Special:FilePath/BRI_2025.svg?width=480",
            "https://commons.wikimedia.org/wiki/Special:FilePath/Bank-Rakyat-Indonesia-Logo.svg?width=480"
        )
    )
}

data class BankCardFetchResult(
    val path: String,
    val fromInternet: Boolean
)

/**
 * Downsamples user-picked bank / e-wallet card artwork, automatically trims solid
 * Pinterest/Google padding backgrounds to tightly frame the card, fetches online
 * Indonesian bank logos/cards, and caches decoded bitmaps in a KB-budgeted LRU cache.
 */
object CardArtworkStore {
    private const val DIR_NAME = "card_artwork"
    private const val BANK_LOGO_DIR = "bank_logos"
    private const val MAX_DIMENSION_PX = 960
    private const val ANALYSIS_PROXY_MAX_PX = 420
    private const val CARD_OUTPUT_WIDTH_PX = 720
    private const val CARD_OUTPUT_HEIGHT_PX = 450
    private const val MAX_CACHE_KB = 6 * 1024 // 6 MB decoded artwork budget
    private const val MAX_DOWNLOAD_BYTES = 6 * 1024 * 1024
    private const val LOGO_CACHE_TTL_MS = 30L * 24L * 60L * 60L * 1000L
    private const val HTTP_USER_AGENT = "VynceWallet/1.1.2.9 (Android)"

    internal data class CropBounds(
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int
    )

    private data class CachedArtwork(
        val image: ImageBitmap,
        val sizeKb: Int
    )

    private val bitmapCache = object : LruCache<String, CachedArtwork>(MAX_CACHE_KB) {
        override fun sizeOf(key: String, value: CachedArtwork): Int =
            value.sizeKb.coerceAtLeast(1)
    }

    private fun artworkDir(context: Context): File =
        File(context.applicationContext.filesDir, DIR_NAME)

    fun trimMemory(level: Int) {
        @Suppress("DEPRECATION")
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE ||
                level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> {
                bitmapCache.evictAll()
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
                level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> {
                bitmapCache.trimToSize(MAX_CACHE_KB / 2)
            }
        }
    }

    fun evictMemoryCache() {
        bitmapCache.evictAll()
    }

    suspend fun decodePreviewFromUri(
        context: Context,
        uri: Uri,
        autoTrimBorder: Boolean = false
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
            val transform = computeFitCanvasTransform(
                imageWidth = source.width,
                imageHeight = source.height,
                zoom = zoom,
                panX = panX,
                panY = panY,
                viewportWidthPx = viewportWidthPx,
                viewportHeightPx = viewportHeightPx,
                outputWidthPx = CARD_OUTPUT_WIDTH_PX,
                outputHeightPx = CARD_OUTPUT_HEIGHT_PX
            )
            val output = Bitmap.createBitmap(
                CARD_OUTPUT_WIDTH_PX,
                CARD_OUTPUT_HEIGHT_PX,
                Bitmap.Config.ARGB_8888
            ).apply {
                setHasAlpha(true)
            }
            val canvas = android.graphics.Canvas(output)
            val matrix = android.graphics.Matrix().apply {
                postTranslate(-source.width / 2f, -source.height / 2f)
                postScale(transform.scaleX, transform.scaleY)
                postTranslate(transform.translateX, transform.translateY)
            }
            val paint = android.graphics.Paint(
                android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG
            )
            canvas.drawBitmap(source, matrix, paint)
            persistCardBitmap(appContext, output)
        }.getOrNull()
    }

    suspend fun fetchOrRenderBankCardPreset(
        context: Context,
        preset: BankCardPreset
    ): BankCardFetchResult? = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        runCatching {
            val logoLoad = loadOrDownloadBankLogo(appContext, preset)
            val cardBitmap = renderBankCardBitmap(preset, logoLoad.first)
            if (logoLoad.first != null && logoLoad.first?.isRecycled == false) {
                logoLoad.first?.recycle()
            }
            val savedPath = persistCardBitmap(appContext, cardBitmap)
            BankCardFetchResult(path = savedPath, fromInternet = logoLoad.second)
        }.getOrNull()
    }

    suspend fun decodePreviewFromUrl(
        context: Context,
        rawUrl: String
    ): Bitmap? = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val cleanUrl = rawUrl.trim()
        if (!isSafeHttpsImageUrl(cleanUrl)) return@withContext null
        if (!hasInternetConnection(appContext)) return@withContext null
        val bytes = downloadHttpsBytes(cleanUrl) ?: return@withContext null
        decodeScaledBitmapFromBytes(bytes, MAX_DIMENSION_PX)
    }

    internal fun isSafeHttpsImageUrl(raw: String): Boolean {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("https://", ignoreCase = true)) return false
        return trimmed.length in 12..1024
    }

    private fun hasInternetConnection(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun loadOrDownloadBankLogo(
        appContext: Context,
        preset: BankCardPreset
    ): Pair<Bitmap?, Boolean> {
        val cacheDir = File(appContext.filesDir, BANK_LOGO_DIR).apply { if (!exists()) mkdirs() }
        val cachedFile = File(cacheDir, "${preset.id}.png")
        val now = System.currentTimeMillis()
        if (cachedFile.exists() && cachedFile.length() > 128L && (now - cachedFile.lastModified()) < LOGO_CACHE_TTL_MS) {
            val cachedBmp = runCatching { BitmapFactory.decodeFile(cachedFile.absolutePath) }.getOrNull()
            if (cachedBmp != null) {
                return cachedBmp to true
            }
        }
        if (hasInternetConnection(appContext)) {
            for (candidateUrl in preset.logoUrls) {
                val bytes = downloadHttpsBytes(candidateUrl) ?: continue
                val decoded = decodeScaledBitmapFromBytes(bytes, 440) ?: continue
                runCatching {
                    FileOutputStream(cachedFile).use { out ->
                        decoded.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                }
                return decoded to true
            }
        }
        val staleBmp = if (cachedFile.exists()) {
            runCatching { BitmapFactory.decodeFile(cachedFile.absolutePath) }.getOrNull()
        } else null
        return staleBmp to (staleBmp != null)
    }

    private fun downloadHttpsBytes(startUrl: String): ByteArray? {
        var currentUrl = startUrl
        var redirects = 0
        while (redirects <= 4) {
            if (!currentUrl.startsWith("https://", ignoreCase = true)) return null
            val conn = (URL(currentUrl).openConnection() as? HttpURLConnection) ?: return null
            try {
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 8_000
                conn.readTimeout = 9_000
                conn.requestMethod = "GET"
                conn.setRequestProperty("User-Agent", HTTP_USER_AGENT)
                conn.setRequestProperty("Accept", "image/png,image/jpeg,image/webp,image/*;q=0.8")
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")?.trim().orEmpty()
                    if (location.isEmpty()) return null
                    currentUrl = if (location.startsWith("http", ignoreCase = true)) {
                        location
                    } else {
                        URL(URL(currentUrl), location).toString()
                    }
                    redirects++
                    continue
                }
                if (code !in 200..299) return null
                conn.inputStream.use { input ->
                    val buffer = ByteArrayOutputStream()
                    val chunk = ByteArray(16 * 1024)
                    var total = 0
                    while (true) {
                        val read = input.read(chunk)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_DOWNLOAD_BYTES) return null
                        buffer.write(chunk, 0, read)
                    }
                    return buffer.toByteArray()
                }
            } catch (_: Exception) {
                return null
            } finally {
                conn.disconnect()
            }
        }
        return null
    }

    private fun decodeScaledBitmapFromBytes(bytes: ByteArray, maxDimPx: Int): Bitmap? {
        if (bytes.isEmpty()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            val opts = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimPx)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val sampled = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return@runCatching null
            val maxSide = max(sampled.width, sampled.height).coerceAtLeast(1)
            if (maxSide > maxDimPx) {
                val ratio = maxDimPx.toFloat() / maxSide.toFloat()
                val scaled = Bitmap.createScaledBitmap(
                    sampled,
                    (sampled.width * ratio).roundToInt().coerceAtLeast(1),
                    (sampled.height * ratio).roundToInt().coerceAtLeast(1),
                    true
                )
                if (scaled !== sampled) sampled.recycle()
                scaled
            } else {
                sampled
            }
        }.getOrNull()
    }

    private fun renderBankCardBitmap(preset: BankCardPreset, logoBitmap: Bitmap?): Bitmap {
        val w = CARD_OUTPUT_WIDTH_PX
        val h = CARD_OUTPUT_HEIGHT_PX
        val output = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(output)

        // Base metallic/matte diagonal gradient matching bank brand finish
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                preset.bgStartHex, preset.bgEndHex,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Subtle geometric debit card curves (no harsh AI glow)
        val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = preset.accentHex
            alpha = 46
            style = Paint.Style.FILL
        }
        val wavePath = Path().apply {
            moveTo(w * 0.45f, 0f)
            cubicTo(w * 0.58f, h * 0.48f, w * 0.85f, h * 0.36f, w.toFloat(), h * 0.68f)
            lineTo(w.toFloat(), 0f)
            close()
        }
        canvas.drawPath(wavePath, wavePaint)

        val arcStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            alpha = 32
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawCircle(w * 0.88f, h * 0.78f, 165f, arcStrokePaint)
        canvas.drawCircle(w * 0.88f, h * 0.78f, 220f, arcStrokePaint)

        // EMV chip on mid-left
        val chipRect = RectF(56f, 184f, 140f, 246f)
        val chipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                chipRect.left, chipRect.top, chipRect.right, chipRect.bottom,
                if (preset.lightChip) 0xFFF1F5F9.toInt() else 0xFFFDE68A.toInt(),
                if (preset.lightChip) 0xFFCBD5E1.toInt() else 0xFFD97706.toInt(),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(chipRect, 12f, 12f, chipPaint)
        val chipLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x55000000
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawLine(chipRect.left + 26f, chipRect.top, chipRect.left + 26f, chipRect.bottom, chipLinePaint)
        canvas.drawLine(chipRect.right - 26f, chipRect.top, chipRect.right - 26f, chipRect.bottom, chipLinePaint)
        canvas.drawLine(chipRect.left, chipRect.centerY(), chipRect.right, chipRect.centerY(), chipLinePaint)

        // Contactless wave glyph beside chip
        val nfcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            alpha = 185
            style = Paint.Style.STROKE
            strokeWidth = 3.2f
            strokeCap = Paint.Cap.ROUND
        }
        for (i in 1..3) {
            val r = 10f * i
            canvas.drawArc(166f - r, 215f - r, 166f + r, 215f + r, -45f, 90f, false, nfcPaint)
        }

        // Official bank logo badge on bottom-left / right-center so top header text never collides
        val badgeRect = RectF(w - 264f, 160f, w - 44f, 258f)
        val badgeFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            alpha = 238
        }
        canvas.drawRoundRect(badgeRect, 18f, 18f, badgeFill)

        if (logoBitmap != null && logoBitmap.width > 0 && logoBitmap.height > 0) {
            val padX = 22f
            val padY = 16f
            val availW = badgeRect.width() - padX * 2f
            val availH = badgeRect.height() - padY * 2f
            val scale = kotlin.math.min(availW / logoBitmap.width.toFloat(), availH / logoBitmap.height.toFloat())
            val drawW = logoBitmap.width * scale
            val drawH = logoBitmap.height * scale
            val left = badgeRect.centerX() - drawW / 2f
            val top = badgeRect.centerY() - drawH / 2f
            val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(logoBitmap, null, RectF(left, top, left + drawW, top + drawH), bmpPaint)
        } else {
            val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = preset.bgEndHex
                textSize = 34f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val fm = fallbackPaint.fontMetrics
            val baseline = badgeRect.centerY() - (fm.ascent + fm.descent) / 2f
            canvas.drawText(preset.displayName, badgeRect.centerX(), baseline, fallbackPaint)
        }

        // Bottom-right network & product subtitle
        val networkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            alpha = 220
            textSize = 22f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
            letterSpacing = 0.08f
        }
        canvas.drawText(preset.networkLabel, w - 48f, h - 46f, networkPaint)

        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            alpha = 180
            textSize = 19f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(preset.subtitle, w - 48f, h - 76f, subtitlePaint)

        return output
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
        val (ext, format, quality) = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> Triple("webp", Bitmap.CompressFormat.WEBP_LOSSY, 88)
            bitmap.hasAlpha() -> Triple("png", Bitmap.CompressFormat.PNG, 100)
            else -> Triple("jpg", Bitmap.CompressFormat.JPEG, 88)
        }
        val fileName = "card_${UUID.randomUUID().toString().take(12)}.$ext"
        val targetFile = File(dir, fileName)
        FileOutputStream(targetFile).use { out ->
            bitmap.compress(format, quality, out)
        }
        val path = targetFile.absolutePath
        val sizeKb = (bitmap.allocationByteCount / 1024).coerceAtLeast(1)
        bitmapCache.put(path, CachedArtwork(bitmap.asImageBitmap(), sizeKb))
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

    internal data class FitCanvasTransform(
        val scaleX: Float,
        val scaleY: Float,
        val translateX: Float,
        val translateY: Float
    )

    internal fun computeFitCanvasTransform(
        imageWidth: Int,
        imageHeight: Int,
        zoom: Float,
        panX: Float,
        panY: Float,
        viewportWidthPx: Int,
        viewportHeightPx: Int,
        outputWidthPx: Int = CARD_OUTPUT_WIDTH_PX,
        outputHeightPx: Int = CARD_OUTPUT_HEIGHT_PX
    ): FitCanvasTransform {
        val safeW = imageWidth.coerceAtLeast(1).toFloat()
        val safeH = imageHeight.coerceAtLeast(1).toFloat()
        val vw = viewportWidthPx.coerceAtLeast(1).toFloat()
        val vh = viewportHeightPx.coerceAtLeast(1).toFloat()
        val outW = outputWidthPx.coerceAtLeast(1).toFloat()
        val outH = outputHeightPx.coerceAtLeast(1).toFloat()

        val safeZoom = zoom.coerceIn(0.4f, 6f)
        val baseScale = kotlin.math.min(vw / safeW, vh / safeH)
        val totalScale = baseScale * safeZoom

        val maxPanX = abs(vw - safeW * totalScale) / 2f
        val maxPanY = abs(vh - safeH * totalScale) / 2f
        val clampedPanX = panX.coerceIn(-maxPanX, maxPanX)
        val clampedPanY = panY.coerceIn(-maxPanY, maxPanY)

        val outRatioX = outW / vw
        val outRatioY = outH / vh
        return FitCanvasTransform(
            scaleX = totalScale * outRatioX,
            scaleY = totalScale * outRatioY,
            translateX = outW / 2f + clampedPanX * outRatioX,
            translateY = outH / 2f + clampedPanY * outRatioY
        )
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
                inPreferredConfig = Bitmap.Config.RGB_565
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
        if (path.isBlank()) null else bitmapCache.get(path)?.image

    suspend fun loadBitmap(path: String): ImageBitmap? {
        if (path.isBlank()) return null
        bitmapCache.get(path)?.let { return it.image }
        return withContext(Dispatchers.IO) {
            runCatching {
                val file = File(path)
                if (!file.exists()) return@runCatching null
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                val decodeOpts = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                    if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                        inSampleSize = computeInSampleSize(
                            bounds.outWidth,
                            bounds.outHeight,
                            CARD_OUTPUT_WIDTH_PX
                        )
                    }
                }
                BitmapFactory.decodeFile(file.absolutePath, decodeOpts)?.let { decoded ->
                    val img = decoded.asImageBitmap()
                    val sizeKb = (decoded.allocationByteCount / 1024).coerceAtLeast(1)
                    bitmapCache.put(path, CachedArtwork(img, sizeKb))
                    img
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

    fun pruneUnusedFiles(context: Context, referencedPaths: Set<String>) {
        runCatching {
            val dir = artworkDir(context)
            if (!dir.exists()) return
            val keepCanonical = referencedPaths.mapNotNull { raw ->
                runCatching { File(raw).canonicalPath }.getOrNull()
            }.toHashSet()
            dir.listFiles()?.forEach { file ->
                if (file.isFile) {
                    val canonical = runCatching { file.canonicalPath }.getOrNull() ?: file.absolutePath
                    if (canonical !in keepCanonical) {
                        bitmapCache.remove(file.absolutePath)
                        file.delete()
                    }
                }
            }
        }
    }

    fun clearAll(context: Context) {
        bitmapCache.evictAll()
        runCatching {
            artworkDir(context).deleteRecursively()
        }
    }

    internal fun scaleTrimmedBounds(
        trimmedLeft: Int,
        trimmedTop: Int,
        trimmedRight: Int,
        trimmedBottom: Int,
        proxyWidth: Int,
        proxyHeight: Int,
        targetWidth: Int,
        targetHeight: Int
    ): CropBounds {
        val pw = proxyWidth.coerceAtLeast(1).toFloat()
        val ph = proxyHeight.coerceAtLeast(1).toFloat()
        val tw = targetWidth.coerceAtLeast(1)
        val th = targetHeight.coerceAtLeast(1)
        val scaleX = tw.toFloat() / pw
        val scaleY = th.toFloat() / ph
        val left = floor(trimmedLeft * scaleX).toInt().coerceIn(0, tw - 1)
        val top = floor(trimmedTop * scaleY).toInt().coerceIn(0, th - 1)
        val right = ceil((trimmedRight + 1) * scaleX).toInt().coerceIn(left + 1, tw)
        val bottom = ceil((trimmedBottom + 1) * scaleY).toInt().coerceIn(top + 1, th)
        return CropBounds(left, top, right, bottom)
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
            val maxSide = max(w, h)
            val proxy = if (maxSide > ANALYSIS_PROXY_MAX_PX) {
                val ratio = ANALYSIS_PROXY_MAX_PX.toFloat() / maxSide.toFloat()
                val pw = (w * ratio).roundToInt().coerceAtLeast(12)
                val ph = (h * ratio).roundToInt().coerceAtLeast(12)
                val argbProxySource = if (softwareSource.config != Bitmap.Config.ARGB_8888) {
                    softwareSource.copy(Bitmap.Config.ARGB_8888, false)
                } else {
                    softwareSource
                }
                val scaledProxy = Bitmap.createScaledBitmap(argbProxySource, pw, ph, false)
                if (argbProxySource !== softwareSource && argbProxySource !== scaledProxy) {
                    argbProxySource.recycle()
                }
                scaledProxy
            } else if (softwareSource.config != Bitmap.Config.ARGB_8888) {
                softwareSource.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                softwareSource
            }

            val pw = proxy.width
            val ph = proxy.height
            val pixels = IntArray(pw * ph)
            proxy.getPixels(pixels, 0, pw, 0, 0, pw, ph)
            if (proxy !== softwareSource) {
                proxy.recycle()
            }

            val result = computeForegroundBoundsAndMask(pixels, pw, ph)
                ?: return@runCatching softwareSource

            val mapped = scaleTrimmedBounds(
                trimmedLeft = result.left,
                trimmedTop = result.top,
                trimmedRight = result.right,
                trimmedBottom = result.bottom,
                proxyWidth = pw,
                proxyHeight = ph,
                targetWidth = w,
                targetHeight = h
            )
            val cropW = (mapped.right - mapped.left).coerceAtLeast(1)
            val cropH = (mapped.bottom - mapped.top).coerceAtLeast(1)
            if (cropW >= w - 2 && cropH >= h - 2) {
                return@runCatching softwareSource
            }

            val cropped = Bitmap.createBitmap(softwareSource, mapped.left, mapped.top, cropW, cropH)
            if (softwareSource !== source && cropped !== softwareSource) {
                softwareSource.recycle()
            }
            cropped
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
