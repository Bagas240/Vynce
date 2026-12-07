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
    val potTransactions: List<PotTransaction> = emptyList()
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
