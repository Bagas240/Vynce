package com.example.data

import com.example.model.AllocationGroup
import com.example.model.AppSettings
import com.example.model.CardColorKey
import com.example.model.CurrencyCode
import com.example.model.DebtRecord
import com.example.model.NotificationItem
import com.example.model.SavingPot
import com.example.model.ThemeMode
import com.example.model.TransactionItem
import com.example.model.UserProfile
import com.example.model.WalletCard
import com.example.model.WalletItemType

object VynceDefaults {
    const val DEFAULT_EMONEY_CARD_ID = "c_emoney_default"

    val defaultEmoneyCard = WalletCard(
        id = DEFAULT_EMONEY_CARD_ID,
        type = WalletItemType.CARD,
        category = "E-Money",
        title = "E-Money",
        currency = "IDR",
        balance = 0.0,
        number = "",
        change = "Tap card",
        color = CardColorKey.CARD_MINT,
        icon = "contactless",
        frozen = false,
        allocationGroup = AllocationGroup.CASH
    )

    val initialCards: List<WalletCard> = listOf(defaultEmoneyCard)

    val initialTransactions: List<TransactionItem> = emptyList()

    val initialPots: List<SavingPot> = emptyList()

    val initialDebts: List<DebtRecord> = emptyList()

    val initialProfile = UserProfile(
        name = "",
        username = "",
        email = "",
        initials = "VN",
        phone = "",
        taxResidency = "",
        verified = true,
        onboarded = false,
        streakDays = 0,
        lastActiveDate = ""
    )

    val initialSettings = AppSettings(
        theme = ThemeMode.LIGHT,
        primaryCurrency = CurrencyCode.IDR,
        transactionAlerts = true,
        weeklyDigest = true,
        debtSavingsReminders = true,
        privacyMode = false,
        hapticFeedback = true,
        autoCheckUpdates = true,
        githubRepo = AppSettings.DEFAULT_GITHUB_REPO,
        lastUpdateCheckMs = 0L,
        autoRecordReceiptScan = true
    )

    val initialNotifications: List<NotificationItem> = emptyList()
}
