package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.security.VaultCrypto
import com.example.model.AllocationGroup
import com.example.model.AppSettings
import com.example.model.CardColorKey
import com.example.model.CurrencyCode
import com.example.model.CustomCategory
import com.example.model.DebtKind
import com.example.model.DebtRecord
import com.example.model.DebtStatus
import com.example.model.NotificationItem
import com.example.model.PageId
import com.example.model.PotBadgeColor
import com.example.model.PotTransaction
import com.example.model.SavingPot
import com.example.model.SpendingCategory
import com.example.model.SubscriptionCycle
import com.example.model.SubscriptionItem
import com.example.model.ThemeMode
import com.example.model.TransactionItem
import com.example.model.TransactionKind
import com.example.model.UserProfile
import com.example.model.WalletCard
import com.example.model.WalletItemType

@Entity(
    tableName = "wallet_cards",
    indices = [Index(value = ["sortOrder"], name = "index_wallet_cards_sortOrder")]
)
data class WalletCardEntity(
    @PrimaryKey val id: String,
    val sortOrder: Int,
    val type: String,
    val category: String,
    val title: String,
    val currency: String,
    val balance: Double,
    val number: String,
    val nfcUidHex: String = "",
    val change: String,
    val color: String,
    val icon: String,
    val frozen: Boolean,
    val allocationGroup: String,
    val customImagePath: String = "",
    val customColorHex: String = ""
)

@Entity(tableName = "custom_categories")
data class CustomCategoryEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val name: String,
    val icon: String,
    val createdAt: Long
)

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["createdAt"], name = "index_transactions_createdAt"),
        Index(value = ["cardId", "createdAt"], name = "index_transactions_cardId_createdAt"),
        Index(value = ["toCardId"], name = "index_transactions_toCardId")
    ]
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val createdAt: Long,
    val kind: String,
    val title: String,
    val subtitle: String,
    val amount: Double,
    val category: String,
    val cardId: String,
    val toCardId: String?,
    val icon: String,
    val timestamp: String
)

@Entity(
    tableName = "saving_pots",
    indices = [Index(value = ["createdAt"], name = "index_saving_pots_createdAt")]
)
data class SavingPotEntity(
    @PrimaryKey val id: String,
    val createdAt: Long,
    val sortOrder: Int = 0,
    val name: String,
    val targetDate: String,
    val saved: Double,
    val goal: Double,
    val icon: String,
    val accentColor: String,
    val badgeColor: String,
    val autoSaveEnabled: Boolean,
    val autoSaveMonthly: Double,
    val autoSaveSourceCardId: String = "",
    val lastAutoSaveYearMonth: String = ""
)

@Entity(
    tableName = "pot_transactions",
    indices = [
        Index(value = ["potId", "createdAt"], name = "index_pot_transactions_potId_createdAt"),
        Index(value = ["createdAt"], name = "index_pot_transactions_createdAt")
    ]
)
data class PotTransactionEntity(
    @PrimaryKey val id: String,
    val potId: String,
    val createdAt: Long,
    val amount: Double,
    val title: String,
    val sourceCardId: String = "",
    val sourceLabel: String = "",
    val isAutoSave: Boolean = false,
    val timestamp: String = ""
)

@Entity(
    tableName = "debt_records",
    indices = [Index(value = ["createdAt"], name = "index_debt_records_createdAt")]
)
data class DebtRecordEntity(
    @PrimaryKey val id: String,
    val createdAt: Long,
    val kind: String,
    val name: String,
    val initials: String,
    val note: String,
    val dueDate: String,
    val amount: Double,
    val paidAmount: Double,
    val status: String
)

@Entity(
    tableName = "notifications",
    indices = [Index(value = ["createdAt"], name = "index_notifications_createdAt")]
)
data class NotificationEntity(
    @PrimaryKey val id: String,
    val createdAt: Long,
    val title: String,
    val detail: String,
    val time: String,
    val read: Boolean,
    val icon: String,
    val targetPage: String,
    val actionUrl: String? = null,
    val actionLabel: String? = null
)

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val name: String,
    val username: String,
    val email: String,
    val initials: String,
    val phone: String,
    val taxResidency: String,
    val verified: Boolean,
    val onboarded: Boolean,
    val pinHash: String,
    val pinSalt: String,
    val streakDays: Int,
    val lastActiveDate: String,
    val lastStreakTxAtMillis: Long = 0L
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val theme: String,
    val primaryCurrency: String,
    val transactionAlerts: Boolean,
    val weeklyDigest: Boolean,
    val debtSavingsReminders: Boolean,
    val privacyMode: Boolean,
    val hapticFeedback: Boolean,
    val autoCheckUpdates: Boolean = true,
    val githubRepo: String = AppSettings.DEFAULT_GITHUB_REPO,
    val lastUpdateCheckMs: Long = 0L,
    val autoRecordReceiptScan: Boolean = true
)

@Entity(
    tableName = "subscriptions",
    indices = [
        Index(value = ["sortOrder"], name = "index_subscriptions_sortOrder"),
        Index(value = ["expiryDate"], name = "index_subscriptions_expiryDate")
    ]
)
data class SubscriptionEntity(
    @PrimaryKey val id: String,
    val createdAt: Long,
    val sortOrder: Int = 0,
    val name: String,
    val brandKey: String,
    val planLabel: String,
    val amount: Double,
    val cycle: String,
    val subscribedDate: String,
    val expiryDate: String,
    val walletCardId: String,
    val color: String,
    val autoRenew: Boolean,
    val active: Boolean,
    val notes: String
)

fun SubscriptionEntity.toDomain() = SubscriptionItem(
    id = id,
    name = VaultCrypto.decrypt(name),
    brandKey = brandKey,
    planLabel = VaultCrypto.decrypt(planLabel),
    amount = amount,
    cycle = SubscriptionCycle.fromValue(cycle),
    subscribedDate = subscribedDate,
    expiryDate = expiryDate,
    walletCardId = walletCardId,
    color = CardColorKey.fromKey(color),
    autoRenew = autoRenew,
    active = active,
    notes = VaultCrypto.decrypt(notes)
)

fun SubscriptionItem.toEntity(createdAt: Long, sortOrder: Int = 0) = SubscriptionEntity(
    id = id,
    createdAt = createdAt,
    sortOrder = sortOrder,
    name = VaultCrypto.encrypt(name),
    brandKey = brandKey,
    planLabel = VaultCrypto.encrypt(planLabel),
    amount = amount,
    cycle = cycle.value,
    subscribedDate = subscribedDate,
    expiryDate = expiryDate,
    walletCardId = walletCardId,
    color = color.key,
    autoRenew = autoRenew,
    active = active,
    notes = VaultCrypto.encrypt(notes)
)

fun WalletCardEntity.toDomain(): WalletCard {
    val decCategory = VaultCrypto.decrypt(category).let {
        if (it.equals("E-Money NFC", ignoreCase = true)) "E-Money" else it
    }
    val decTitle = VaultCrypto.decrypt(title).let {
        if (it.equals("E-Money NFC", ignoreCase = true)) "E-Money" else it
    }
    return WalletCard(
        id = id,
        type = WalletItemType.fromValue(type),
        category = decCategory,
        title = decTitle,
        currency = currency,
        balance = balance,
        number = VaultCrypto.decrypt(number),
        nfcUidHex = VaultCrypto.decrypt(nfcUidHex),
        change = change,
        color = CardColorKey.fromKey(color),
        icon = icon,
        frozen = frozen,
        allocationGroup = AllocationGroup.fromValue(allocationGroup),
        customImagePath = VaultCrypto.decrypt(customImagePath),
        customColorHex = customColorHex
    )
}

fun WalletCard.toEntity(sortOrder: Int) = WalletCardEntity(
    id = id,
    sortOrder = sortOrder,
    type = type.value,
    category = VaultCrypto.encrypt(category),
    title = VaultCrypto.encrypt(title),
    currency = currency,
    balance = balance,
    number = VaultCrypto.encrypt(number),
    nfcUidHex = VaultCrypto.encrypt(nfcUidHex),
    change = change,
    color = color.key,
    icon = icon,
    frozen = frozen,
    allocationGroup = allocationGroup.value,
    customImagePath = if (customImagePath.isBlank()) "" else VaultCrypto.encrypt(customImagePath),
    customColorHex = customColorHex
)

fun CustomCategoryEntity.toDomain() = CustomCategory(
    id = id,
    kind = TransactionKind.fromValue(kind),
    name = VaultCrypto.decrypt(name),
    icon = icon
)

fun CustomCategory.toEntity(createdAt: Long) = CustomCategoryEntity(
    id = id,
    kind = kind.value,
    name = VaultCrypto.encrypt(name),
    icon = icon,
    createdAt = createdAt
)

fun TransactionEntity.toDomain(): TransactionItem {
    val decryptedCat = VaultCrypto.decrypt(category)
    val matchedEnum = SpendingCategory.entries.firstOrNull {
        it.displayName.equals(decryptedCat, ignoreCase = true)
    }
    val txKind = TransactionKind.fromValue(kind)
    return TransactionItem(
        id = id,
        kind = txKind,
        title = VaultCrypto.decrypt(title),
        subtitle = VaultCrypto.decrypt(subtitle),
        amount = amount,
        category = matchedEnum ?: if (txKind == TransactionKind.INCOME) {
            SpendingCategory.SALARY_TRANSFERS
        } else {
            SpendingCategory.GROCERIES_DINING
        },
        cardId = cardId,
        toCardId = toCardId,
        icon = icon,
        timestamp = timestamp,
        customCategory = if (matchedEnum == null && decryptedCat.isNotBlank()) decryptedCat else null,
        createdAtMillis = createdAt
    )
}

fun TransactionItem.toEntity(createdAt: Long) = TransactionEntity(
    id = id,
    createdAt = if (createdAtMillis > 0L) createdAtMillis else createdAt,
    kind = kind.value,
    title = VaultCrypto.encrypt(title),
    subtitle = VaultCrypto.encrypt(subtitle),
    amount = amount,
    category = effectiveCategoryName,
    cardId = cardId,
    toCardId = toCardId,
    icon = icon,
    timestamp = timestamp
)

fun SavingPotEntity.toDomain() = SavingPot(
    id = id,
    name = VaultCrypto.decrypt(name),
    targetDate = targetDate,
    saved = saved,
    goal = goal,
    icon = icon,
    accentColor = CardColorKey.fromKey(accentColor),
    badgeColor = PotBadgeColor.fromValue(badgeColor),
    autoSaveEnabled = autoSaveEnabled,
    autoSaveMonthly = autoSaveMonthly,
    autoSaveSourceCardId = autoSaveSourceCardId,
    lastAutoSaveYearMonth = lastAutoSaveYearMonth
)

fun SavingPot.toEntity(createdAt: Long, sortOrder: Int = 0) = SavingPotEntity(
    id = id,
    createdAt = createdAt,
    sortOrder = sortOrder,
    name = VaultCrypto.encrypt(name),
    targetDate = targetDate,
    saved = saved,
    goal = goal,
    icon = icon,
    accentColor = accentColor.key,
    badgeColor = badgeColor.value,
    autoSaveEnabled = autoSaveEnabled,
    autoSaveMonthly = autoSaveMonthly,
    autoSaveSourceCardId = autoSaveSourceCardId,
    lastAutoSaveYearMonth = lastAutoSaveYearMonth
)

fun PotTransactionEntity.toDomain() = PotTransaction(
    id = id,
    potId = potId,
    amount = amount,
    title = VaultCrypto.decrypt(title),
    sourceCardId = sourceCardId,
    sourceLabel = VaultCrypto.decrypt(sourceLabel),
    isAutoSave = isAutoSave,
    createdAtMillis = createdAt,
    timestamp = timestamp
)

fun PotTransaction.toEntity(fallbackCreatedAt: Long = System.currentTimeMillis()) = PotTransactionEntity(
    id = id,
    potId = potId,
    createdAt = if (createdAtMillis > 0L) createdAtMillis else fallbackCreatedAt,
    amount = amount,
    title = VaultCrypto.encrypt(title),
    sourceCardId = sourceCardId,
    sourceLabel = VaultCrypto.encrypt(sourceLabel),
    isAutoSave = isAutoSave,
    timestamp = timestamp
)

fun DebtRecordEntity.toDomain() = DebtRecord(
    id = id,
    kind = DebtKind.fromValue(kind),
    name = VaultCrypto.decrypt(name),
    initials = initials,
    note = VaultCrypto.decrypt(note),
    dueDate = dueDate,
    amount = amount,
    paidAmount = paidAmount,
    status = DebtStatus.fromDisplayName(status)
)

fun DebtRecord.toEntity(createdAt: Long) = DebtRecordEntity(
    id = id,
    createdAt = createdAt,
    kind = kind.value,
    name = VaultCrypto.encrypt(name),
    initials = initials,
    note = VaultCrypto.encrypt(note),
    dueDate = dueDate,
    amount = amount,
    paidAmount = paidAmount,
    status = status.displayName
)

fun NotificationEntity.toDomain() = NotificationItem(
    id = id,
    title = VaultCrypto.decrypt(title),
    detail = VaultCrypto.decrypt(detail),
    time = time,
    read = read,
    icon = icon,
    targetPage = PageId.entries.firstOrNull { it.route == targetPage } ?: PageId.DASHBOARD,
    actionUrl = actionUrl,
    actionLabel = actionLabel
)

fun NotificationItem.toEntity(createdAt: Long) = NotificationEntity(
    id = id,
    createdAt = createdAt,
    title = VaultCrypto.encrypt(title),
    detail = VaultCrypto.encrypt(detail),
    time = time,
    read = read,
    icon = icon,
    targetPage = targetPage.route,
    actionUrl = actionUrl,
    actionLabel = actionLabel
)

fun UserProfileEntity.toDomain() = UserProfile(
    name = VaultCrypto.decrypt(name),
    username = VaultCrypto.decrypt(username),
    email = VaultCrypto.decrypt(email),
    initials = VaultCrypto.decrypt(initials),
    phone = VaultCrypto.decrypt(phone),
    taxResidency = VaultCrypto.decrypt(taxResidency),
    verified = verified,
    onboarded = onboarded,
    streakDays = streakDays,
    lastActiveDate = VaultCrypto.decrypt(lastActiveDate),
    lastStreakTxAtMillis = lastStreakTxAtMillis
)

fun UserProfile.toEntity(
    pinHash: String = "",
    pinSalt: String = ""
) = UserProfileEntity(
    id = 1,
    name = VaultCrypto.encrypt(name),
    username = VaultCrypto.encrypt(username),
    email = VaultCrypto.encrypt(email),
    initials = VaultCrypto.encrypt(initials),
    phone = VaultCrypto.encrypt(phone),
    taxResidency = VaultCrypto.encrypt(taxResidency),
    verified = verified,
    onboarded = onboarded,
    pinHash = pinHash,
    pinSalt = pinSalt,
    streakDays = streakDays,
    lastActiveDate = VaultCrypto.encrypt(lastActiveDate),
    lastStreakTxAtMillis = lastStreakTxAtMillis
)

fun AppSettingsEntity.toDomain() = AppSettings(
    theme = ThemeMode.fromValue(theme),
    primaryCurrency = CurrencyCode.fromCode(primaryCurrency),
    transactionAlerts = transactionAlerts,
    weeklyDigest = weeklyDigest,
    debtSavingsReminders = debtSavingsReminders,
    privacyMode = privacyMode,
    hapticFeedback = hapticFeedback,
    autoCheckUpdates = autoCheckUpdates,
    githubRepo = githubRepo.takeIf {
        it.isNotBlank() && !it.equals("Bagas240/hhhhhhhhhhhhhhh", ignoreCase = true)
    } ?: AppSettings.DEFAULT_GITHUB_REPO,
    lastUpdateCheckMs = lastUpdateCheckMs,
    autoRecordReceiptScan = autoRecordReceiptScan
)

fun AppSettings.toEntity() = AppSettingsEntity(
    id = 1,
    theme = theme.value,
    primaryCurrency = primaryCurrency.name,
    transactionAlerts = transactionAlerts,
    weeklyDigest = weeklyDigest,
    debtSavingsReminders = debtSavingsReminders,
    privacyMode = privacyMode,
    hapticFeedback = hapticFeedback,
    autoCheckUpdates = autoCheckUpdates,
    githubRepo = githubRepo,
    lastUpdateCheckMs = lastUpdateCheckMs,
    autoRecordReceiptScan = autoRecordReceiptScan
)
