package com.example.model

import kotlinx.serialization.Serializable

enum class AuthStage {
    SPLASH,
    ONBOARDING,
    PIN_LOCK,
    AUTHENTICATED
}

@Serializable
enum class PageId(val route: String) {
    DASHBOARD("dashboard"),
    WALLET("wallet"),
    ANALYTICS("analytics"),
    DEBTS("debts"),
    SAVINGS("savings"),
    SUBSCRIPTIONS("subscriptions"),
    SETTINGS("settings")
}

@Serializable
enum class CardColorKey(val key: String) {
    CARD_FOREST("card-forest"),
    CARD_MINT("card-mint"),
    CARD_SAND("card-sand"),
    CARD_SLATE("card-slate"),
    CARD_SAGE("card-sage"),
    CARD_PLUM("card-plum");

    companion object {
        fun fromKey(key: String): CardColorKey =
            entries.firstOrNull { it.key == key } ?: CARD_FOREST
    }
}

@Serializable
enum class WalletItemType(val value: String) {
    CARD("card"),
    ASSET("asset");

    companion object {
        fun fromValue(value: String): WalletItemType =
            entries.firstOrNull { it.value == value } ?: CARD
    }
}

@Serializable
enum class AllocationGroup(val value: String) {
    CASH("cash"),
    STOCKS("stocks"),
    CRYPTO("crypto");

    companion object {
        fun fromValue(value: String): AllocationGroup =
            entries.firstOrNull { it.value == value } ?: CASH
    }
}

@Serializable
data class WalletCard(
    val id: String,
    val type: WalletItemType,
    val category: String,
    val title: String,
    val currency: String = "USD",
    val balance: Double,
    val number: String,
    val nfcUidHex: String = "",
    val change: String,
    val color: CardColorKey,
    val icon: String,
    val frozen: Boolean,
    val allocationGroup: AllocationGroup,
    val customImagePath: String = "",
    val customColorHex: String = ""
)

@Serializable
enum class TransactionKind(val value: String) {
    INCOME("income"),
    EXPENSE("expense"),
    TRANSFER("transfer");

    companion object {
        fun fromValue(value: String): TransactionKind =
            entries.firstOrNull { it.value == value } ?: EXPENSE
    }
}

@Serializable
enum class SpendingCategory(val displayName: String) {
    HOUSING_UTILITIES("Housing & Utilities"),
    GROCERIES_DINING("Groceries & Dining"),
    TRAVEL_TRANSIT("Travel & Transit"),
    SUBSCRIPTIONS("Subscriptions"),
    COFFEE_LEISURE("Coffee & Leisure"),
    SALARY_TRANSFERS("Salary & Transfers"),
    DIVIDENDS("Dividends");

    fun defaultIconName(): String = when (this) {
        HOUSING_UTILITIES -> "home_work"
        GROCERIES_DINING -> "shopping_bag"
        TRAVEL_TRANSIT -> "train"
        SUBSCRIPTIONS -> "credit_card"
        COFFEE_LEISURE -> "local_cafe"
        SALARY_TRANSFERS -> "account_balance"
        DIVIDENDS -> "trending_up"
    }

    companion object {
        val expenseCategories = listOf(
            GROCERIES_DINING,
            HOUSING_UTILITIES,
            TRAVEL_TRANSIT,
            SUBSCRIPTIONS,
            COFFEE_LEISURE
        )

        val incomeCategories = listOf(
            SALARY_TRANSFERS,
            DIVIDENDS
        )

        fun fromDisplayName(name: String): SpendingCategory =
            entries.firstOrNull { it.displayName == name } ?: GROCERIES_DINING
    }
}

@Serializable
data class CustomCategory(
    val id: String,
    val kind: TransactionKind,
    val name: String,
    val icon: String = "label"
)

@Serializable
data class TransactionItem(
    val id: String,
    val kind: TransactionKind,
    val title: String,
    val subtitle: String,
    val amount: Double,
    val category: SpendingCategory,
    val cardId: String,
    val toCardId: String? = null,
    val icon: String,
    val timestamp: String,
    val customCategory: String? = null,
    val createdAtMillis: Long = 0L
) {
    val effectiveCategoryName: String
        get() = customCategory?.takeIf { it.isNotBlank() } ?: category.displayName

    fun isEditableAt(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (createdAtMillis <= 0L) return false
        val ageMs = nowMs - createdAtMillis
        return ageMs in 0L until EDIT_WINDOW_MS
    }

    fun remainingEditMillisAt(nowMs: Long = System.currentTimeMillis()): Long {
        if (createdAtMillis <= 0L) return 0L
        return (EDIT_WINDOW_MS - (nowMs - createdAtMillis)).coerceAtLeast(0L)
    }

    companion object {
        const val EDIT_WINDOW_MS: Long = 24L * 60L * 60L * 1000L
    }
}

@Serializable
enum class PotBadgeColor(val value: String) {
    SECONDARY("secondary"),
    MINT("mint"),
    SAND("sand");

    companion object {
        fun fromValue(value: String): PotBadgeColor =
            entries.firstOrNull { it.value == value } ?: SECONDARY
    }
}

@Serializable
data class SavingPot(
    val id: String,
    val name: String,
    val targetDate: String,
    val saved: Double,
    val goal: Double,
    val icon: String,
    val accentColor: CardColorKey,
    val badgeColor: PotBadgeColor,
    val autoSaveEnabled: Boolean,
    val autoSaveMonthly: Double,
    val autoSaveSourceCardId: String = "",
    val lastAutoSaveYearMonth: String = ""
)

@Serializable
data class PotTransaction(
    val id: String,
    val potId: String,
    val amount: Double,
    val title: String,
    val sourceCardId: String = "",
    val sourceLabel: String = "",
    val isAutoSave: Boolean = false,
    val createdAtMillis: Long = 0L,
    val timestamp: String = ""
)

@Serializable
enum class DebtKind(val value: String) {
    RECEIVABLE("receivable"),
    PAYABLE("payable");

    companion object {
        fun fromValue(value: String): DebtKind =
            entries.firstOrNull { it.value == value } ?: RECEIVABLE
    }
}

@Serializable
enum class DebtStatus(val displayName: String) {
    PENDING("Pending"),
    DUE_SOON("Due soon"),
    SCHEDULED("Scheduled"),
    SETTLED("Settled");

    companion object {
        fun fromDisplayName(name: String): DebtStatus =
            entries.firstOrNull { it.displayName == name } ?: PENDING
    }
}

@Serializable
data class DebtRecord(
    val id: String,
    val kind: DebtKind,
    val name: String,
    val initials: String,
    val note: String,
    val dueDate: String,
    val amount: Double,
    val paidAmount: Double = 0.0,
    val status: DebtStatus
) {
    val remainingAmount: Double
        get() = if (status == DebtStatus.SETTLED) 0.0 else (amount - paidAmount).coerceAtLeast(0.0)
}

@Serializable
enum class SubscriptionCycle(val value: String, val label: String, val shortLabel: String) {
    WEEKLY("weekly", "Mingguan", "/mgg"),
    MONTHLY("monthly", "Bulanan", "/bln"),
    YEARLY("yearly", "Tahunan", "/thn");

    companion object {
        fun fromValue(value: String): SubscriptionCycle =
            entries.firstOrNull { it.value == value } ?: MONTHLY
    }
}

enum class SubscriptionStatus {
    ACTIVE,
    DUE_SOON,
    DUE_TODAY,
    OVERDUE,
    PAUSED
}

enum class SubscriptionBrand(
    val key: String,
    val displayName: String,
    val primaryHex: Long,
    val secondaryHex: Long,
    val tertiaryHex: Long? = null,
    val isDarkText: Boolean = false
) {
    SPOTIFY("spotify", "Spotify", 0xFF1DB954, 0xFF127A37),
    YOUTUBE_MUSIC("youtube_music", "YouTube Music", 0xFFE50924, 0xFF990014),
    YOUTUBE_PREMIUM("youtube_premium", "YouTube Premium", 0xFFFF0000, 0xFFB80000),
    APPLE_MUSIC("apple_music", "Apple Music", 0xFFFA243C, 0xFFC8142E),
    WEBTOON("webtoon", "Webtoon", 0xFF00D564, 0xFF00A049, isDarkText = true),
    GOOGLE_DRIVE("google_drive", "Google Drive", 0xFF1A73E8, 0xFF1356B0),
    WHATSAPP("whatsapp", "WhatsApp", 0xFF25D366, 0xFF128C7E),
    INSTAGRAM("instagram", "Instagram", 0xFF833AB4, 0xFFE1306C, tertiaryHex = 0xFFF77737),
    X("x", "X", 0xFF181C21, 0xFF07090B),
    CUSTOM("custom", "Lainnya", 0xFF2A3B4C, 0xFF1A2530);

    companion object {
        val selectableBrands: List<SubscriptionBrand> = listOf(
            SPOTIFY,
            YOUTUBE_MUSIC,
            YOUTUBE_PREMIUM,
            APPLE_MUSIC,
            WEBTOON,
            GOOGLE_DRIVE,
            WHATSAPP,
            INSTAGRAM,
            X
        )

        fun fromKey(key: String): SubscriptionBrand =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: CUSTOM

        private val X_WORD_REGEX = Regex("(^|\\s)x(\\s|$)")
        private val IG_WORD_REGEX = Regex("(^|\\s)ig(\\s|$)")
        private val WA_WORD_REGEX = Regex("(^|\\s)wa(\\s|$)")

        fun detectFromName(rawName: String): SubscriptionBrand {
            val normalized = rawName.trim().lowercase().replace(Regex("\\s+"), " ")
            if (normalized.isEmpty()) return CUSTOM
            return when {
                normalized.contains("youtube music") || normalized.contains("yt music") -> YOUTUBE_MUSIC
                normalized.contains("youtube") || normalized.contains("yt premium") -> YOUTUBE_PREMIUM
                normalized.contains("apple music") -> APPLE_MUSIC
                normalized.contains("spotify") -> SPOTIFY
                normalized.contains("webtoon") -> WEBTOON
                normalized.contains("google drive") ||
                    normalized.contains("google one") ||
                    normalized.contains("gdrive") ||
                    normalized.contains("google") -> GOOGLE_DRIVE
                normalized.contains("whatsapp") || WA_WORD_REGEX.containsMatchIn(normalized) -> WHATSAPP
                normalized.contains("instagram") || IG_WORD_REGEX.containsMatchIn(normalized) -> INSTAGRAM
                normalized.contains("twitter") ||
                    normalized.contains("x premium") ||
                    X_WORD_REGEX.containsMatchIn(normalized) -> X
                else -> CUSTOM
            }
        }
    }
}

data class SubscriptionStatusInfo(
    val status: SubscriptionStatus,
    val daysUntilExpiry: Long?,
    val badgeText: String,
    val detailText: String
)

@Serializable
data class SubscriptionItem(
    val id: String,
    val name: String,
    val brandKey: String = SubscriptionBrand.CUSTOM.key,
    val planLabel: String = "",
    val amount: Double,
    val cycle: SubscriptionCycle = SubscriptionCycle.MONTHLY,
    val subscribedDate: String,
    val expiryDate: String,
    val walletCardId: String = "",
    val color: CardColorKey = CardColorKey.CARD_SLATE,
    val autoRenew: Boolean = true,
    val active: Boolean = true,
    val notes: String = ""
) {
    val resolvedBrand: SubscriptionBrand
        get() {
            val fromKey = SubscriptionBrand.fromKey(brandKey)
            return if (fromKey != SubscriptionBrand.CUSTOM) fromKey
            else SubscriptionBrand.detectFromName(name)
        }
}

fun evaluateSubscriptionStatus(
    subscription: SubscriptionItem,
    today: java.time.LocalDate = java.time.LocalDate.now()
): SubscriptionStatusInfo {
    if (!subscription.active) {
        return SubscriptionStatusInfo(
            status = SubscriptionStatus.PAUSED,
            daysUntilExpiry = null,
            badgeText = "Dijeda",
            detailText = "Langganan nonaktif"
        )
    }
    val parsedExpiry = runCatching { java.time.LocalDate.parse(subscription.expiryDate.trim()) }.getOrNull()
        ?: return SubscriptionStatusInfo(
            status = SubscriptionStatus.ACTIVE,
            daysUntilExpiry = null,
            badgeText = "Aktif",
            detailText = "Expired: ${subscription.expiryDate.ifBlank { "-" }}"
        )
    val diffDays = java.time.temporal.ChronoUnit.DAYS.between(today, parsedExpiry)
    return when {
        diffDays < 0L -> {
            val lateDays = -diffDays
            SubscriptionStatusInfo(
                status = SubscriptionStatus.OVERDUE,
                daysUntilExpiry = diffDays,
                badgeText = "Telat $lateDays hari",
                detailText = "Jatuh tempo terlewat $lateDays hari (${subscription.expiryDate})"
            )
        }
        diffDays == 0L -> SubscriptionStatusInfo(
            status = SubscriptionStatus.DUE_TODAY,
            daysUntilExpiry = 0L,
            badgeText = "Bayar hari ini",
            detailText = "Jatuh tempo hari ini (${subscription.expiryDate})"
        )
        diffDays <= 3L -> SubscriptionStatusInfo(
            status = SubscriptionStatus.DUE_SOON,
            daysUntilExpiry = diffDays,
            badgeText = "$diffDays hari lagi",
            detailText = "Harus dibayar $diffDays hari lagi (${subscription.expiryDate})"
        )
        else -> SubscriptionStatusInfo(
            status = SubscriptionStatus.ACTIVE,
            daysUntilExpiry = diffDays,
            badgeText = "Aktif · $diffDays h",
            detailText = "Expired ${subscription.expiryDate}"
        )
    }
}

fun computeNextSubscriptionExpiry(
    currentExpiryOrToday: java.time.LocalDate,
    cycle: SubscriptionCycle
): java.time.LocalDate = when (cycle) {
    SubscriptionCycle.WEEKLY -> currentExpiryOrToday.plusWeeks(1)
    SubscriptionCycle.MONTHLY -> currentExpiryOrToday.plusMonths(1)
    SubscriptionCycle.YEARLY -> currentExpiryOrToday.plusYears(1)
}

@Serializable
enum class CurrencyCode(val symbol: String, val rateFromUSD: Double, val label: String) {
    USD("$", 1.0, "USD ($)"),
    EUR("€", 0.92, "EUR (€)"),
    GBP("£", 0.79, "GBP (£)"),
    IDR("Rp", 15800.0, "IDR (Rp)");

    fun toUsdBase(inputAmount: Double): Double =
        if (inputAmount.isFinite()) inputAmount / rateFromUSD else 0.0

    fun fromUsdBase(amountUSD: Double): Double =
        if (amountUSD.isFinite()) amountUSD * rateFromUSD else 0.0

    companion object {
        fun fromCode(code: String): CurrencyCode =
            entries.firstOrNull { it.name == code } ?: IDR
    }
}

@Serializable
enum class ThemeMode(val value: String) {
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromValue(value: String): ThemeMode =
            entries.firstOrNull { it.value == value } ?: LIGHT
    }
}

enum class StreakTier(val label: String, val minDays: Int, val levelNum: Int) {
    EMBER("Percik", 1, 1),
    FLARE("Surya", 2, 2),
    BLAZE("Api Muda", 3, 3),
    TORCH("Obor Biru", 5, 4),
    PLASMA("Ksatria", 7, 5),
    INFERNO("Penjaga", 10, 6),
    OBSIDIAN("Bayangan", 14, 7),
    AURORA("Aurora", 21, 8),
    NOVA("Nova", 30, 9),
    SOLARIS("Solaris", 45, 10);

    companion object {
        fun fromDays(days: Int): StreakTier = when {
            days >= 45 -> SOLARIS
            days >= 30 -> NOVA
            days >= 21 -> AURORA
            days >= 14 -> OBSIDIAN
            days >= 10 -> INFERNO
            days >= 7 -> PLASMA
            days >= 5 -> TORCH
            days >= 3 -> BLAZE
            days >= 2 -> FLARE
            else -> EMBER
        }
    }
}

enum class StreakArchetype {
    EGG,
    EMBER,
    FLARE,
    BLAZE,
    TORCH,
    KNIGHT,
    INFERNO,
    KING,
    AURORA,
    NOVA,
    SOLARIS,
    CELESTIAL,
    ASTRAL,
    ETERNA
}

data class StreakLevelMeta(
    val level: Int,
    val id: String,
    val title: String,
    val minDays: Int,
    val tier: StreakTier,
    val archetype: StreakArchetype,
    val darkHex: Long,
    val mainHex: Long,
    val coreHex: Long,
    val sparkHex: Long,
    val crownHex: Long
) {
    companion object {
        val EGG = StreakLevelMeta(
            level = 0,
            id = "egg",
            title = "Telur Streak",
            minDays = 0,
            tier = StreakTier.EMBER,
            archetype = StreakArchetype.EGG,
            darkHex = 0xFF9C9178,
            mainHex = 0xFFEFE6D0,
            coreHex = 0xFFFFFBF2,
            sparkHex = 0xFF9FE870,
            crownHex = 0xFFEAB308
        )

        val LEVELS_30: List<StreakLevelMeta> = listOf(
            StreakLevelMeta(1, "lv1", "Percik Awal", 1, StreakTier.EMBER, StreakArchetype.EMBER, 0xFF1D4ED8, 0xFF5FA8FF, 0xFFE0F2FE, 0xFF9FE870, 0xFFFACC15),
            StreakLevelMeta(2, "lv2", "Si Kilat", 2, StreakTier.FLARE, StreakArchetype.FLARE, 0xFF0284C7, 0xFF38BDF8, 0xFFECFEFF, 0xFFF59E0B, 0xFFFDE047),
            StreakLevelMeta(3, "lv3", "Bara Muda", 3, StreakTier.BLAZE, StreakArchetype.BLAZE, 0xFFDC2626, 0xFFFB923C, 0xFFFEF3C7, 0xFF60A5FA, 0xFFFACC15),
            StreakLevelMeta(4, "lv4", "Suluh Pagi", 5, StreakTier.TORCH, StreakArchetype.TORCH, 0xFFB45309, 0xFFF59E0B, 0xFFFEF9C3, 0xFF38BDF8, 0xFFEF4444),
            StreakLevelMeta(5, "lv5", "Api Seminggu", 7, StreakTier.PLASMA, StreakArchetype.TORCH, 0xFF0F766E, 0xFF2DD4BF, 0xFFCCFBF1, 0xFFFACC15, 0xFF9FE870),
            StreakLevelMeta(6, "lv6", "Ksatria Bara", 10, StreakTier.INFERNO, StreakArchetype.KNIGHT, 0xFF1E40AF, 0xFF3B82F6, 0xFFDBEAFE, 0xFF7DD3FC, 0xFFFACC15),
            StreakLevelMeta(7, "lv7", "Pedang Plasma", 13, StreakTier.INFERNO, StreakArchetype.KNIGHT, 0xFF4338CA, 0xFF6366F1, 0xFFE0E7FF, 0xFF38BDF8, 0xFFFDE047),
            StreakLevelMeta(8, "lv8", "Sayap Inferno", 16, StreakTier.OBSIDIAN, StreakArchetype.INFERNO, 0xFF9D174D, 0xFFEC4899, 0xFFFCE7F3, 0xFFFB923C, 0xFFFACC15),
            StreakLevelMeta(9, "lv9", "Feniks Fajar", 20, StreakTier.OBSIDIAN, StreakArchetype.INFERNO, 0xFFBE123C, 0xFFF43F5E, 0xFFFFE4E6, 0xFFFDE047, 0xFF9FE870),
            StreakLevelMeta(10, "lv10", "Pangeran Zamrud", 24, StreakTier.AURORA, StreakArchetype.KING, 0xFF166534, 0xFF22C55E, 0xFFDCFCE7, 0xFF9FE870, 0xFFFACC15),
            StreakLevelMeta(11, "lv11", "Raja Obsidian", 28, StreakTier.AURORA, StreakArchetype.KING, 0xFF1E293B, 0xFF475569, 0xFFE2E8F0, 0xFF9FE870, 0xFFFACC15),
            StreakLevelMeta(12, "lv12", "Penakluk Bulan", 33, StreakTier.NOVA, StreakArchetype.KING, 0xFF312E81, 0xFF4F46E5, 0xFFE0E7FF, 0xFFA5B4FC, 0xFFFDE047),
            StreakLevelMeta(13, "lv13", "Roh Aurora", 38, StreakTier.NOVA, StreakArchetype.AURORA, 0xFF0F766E, 0xFF14B8A6, 0xFFCCFBF1, 0xFF9FE870, 0xFF5EEAD4),
            StreakLevelMeta(14, "lv14", "Kristal Rimba", 44, StreakTier.NOVA, StreakArchetype.AURORA, 0xFF15803D, 0xFF4ADE80, 0xFFF0FDF4, 0xFFFDE047, 0xFF9FE870),
            StreakLevelMeta(15, "lv15", "Naga Bintang", 50, StreakTier.SOLARIS, StreakArchetype.AURORA, 0xFF0369A1, 0xFF0EA5E9, 0xFFE0F2FE, 0xFFFDE047, 0xFF38BDF8),
            StreakLevelMeta(16, "lv16", "Komandan Nova", 58, StreakTier.SOLARIS, StreakArchetype.NOVA, 0xFF4338CA, 0xFF818CF8, 0xFFF8FAFC, 0xFF38BDF8, 0xFFFDE047),
            StreakLevelMeta(17, "lv17", "Pengawal Kosmos", 66, StreakTier.SOLARIS, StreakArchetype.NOVA, 0xFF6D28D9, 0xFFA855F7, 0xFFFAF5FF, 0xFF9FE870, 0xFFFACC15),
            StreakLevelMeta(18, "lv18", "Kaisar Solaris", 75, StreakTier.SOLARIS, StreakArchetype.SOLARIS, 0xFFD97706, 0xFFF59E0B, 0xFFFEF9C3, 0xFF9FE870, 0xFFFEF08A),
            StreakLevelMeta(19, "lv19", "Sinar Agung", 85, StreakTier.SOLARIS, StreakArchetype.SOLARIS, 0xFF1597FF, 0xFF60C3FF, 0xFFFFFFFF, 0xFFFACC15, 0xFFFDE047),
            StreakLevelMeta(20, "lv20", "Penjaga Galaksi", 95, StreakTier.SOLARIS, StreakArchetype.CELESTIAL, 0xFF0E7490, 0xFF06B6D4, 0xFFCFFAFE, 0xFF9FE870, 0xFFFDE047),
            StreakLevelMeta(21, "lv21", "Meteor Emas", 108, StreakTier.SOLARIS, StreakArchetype.CELESTIAL, 0xFFA16207, 0xFFEAB308, 0xFFFEF9C3, 0xFFFB923C, 0xFFFFFFFF),
            StreakLevelMeta(22, "lv22", "Pulsar Abadi", 122, StreakTier.SOLARIS, StreakArchetype.CELESTIAL, 0xFF9D174D, 0xFFF472B6, 0xFFFDF2F8, 0xFF38BDF8, 0xFFFDE047),
            StreakLevelMeta(23, "lv23", "Penguasa Nebula", 138, StreakTier.SOLARIS, StreakArchetype.ASTRAL, 0xFF581C87, 0xFF9333EA, 0xFFF3E8FF, 0xFF9FE870, 0xFFFDE047),
            StreakLevelMeta(24, "lv24", "Pelindung Astral", 155, StreakTier.SOLARIS, StreakArchetype.ASTRAL, 0xFF1E3A8A, 0xFF2563EB, 0xFFEFF6FF, 0xFF2DD4BF, 0xFFFACC15),
            StreakLevelMeta(25, "lv25", "Avatar Cahaya", 175, StreakTier.SOLARIS, StreakArchetype.ASTRAL, 0xFF047857, 0xFF10B981, 0xFFECFDF5, 0xFFFDE047, 0xFF9FE870),
            StreakLevelMeta(26, "lv26", "Sang Sovereign", 200, StreakTier.SOLARIS, StreakArchetype.ETERNA, 0xFF7C2D12, 0xFFEA580C, 0xFFFFF7ED, 0xFFFACC15, 0xFFFFFFFF),
            StreakLevelMeta(27, "lv27", "Penjaga Takdir", 230, StreakTier.SOLARIS, StreakArchetype.ETERNA, 0xFF163300, 0xFF9FE870, 0xFFF4FCEB, 0xFFFDE047, 0xFFFFFFFF),
            StreakLevelMeta(28, "lv28", "Titah Semesta", 265, StreakTier.SOLARIS, StreakArchetype.ETERNA, 0xFF0F172A, 0xFF38BDF8, 0xFFF0F9FF, 0xFFFACC15, 0xFF9FE870),
            StreakLevelMeta(29, "lv29", "Legenda Abadi", 310, StreakTier.SOLARIS, StreakArchetype.ETERNA, 0xFF831843, 0xFFEC4899, 0xFFFFFFFF, 0xFFFDE047, 0xFF9FE870),
            StreakLevelMeta(30, "lv30", "Dewa Finansial", 365, StreakTier.SOLARIS, StreakArchetype.ETERNA, 0xFF0E396B, 0xFF5FA8FF, 0xFFFFFFFF, 0xFFFACC15, 0xFFFDE047)
        )

        fun fromDays(days: Int): StreakLevelMeta {
            if (days <= 0) return EGG
            return LEVELS_30.lastOrNull { days >= it.minDays } ?: LEVELS_30.first()
        }

        fun fromLevel(level: Int): StreakLevelMeta {
            if (level <= 0) return EGG
            return LEVELS_30.firstOrNull { it.level == level } ?: LEVELS_30.last()
        }
    }
}

@Serializable
data class UserProfile(
    val name: String,
    val username: String = "",
    val email: String = "",
    val initials: String,
    val phone: String = "",
    val taxResidency: String = "",
    val verified: Boolean = true,
    val onboarded: Boolean = false,
    val streakDays: Int = 0,
    val lastActiveDate: String = "",
    val lastStreakTxAtMillis: Long = 0L
)

@Serializable
data class AppSettings(
    val theme: ThemeMode,
    val primaryCurrency: CurrencyCode,
    val transactionAlerts: Boolean,
    val weeklyDigest: Boolean,
    val debtSavingsReminders: Boolean,
    val privacyMode: Boolean,
    val hapticFeedback: Boolean,
    val autoCheckUpdates: Boolean = true,
    val githubRepo: String = DEFAULT_GITHUB_REPO,
    val lastUpdateCheckMs: Long = 0L,
    val autoRecordReceiptScan: Boolean = true
) {
    companion object {
        const val DEFAULT_GITHUB_REPO = "Bagas240/Vynce"
    }
}

@Serializable
data class NotificationItem(
    val id: String,
    val title: String,
    val detail: String,
    val time: String,
    val read: Boolean,
    val icon: String,
    val targetPage: PageId,
    val actionUrl: String? = null,
    val actionLabel: String? = null
)

@Serializable
data class VyncePersistedState(
    val cards: List<WalletCard>,
    val transactions: List<TransactionItem>,
    val savingsPots: List<SavingPot>,
    val debts: List<DebtRecord>,
    val profile: UserProfile,
    val settings: AppSettings,
    val notifications: List<NotificationItem>,
    val customCategories: List<CustomCategory> = emptyList(),
    val potTransactions: List<PotTransaction> = emptyList(),
    val subscriptions: List<SubscriptionItem> = emptyList()
)

private val IDR_THOUSANDS_DOT_REGEX = Regex("^-?\\d{1,3}(\\.\\d{3})+$")
private val MULTI_DOT_REGEX = Regex("^-?\\d+(\\.\\d{3}){2,}$")

fun parseMoneyInput(raw: String, currency: CurrencyCode = CurrencyCode.USD): Double? {
    val trimmed = raw.trim()
        .replace("Rp", "", ignoreCase = true)
        .replace("$", "")
        .replace(" ", "")
    if (trimmed.isEmpty()) return null
    val lastComma = trimmed.lastIndexOf(',')
    val lastDot = trimmed.lastIndexOf('.')
    val normalized = when {
        lastComma >= 0 && lastDot >= 0 -> {
            if (lastComma > lastDot) {
                trimmed.replace(".", "").replace(',', '.')
            } else {
                trimmed.replace(",", "")
            }
        }
        lastComma >= 0 -> trimmed.replace(',', '.')
        MULTI_DOT_REGEX.matches(trimmed) -> trimmed.replace(".", "")
        currency == CurrencyCode.IDR && IDR_THOUSANDS_DOT_REGEX.matches(trimmed) ->
            trimmed.replace(".", "")
        else -> trimmed
    }
    return normalized.toDoubleOrNull()?.takeIf { it.isFinite() }
}
