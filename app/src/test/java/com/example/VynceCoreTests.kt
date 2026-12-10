package com.example

import com.example.data.BankCardPreset
import com.example.data.CardArtworkStore
import com.example.data.VynceDefaults
import com.example.data.VynceRepository
import com.example.data.export.ExcelWorkbookExporter
import com.example.data.security.AppIntegrityGuard
import com.example.data.security.VaultCrypto
import com.example.data.update.ApkDownloadResult
import com.example.data.update.GitHubReleaseChecker
import com.example.model.AllocationGroup
import com.example.model.AppSettings
import com.example.model.CardColorKey
import com.example.model.CurrencyCode
import com.example.model.CustomCategory
import com.example.model.DebtKind
import com.example.model.DebtRecord
import com.example.model.DebtStatus
import com.example.model.PotBadgeColor
import com.example.model.SavingPot
import com.example.model.SpendingCategory
import com.example.model.StreakArchetype
import com.example.model.StreakLevelMeta
import com.example.model.StreakTier
import com.example.model.SubscriptionBrand
import com.example.model.SubscriptionCycle
import com.example.model.SubscriptionItem
import com.example.model.SubscriptionStatus
import com.example.model.TransactionItem
import com.example.model.TransactionKind
import com.example.model.VyncePersistedState
import com.example.model.WalletCard
import com.example.model.WalletItemType
import com.example.model.computeNextSubscriptionExpiry
import com.example.model.evaluateSubscriptionStatus
import com.example.model.parseMoneyInput
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import com.example.nfc.EmoneyApduParser
import com.example.nfc.EmoneyIssuer
import com.example.nfc.EmoneyNfcService
import com.example.nfc.EmoneyScanResult
import com.example.nfc.EmoneyTxRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipInputStream
import kotlinx.coroutines.runBlocking

class VynceCoreTests {

    @Test
    fun pinHashingAndVerificationWorksWithSalt() {
        val salt = VaultCrypto.generateSaltBase64()
        val hash = VaultCrypto.hashPin("482910", salt)

        assertTrue(VaultCrypto.verifyPin("482910", hash, salt))
        assertFalse(VaultCrypto.verifyPin("482911", hash, salt))
        assertFalse(VaultCrypto.verifyPin("482910", hash, ""))

        VaultCrypto.clearSessionCache()
        assertEquals("plain-value", VaultCrypto.decrypt("plain-value"))
    }

    @Test
    fun appIntegrityGuardEnforcesPinBruteForceBackoffAndResetsCleanly() {
        AppIntegrityGuard.resetPinRateLimit()
        val baseTime = 1_000_000L

        repeat(4) { attempt ->
            assertEquals(0L, AppIntegrityGuard.recordFailedPinAttempt(baseTime + attempt))
            assertEquals(0L, AppIntegrityGuard.remainingCooldownMs(baseTime + attempt))
        }

        val lockout15s = AppIntegrityGuard.recordFailedPinAttempt(baseTime + 100L)
        assertEquals(15_000L, lockout15s)
        assertTrue(AppIntegrityGuard.remainingCooldownMs(baseTime + 1_000L) > 0L)

        val lockout30s = AppIntegrityGuard.recordFailedPinAttempt(baseTime + 20_000L)
        assertEquals(30_000L, lockout30s)

        AppIntegrityGuard.resetPinRateLimit()
        assertEquals(0L, AppIntegrityGuard.remainingCooldownMs(baseTime + 20_500L))
    }

    @Test
    fun nfcCardSyncClaimsDefaultCreatesNewPerUidAndUpdatesInPlace() {
        val initialDeck = listOf(VynceDefaults.defaultEmoneyCard)

        val scanCardA = EmoneyScanResult(
            issuer = EmoneyIssuer.MANDIRI_EMONEY,
            uidHex = "04:AA:BB:CC:11:22:33",
            cardNumber = "6032 9841 0001 1111",
            balanceIdr = 120_000L,
            lastTransactions = listOf(
                EmoneyTxRecord(
                    typeLabel = "Tol / Transportasi",
                    amountIdr = 15_000L,
                    dateLabel = "30/11/2026 08:45",
                    detail = "Gate Jasa Marga"
                )
            ),
            techSummary = "IsoDep / ISO-DEP",
            statusNote = "OK"
        )

        // First tap claims the unclaimed default e-Money card
        val outcome1 = VynceRepository.resolveEmoneyCardSync(initialDeck, scanCardA, nowMs = 1000L)
        assertFalse(outcome1.createdNew)
        assertEquals(VynceDefaults.DEFAULT_EMONEY_CARD_ID, outcome1.card.id)
        assertEquals("04:AA:BB:CC:11:22:33", outcome1.card.nfcUidHex)
        assertEquals("6032 9841 0001 1111", outcome1.card.number)

        // Second tap with a DIFFERENT card UID automatically creates a distinct WalletCard
        val deckWithCardA = listOf(outcome1.card)
        val scanCardB = scanCardA.copy(
            issuer = EmoneyIssuer.BCA_FLAZZ,
            uidHex = "04:DD:EE:FF:44:55:66",
            cardNumber = "0123 4567 8901 2345",
            balanceIdr = 85_000L
        )
        val outcome2 = VynceRepository.resolveEmoneyCardSync(deckWithCardA, scanCardB, nowMs = 2000L)
        assertTrue(outcome2.createdNew)
        assertNotEquals(outcome1.card.id, outcome2.card.id)
        assertEquals("BCA Flazz", outcome2.card.title)
        assertEquals("04:DD:EE:FF:44:55:66", outcome2.card.nfcUidHex)

        // Re-tapping Card A updates Card A's existing WalletCard balance cleanly in place
        val deckWithBoth = listOf(outcome2.card, outcome1.card)
        val rescanCardA = scanCardA.copy(balanceIdr = 95_000L)
        val outcome3 = VynceRepository.resolveEmoneyCardSync(deckWithBoth, rescanCardA, nowMs = 3000L)
        assertFalse(outcome3.createdNew)
        assertEquals(outcome1.card.id, outcome3.card.id)
        assertEquals(95_000.0, CurrencyCode.IDR.fromUsdBase(outcome3.card.balance), 1.0)
    }

    @Test
    fun nfcServiceDebounceFiltersRapidDuplicateUidScans() {
        val debounce = EmoneyNfcService.ScanDebounceState()
        assertTrue(debounce.shouldAccept("04:AA:BB:CC", 1000L))
        debounce.markSeen("04:AA:BB:CC", 1000L)

        assertFalse(debounce.shouldAccept("04:AA:BB:CC", 1800L))
        assertTrue(debounce.shouldAccept("04:11:22:33", 1800L))
        assertTrue(debounce.shouldAccept("04:AA:BB:CC", 3000L))
    }

    @Test
    fun excelExportGeneratesValidFiveSheetXlsxAndNeutralizesFormulas() {
        val state = VyncePersistedState(
            cards = listOf(
                WalletCard(
                    id = "c1",
                    type = WalletItemType.CARD,
                    category = "Bank Card",
                    title = "=CMD|' /C calc'!A0 & <Main>",
                    balance = 1250.50,
                    currency = "USD",
                    number = "•••• 4242",
                    change = "+4.2%",
                    color = CardColorKey.CARD_MINT,
                    icon = "credit_card",
                    allocationGroup = AllocationGroup.CASH,
                    frozen = false
                )
            ),
            transactions = listOf(
                TransactionItem(
                    id = "tx1",
                    kind = TransactionKind.INCOME,
                    title = "Salary",
                    subtitle = "Direct deposit",
                    amount = 2000.0,
                    category = SpendingCategory.SALARY_TRANSFERS,
                    timestamp = "2026-11-28",
                    icon = "arrow_downward",
                    cardId = "c1"
                )
            ),
            savingsPots = listOf(
                SavingPot(
                    id = "p1",
                    name = "Emergency",
                    saved = 500.0,
                    goal = 1000.0,
                    targetDate = "2027-06-01",
                    badgeColor = PotBadgeColor.MINT,
                    accentColor = CardColorKey.CARD_FOREST,
                    icon = "shield",
                    autoSaveEnabled = true,
                    autoSaveMonthly = 100.0
                )
            ),
            debts = listOf(
                DebtRecord(
                    id = "d1",
                    kind = DebtKind.PAYABLE,
                    name = "Budi",
                    initials = "BD",
                    note = "+SUM(1,2)",
                    amount = 300.0,
                    paidAmount = 100.0,
                    dueDate = "2026-12-30",
                    status = DebtStatus.PENDING
                )
            ),
            profile = VynceDefaults.initialProfile.copy(name = "Bagas", username = "bagas240", onboarded = true),
            settings = VynceDefaults.initialSettings.copy(primaryCurrency = CurrencyCode.IDR),
            notifications = emptyList()
        )

        val bytes = ExcelWorkbookExporter.generateWorkbookBytes(state)
        assertTrue(bytes.isNotEmpty())

        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                entry = zis.nextEntry
            }
        }

        assertTrue(entries.containsKey("[Content_Types].xml"))
        assertTrue(entries.containsKey("_rels/.rels"))
        assertTrue(entries.containsKey("xl/workbook.xml"))
        assertTrue(entries.containsKey("xl/_rels/workbook.xml.rels"))
        assertTrue(entries.containsKey("xl/styles.xml"))
        for (i in 1..5) {
            assertTrue("Missing sheet$i.xml", entries.containsKey("xl/worksheets/sheet$i.xml"))
        }

        val walletsXml = entries["xl/worksheets/sheet2.xml"].orEmpty()
        assertTrue(walletsXml.contains("&apos;=CMD|&apos; /C calc&apos;!A0 &amp; &lt;Main&gt;"))

        val debtsXml = entries["xl/worksheets/sheet5.xml"].orEmpty()
        assertTrue(debtsXml.contains("&apos;+SUM(1,2)"))
    }

    @Test
    fun githubReleaseCheckerValidatesVersionsAndUrlsStrictly() {
        assertTrue(GitHubReleaseChecker.isNewerVersion("v1.1.1.5", "1.1.1.4"))
        assertTrue(GitHubReleaseChecker.isNewerVersion("1.2.0.0", "1.1.1.5"))
        assertFalse(GitHubReleaseChecker.isNewerVersion("v1.1.1.5", "1.1.1.5"))
        assertFalse(GitHubReleaseChecker.isNewerVersion("v1.1.1.4", "1.1.1.5"))

        val repo = AppSettings.DEFAULT_GITHUB_REPO
        assertEquals("Bagas240/Vynce", repo)
        assertNotNull(
            GitHubReleaseChecker.sanitizeGitHubReleaseUrl(
                "https://github.com/Bagas240/Vynce/releases/tag/v1.1.1.4",
                repo
            )
        )
        assertNull(
            GitHubReleaseChecker.sanitizeGitHubReleaseUrl(
                "http://github.com/Bagas240/Vynce/releases/tag/v1.1.1.4",
                repo
            )
        )
        assertNull(
            GitHubReleaseChecker.sanitizeGitHubReleaseUrl(
                "https://evil.example.com/Bagas240/Vynce/releases/tag/v1.1.1.4",
                repo
            )
        )
        assertNotNull(
            GitHubReleaseChecker.sanitizeGitHubAssetUrl(
                "https://objects.githubusercontent.com/github-production-release-asset/vynce-release.apk"
            )
        )
        assertNull(
            GitHubReleaseChecker.sanitizeGitHubAssetUrl(
                "https://malicious.example.com/vynce-release.apk"
            )
        )

        val releaseJson = """
            {
              "tag_name": "v1.1.1.5",
              "name": "Vynce v1.1.1.5",
              "html_url": "https://github.com/Bagas240/Vynce/releases/tag/v1.1.1.5",
              "published_at": "2026-12-05T00:00:00Z",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "app-debug.apk",
                  "browser_download_url": "https://github.com/Bagas240/Vynce/releases/download/v1.1.1.5/app-debug.apk",
                  "size": 12000000
                },
                {
                  "name": "app-release.apk",
                  "browser_download_url": "https://github.com/Bagas240/Vynce/releases/download/v1.1.1.5/app-release.apk",
                  "size": 8500000
                }
              ]
            }
        """.trimIndent()
        val checkResult = GitHubReleaseChecker.parseReleaseCheckResponse(releaseJson, repo, "1.1.1.4")
        assertTrue(checkResult is com.example.data.update.UpdateCheckResult.UpdateAvailable)
        val releaseInfo = (checkResult as com.example.data.update.UpdateCheckResult.UpdateAvailable).release
        assertEquals("app-release.apk", releaseInfo.apkFileName)
        assertEquals(8500000L, releaseInfo.apkSizeBytes)
        assertEquals(
            "'=1+1",
            ExcelWorkbookExporter.neutralizeFormula("=1+1")
        )
    }

    @Test
    fun cardArtworkTrimmerStripsSolidPaddingAndPreservesFullBleedImages() {
        val w = 40
        val h = 30
        val whiteBg = 0xFFFFFFFF.toInt()
        val cardBlue = 0xFF1F6ED4.toInt()
        val padded = IntArray(w * h) { whiteBg }
        for (y in 6..23) {
            for (x in 5..34) {
                padded[y * w + x] = cardBlue
            }
        }
        val trimmed = com.example.data.CardArtworkStore.computeForegroundBoundsAndMask(padded, w, h)
        assertNotNull(trimmed)
        assertEquals(5, trimmed!!.left)
        assertEquals(6, trimmed.top)
        assertEquals(34, trimmed.right)
        assertEquals(23, trimmed.bottom)

        // Portrait screenshot with uniform top/bottom padding frames horizontally to the card
        val pW = 30
        val pH = 50
        val portraitScreenshot = IntArray(pW * pH) { 0xFFF4F6F9.toInt() }
        for (y in 12..31) {
            for (x in 3..26) {
                portraitScreenshot[y * pW + x] = cardBlue
            }
        }
        val trimmedPortrait = com.example.data.CardArtworkStore.computeForegroundBoundsAndMask(portraitScreenshot, pW, pH)
        assertNotNull(trimmedPortrait)
        assertEquals(3, trimmedPortrait!!.left)
        assertEquals(12, trimmedPortrait.top)
        assertEquals(26, trimmedPortrait.right)
        assertEquals(31, trimmedPortrait.bottom)

        // Full-bleed textured card with non-uniform edges should not be trimmed
        val fullBleed = IntArray(w * h) { idx ->
            if ((idx % 5) == 0) 0xFF1F6ED4.toInt() else 0xFFE63946.toInt()
        }
        assertNull(com.example.data.CardArtworkStore.computeForegroundBoundsAndMask(fullBleed, w, h))
    }

    @Test
    fun profileAvatarCropBoundsCentersAndZoomsAccurately() {
        // Landscape 1600x800 in 400px square viewport at zoom=1 -> centered 800x800 crop (left=400, right=1200)
        val centered = com.example.data.ProfileAvatarStore.computeCropBounds(
            imageWidth = 1600,
            imageHeight = 800,
            zoom = 1f,
            panX = 0f,
            panY = 0f,
            viewportSizePx = 400
        )
        assertEquals(400, centered.left)
        assertEquals(0, centered.top)
        assertEquals(1200, centered.right)
        assertEquals(800, centered.bottom)

        // Zoom 2x with huge positive panX clamps cleanly to left edge (left=0, width=400)
        val pannedLeftEdge = com.example.data.ProfileAvatarStore.computeCropBounds(
            imageWidth = 1600,
            imageHeight = 800,
            zoom = 2f,
            panX = 5000f,
            panY = 5000f,
            viewportSizePx = 400
        )
        assertEquals(0, pannedLeftEdge.left)
        assertEquals(0, pannedLeftEdge.top)
        assertEquals(400, pannedLeftEdge.right)
        assertEquals(400, pannedLeftEdge.bottom)

        // Sample size power-of-two downsampling helper
        assertEquals(1, com.example.data.ProfileAvatarStore.computeInSampleSize(800, 600, 1080))
        assertEquals(2, com.example.data.ProfileAvatarStore.computeInSampleSize(2400, 1800, 1080))
        assertEquals(4, com.example.data.ProfileAvatarStore.computeInSampleSize(4800, 3200, 1080))
    }

    @Test
    fun streakTierProgressionMapsAllTenLevelsAccurately() {
        assertEquals(StreakTier.EMBER, StreakTier.fromDays(1))
        assertEquals(StreakTier.FLARE, StreakTier.fromDays(2))
        assertEquals(StreakTier.BLAZE, StreakTier.fromDays(3))
        assertEquals(StreakTier.BLAZE, StreakTier.fromDays(4))
        assertEquals(StreakTier.TORCH, StreakTier.fromDays(5))
        assertEquals(StreakTier.TORCH, StreakTier.fromDays(6))
        assertEquals(StreakTier.PLASMA, StreakTier.fromDays(7))
        assertEquals(StreakTier.INFERNO, StreakTier.fromDays(10))
        assertEquals(StreakTier.OBSIDIAN, StreakTier.fromDays(14))
        assertEquals(StreakTier.AURORA, StreakTier.fromDays(21))
        assertEquals(StreakTier.NOVA, StreakTier.fromDays(30))
        assertEquals(StreakTier.SOLARIS, StreakTier.fromDays(45))
        assertEquals(10, StreakTier.entries.size)
    }

    @Test
    fun parseMoneyInputHandlesLocaleSeparatorsAndRejectsInvalidValues() {
        assertEquals(125.50, parseMoneyInput("125.50")!!, 0.0001)
        assertEquals(10.50, parseMoneyInput("10,50")!!, 0.0001)
        assertEquals(1250.50, parseMoneyInput("1.250,50")!!, 0.0001)
        assertEquals(1250.50, parseMoneyInput("1,250.50")!!, 0.0001)
        assertEquals(50000.0, parseMoneyInput("50.000", CurrencyCode.IDR)!!, 0.0001)
        assertEquals(1500000.0, parseMoneyInput("Rp 1.500.000", CurrencyCode.IDR)!!, 0.0001)
        assertEquals(0.0, parseMoneyInput(" 0 ")!!, 0.0001)
        assertEquals(-42.5, parseMoneyInput("-42,5")!!, 0.0001)
        assertNull(parseMoneyInput(""))
        assertNull(parseMoneyInput("   "))
        assertNull(parseMoneyInput("NaN"))
        assertNull(parseMoneyInput("Infinity"))
        assertNull(parseMoneyInput("abc"))
    }

    @Test
    fun defaultsIncludeIdrCurrencyAndSingleEmoneyCard() {
        assertEquals(CurrencyCode.IDR, VynceDefaults.initialSettings.primaryCurrency)
        assertTrue(VynceDefaults.initialSettings.autoRecordReceiptScan)
        assertEquals(1, VynceDefaults.initialCards.size)
        val defaultCard = VynceDefaults.initialCards.first()
        assertEquals(VynceDefaults.DEFAULT_EMONEY_CARD_ID, defaultCard.id)
        assertEquals("E-Money", defaultCard.category)

        val usdBase = CurrencyCode.IDR.toUsdBase(50_000.0)
        assertEquals(50_000.0, CurrencyCode.IDR.fromUsdBase(usdBase), 0.01)
    }

    @Test
    fun jsonBackupRoundTripPreservesCustomCategoriesAndCustomCardColors() {
        val original = VyncePersistedState(
            cards = listOf(
                WalletCard(
                    id = "cash_1",
                    type = WalletItemType.CARD,
                    category = "Cash",
                    title = "Petty Cash",
                    currency = "IDR",
                    balance = 25.0,
                    number = "Cash Wallet",
                    change = "Local Cash",
                    color = CardColorKey.CARD_FOREST,
                    icon = "payments",
                    frozen = false,
                    allocationGroup = AllocationGroup.CASH,
                    customColorHex = "#1597FF"
                )
            ),
            transactions = listOf(
                TransactionItem(
                    id = "tx_custom",
                    kind = TransactionKind.INCOME,
                    title = "Design Retainer",
                    subtitle = "Freelance",
                    amount = 300.0,
                    category = SpendingCategory.SALARY_TRANSFERS,
                    cardId = "cash_1",
                    icon = "arrow_downward",
                    timestamp = "2026-12-04",
                    customCategory = "Freelance"
                )
            ),
            savingsPots = emptyList(),
            debts = emptyList(),
            profile = VynceDefaults.initialProfile.copy(name = "Bagas", onboarded = true),
            settings = VynceDefaults.initialSettings,
            notifications = emptyList(),
            customCategories = listOf(
                CustomCategory(
                    id = "cat_freelance",
                    kind = TransactionKind.INCOME,
                    name = "Freelance"
                )
            )
        )

        val serializer = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val encoded = serializer.encodeToString(original)
        val decoded = VynceRepository.parseBackupJson(encoded)

        assertEquals(1, decoded.customCategories.size)
        assertEquals("Freelance", decoded.customCategories.first().name)
        assertEquals("#1597FF", decoded.cards.first().customColorHex)
        assertEquals("Cash", decoded.cards.first().category)
        assertEquals("Freelance", decoded.transactions.first().effectiveCategoryName)
    }

    @Test
    fun emoneyApduParserExtractsMandiriCardNumberBalanceAndTxRecord() {
        // 6032 9841 0012 3456 in BCD + SW 90 00
        val cardInfo = byteArrayOf(
            0x60, 0x32, 0x98.toByte(), 0x41, 0x00, 0x12, 0x34, 0x56,
            0x00, 0x00,
            0x90.toByte(), 0x00
        )
        assertEquals("6032 9841 0012 3456", EmoneyApduParser.parseMandiriCardNumber(cardInfo))

        // Rp 75.000 = 0x000124F8 in 4-byte LE -> F8 24 01 00
        val balResp = byteArrayOf(0xF8.toByte(), 0x24, 0x01, 0x00, 0x90.toByte(), 0x00)
        assertEquals(75_000L, EmoneyApduParser.parse4ByteLeUnsigned(balResp, 0))

        // Mandiri EF log: type=0x03 (Tol), reserved(3), amount=15000 LE (98 3A 00 00), BCD date 26-11-30 08:45, terminal(4), SW 90 00
        val logResp = byteArrayOf(
            0x03, 0x00, 0x00, 0x00,
            0x98.toByte(), 0x3A, 0x00, 0x00,
            0x26, 0x11, 0x30, 0x08, 0x45,
            0xAA.toByte(), 0xBB.toByte(), 0xCC.toByte(), 0xDD.toByte(),
            0x90.toByte(), 0x00
        )
        val tx = EmoneyApduParser.parseMandiriTxRecord(logResp)
        assertNotNull(tx)
        assertEquals("Tol / Transportasi", tx!!.typeLabel)
        assertEquals(15_000L, tx.amountIdr)
        assertEquals("30/11/2026 08:45", tx.dateLabel)

        assertTrue(EmoneyApduParser.isDesfireOrIsoSuccess(byteArrayOf(0x91.toByte(), 0x00)))
        assertEquals(
            EmoneyIssuer.BCA_FLAZZ,
            EmoneyApduParser.guessIssuerFromHistorical("FLAZZ".toByteArray(), null, null)
        )
        assertTrue(EmoneyApduParser.containsAscii(byteArrayOf(0x00, 0x46, 0x6C, 0x61, 0x7A, 0x7A, 0x01), "FLAZZ"))
        assertFalse(EmoneyApduParser.containsAscii(byteArrayOf(0x00, 0x01), "FLAZZ"))
        assertEquals(
            "0123 4567 8901 2345",
            EmoneyApduParser.extract16DigitAsciiOrBcd("HDR0123456789012345END".toByteArray())
        )
        assertEquals("0A:FF:10", EmoneyApduParser.formatHex(byteArrayOf(0x0A, 0xFF.toByte(), 0x10), ":"))
    }

    @Test
    fun cardArtworkCropBoundsPreserves16To10RatioAndClamps() {
        // 1600x1600 square image in a 480x300 (1.6f) card viewport -> centered 1600x1000 crop
        val centered = com.example.data.CardArtworkStore.computeCropBounds(
            imageWidth = 1600,
            imageHeight = 1600,
            zoom = 1f,
            panX = 0f,
            panY = 0f,
            viewportWidthPx = 480,
            viewportHeightPx = 300
        )
        assertEquals(0, centered.left)
        assertEquals(300, centered.top)
        assertEquals(1600, centered.right)
        assertEquals(1300, centered.bottom)

        // Zoom 2x with huge pan clamps cleanly to top-left 800x500 region
        val clamped = com.example.data.CardArtworkStore.computeCropBounds(
            imageWidth = 1600,
            imageHeight = 1600,
            zoom = 2f,
            panX = 9999f,
            panY = 9999f,
            viewportWidthPx = 480,
            viewportHeightPx = 300
        )
        assertEquals(0, clamped.left)
        assertEquals(0, clamped.top)
        assertEquals(800, clamped.right)
        assertEquals(500, clamped.bottom)
    }

    @Test
    fun cardArtworkFitCanvasTransformSupportsZoomOutAndPanClamping() {
        // 1000x1000 square photo in 480x300 (1.6f) viewport -> fit baseScale = 300/1000 = 0.3f
        // Output 720x450 -> outRatio = 1.5f -> at zoom=1f, effective scale = 0.45f centered at (360, 225)
        val fit = com.example.data.CardArtworkStore.computeFitCanvasTransform(
            imageWidth = 1000,
            imageHeight = 1000,
            zoom = 1f,
            panX = 0f,
            panY = 0f,
            viewportWidthPx = 480,
            viewportHeightPx = 300,
            outputWidthPx = 720,
            outputHeightPx = 450
        )
        assertEquals(0.45f, fit.scaleX, 0.001f)
        assertEquals(0.45f, fit.scaleY, 0.001f)
        assertEquals(360f, fit.translateX, 0.01f)
        assertEquals(225f, fit.translateY, 0.01f)

        // Zoom out to 0.5x -> effective scale = 0.225f; huge pan clamps within viewport bounds
        val zoomedOut = com.example.data.CardArtworkStore.computeFitCanvasTransform(
            imageWidth = 1000,
            imageHeight = 1000,
            zoom = 0.5f,
            panX = 9999f,
            panY = -9999f,
            viewportWidthPx = 480,
            viewportHeightPx = 300,
            outputWidthPx = 720,
            outputHeightPx = 450
        )
        assertEquals(0.225f, zoomedOut.scaleX, 0.001f)
        // At 0.5x, scaled image is 150x150 inside 480x300 viewport -> maxPanX=(480-150)/2=165, maxPanY=(300-150)/2=75
        // Scaled to 720x450: translateX = 360 + 165*1.5 = 607.5, translateY = 225 - 75*1.5 = 112.5
        assertEquals(607.5f, zoomedOut.translateX, 0.05f)
        assertEquals(112.5f, zoomedOut.translateY, 0.05f)
    }

    @Test
    fun transactionEditWindowEnforces24HourExpiry() {
        val createdAt = 1_700_000_000_000L
        val tx = TransactionItem(
            id = "tx_edit_window",
            kind = TransactionKind.EXPENSE,
            title = "Kopi Susu",
            subtitle = "BCA",
            amount = 5.0,
            category = SpendingCategory.COFFEE_LEISURE,
            cardId = "c1",
            icon = "local_cafe",
            timestamp = "05 Des · 10:00",
            createdAtMillis = createdAt
        )
        assertTrue(tx.isEditableAt(createdAt + 1_000L))
        assertTrue(tx.isEditableAt(createdAt + TransactionItem.EDIT_WINDOW_MS - 1L))
        assertEquals(1L, tx.remainingEditMillisAt(createdAt + TransactionItem.EDIT_WINDOW_MS - 1L))
        assertFalse(tx.isEditableAt(createdAt + TransactionItem.EDIT_WINDOW_MS))
        assertFalse(tx.isEditableAt(createdAt + TransactionItem.EDIT_WINDOW_MS + 60_000L))
        assertEquals(0L, tx.remainingEditMillisAt(createdAt + TransactionItem.EDIT_WINDOW_MS))

        val legacyTx = tx.copy(createdAtMillis = 0L)
        assertFalse(legacyTx.isEditableAt(createdAt + 1_000L))
    }

    @Test
    fun transactionUpdateAndDeleteReconcileWalletBalancesAccurately() {
        val cardA = WalletCard(
            id = "card_a",
            type = WalletItemType.CARD,
            category = "Bank",
            title = "BCA",
            currency = "USD",
            balance = 500.0,
            number = "1234",
            change = "",
            color = CardColorKey.CARD_MINT,
            icon = "credit_card",
            frozen = false,
            allocationGroup = AllocationGroup.CASH
        )
        val cardB = cardA.copy(id = "card_b", title = "Mandiri", balance = 200.0)
        val cards = listOf(cardA, cardB)

        val oldExpense = TransactionItem(
            id = "tx1",
            kind = TransactionKind.EXPENSE,
            title = "Dinner",
            subtitle = "BCA",
            amount = 50.0,
            category = SpendingCategory.GROCERIES_DINING,
            cardId = "card_a",
            icon = "arrow_upward",
            timestamp = "05 Des · 19:00",
            createdAtMillis = 1_000_000L
        )

        // Deleting a $50 expense refunds $50 back to card_a -> 550.0
        val afterDelete = VynceRepository.reconcileCardBalancesForDelete(cards, oldExpense)
        assertEquals(550.0, afterDelete["card_a"]!!, 0.0001)
        assertEquals(200.0, afterDelete["card_b"]!!, 0.0001)

        // Updating $50 expense on card_a to $80 expense on card_b -> card_a = 550, card_b = 120
        val movedExpense = oldExpense.copy(amount = 80.0, cardId = "card_b")
        val afterMove = VynceRepository.reconcileCardBalancesForUpdate(cards, oldExpense, movedExpense)
        assertEquals(550.0, afterMove["card_a"]!!, 0.0001)
        assertEquals(120.0, afterMove["card_b"]!!, 0.0001)

        // Updating $50 expense on card_a to a $100 transfer from card_a to card_b -> card_a = 450, card_b = 300
        val toTransfer = oldExpense.copy(
            kind = TransactionKind.TRANSFER,
            amount = 100.0,
            cardId = "card_a",
            toCardId = "card_b"
        )
        val afterTransfer = VynceRepository.reconcileCardBalancesForUpdate(cards, oldExpense, toTransfer)
        assertEquals(450.0, afterTransfer["card_a"]!!, 0.0001)
        assertEquals(300.0, afterTransfer["card_b"]!!, 0.0001)
    }

    @Test
    fun analyticsCalculatorFiltersAndComputesMbankingBreakdownAccurately() {
        val nowMs = 1_765_000_000_000L
        val card = WalletCard(
            id = "c1",
            type = WalletItemType.CARD,
            category = "Bank",
            title = "BCA",
            currency = "USD",
            balance = 800.0,
            number = "•••• 1234",
            change = "",
            color = CardColorKey.CARD_MINT,
            icon = "credit_card",
            frozen = false,
            allocationGroup = AllocationGroup.CASH
        )
        val txs = listOf(
            TransactionItem(
                id = "t1",
                kind = TransactionKind.INCOME,
                title = "Gaji",
                subtitle = "BCA",
                amount = 1000.0,
                category = SpendingCategory.SALARY_TRANSFERS,
                cardId = "c1",
                icon = "arrow_downward",
                timestamp = "04 Des · 09:00",
                createdAtMillis = nowMs - 86_400_000L
            ),
            TransactionItem(
                id = "t2",
                kind = TransactionKind.EXPENSE,
                title = "Belanja",
                subtitle = "BCA",
                amount = 300.0,
                category = SpendingCategory.GROCERIES_DINING,
                cardId = "c1",
                icon = "arrow_upward",
                timestamp = "04 Des · 12:00",
                createdAtMillis = nowMs - 43_200_000L
            ),
            TransactionItem(
                id = "t3",
                kind = TransactionKind.EXPENSE,
                title = "Kopi Lama",
                subtitle = "BCA",
                amount = 100.0,
                category = SpendingCategory.COFFEE_LEISURE,
                cardId = "c1",
                icon = "arrow_upward",
                timestamp = "01 Nov · 10:00",
                createdAtMillis = nowMs - 20L * 86_400_000L
            )
        )

        val weekFiltered = com.example.ui.screens.AnalyticsCalculator.filterByPeriod(
            transactions = txs,
            period = com.example.ui.screens.AnalyticsViewKey.WEEK,
            nowMs = nowMs
        )
        assertEquals(2, weekFiltered.size)

        val computed = com.example.ui.screens.AnalyticsCalculator.compute(
            scopedTransactions = weekFiltered,
            cards = listOf(card),
            savingsPots = emptyList(),
            debts = emptyList(),
            period = com.example.ui.screens.AnalyticsViewKey.WEEK,
            nowMs = nowMs
        )
        assertEquals(1000.0, computed.totalInflow, 0.01)
        assertEquals(300.0, computed.totalSpent, 0.01)
        assertEquals(700.0, computed.netSaved, 0.01)
        assertEquals(70, computed.saveRatePct)
        assertEquals(30, computed.expenseRatioPct)
        assertEquals(1, computed.expenseCategories.size)
        assertEquals(100, computed.expenseCategories.first().pct)
        assertEquals(1, computed.walletFlows.size)
        assertEquals(1000.0, computed.walletFlows.first().inflow, 0.01)
        assertEquals(300.0, computed.walletFlows.first().outflow, 0.01)
    }

    @Test
    fun githubReleaseCheckerHandlesNullFieldsPrereleasesAndWebFallback() {
        assertEquals(
            "Bagas240/Vynce",
            GitHubReleaseChecker.cleanRepoSlug("  https://github.com/Bagas240/Vynce.git/ ")
        )
        assertEquals(
            "Bagas240/Vynce",
            GitHubReleaseChecker.cleanRepoSlug("github.com/Bagas240/Vynce")
        )

        val nullableJson = """
            {
              "tag_name": "v1.1.1.6",
              "name": null,
              "html_url": "https://github.com/Bagas240/Vynce/releases/tag/v1.1.1.6",
              "published_at": null,
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "vynce-1.1.1.6-release.apk",
                  "browser_download_url": "https://github.com/Bagas240/Vynce/releases/download/v1.1.1.6/vynce-1.1.1.6-release.apk",
                  "size": 9100000,
                  "content_type": null
                }
              ]
            }
        """.trimIndent()
        val nullFieldResult = GitHubReleaseChecker.parseReleaseCheckResponse(
            body = nullableJson,
            repoSlug = "bagas240/vynce",
            currentVersion = "1.1.1.5"
        )
        assertTrue(nullFieldResult is com.example.data.update.UpdateCheckResult.UpdateAvailable)
        val release = (nullFieldResult as com.example.data.update.UpdateCheckResult.UpdateAvailable).release
        assertEquals("v1.1.1.6", release.tagName)
        assertEquals("Vynce v1.1.1.6", release.releaseName)
        assertEquals("vynce-1.1.1.6-release.apk", release.apkFileName)
        assertNotNull(release.apkDownloadUrl)

        val prereleaseListJson = """
            [
              {
                "tag_name": "v1.1.2.0-draft",
                "draft": true,
                "prerelease": false,
                "assets": []
              },
              {
                "tag_name": "v1.1.1.7-beta1",
                "name": null,
                "html_url": "https://github.com/Bagas240/Vynce/releases/tag/v1.1.1.7-beta1",
                "draft": false,
                "prerelease": true,
                "assets": [
                  {
                    "name": "app-release.apk",
                    "browser_download_url": "https://github.com/Bagas240/Vynce/releases/download/v1.1.1.7-beta1/app-release.apk",
                    "size": 8800000
                  }
                ]
              }
            ]
        """.trimIndent()
        val listResult = GitHubReleaseChecker.parseReleaseListResponse(
            body = prereleaseListJson,
            repoSlug = "bagas240/vynce",
            currentVersion = "1.1.1.5"
        )
        assertTrue(listResult is com.example.data.update.UpdateCheckResult.UpdateAvailable)
        assertEquals(
            "v1.1.1.7-beta1",
            (listResult as com.example.data.update.UpdateCheckResult.UpdateAvailable).release.tagName
        )

        assertEquals(
            "v1.1.1.6",
            GitHubReleaseChecker.extractTagFromReleaseRedirect("https://github.com/Bagas240/Vynce/releases/tag/v1.1.1.6")
        )
        assertNull(
            GitHubReleaseChecker.extractTagFromReleaseRedirect("https://github.com/Bagas240/Vynce/releases")
        )

        val expandedAssetsHtml = """
            <ul>
              <li><a href="/Bagas240/Vynce/releases/download/v1.1.1.6/app-debug.apk">app-debug.apk</a></li>
              <li><a href="/Bagas240/Vynce/releases/download/v1.1.1.6/Vynce-v1.1.1.6-release.apk">Vynce-v1.1.1.6-release.apk</a></li>
              <li><a href="https://evil.example.com/Bagas240/Vynce/releases/download/v1.1.1.6/evil-release.apk">evil</a></li>
            </ul>
        """.trimIndent()
        val webApk = GitHubReleaseChecker.extractPreferredApkFromExpandedAssetsHtml(
            html = expandedAssetsHtml,
            repoSlug = "bagas240/vynce"
        )
        assertNotNull(webApk)
        assertEquals(
            "https://github.com/Bagas240/Vynce/releases/download/v1.1.1.6/Vynce-v1.1.1.6-release.apk",
            webApk!!.first
        )
        assertEquals("Vynce-v1.1.1.6-release.apk", webApk.second)
    }

    @Test
    fun cardArtworkProxyBoundsScaleAccuratelyToSourceDimensions() {
        val mapped = com.example.data.CardArtworkStore.scaleTrimmedBounds(
            trimmedLeft = 21,
            trimmedTop = 42,
            trimmedRight = 398,
            trimmedBottom = 277,
            proxyWidth = 420,
            proxyHeight = 315,
            targetWidth = 1260,
            targetHeight = 945
        )
        assertEquals(63, mapped.left)
        assertEquals(126, mapped.top)
        assertEquals(1197, mapped.right)
        assertEquals(834, mapped.bottom)
    }

    @Test
    fun cachedMatchingApkIsReusedWithoutNetworkDownloadWhileStaleFilesArePruned() = runBlocking {
        val tempDir = Files.createTempDirectory("vynce_apk_cache_test").toFile()
        try {
            val cachedApk = File(tempDir, "app-release.apk").apply {
                writeBytes(ByteArray(128) { 0x42 })
            }
            val staleApk = File(tempDir, "old-release.apk").apply {
                writeBytes(ByteArray(32) { 0x11 })
            }
            val stalePart = File(tempDir, "broken.apk.part").apply {
                writeBytes(ByteArray(16) { 0x22 })
            }

            var progressCallbackHit = false
            val result = GitHubReleaseChecker.downloadApkWithProgress(
                downloadUrl = "https://github.com/Bagas240/Vynce/releases/download/v1.1.1.6/app-release.apk",
                targetDir = tempDir,
                fileName = "app-release.apk",
                expectedSizeBytes = 128L,
                onProgress = { downloaded, total ->
                    if (downloaded == 128L && total == 128L) progressCallbackHit = true
                }
            )

            assertTrue(result is ApkDownloadResult.Success)
            assertEquals(cachedApk.absolutePath, (result as ApkDownloadResult.Success).apkFile.absolutePath)
            assertTrue(cachedApk.exists())
            assertFalse(staleApk.exists())
            assertFalse(stalePart.exists())
            assertTrue(progressCallbackHit)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun uiStatePrecomputedAggregatesMatchCollectionTotals() {
        val cards = listOf(
            WalletCard(
                id = "c1",
                type = WalletItemType.CARD,
                category = "Bank",
                title = "BCA",
                currency = "USD",
                balance = 120.5,
                number = "1111",
                change = "",
                color = CardColorKey.CARD_MINT,
                icon = "credit_card",
                frozen = false,
                allocationGroup = AllocationGroup.CASH
            ),
            WalletCard(
                id = "c2",
                type = WalletItemType.ASSET,
                category = "Cash",
                title = "Tunai",
                currency = "USD",
                balance = 29.5,
                number = "",
                change = "",
                color = CardColorKey.CARD_FOREST,
                icon = "payments",
                frozen = false,
                allocationGroup = AllocationGroup.CASH
            )
        )
        val notifications = listOf(
            com.example.model.NotificationItem(
                id = "n1",
                title = "A",
                detail = "B",
                time = "now",
                read = false,
                icon = "bell",
                targetPage = com.example.model.PageId.DASHBOARD
            ),
            com.example.model.NotificationItem(
                id = "n2",
                title = "C",
                detail = "D",
                time = "now",
                read = true,
                icon = "bell",
                targetPage = com.example.model.PageId.DASHBOARD
            )
        )
        val state = com.example.ui.VynceUiState(
            cards = cards,
            notifications = notifications
        )
        assertEquals(150.0, state.netWorthUSD, 0.0001)
        assertEquals(1, state.unreadCount)
    }

    @Test
    fun receiptParserClustersSplitColumnsAndClassifiesExpenseVsIncome() {
        val cards = listOf(
            WalletCard(
                id = "bca_1",
                type = WalletItemType.CARD,
                category = "Bank",
                title = "BCA Debit",
                currency = "IDR",
                balance = 100.0,
                number = "4242",
                change = "",
                color = CardColorKey.CARD_MINT,
                icon = "credit_card",
                frozen = false,
                allocationGroup = AllocationGroup.CASH
            ),
            WalletCard(
                id = "cash_1",
                type = WalletItemType.ASSET,
                category = "Cash",
                title = "Dompet Tunai",
                currency = "IDR",
                balance = 50.0,
                number = "Cash",
                change = "",
                color = CardColorKey.CARD_FOREST,
                icon = "payments",
                frozen = false,
                allocationGroup = AllocationGroup.CASH
            )
        )

        // Two-column supermarket receipt where left labels and right prices are separate OCR blocks
        val groceryBoxes = listOf(
            com.example.data.receipt.ReceiptOcrLine("ALFAMART KEMANG", left = 40, top = 20, right = 320, bottom = 52),
            com.example.data.receipt.ReceiptOcrLine("TELP 081234567890", left = 40, top = 60, right = 300, bottom = 84),
            com.example.data.receipt.ReceiptOcrLine("05/12/2026 14:22", left = 40, top = 92, right = 260, bottom = 114),
            com.example.data.receipt.ReceiptOcrLine("Susu UHT 1L", left = 20, top = 140, right = 200, bottom = 166),
            com.example.data.receipt.ReceiptOcrLine("24.500", left = 320, top = 142, right = 420, bottom = 168),
            com.example.data.receipt.ReceiptOcrLine("Roti Tawar", left = 20, top = 178, right = 180, bottom = 204),
            com.example.data.receipt.ReceiptOcrLine("18.000", left = 320, top = 179, right = 420, bottom = 205),
            com.example.data.receipt.ReceiptOcrLine("SUBTOTAL", left = 20, top = 220, right = 160, bottom = 246),
            com.example.data.receipt.ReceiptOcrLine("42.500", left = 320, top = 221, right = 420, bottom = 247),
            com.example.data.receipt.ReceiptOcrLine("GRAND TOTAL", left = 20, top = 258, right = 190, bottom = 286),
            com.example.data.receipt.ReceiptOcrLine("Rp 42.500", left = 300, top = 260, right = 430, bottom = 288),
            com.example.data.receipt.ReceiptOcrLine("TUNAI", left = 20, top = 298, right = 120, bottom = 324),
            com.example.data.receipt.ReceiptOcrLine("Rp 100.000", left = 300, top = 299, right = 430, bottom = 325),
            com.example.data.receipt.ReceiptOcrLine("KEMBALI", left = 20, top = 336, right = 140, bottom = 362),
            com.example.data.receipt.ReceiptOcrLine("Rp 57.500", left = 300, top = 337, right = 430, bottom = 363)
        )

        val groceryParsed = com.example.data.receipt.ReceiptParser.parse(
            lines = groceryBoxes,
            cards = cards,
            customCategories = emptyList(),
            primaryCurrency = CurrencyCode.IDR,
            fallbackCardId = "bca_1"
        )
        assertEquals(TransactionKind.EXPENSE, groceryParsed.kind)
        assertEquals(42_500.0, groceryParsed.amountPrimary, 1.0)
        assertEquals(SpendingCategory.GROCERIES_DINING, groceryParsed.category)
        assertEquals("cash_1", groceryParsed.suggestedCardId)
        assertTrue(groceryParsed.title.startsWith("Alfamart"))
        assertTrue(groceryParsed.title.contains("Susu Uht 1l", ignoreCase = true))

        // Incoming transfer slip (INCOME) + BCA card matching + custom category match
        val customCats = listOf(
            CustomCategory(id = "cc1", kind = TransactionKind.INCOME, name = "Freelance"),
            CustomCategory(id = "cc2", kind = TransactionKind.EXPENSE, name = "Ngopi")
        )
        val transferSlip = """
            BUKTI TRANSFER MASUK BERHASIL
            Bank BCA
            Proyek Freelance UI Mobile
            Nominal Transfer
            Rp 1.500.000
            Terima kasih telah bertransaksi
        """.trimIndent()
        val incomeParsed = com.example.data.receipt.ReceiptParser.parseFromPlainText(
            rawText = transferSlip,
            cards = cards,
            customCategories = customCats,
            primaryCurrency = CurrencyCode.IDR,
            fallbackCardId = "cash_1"
        )
        assertEquals(TransactionKind.INCOME, incomeParsed.kind)
        assertEquals(1_500_000.0, incomeParsed.amountPrimary, 1.0)
        assertEquals(SpendingCategory.SALARY_TRANSFERS, incomeParsed.category)
        assertEquals("Freelance", incomeParsed.customCategoryName)
        assertEquals("bca_1", incomeParsed.suggestedCardId)

        // Cafe receipt with USD pricing converts to primary IDR cleanly
        val usdCafeReceipt = """
            STARBUCKS COFFEE
            Iced Caramel Latte $6.50
            Croissant $4.00
            Total Due: $10.50
            Thank you!
        """.trimIndent()
        val cafeParsed = com.example.data.receipt.ReceiptParser.parseFromPlainText(
            rawText = usdCafeReceipt,
            cards = cards,
            customCategories = customCats,
            primaryCurrency = CurrencyCode.IDR,
            fallbackCardId = "bca_1"
        )
        assertEquals(TransactionKind.EXPENSE, cafeParsed.kind)
        assertEquals(CurrencyCode.USD, cafeParsed.detectedCurrency)
        assertEquals(10.50, cafeParsed.amountUsdBase, 0.001)
        assertEquals(SpendingCategory.COFFEE_LEISURE, cafeParsed.category)
        assertEquals("Starbucks", cafeParsed.merchantName)
    }

    @Test
    fun streakWindowExpiresAfter24HoursAndEnforcesTwoDayTolerance() {
        val utc = java.time.ZoneId.of("UTC")
        val t0 = java.time.ZonedDateTime.of(2026, 12, 1, 10, 0, 0, 0, utc).toInstant().toEpochMilli()

        // Streak = 1: valid inside 24h, expires immediately after >24h (no tolerance below 2 days)
        val within24h = VynceRepository.evaluateStreakOnCheck(
            streakDays = 1,
            lastActiveDate = "2026-12-01",
            lastStreakTxAtMillis = t0,
            nowMs = t0 + 23L * 3_600_000L,
            zoneId = utc
        )
        assertEquals(VynceRepository.StreakEvaluationStatus.ACTIVE, within24h.status)
        assertEquals(1, within24h.streakDays)

        val after24hDay1 = VynceRepository.evaluateStreakOnCheck(
            streakDays = 1,
            lastActiveDate = "2026-12-01",
            lastStreakTxAtMillis = t0,
            nowMs = t0 + 25L * 3_600_000L,
            zoneId = utc
        )
        assertEquals(VynceRepository.StreakEvaluationStatus.EXPIRED, after24hDay1.status)
        assertEquals(0, after24hDay1.streakDays)
        assertTrue(after24hDay1.didReset)

        // Streak = 2: >24h and <=48h freezes at 2 ("stuck di situ") even on a new calendar date
        val t1 = java.time.ZonedDateTime.of(2026, 12, 2, 10, 0, 0, 0, utc).toInstant().toEpochMilli()
        val frozenCheck = VynceRepository.evaluateStreakOnCheck(
            streakDays = 2,
            lastActiveDate = "2026-12-02",
            lastStreakTxAtMillis = t1,
            nowMs = t1 + 26L * 3_600_000L,
            zoneId = utc
        )
        assertEquals(VynceRepository.StreakEvaluationStatus.TOLERANCE_FROZEN, frozenCheck.status)
        assertEquals(2, frozenCheck.streakDays)
        assertFalse(frozenCheck.didReset)

        val rescuedTx = VynceRepository.resolveStreakAfterTransaction(
            streakDays = 2,
            lastActiveDate = "2026-12-02",
            lastStreakTxAtMillis = t1,
            nowMs = t1 + 26L * 3_600_000L,
            zoneId = utc
        )
        assertEquals(2, rescuedTx.streakDays)
        assertFalse(rescuedTx.didAdvance)
        assertTrue(rescuedTx.rescuedTolerance)

        // Within 24h on the next calendar date advances normally
        val normalAdvance = VynceRepository.resolveStreakAfterTransaction(
            streakDays = 2,
            lastActiveDate = "2026-12-02",
            lastStreakTxAtMillis = t1,
            nowMs = t1 + 20L * 3_600_000L,
            zoneId = utc
        )
        assertEquals(3, normalAdvance.streakDays)
        assertTrue(normalAdvance.didAdvance)
        assertFalse(normalAdvance.rescuedTolerance)

        // Beyond 48h expires completely
        val expiredCheck = VynceRepository.evaluateStreakOnCheck(
            streakDays = 5,
            lastActiveDate = "2026-12-02",
            lastStreakTxAtMillis = t1,
            nowMs = t1 + 49L * 3_600_000L,
            zoneId = utc
        )
        assertEquals(VynceRepository.StreakEvaluationStatus.EXPIRED, expiredCheck.status)
        assertEquals(0, expiredCheck.streakDays)
        assertTrue(expiredCheck.didReset)
    }

    @Test
    fun monthlyAutoSaveTriggerRespectsEnabledStateGoalAndCurrentMonth() {
        val basePot = SavingPot(
            id = "p_auto",
            name = "Dana Darurat",
            targetDate = "2027-12",
            saved = 200.0,
            goal = 1000.0,
            icon = "shield",
            accentColor = CardColorKey.CARD_MINT,
            badgeColor = PotBadgeColor.MINT,
            autoSaveEnabled = true,
            autoSaveMonthly = 100.0,
            autoSaveSourceCardId = "c1",
            lastAutoSaveYearMonth = "2026-11"
        )

        assertTrue(VynceRepository.shouldRunMonthlyAutoSave(basePot, "2026-12", dayOfMonth = 6))
        assertFalse(VynceRepository.shouldRunMonthlyAutoSave(basePot.copy(lastAutoSaveYearMonth = "2026-12"), "2026-12", dayOfMonth = 6))
        assertFalse(VynceRepository.shouldRunMonthlyAutoSave(basePot.copy(autoSaveEnabled = false), "2026-12", dayOfMonth = 1))
        assertFalse(VynceRepository.shouldRunMonthlyAutoSave(basePot.copy(saved = 1000.0), "2026-12", dayOfMonth = 1))
        assertTrue(VynceRepository.shouldRunMonthlyAutoSave(basePot.copy(lastAutoSaveYearMonth = ""), "2026-12", dayOfMonth = 1))
        assertFalse(VynceRepository.shouldRunMonthlyAutoSave(basePot.copy(lastAutoSaveYearMonth = ""), "2026-12", dayOfMonth = 15))
    }

    @Test
    fun analyticsCalculatorResolvesCustomCategoryIcons() {
        val now = 1_765_000_000_000L
        val customCats = listOf(
            CustomCategory(id = "cc_tech", kind = TransactionKind.EXPENSE, name = "Gadget & Hobi", icon = "laptop_mac")
        )
        val txs = listOf(
            TransactionItem(
                id = "tx_custom",
                kind = TransactionKind.EXPENSE,
                title = "Keyboard",
                subtitle = "Toko",
                amount = 50.0,
                category = SpendingCategory.GROCERIES_DINING,
                customCategory = "Gadget & Hobi",
                cardId = "c1",
                icon = "laptop_mac",
                timestamp = "Hari ini",
                createdAtMillis = now
            )
        )

        val computed = com.example.ui.screens.AnalyticsCalculator.compute(
            scopedTransactions = txs,
            cards = emptyList(),
            savingsPots = emptyList(),
            debts = emptyList(),
            period = com.example.ui.screens.AnalyticsViewKey.ALL,
            nowMs = now,
            customCategories = customCats
        )

        assertEquals(1, computed.expenseCategories.size)
        assertEquals("Gadget & Hobi", computed.expenseCategories.first().displayName)
        assertEquals("laptop_mac", computed.expenseCategories.first().icon)
    }

    @Test
    fun subscriptionBrandAutoDetectionMatchesOnlySpecifiedNineBrands() {
        assertEquals(SubscriptionBrand.SPOTIFY, SubscriptionBrand.detectFromName("Spotify Premium"))
        assertEquals(SubscriptionBrand.YOUTUBE_MUSIC, SubscriptionBrand.detectFromName("YouTube Music Family"))
        assertEquals(SubscriptionBrand.YOUTUBE_PREMIUM, SubscriptionBrand.detectFromName("YouTube Premium"))
        assertEquals(SubscriptionBrand.APPLE_MUSIC, SubscriptionBrand.detectFromName("Apple Music"))
        assertEquals(SubscriptionBrand.WEBTOON, SubscriptionBrand.detectFromName("LINE Webtoon Coins"))
        assertEquals(SubscriptionBrand.GOOGLE_DRIVE, SubscriptionBrand.detectFromName("Google Drive 200GB"))
        assertEquals(SubscriptionBrand.GOOGLE_DRIVE, SubscriptionBrand.detectFromName("Google One"))
        assertEquals(SubscriptionBrand.WHATSAPP, SubscriptionBrand.detectFromName("WhatsApp Business"))
        assertEquals(SubscriptionBrand.INSTAGRAM, SubscriptionBrand.detectFromName("Instagram Verified"))
        assertEquals(SubscriptionBrand.X, SubscriptionBrand.detectFromName("X Premium"))
        assertEquals(SubscriptionBrand.X, SubscriptionBrand.detectFromName("X"))
        // Ensure "Netflix" or unrelated words containing 'x' do not match X logo
        assertEquals(SubscriptionBrand.CUSTOM, SubscriptionBrand.detectFromName("Netflix Ultra HD"))
    }

    @Test
    fun subscriptionStatusEvaluatesOverdueDueTodayDueSoonActiveAndPaused() {
        val today = java.time.LocalDate.of(2026, 12, 8)
        val base = SubscriptionItem(
            id = "sub_1",
            name = "Spotify",
            brandKey = SubscriptionBrand.SPOTIFY.key,
            planLabel = "Individual",
            amount = 4.0,
            cycle = SubscriptionCycle.MONTHLY,
            subscribedDate = "2026-11-06",
            expiryDate = "2026-12-06",
            active = true
        )

        val overdue = evaluateSubscriptionStatus(base, today)
        assertEquals(SubscriptionStatus.OVERDUE, overdue.status)
        assertEquals("Telat 2 hari", overdue.badgeText)

        val dueToday = evaluateSubscriptionStatus(base.copy(expiryDate = "2026-12-08"), today)
        assertEquals(SubscriptionStatus.DUE_TODAY, dueToday.status)
        assertEquals("Bayar hari ini", dueToday.badgeText)

        val dueSoon = evaluateSubscriptionStatus(base.copy(expiryDate = "2026-12-10"), today)
        assertEquals(SubscriptionStatus.DUE_SOON, dueSoon.status)
        assertEquals("2 hari lagi", dueSoon.badgeText)

        val active = evaluateSubscriptionStatus(base.copy(expiryDate = "2026-12-25"), today)
        assertEquals(SubscriptionStatus.ACTIVE, active.status)

        val paused = evaluateSubscriptionStatus(base.copy(active = false), today)
        assertEquals(SubscriptionStatus.PAUSED, paused.status)

        assertEquals(
            java.time.LocalDate.of(2026, 12, 15),
            computeNextSubscriptionExpiry(today, SubscriptionCycle.WEEKLY)
        )
        assertEquals(
            java.time.LocalDate.of(2027, 1, 8),
            computeNextSubscriptionExpiry(today, SubscriptionCycle.MONTHLY)
        )
        assertEquals(
            java.time.LocalDate.of(2027, 12, 8),
            computeNextSubscriptionExpiry(today, SubscriptionCycle.YEARLY)
        )
    }

    @Test
    fun persistedStateRoundTripsWithSubscriptionsAndProfileDetails() {
        val codec = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val state = VyncePersistedState(
            cards = VynceDefaults.initialCards,
            transactions = emptyList(),
            savingsPots = emptyList(),
            debts = emptyList(),
            profile = VynceDefaults.initialProfile.copy(
                email = "bagas@vynce.id",
                phone = "+628123456789",
                taxResidency = "Indonesia"
            ),
            settings = VynceDefaults.initialSettings,
            notifications = emptyList(),
            subscriptions = listOf(
                SubscriptionItem(
                    id = "sub_sp",
                    name = "Spotify",
                    brandKey = SubscriptionBrand.SPOTIFY.key,
                    planLabel = "Duo",
                    amount = 5.5,
                    cycle = SubscriptionCycle.MONTHLY,
                    subscribedDate = "2026-12-01",
                    expiryDate = "2027-01-01"
                )
            )
        )
        val decoded = codec.decodeFromString<VyncePersistedState>(codec.encodeToString(state))
        assertEquals(1, decoded.subscriptions.size)
        assertEquals(SubscriptionBrand.SPOTIFY, decoded.subscriptions.first().resolvedBrand)
        assertEquals("bagas@vynce.id", decoded.profile.email)
        assertEquals("+628123456789", decoded.profile.phone)
        assertEquals("Indonesia", decoded.profile.taxResidency)
    }

    @Test
    fun streakLevel30ProgressionCoversAllThirtyLevelsAndEgg() {
        val levels = StreakLevelMeta.LEVELS_30
        assertEquals(30, levels.size)
        for (i in levels.indices) {
            assertEquals(i + 1, levels[i].level)
            if (i > 0) {
                assertTrue(levels[i].minDays > levels[i - 1].minDays)
            }
        }
        val egg = StreakLevelMeta.fromDays(0)
        assertEquals(0, egg.level)
        assertEquals(StreakArchetype.EGG, egg.archetype)
        assertEquals(1, StreakLevelMeta.fromDays(1).level)
        assertEquals(15, StreakLevelMeta.fromDays(50).level)
        assertEquals(30, StreakLevelMeta.fromDays(365).level)
        assertEquals(30, StreakLevelMeta.fromDays(999).level)
    }

    @Test
    fun frozenCardValidationBlocksTransactionsAndTransfers() {
        val activeCard = WalletCard(
            id = "c_active",
            type = WalletItemType.CARD,
            category = "Bank",
            title = "BCA Utama",
            currency = "IDR",
            balance = 500.0,
            number = "1234",
            change = "",
            color = CardColorKey.CARD_MINT,
            icon = "credit_card",
            frozen = false,
            allocationGroup = AllocationGroup.CASH
        )
        val frozenCard = activeCard.copy(
            id = "c_frozen",
            title = "Mandiri Beku",
            frozen = true
        )
        val cards = listOf(activeCard, frozenCard)

        assertNull(VynceRepository.validateCardsNotFrozen(cards, "c_active", null))

        val blockedSource = VynceRepository.validateCardsNotFrozen(cards, "c_frozen")
        assertTrue(blockedSource is com.example.data.WalletActionOutcome.BlockedFrozen)
        assertEquals("Mandiri Beku", blockedSource?.cardTitle)

        val blockedDest = VynceRepository.validateCardsNotFrozen(cards, "c_active", "c_frozen")
        assertTrue(blockedDest is com.example.data.WalletActionOutcome.BlockedFrozen)
        assertEquals("Mandiri Beku", blockedDest?.cardTitle)
    }

    @Test
    fun analyticsCalculatorComputesTradingCandlesTopWalletAndSubscriptions() {
        val t0 = 1_765_000_000_000L
        val cardA = WalletCard(
            id = "c_bca",
            type = WalletItemType.CARD,
            category = "Bank BCA",
            title = "BCA Debit",
            currency = "IDR",
            balance = 800.0,
            number = "4242",
            change = "",
            color = CardColorKey.CARD_MINT,
            icon = "credit_card",
            frozen = false,
            allocationGroup = AllocationGroup.CASH
        )
        val cardB = cardA.copy(
            id = "c_gopay",
            category = "E-Wallet",
            title = "GoPay",
            balance = 120.0,
            number = "0812"
        )
        val txs = listOf(
            TransactionItem(
                id = "t1",
                kind = TransactionKind.INCOME,
                title = "Gaji",
                subtitle = "Perusahaan",
                amount = 500.0,
                category = SpendingCategory.SALARY_TRANSFERS,
                cardId = "c_bca",
                icon = "account_balance",
                timestamp = "01/12",
                createdAtMillis = t0 - 2 * 86_400_000L
            ),
            TransactionItem(
                id = "t2",
                kind = TransactionKind.EXPENSE,
                title = "Belanja",
                subtitle = "Supermarket",
                amount = 150.0,
                category = SpendingCategory.GROCERIES_DINING,
                cardId = "c_bca",
                icon = "shopping_bag",
                timestamp = "02/12",
                createdAtMillis = t0 - 86_400_000L
            ),
            TransactionItem(
                id = "t3",
                kind = TransactionKind.EXPENSE,
                title = "Kopi",
                subtitle = "Cafe",
                amount = 20.0,
                category = SpendingCategory.COFFEE_LEISURE,
                cardId = "c_gopay",
                icon = "local_cafe",
                timestamp = "03/12",
                createdAtMillis = t0
            )
        )
        val subs = listOf(
            SubscriptionItem(
                id = "s1",
                name = "Spotify",
                brandKey = SubscriptionBrand.SPOTIFY.key,
                amount = 10.0,
                cycle = SubscriptionCycle.MONTHLY,
                subscribedDate = "2026-11-20",
                expiryDate = "2026-12-08",
                walletCardId = "c_bca",
                active = true
            ),
            SubscriptionItem(
                id = "s2",
                name = "Google Drive",
                brandKey = SubscriptionBrand.GOOGLE_DRIVE.key,
                amount = 24.0,
                cycle = SubscriptionCycle.YEARLY,
                subscribedDate = "2026-01-01",
                expiryDate = "2027-01-01",
                walletCardId = "c_bca",
                active = true
            )
        )

        val computed = com.example.ui.screens.AnalyticsCalculator.compute(
            scopedTransactions = txs,
            cards = listOf(cardA, cardB),
            savingsPots = emptyList(),
            debts = emptyList(),
            period = com.example.ui.screens.AnalyticsViewKey.ALL,
            nowMs = t0,
            subscriptions = subs
        )

        assertTrue(computed.tradingCandles.size >= 2)
        assertEquals("c_bca", computed.mostUsedWallet?.cardId)
        assertEquals(2, computed.mostUsedWallet?.txCount)
        assertEquals("Groceries & Dining", computed.topExpenseCategory?.displayName)
        assertEquals(2, computed.subscriptionStats.activeCount)
        assertEquals(12.0, computed.subscriptionStats.monthlyBurn, 0.01)
        assertEquals(144.0, computed.subscriptionStats.yearlyProjection, 0.05)
    }

    @Test
    fun negativeWalletBalanceParsingAndReconciliationWorkWithoutClamping() {
        assertEquals(-500_000.0, parseMoneyInput("-500.000", CurrencyCode.IDR)!!, 0.001)
        assertEquals(-125.50, parseMoneyInput("-125,50", CurrencyCode.USD)!!, 0.001)
        assertEquals(-750_000.0, parseMoneyInput("-Rp 750.000", CurrencyCode.IDR)!!, 0.001)

        val card = WalletCard(
            id = "bca_od",
            type = WalletItemType.CARD,
            category = "Bank Card",
            title = "BCA",
            currency = "IDR",
            balance = 20.0,
            number = "1234",
            change = "",
            color = CardColorKey.CARD_FOREST,
            icon = "credit_card",
            frozen = false,
            allocationGroup = AllocationGroup.CASH
        )
        val oldExp = TransactionItem(
            id = "tx_1",
            kind = TransactionKind.EXPENSE,
            title = "Tagihan",
            subtitle = "Kartu",
            amount = 10.0,
            category = SpendingCategory.GROCERIES_DINING,
            cardId = "bca_od",
            icon = "receipt",
            timestamp = "09/12"
        )
        val largerExp = oldExp.copy(amount = 65.0)
        val updatedBalances = VynceRepository.reconcileCardBalancesForUpdate(
            cards = listOf(card),
            oldTx = oldExp,
            newTx = largerExp
        )
        // Reverts +10 (to 30), then subtracts 65 => -35.0 (negative balance preserved)
        assertEquals(-35.0, updatedBalances["bca_od"]!!, 0.0001)

        val incomeTx = TransactionItem(
            id = "tx_inc",
            kind = TransactionKind.INCOME,
            title = "Bonus",
            subtitle = "Gaji",
            amount = 50.0,
            category = SpendingCategory.SALARY_TRANSFERS,
            cardId = "bca_od",
            icon = "arrow_downward",
            timestamp = "09/12"
        )
        val deletedBalances = VynceRepository.reconcileCardBalancesForDelete(
            cards = listOf(card.copy(balance = 10.0)),
            tx = incomeTx
        )
        assertEquals(-40.0, deletedBalances["bca_od"]!!, 0.0001)
    }

    @Test
    fun bankCardPresetsCoverAllSixIndonesianBanksAndValidateHttpsUrls() {
        val ids = BankCardPreset.entries.map { it.id }.toSet()
        assertEquals(
            setOf("bca", "blu_bca", "bank_jago", "seabank", "mandiri", "bri"),
            ids
        )
        BankCardPreset.entries.forEach { preset ->
            assertTrue(preset.logoUrls.isNotEmpty())
            assertTrue(preset.logoUrls.all { CardArtworkStore.isSafeHttpsImageUrl(it) })
            assertTrue(preset.defaultCardTitle.isNotBlank())
        }

        assertTrue(CardArtworkStore.isSafeHttpsImageUrl("https://example.com/card.png"))
        assertFalse(CardArtworkStore.isSafeHttpsImageUrl("http://example.com/card.png"))
        assertFalse(CardArtworkStore.isSafeHttpsImageUrl("file:///etc/passwd"))
        assertFalse(CardArtworkStore.isSafeHttpsImageUrl(""))
    }
}
