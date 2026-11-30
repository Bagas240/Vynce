package com.example.data

import com.example.model.AppSettings
import com.example.model.CurrencyCode
import com.example.model.DebtRecord
import com.example.model.NotificationItem
import com.example.model.SavingPot
import com.example.model.ThemeMode
import com.example.model.TransactionItem
import com.example.model.UserProfile
import com.example.model.WalletCard

object VynceDefaults {
    val initialCards: List<WalletCard> = emptyList()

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
        primaryCurrency = CurrencyCode.USD,
        transactionAlerts = true,
        weeklyDigest = true,
        debtSavingsReminders = true,
        privacyMode = false,
        hapticFeedback = true,
        autoCheckUpdates = true,
        githubRepo = AppSettings.DEFAULT_GITHUB_REPO,
        lastUpdateCheckMs = 0L
    )

    val initialNotifications: List<NotificationItem> = emptyList()
}
