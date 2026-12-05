package com.example.data.receipt

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import com.example.model.CurrencyCode
import com.example.model.CustomCategory
import com.example.model.SpendingCategory
import com.example.model.TransactionKind
import com.example.model.WalletCard
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

data class ReceiptOcrLine(
    val text: String,
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0
)

data class ParsedReceipt(
    val kind: TransactionKind,
    val amountPrimary: Double,
    val amountUsdBase: Double,
    val detectedCurrency: CurrencyCode,
    val title: String,
    val merchantName: String?,
    val itemsPreview: List<String>,
    val category: SpendingCategory,
    val customCategoryName: String?,
    val suggestedCardId: String?,
    val rawLineCount: Int
)

sealed interface ReceiptScanResult {
    data class Success(val receipt: ParsedReceipt) : ReceiptScanResult
    data class Error(val message: String) : ReceiptScanResult
}

object ReceiptScanner {
    private const val MAX_OCR_DIMENSION_PX = 1600
    private const val TEMP_DIR_NAME = "receipt_scans"

    fun createTempCaptureFile(context: Context): File {
        val dir = File(context.applicationContext.cacheDir, TEMP_DIR_NAME)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return File(dir, "receipt_${System.currentTimeMillis()}.jpg")
    }

    fun cleanupStaleTempFiles(context: Context, maxAgeMs: Long = 10L * 60L * 1000L) {
        val now = System.currentTimeMillis()
        runCatching {
            val dir = File(context.applicationContext.cacheDir, TEMP_DIR_NAME)
            if (dir.exists()) {
                dir.listFiles()?.forEach { file ->
                    if (file.isFile && (now - file.lastModified()) > maxAgeMs) {
                        file.delete()
                    }
                }
            }
        }
    }

    suspend fun scanFromUri(
        context: Context,
        uri: Uri,
        cards: List<WalletCard>,
        customCategories: List<CustomCategory>,
        primaryCurrency: CurrencyCode,
        fallbackCardId: String?
    ): ReceiptScanResult {
        val appContext = context.applicationContext
        val decoded = withContext(Dispatchers.IO) {
            runCatching { decodeReceiptBitmap(appContext, uri) }.getOrNull()
        } ?: return ReceiptScanResult.Error("Gambar struk tidak dapat dibuka. Coba foto ulang.")

        val (bitmap, rotationDegrees) = decoded
        var recognizer: com.google.mlkit.vision.text.TextRecognizer? = null
        return try {
            val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer = client
            val inputImage = InputImage.fromBitmap(bitmap, rotationDegrees)
            val visionText = recognizeTextAwait(client, inputImage)
            val ocrLines = extractOcrLines(visionText)
            runCatching { client.close() }
            recognizer = null
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
            if (ocrLines.isEmpty()) {
                return ReceiptScanResult.Error(
                    "Teks pada struk tidak terbaca. Pastikan struk terlihat jelas dan terang."
                )
            }
            val parsed = withContext(Dispatchers.Default) {
                ReceiptParser.parse(
                    lines = ocrLines,
                    cards = cards,
                    customCategories = customCategories,
                    primaryCurrency = primaryCurrency,
                    fallbackCardId = fallbackCardId
                )
            }
            ReceiptScanResult.Success(parsed)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Throwable) {
            ReceiptScanResult.Error("Gagal memindai struk. Pastikan teks struk cukup jelas.")
        } finally {
            recognizer?.let { client -> runCatching { client.close() } }
        }
    }

    private suspend fun recognizeTextAwait(
        recognizer: com.google.mlkit.vision.text.TextRecognizer,
        image: InputImage
    ): Text = suspendCancellableCoroutine { cont ->
        recognizer.process(image)
            .addOnSuccessListener { result ->
                if (cont.isActive) {
                    cont.resume(result)
                }
            }
            .addOnFailureListener { error ->
                if (cont.isActive) {
                    cont.resumeWithException(error)
                }
            }
            .addOnCanceledListener {
                if (cont.isActive) {
                    cont.cancel()
                }
            }
    }

    private fun extractOcrLines(visionText: Text): List<ReceiptOcrLine> {
        val out = ArrayList<ReceiptOcrLine>()
        for (block in visionText.textBlocks) {
            for (line in block.lines) {
                val trimmed = line.text.trim()
                if (trimmed.isNotEmpty()) {
                    val box = line.boundingBox
                    out.add(
                        ReceiptOcrLine(
                            text = trimmed,
                            left = box?.left ?: 0,
                            top = box?.top ?: 0,
                            right = box?.right ?: 0,
                            bottom = box?.bottom ?: 0
                        )
                    )
                }
            }
        }
        return out
    }

    private fun decodeReceiptBitmap(context: Context, uri: Uri): Pair<Bitmap, Int>? {
        val localFile = if (uri.scheme == "file") uri.path?.let(::File)?.takeIf { it.exists() } else null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decoded = runCatching {
                val source = if (localFile != null) {
                    ImageDecoder.createSource(localFile)
                } else {
                    ImageDecoder.createSource(context.contentResolver, uri)
                }
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    // ML Kit requires 8-bit sRGB software bitmaps; avoid HARDWARE or RGBA_F16 allocator.
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
                    val srcW = info.size.width.coerceAtLeast(1)
                    val srcH = info.size.height.coerceAtLeast(1)
                    val maxSide = max(srcW, srcH)
                    if (maxSide > MAX_OCR_DIMENSION_PX) {
                        val ratio = MAX_OCR_DIMENSION_PX.toFloat() / maxSide.toFloat()
                        decoder.setTargetSize(
                            (srcW * ratio).roundToInt().coerceAtLeast(1),
                            (srcH * ratio).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            }.getOrNull()
            if (decoded != null) {
                // ImageDecoder already normalizes EXIF orientation.
                return Pair(ensureArgb8888(decoded), 0)
            }
        }

        return runCatching {
            val rotationDegrees = readExifRotationDegrees(context, uri, localFile)
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val openedBounds = if (localFile != null) {
                BitmapFactory.decodeFile(localFile.absolutePath, boundsOpts)
                true
            } else {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOpts)
                    true
                } ?: false
            }
            if (!openedBounds || boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
                return@runCatching null
            }

            val sampleSize = computeInSampleSize(
                boundsOpts.outWidth,
                boundsOpts.outHeight,
                MAX_OCR_DIMENSION_PX
            )
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val sampled = if (localFile != null) {
                BitmapFactory.decodeFile(localFile.absolutePath, decodeOpts)
            } else {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                }
            } ?: return@runCatching null

            val maxSide = max(sampled.width, sampled.height).coerceAtLeast(1)
            val finalBitmap = if (maxSide > MAX_OCR_DIMENSION_PX) {
                val ratio = MAX_OCR_DIMENSION_PX.toFloat() / maxSide.toFloat()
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
            Pair(ensureArgb8888(finalBitmap), rotationDegrees)
        }.getOrNull()
    }

    private fun ensureArgb8888(bitmap: Bitmap): Bitmap {
        if (bitmap.config == Bitmap.Config.ARGB_8888) return bitmap
        val converted = runCatching {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        }.getOrNull() ?: return bitmap
        if (converted !== bitmap && !bitmap.isRecycled) {
            bitmap.recycle()
        }
        return converted
    }

    private fun readExifRotationDegrees(context: Context, uri: Uri, localFile: File? = null): Int =
        runCatching {
            val orientation = if (localFile != null) {
                ExifInterface(localFile.absolutePath).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } else {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
            }
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        }.getOrDefault(0)

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        var halfW = width / 2
        var halfH = height / 2
        while (halfW / inSampleSize >= maxDim || halfH / inSampleSize >= maxDim) {
            inSampleSize *= 2
        }
        return inSampleSize.coerceAtLeast(1)
    }
}

/**
 * Pure-Kotlin offline receipt classifier and parser.
 * Clusters multi-column OCR bounding boxes into logical rows, isolates the true grand total
 * (ignoring dates, phones, receipt IDs, change, and tax percentages), classifies income vs expense,
 * builds a concise merchant + item description, and matches custom/built-in categories & wallets.
 */
object ReceiptParser {

    private data class CandidateAmount(
        val value: Double,
        val rowIndex: Int,
        val score: Int
    )

    private val NON_ALNUM_CLEAN_REGEX = Regex("\\s+")
    private val DATE_TOKEN_REGEX = Regex("\\b\\d{1,2}[/-]\\d{1,2}[/-]\\d{2,4}\\b")
    private val TIME_TOKEN_REGEX = Regex("\\b\\d{1,2}:\\d{2}(:\\d{2})?\\b")
    private val PHONE_LINE_REGEX = Regex("(?i)\\b(telp|tlp|hp|wa|whatsapp|phone|fax|call\\s*center|npwp|nib|siup|ref\\s*no|no\\.\\s*trx|kode\\s*booking)\\b")
    private val PERCENT_TOKEN_REGEX = Regex("\\b\\d{1,2}([.,]\\d{1,2})?\\s*%")
    private val MASKED_CARD_REGEX = Regex("[*xX]{3,}\\s*\\d{3,4}")
    private val NUMBER_TOKEN_REGEX = Regex("(?:(?:rp|idr|usd|eur|gbp|\\$|€|£)\\.?\\s*)?\\d+(?:[.,]\\d{3})*(?:[.,]\\d{1,2})?", RegexOption.IGNORE_CASE)
    private val TRAILING_PRICE_REGEX = Regex("(?:(?:rp|idr|usd|eur|gbp|\\$|€|£)\\.?\\s*)?\\d+(?:[.,]\\d{3})*(?:[.,]\\d{1,2})?(?:\\s*[-/=]*)?$", RegexOption.IGNORE_CASE)
    private val QTY_PREFIX_REGEX = Regex("^(\\d+\\s*[xX*]\\s*|\\d+\\s+)")
    private val PURE_PUNCT_OR_DIGITS_REGEX = Regex("^[\\d\\s.,:/\\-*#=]+$")
    private val USD_CURRENCY_REGEX = Regex("(?i)\\busd\\b|us\\$|\\$\\s*\\d+\\.\\d{2}")
    private val CHANGE_LABEL_REGEX = Regex("\\bchange\\b")
    private val POINTS_LABEL_REGEX = Regex("\\b(poin|point|points)\\b")
    private val TAX_LABEL_REGEX = Regex("\\b(ppn|pb1|tax|pajak|service\\s*charge|svc)\\b")
    private val DPP_LABEL_REGEX = Regex("\\bdpp\\b")
    private val TOTAL_LABEL_REGEX = Regex("\\b(total|jumlah|nominal|nilai\\s*transaksi|amount)\\b")
    private val PAYMENT_METHOD_LABEL_REGEX = Regex("\\b(tunai|cash|debit|qris|gopay|ovo|dana|shopeepay|transfer|bayar)\\b")
    private val CURRENCY_PREFIX_REGEX = Regex("(?i)rp\\.?|idr|usd|eur|gbp|\\$|€|£")
    private val IDR_DOT_PATTERN = Regex("^\\d{1,3}(\\.\\d{3})+$")
    private val IDR_COMMA_PATTERN = Regex("^\\d{1,3}(,\\d{3})+$")
    private val MULTI_DOT_PATTERN = Regex("^\\d+(\\.\\d{3}){2,}$")
    private val MULTI_COMMA_PATTERN = Regex("^\\d+(,\\d{3}){2,}$")
    private val PT_PREFIX_REGEX = Regex("(?i)^pt\\.?\\s*")
    private val TBK_SUFFIX_REGEX = Regex("(?i)\\btbk\\.?$")
    private val ITEM_QTY_PRICE_REGEX = Regex("\\b\\d+\\s*[xX*]\\s*@?\\s*[\\d.,]+$")
    private val ITEM_TRAILING_QTY_REGEX = Regex("\\s+\\d{1,3}$")
    private val TOKEN_SPLIT_REGEX = Regex("[\\s/&,-]+")
    private val CARD_TITLE_SPLIT_REGEX = Regex("[\\s/\\-_]+")
    private val CASH_METHOD_REGEX = Regex("\\b(tunai|cash)\\b")
    private val DIGITAL_METHOD_REGEX = Regex("\\b(qris|gopay|ovo|dana|shopeepay|debit|kredit|transfer)\\b")
    private val DIVIDEND_KEYWORDS_REGEX = Regex("\\b(dividen|dividend|saham|reksa\\s*dana|obligasi|kupon|bunga|yield)\\b")
    private val COFFEE_KEYWORDS_REGEX = Regex("\\b(kopi|coffee|cafe|kafe|starbucks|kenangan|janji\\s*jiwa|fore|tomoro|chatime|mixue|boba|xxi|cgv|bioskop|cinema|steam|playstation|bakery|cake|ice\\s*cream|tea)\\b")
    private val TRAVEL_KEYWORDS_REGEX = Regex("\\b(gojek|goride|gocar|grab|maxim|bluebird|parkir|parking|tol|jasa\\s*marga|e-toll|mrt|lrt|krl|kai|kereta|pesawat|garuda|lion\\s*air|airasia|traveloka|tiket|pertamina|shell|spbu|bensin|bbm|pertalite|pertamax|solar|transjakarta|hotel)\\b")
    private val HOUSING_KEYWORDS_REGEX = Regex("\\b(pln|listrik|token|pdam|air\\s*bersih|pgn|gas|indihome|biznet|firstmedia|myrepublic|wifi|internet|telkomsel|indosat|xl|smartfren|pulsa|paket\\s*data|sewa|kost|kontrakan|apartemen|ikea|ace\\s*hardware)\\b")
    private val SUBSCRIPTION_KEYWORDS_REGEX = Regex("\\b(netflix|spotify|youtube|disney|vidio|viu|icloud|google\\s*one|chatgpt|openai|canva|adobe|microsoft|langganan|subscription|membership|gym)\\b")

    private val GENERIC_HEADER_SKIP = listOf(
        "selamat datang", "welcome", "terima kasih", "thank you", "struk", "receipt",
        "nota", "invoice", "bukti transaksi", "transaksi berhasil", "pembayaran berhasil",
        "transfer berhasil", "rincian", "detail transaksi", "jl.", "jl ", "jalan ",
        "kec.", "kel.", "kab.", "kota ", "indonesia", "npwp", "telp", "tlp",
        "kasir", "cashier", "tgl", "tanggal", "date", "waktu", "time", "no."
    )

    private val INCOME_STRONG_KEYWORDS = listOf(
        "transfer masuk", "dana masuk", "uang masuk", "saldo masuk",
        "top up berhasil", "topup berhasil", "isi saldo berhasil", "cashback",
        "refund", "pengembalian dana", "reimburse", "gaji", "payroll", "salary",
        "bonus", "dividen", "dividend", "penerimaan", "pendapatan",
        "setoran tunai", "deposit berhasil", "kredit masuk"
    )

    private val EXPENSE_POS_KEYWORDS = listOf(
        "kembali", "kembalian", "change", "kasir", "cashier", "ppn", "pb1",
        "total belanja", "subtotal", "sub total", "tagihan", "pembayaran",
        "grand total", "total bayar", "qris", "struk belanja", "bayar"
    )

    private val KNOWN_MERCHANTS = listOf(
        "Alfamart", "Alfamidi", "Indomaret", "Superindo", "Hypermart", "Transmart",
        "Lotte Mart", "Ranch Market", "FamilyMart", "Lawson", "Circle K",
        "Kopi Kenangan", "Janji Jiwa", "Fore Coffee", "Tomoro Coffee", "Starbucks",
        "Chatime", "Mixue", "McDonald's", "KFC", "HokBen", "Solaria", "Bakmi GM",
        "Pizza Hut", "Domino's", "Gojek", "Grab", "Pertamina", "Shell", "PLN",
        "PDAM", "IndiHome", "Biznet", "Kimia Farma", "Guardian", "Watsons",
        "Uniqlo", "IKEA", "Tokopedia", "Shopee", "Blibli", "Traveloka", "XXI", "CGV"
    )

    fun parse(
        lines: List<ReceiptOcrLine>,
        cards: List<WalletCard>,
        customCategories: List<CustomCategory>,
        primaryCurrency: CurrencyCode,
        fallbackCardId: String?
    ): ParsedReceipt {
        val rows = clusterIntoRows(lines)
        val fullText = rows.joinToString("\n")
        val lowerText = fullText.lowercase(Locale.ROOT)

        val detectedCurrency = detectReceiptCurrency(fullText, primaryCurrency)
        val kind = classifyKind(lowerText)
        val amountInDetected = extractBestTotal(rows, detectedCurrency, kind)
        val amountUsdBase = if (amountInDetected > 0.0) {
            detectedCurrency.toUsdBase(amountInDetected)
        } else {
            0.0
        }
        val amountInPrimary = if (amountUsdBase > 0.0) {
            primaryCurrency.fromUsdBase(amountUsdBase)
        } else {
            0.0
        }

        val merchant = extractMerchantName(rows)
        val itemsPreview = extractItemNames(rows, merchant)
        val (category, customCategoryName) = classifyCategory(
            lowerText = lowerText,
            kind = kind,
            customCategories = customCategories
        )
        val title = buildTransactionTitle(
            kind = kind,
            merchant = merchant,
            items = itemsPreview,
            fallbackCategory = customCategoryName ?: category.displayName,
            lowerText = lowerText
        )
        val suggestedCardId = matchWalletCard(
            lowerText = lowerText,
            cards = cards,
            fallbackCardId = fallbackCardId
        )

        return ParsedReceipt(
            kind = kind,
            amountPrimary = amountInPrimary,
            amountUsdBase = amountUsdBase,
            detectedCurrency = detectedCurrency,
            title = title,
            merchantName = merchant,
            itemsPreview = itemsPreview,
            category = category,
            customCategoryName = customCategoryName,
            suggestedCardId = suggestedCardId,
            rawLineCount = rows.size
        )
    }

    fun parseFromPlainText(
        rawText: String,
        cards: List<WalletCard> = emptyList(),
        customCategories: List<CustomCategory> = emptyList(),
        primaryCurrency: CurrencyCode = CurrencyCode.IDR,
        fallbackCardId: String? = cards.firstOrNull()?.id
    ): ParsedReceipt {
        val lines = rawText.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { ReceiptOcrLine(text = it) }
        return parse(
            lines = lines,
            cards = cards,
            customCategories = customCategories,
            primaryCurrency = primaryCurrency,
            fallbackCardId = fallbackCardId
        )
    }

    internal fun clusterIntoRows(lines: List<ReceiptOcrLine>): List<String> {
        if (lines.isEmpty()) return emptyList()
        val hasBounds = lines.any { it.bottom > it.top && it.right > it.left }
        if (!hasBounds) {
            return lines.map { cleanWhitespace(it.text) }.filter { it.isNotEmpty() }
        }

        val avgHeight = lines
            .mapNotNull { line -> (line.bottom - line.top).takeIf { it > 0 } }
            .average()
            .takeIf { !it.isNaN() && it > 0.0 }
            ?: 24.0
        val yTolerance = max(12.0, avgHeight * 0.65)

        val sorted = lines.sortedBy { (it.top + it.bottom) / 2.0 }
        val clusters = ArrayList<MutableList<ReceiptOcrLine>>()
        val clusterCenters = ArrayList<Double>()

        for (line in sorted) {
            val cy = (line.top + line.bottom) / 2.0
            var matchedIndex = -1
            var bestDelta = Double.MAX_VALUE
            for (i in clusterCenters.indices) {
                val delta = abs(cy - clusterCenters[i])
                if (delta <= yTolerance && delta < bestDelta) {
                    bestDelta = delta
                    matchedIndex = i
                }
            }
            if (matchedIndex >= 0) {
                val cluster = clusters[matchedIndex]
                cluster.add(line)
                clusterCenters[matchedIndex] = cluster.map { (it.top + it.bottom) / 2.0 }.average()
            } else {
                clusters.add(mutableListOf(line))
                clusterCenters.add(cy)
            }
        }

        return clusters.mapNotNull { cluster ->
            val joined = cluster
                .sortedBy { it.left }
                .joinToString(" ") { cleanWhitespace(it.text) }
                .trim()
            joined.takeIf { it.isNotEmpty() }
        }
    }

    private fun detectReceiptCurrency(rawText: String, fallback: CurrencyCode): CurrencyCode {
        val lower = rawText.lowercase(Locale.ROOT)
        return when {
            lower.contains("rp") || lower.contains("idr") -> CurrencyCode.IDR
            lower.contains("eur") || rawText.contains("€") -> CurrencyCode.EUR
            lower.contains("gbp") || rawText.contains("£") -> CurrencyCode.GBP
            USD_CURRENCY_REGEX.containsMatchIn(rawText) -> CurrencyCode.USD
            else -> fallback
        }
    }

    private fun classifyKind(lowerText: String): TransactionKind {
        val cleaned = lowerText
            .replace("terima kasih", "")
            .replace("kartu kredit", "")
            .replace("credit card", "")
            .replace("credit/debit", "")
            .replace("debit/credit", "")

        val incomeScore = INCOME_STRONG_KEYWORDS.count { cleaned.contains(it) }
        val posExpenseScore = EXPENSE_POS_KEYWORDS.count { cleaned.contains(it) }

        return if (incomeScore > 0 && posExpenseScore == 0) {
            TransactionKind.INCOME
        } else if (incomeScore >= 2 && !cleaned.contains("kembali") && !cleaned.contains("kembalian")) {
            TransactionKind.INCOME
        } else {
            TransactionKind.EXPENSE
        }
    }

    private fun extractBestTotal(
        rows: List<String>,
        currency: CurrencyCode,
        kind: TransactionKind
    ): Double {
        val candidates = ArrayList<CandidateAmount>()

        for (i in rows.indices) {
            val row = rows[i]
            val lower = row.lowercase(Locale.ROOT)
            if (PHONE_LINE_REGEX.containsMatchIn(lower)) continue

            val labelScore = scoreRowLabel(lower, kind)
            val amounts = extractMonetaryTokens(row, currency)

            if (amounts.isNotEmpty()) {
                val chosenValue = amounts.last()
                val baseBonus = if (rowContainsExplicitCurrencySymbol(row)) 12 else 0
                candidates.add(
                    CandidateAmount(
                        value = chosenValue,
                        rowIndex = i,
                        score = labelScore + baseBonus
                    )
                )
            } else if (labelScore >= 70 && i + 1 < rows.size) {
                // Handle mobile banking / QRIS slips where "TOTAL BAYAR" is on row i and "Rp 75.000" is on row i+1
                val nextRow = rows[i + 1]
                val nextAmounts = extractMonetaryTokens(nextRow, currency)
                if (nextAmounts.isNotEmpty() && scoreRowLabel(nextRow.lowercase(Locale.ROOT), kind) >= -20) {
                    candidates.add(
                        CandidateAmount(
                            value = nextAmounts.last(),
                            rowIndex = i + 1,
                            score = labelScore - 5
                        )
                    )
                }
            }
        }

        if (candidates.isEmpty()) return 0.0

        val positiveCandidates = candidates.filter { it.score >= 0 }
        val pool = positiveCandidates.ifEmpty { candidates }
        return pool.maxWithOrNull(
            compareBy<CandidateAmount> { it.score }
                .thenBy { it.rowIndex }
                .thenBy { it.value }
        )?.value ?: 0.0
    }

    private fun scoreRowLabel(lower: String, kind: TransactionKind): Int {
        if (lower.contains("kembalian") || lower.contains("kembali") || CHANGE_LABEL_REGEX.containsMatchIn(lower)) {
            return -120
        }
        if (lower.contains("sisa saldo") || lower.contains("saldo akhir") || lower.contains("saldo awal")) {
            return -100
        }
        if (lower.contains("diskon") || lower.contains("discount") || lower.contains("hemat") ||
            lower.contains("potongan") || POINTS_LABEL_REGEX.containsMatchIn(lower)
        ) {
            return -80
        }
        if (TAX_LABEL_REGEX.containsMatchIn(lower) &&
            !lower.contains("total")
        ) {
            return -60
        }
        if (lower.contains("total item") || lower.contains("total qty") || lower.contains("total barang")) {
            return -70
        }

        if (lower.contains("biaya admin") || lower.contains("admin fee") || lower.contains("biaya layanan")) {
            if (!lower.contains("total")) return -50
        }

        if (lower.contains("grand total") ||
            lower.contains("total bayar") ||
            lower.contains("total pembayaran") ||
            lower.contains("total tagihan") ||
            lower.contains("total harga") ||
            lower.contains("jumlah total") ||
            lower.contains("yang harus dibayar") ||
            lower.contains("jumlah bayar") ||
            lower.contains("total belanja") ||
            lower.contains("amount due") ||
            lower.contains("total due") ||
            lower.contains("net total") ||
            lower.contains("total amount")
        ) {
            return 100
        }

        if (lower.contains("subtotal") || lower.contains("sub total") || DPP_LABEL_REGEX.containsMatchIn(lower)) {
            return 45
        }

        if (TOTAL_LABEL_REGEX.containsMatchIn(lower)) {
            return 85
        }

        if (kind == TransactionKind.INCOME &&
            (lower.contains("masuk") || lower.contains("berhasil") || lower.contains("gaji") ||
                lower.contains("cashback") || lower.contains("refund") || lower.contains("top up"))
        ) {
            return 78
        }

        if (PAYMENT_METHOD_LABEL_REGEX.containsMatchIn(lower)) {
            return 30
        }

        return 5
    }

    private fun rowContainsExplicitCurrencySymbol(row: String): Boolean {
        val lower = row.lowercase(Locale.ROOT)
        return lower.contains("rp") || lower.contains("idr") || lower.contains("usd") ||
            row.contains("$") || row.contains("€") || row.contains("£")
    }

    internal fun extractMonetaryTokens(row: String, currency: CurrencyCode): List<Double> {
        val sanitized = row
            .replace(DATE_TOKEN_REGEX, " ")
            .replace(TIME_TOKEN_REGEX, " ")
            .replace(PERCENT_TOKEN_REGEX, " ")
            .replace(MASKED_CARD_REGEX, " ")

        val results = ArrayList<Double>()
        for (match in NUMBER_TOKEN_REGEX.findAll(sanitized)) {
            val rawToken = match.value.trim()
            val digitsOnly = rawToken.filter { it.isDigit() }
            if (digitsOnly.length >= 10) {
                // Skip receipt IDs, phone numbers, barcodes, 16-digit card numbers
                continue
            }
            val parsed = parseReceiptNumberToken(rawToken, currency) ?: continue
            if (currency == CurrencyCode.IDR && parsed < 100.0 && !rowContainsExplicitCurrencySymbol(rawToken)) {
                // Skip small quantities like "2 x" on Indonesian receipts
                continue
            }
            if (parsed > 0.0 && parsed <= 1_000_000_000.0) {
                results.add(parsed)
            }
        }
        return results
    }

    private fun parseReceiptNumberToken(token: String, currency: CurrencyCode): Double? {
        val cleaned = token
            .replace(CURRENCY_PREFIX_REGEX, "")
            .replace(" ", "")
            .trim()
        if (cleaned.isEmpty()) return null

        val lastComma = cleaned.lastIndexOf(',')
        val lastDot = cleaned.lastIndexOf('.')

        val normalized = when {
            lastComma >= 0 && lastDot >= 0 -> {
                if (lastComma > lastDot) {
                    cleaned.replace(".", "").replace(',', '.')
                } else {
                    cleaned.replace(",", "")
                }
            }
            MULTI_DOT_PATTERN.matches(cleaned) -> cleaned.replace(".", "")
            MULTI_COMMA_PATTERN.matches(cleaned) -> cleaned.replace(",", "")
            currency == CurrencyCode.IDR && IDR_DOT_PATTERN.matches(cleaned) -> cleaned.replace(".", "")
            currency == CurrencyCode.IDR && IDR_COMMA_PATTERN.matches(cleaned) -> cleaned.replace(",", "")
            lastComma >= 0 -> {
                val decimals = cleaned.length - lastComma - 1
                if (decimals == 3 && currency == CurrencyCode.IDR) cleaned.replace(",", "")
                else cleaned.replace(',', '.')
            }
            lastDot >= 0 -> {
                val decimals = cleaned.length - lastDot - 1
                if (decimals == 3 && currency == CurrencyCode.IDR) cleaned.replace(".", "")
                else cleaned
            }
            else -> cleaned
        }

        return normalized.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }
    }

    private fun extractMerchantName(rows: List<String>): String? {
        val fullLower = rows.joinToString(" ").lowercase(Locale.ROOT)
        for (known in KNOWN_MERCHANTS) {
            if (fullLower.contains(known.lowercase(Locale.ROOT))) {
                return known
            }
        }

        val topSlice = rows.take(5)
        for (row in topSlice) {
            val cleaned = cleanWhitespace(row)
            val lower = cleaned.lowercase(Locale.ROOT)
            if (cleaned.length < 3 || cleaned.length > 42) continue
            if (PURE_PUNCT_OR_DIGITS_REGEX.matches(cleaned)) continue
            if (DATE_TOKEN_REGEX.containsMatchIn(cleaned) || TIME_TOKEN_REGEX.containsMatchIn(cleaned)) continue
            if (GENERIC_HEADER_SKIP.any { lower.startsWith(it) || lower == it }) continue
            if (lower.contains("pt ") || lower.contains("tbk")) {
                val stripped = cleaned
                    .replace(PT_PREFIX_REGEX, "")
                    .replace(TBK_SUFFIX_REGEX, "")
                    .trim()
                if (stripped.length >= 3) return toReadableName(stripped)
            }
            val letterCount = cleaned.count { it.isLetter() }
            if (letterCount >= 3) {
                return toReadableName(cleaned)
            }
        }
        return null
    }

    private fun extractItemNames(rows: List<String>, merchantName: String?): List<String> {
        val found = ArrayList<String>()
        val merchantLower = merchantName?.lowercase(Locale.ROOT) ?: ""

        for (row in rows) {
            val lower = row.lowercase(Locale.ROOT)
            if (lower.contains("total") || lower.contains("subtotal") || lower.contains("tunai") ||
                lower.contains("kembali") || lower.contains("change") || lower.contains("ppn") ||
                lower.contains("tax") || lower.contains("diskon") || lower.contains("qris") ||
                lower.contains("kasir") || lower.contains("terima kasih") || lower.contains("saldo")
            ) {
                continue
            }
            if (PHONE_LINE_REGEX.containsMatchIn(lower) ||
                DATE_TOKEN_REGEX.containsMatchIn(lower) ||
                TIME_TOKEN_REGEX.containsMatchIn(lower)
            ) {
                continue
            }
            if (!TRAILING_PRICE_REGEX.containsMatchIn(row)) continue

            var namePart = TRAILING_PRICE_REGEX.replace(row, "").trim()
            namePart = QTY_PREFIX_REGEX.replace(namePart, "").trim()
            namePart = namePart
                .replace(ITEM_QTY_PRICE_REGEX, "")
                .replace(ITEM_TRAILING_QTY_REGEX, "")
                .trim(' ', '-', ':', '*', '.')
            if (namePart.length < 3 || namePart.length > 36) continue
            if (PURE_PUNCT_OR_DIGITS_REGEX.matches(namePart)) continue
            if (merchantLower.isNotEmpty() && namePart.lowercase(Locale.ROOT) == merchantLower) continue

            val readable = toReadableName(namePart)
            if (readable.isNotEmpty() && found.none { it.equals(readable, ignoreCase = true) }) {
                found.add(readable)
                if (found.size >= 2) break
            }
        }
        return found
    }

    private fun classifyCategory(
        lowerText: String,
        kind: TransactionKind,
        customCategories: List<CustomCategory>
    ): Pair<SpendingCategory, String?> {
        // 1. Prioritize user-defined custom categories matching this transaction kind
        val matchingCustom = customCategories
            .filter { it.kind == kind }
            .firstOrNull { custom ->
                val catLower = custom.name.trim().lowercase(Locale.ROOT)
                if (catLower.length < 3) return@firstOrNull false
                if (lowerText.contains(catLower)) {
                    true
                } else {
                    catLower.split(TOKEN_SPLIT_REGEX)
                        .any { token -> token.length >= 4 && lowerText.contains(token) }
                }
            }
        val customName = matchingCustom?.name

        if (kind == TransactionKind.INCOME) {
            val isDividend = DIVIDEND_KEYWORDS_REGEX.containsMatchIn(lowerText)
            return Pair(
                if (isDividend) SpendingCategory.DIVIDENDS else SpendingCategory.SALARY_TRANSFERS,
                customName
            )
        }

        val spendingCat = when {
            COFFEE_KEYWORDS_REGEX.containsMatchIn(lowerText) -> SpendingCategory.COFFEE_LEISURE
            TRAVEL_KEYWORDS_REGEX.containsMatchIn(lowerText) -> SpendingCategory.TRAVEL_TRANSIT
            HOUSING_KEYWORDS_REGEX.containsMatchIn(lowerText) -> SpendingCategory.HOUSING_UTILITIES
            SUBSCRIPTION_KEYWORDS_REGEX.containsMatchIn(lowerText) -> SpendingCategory.SUBSCRIPTIONS
            else -> SpendingCategory.GROCERIES_DINING
        }

        return Pair(spendingCat, customName)
    }

    private fun buildTransactionTitle(
        kind: TransactionKind,
        merchant: String?,
        items: List<String>,
        fallbackCategory: String,
        lowerText: String
    ): String {
        if (kind == TransactionKind.INCOME) {
            val baseLabel = when {
                lowerText.contains("gaji") || lowerText.contains("salary") || lowerText.contains("payroll") -> "Gaji"
                lowerText.contains("cashback") -> "Cashback"
                lowerText.contains("refund") || lowerText.contains("pengembalian") -> "Refund"
                lowerText.contains("dividen") || lowerText.contains("dividend") -> "Dividen"
                lowerText.contains("top up") || lowerText.contains("topup") || lowerText.contains("isi saldo") -> "Top Up"
                else -> "Transfer Masuk"
            }
            return if (!merchant.isNullOrBlank() && !merchant.equals(baseLabel, ignoreCase = true)) {
                "$baseLabel · $merchant"
            } else {
                baseLabel
            }
        }

        return when {
            !merchant.isNullOrBlank() && items.isNotEmpty() -> {
                val preview = items.joinToString(", ").take(28)
                "$merchant · $preview"
            }
            !merchant.isNullOrBlank() -> merchant
            items.isNotEmpty() -> items.joinToString(", ").take(40)
            else -> "Struk · $fallbackCategory"
        }
    }

    private fun matchWalletCard(
        lowerText: String,
        cards: List<WalletCard>,
        fallbackCardId: String?
    ): String? {
        if (cards.isEmpty()) return fallbackCardId

        // 1. Direct match by card title keywords (e.g. "BCA", "Mandiri", "GoPay", "Flazz")
        for (card in cards) {
            val tokens = card.title.lowercase(Locale.ROOT)
                .split(CARD_TITLE_SPLIT_REGEX)
                .filter { it.length >= 3 && it !in setOf("card", "bank", "wallet", "account", "main") }
            if (tokens.any { token -> Regex("\\b${Regex.escape(token)}\\b").containsMatchIn(lowerText) }) {
                return card.id
            }
        }

        // 2. Match explicit cash receipt to a Cash card if user has one
        if (CASH_METHOD_REGEX.containsMatchIn(lowerText) &&
            !DIGITAL_METHOD_REGEX.containsMatchIn(lowerText)
        ) {
            cards.firstOrNull {
                it.category.equals("Cash", ignoreCase = true) ||
                    it.title.contains("tunai", ignoreCase = true) ||
                    it.title.contains("cash", ignoreCase = true)
            }?.let { return it.id }
        }

        return fallbackCardId?.takeIf { id -> cards.any { it.id == id } } ?: cards.first().id
    }

    private fun cleanWhitespace(value: String): String =
        value.trim().replace(NON_ALNUM_CLEAN_REGEX, " ")

    private fun toReadableName(raw: String): String {
        val words = cleanWhitespace(raw).split(" ").filter { it.isNotEmpty() }
        return words.joinToString(" ") { word ->
            if (word.length <= 3 && word.all { it.isUpperCase() }) {
                word
            } else {
                word.lowercase(Locale.ROOT).replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
                }
            }
        }
    }
}
