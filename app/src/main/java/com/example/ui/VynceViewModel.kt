package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.CardArtworkStore
import com.example.data.EmoneySyncOutcome
import com.example.data.VynceDefaults
import com.example.data.VynceRepository
import com.example.data.WalletActionOutcome
import com.example.data.security.AppIntegrityGuard
import com.example.data.security.VaultCrypto
import com.example.data.update.ApkDownloadResult
import com.example.data.update.GitHubReleaseChecker
import com.example.data.update.GitHubReleaseInfo
import com.example.data.update.UpdateCheckResult
import com.example.model.AllocationGroup
import com.example.model.AppSettings
import com.example.model.AuthStage
import com.example.model.CardColorKey
import com.example.model.CurrencyCode
import com.example.model.CustomCategory
import com.example.model.DebtKind
import com.example.model.DebtRecord
import com.example.model.NotificationItem
import com.example.model.PageId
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
import com.example.nfc.EmoneyScanResult
import com.example.ui.components.UpdateDownloadState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil

data class VynceUiState(
    val authStage: AuthStage = AuthStage.SPLASH,
    val cards: List<WalletCard> = VynceDefaults.initialCards,
    val transactions: List<TransactionItem> = VynceDefaults.initialTransactions,
    val savingsPots: List<SavingPot> = VynceDefaults.initialPots,
    val debts: List<DebtRecord> = VynceDefaults.initialDebts,
    val profile: UserProfile = VynceDefaults.initialProfile,
    val settings: AppSettings = VynceDefaults.initialSettings,
    val notifications: List<NotificationItem> = VynceDefaults.initialNotifications,
    val customCategories: List<CustomCategory> = emptyList(),
    val potTransactions: List<PotTransaction> = emptyList(),
    val subscriptions: List<SubscriptionItem> = emptyList(),
    val activePage: PageId = PageId.DASHBOARD,
    val quickAddOpen: Boolean = false,
    val quickAddInitialKind: TransactionKind = TransactionKind.INCOME,
    val quickAddInitialCardId: String = "",
    val transferOpen: Boolean = false,
    val notificationsOpen: Boolean = false,
    val streakOpen: Boolean = false,
    val isCheckingUpdates: Boolean = false,
    val nfcScannerOpen: Boolean = false,
    val nfcScanErrorResult: EmoneyScanResult? = null,
    val lastSyncedEmoneyOutcome: EmoneySyncOutcome? = null,
    val pinLockoutRemainingSec: Int = 0,
    val streakCelebrationDays: Int? = null,
    val activeUpdateRelease: GitHubReleaseInfo? = null,
    val latestAvailableRelease: GitHubReleaseInfo? = null,
    val lastUpdateCheckStatus: String? = null,
    val updateDownloadState: UpdateDownloadState = UpdateDownloadState.Idle,
    val unreadCount: Int = notifications.count { !it.read },
    val netWorthUSD: Double = cards.sumOf { it.balance }
) {

    fun formatMoney(
        amountUSD: Double,
        signed: Boolean = false,
        currencyOverride: String? = null
    ): String {
        if (settings.privacyMode) {
            return if (signed) "••••••" else "•••••"
        }

        val absVal = abs(amountUSD)
        val signPrefix = when {
            signed && amountUSD >= 0.0 -> "+"
            signed && amountUSD < 0.0 -> "-"
            !signed && amountUSD < 0.0 -> "-"
            else -> ""
        }

        if (currencyOverride == "EUR") {
            val formatted = twoDecimalFormatter.get()?.format(absVal) ?: String.format(Locale.US, "%.2f", absVal)
            return "$signPrefix€$formatted"
        }

        val currency = settings.primaryCurrency
        val converted = absVal * currency.rateFromUSD
        val formatted = if (currency == CurrencyCode.IDR) {
            zeroDecimalFormatter.get()?.format(converted) ?: String.format(Locale.US, "%.0f", converted)
        } else {
            twoDecimalFormatter.get()?.format(converted) ?: String.format(Locale.US, "%.2f", converted)
        }
        return "$signPrefix${currency.symbol}$formatted"
    }

    private companion object {
        val twoDecimalFormatter: ThreadLocal<NumberFormat> = ThreadLocal.withInitial {
            NumberFormat.getNumberInstance(Locale.US).apply {
                minimumFractionDigits = 2
                maximumFractionDigits = 2
            }
        }
        val zeroDecimalFormatter: ThreadLocal<NumberFormat> = ThreadLocal.withInitial {
            NumberFormat.getNumberInstance(Locale.US).apply {
                minimumFractionDigits = 0
                maximumFractionDigits = 0
            }
        }
    }
}

class VynceViewModel(
    private val repository: VynceRepository,
    val appVersionName: String
) : ViewModel() {

    private data class NavModalState(
        val authStage: AuthStage = AuthStage.SPLASH,
        val activePage: PageId = PageId.DASHBOARD,
        val quickAddOpen: Boolean = false,
        val quickAddInitialKind: TransactionKind = TransactionKind.INCOME,
        val quickAddInitialCardId: String = "",
        val transferOpen: Boolean = false,
        val notificationsOpen: Boolean = false,
        val streakOpen: Boolean = false,
        val isCheckingUpdates: Boolean = false,
        val nfcScannerOpen: Boolean = false,
        val nfcScanErrorResult: EmoneyScanResult? = null,
        val lastSyncedEmoneyOutcome: EmoneySyncOutcome? = null,
        val pinLockoutRemainingSec: Int = 0,
        val streakCelebrationDays: Int? = null,
        val activeUpdateRelease: GitHubReleaseInfo? = null,
        val latestAvailableRelease: GitHubReleaseInfo? = null,
        val lastUpdateCheckStatus: String? = null,
        val updateDownloadState: UpdateDownloadState = UpdateDownloadState.Idle
    )

    private val navModalState = MutableStateFlow(NavModalState())
    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()
    private var toastJob: Job? = null
    private var lockoutJob: Job? = null
    private var downloadJob: Job? = null
    private var autoUpdateJob: Job? = null
    private var hasCheckedUpdatesThisSession: Boolean = false
    private var dismissedUpdateTag: String? = null

    private data class PersistedWithAggregates(
        val persisted: com.example.model.VyncePersistedState,
        val unreadCount: Int,
        val netWorthUSD: Double
    )

    val uiState: StateFlow<VynceUiState> = combine(
        repository.stateFlow.map { persisted ->
            var unread = 0
            for (n in persisted.notifications) {
                if (!n.read) unread++
            }
            var netWorth = 0.0
            for (c in persisted.cards) {
                netWorth += c.balance
            }
            PersistedWithAggregates(
                persisted = persisted,
                unreadCount = unread,
                netWorthUSD = netWorth
            )
        },
        navModalState
    ) { agg, nav ->
        val persisted = agg.persisted
        VynceUiState(
            authStage = nav.authStage,
            cards = persisted.cards,
            transactions = persisted.transactions,
            savingsPots = persisted.savingsPots,
            debts = persisted.debts,
            profile = persisted.profile,
            settings = persisted.settings,
            notifications = persisted.notifications,
            customCategories = persisted.customCategories,
            potTransactions = persisted.potTransactions,
            subscriptions = persisted.subscriptions,
            activePage = nav.activePage,
            quickAddOpen = nav.quickAddOpen,
            quickAddInitialKind = nav.quickAddInitialKind,
            quickAddInitialCardId = nav.quickAddInitialCardId,
            transferOpen = nav.transferOpen,
            notificationsOpen = nav.notificationsOpen,
            streakOpen = nav.streakOpen,
            isCheckingUpdates = nav.isCheckingUpdates,
            nfcScannerOpen = nav.nfcScannerOpen,
            nfcScanErrorResult = nav.nfcScanErrorResult,
            lastSyncedEmoneyOutcome = nav.lastSyncedEmoneyOutcome,
            pinLockoutRemainingSec = nav.pinLockoutRemainingSec,
            streakCelebrationDays = nav.streakCelebrationDays,
            activeUpdateRelease = nav.activeUpdateRelease,
            latestAvailableRelease = nav.latestAvailableRelease,
            lastUpdateCheckStatus = nav.lastUpdateCheckStatus,
            updateDownloadState = nav.updateDownloadState,
            unreadCount = agg.unreadCount,
            netWorthUSD = agg.netWorthUSD
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = VynceUiState()
    )

    init {
        viewModelScope.launch {
            repository.streakCelebrations.collect { days ->
                navModalState.update { it.copy(streakCelebrationDays = days) }
            }
        }
        viewModelScope.launch {
            repository.ensureInitialized()
            val persisted = repository.stateFlow.first()
            delay(1850)
            val nextStage = if (persisted.profile.onboarded) {
                AuthStage.PIN_LOCK
            } else {
                AuthStage.ONBOARDING
            }
            navModalState.update { it.copy(authStage = nextStage) }
            refreshPinCooldownTicker()
        }
    }

    private fun refreshPinCooldownTicker() {
        val remainingMs = AppIntegrityGuard.remainingCooldownMs()
        if (remainingMs <= 0L) {
            navModalState.update { it.copy(pinLockoutRemainingSec = 0) }
            return
        }
        lockoutJob?.cancel()
        lockoutJob = viewModelScope.launch {
            while (true) {
                val left = AppIntegrityGuard.remainingCooldownMs()
                if (left <= 0L) {
                    navModalState.update { it.copy(pinLockoutRemainingSec = 0) }
                    break
                }
                val secs = ceil(left / 1000.0).toInt().coerceAtLeast(1)
                navModalState.update { it.copy(pinLockoutRemainingSec = secs) }
                delay(1000L)
            }
        }
    }

    fun completeOnboarding(
        name: String,
        username: String,
        pin: String,
        preferredCurrency: CurrencyCode = CurrencyCode.IDR
    ) {
        if (navModalState.value.authStage != AuthStage.ONBOARDING) return
        viewModelScope.launch {
            AppIntegrityGuard.resetPinRateLimit()
            repository.completeOnboarding(name, username, pin, preferredCurrency)
            navModalState.update {
                it.copy(
                    authStage = AuthStage.AUTHENTICATED,
                    activePage = PageId.DASHBOARD,
                    pinLockoutRemainingSec = 0
                )
            }
            triggerAutoUpdateCheckIfDue()
        }
    }

    suspend fun verifyPinAndUnlock(pin: String): Boolean {
        val remainingMs = AppIntegrityGuard.remainingCooldownMs()
        if (remainingMs > 0L) {
            refreshPinCooldownTicker()
            return false
        }

        val ok = repository.verifyPin(pin)
        if (ok) {
            AppIntegrityGuard.resetPinRateLimit()
            lockoutJob?.cancel()
            navModalState.update {
                it.copy(
                    authStage = AuthStage.AUTHENTICATED,
                    pinLockoutRemainingSec = 0
                )
            }
            triggerAutoUpdateCheckIfDue()
        } else {
            val cooldownMs = AppIntegrityGuard.recordFailedPinAttempt()
            if (cooldownMs > 0L) {
                refreshPinCooldownTicker()
            }
        }
        return ok
    }

    suspend fun verifyRecoveryUsername(username: String): Boolean {
        return repository.verifyRecoveryUsername(username)
    }

    suspend fun resetPinWithUsername(username: String, newPin: String): Boolean {
        val ok = repository.resetPinWithUsername(username, newPin)
        if (ok) {
            AppIntegrityGuard.resetPinRateLimit()
            lockoutJob?.cancel()
            repository.refreshStreakAndAutoSave()
            navModalState.update {
                it.copy(
                    authStage = AuthStage.AUTHENTICATED,
                    pinLockoutRemainingSec = 0
                )
            }
            showToast("PIN updated successfully.")
            triggerAutoUpdateCheckIfDue()
        }
        return ok
    }

    fun onAppResumed() {
        if (navModalState.value.authStage == AuthStage.AUTHENTICATED) {
            viewModelScope.launch {
                repository.refreshStreakAndAutoSave()
            }
            triggerAutoUpdateCheckIfDue(bypassInterval = false)
        }
    }

    private fun triggerAutoUpdateCheckIfDue(bypassInterval: Boolean = false) {
        if (autoUpdateJob?.isActive == true || navModalState.value.isCheckingUpdates) return
        val shouldBypass = bypassInterval || !hasCheckedUpdatesThisSession
        autoUpdateJob = viewModelScope.launch {
            val result = repository.checkForGitHubUpdates(
                currentVersion = appVersionName,
                manual = false,
                bypassInterval = shouldBypass
            )
            hasCheckedUpdatesThisSession = true
            when (result) {
                is UpdateCheckResult.UpdateAvailable -> {
                    val alreadyDismissed = dismissedUpdateTag == result.release.tagName
                    navModalState.update {
                        it.copy(
                            latestAvailableRelease = result.release,
                            lastUpdateCheckStatus = "Tersedia versi ${result.release.tagName}",
                            activeUpdateRelease = if (alreadyDismissed) it.activeUpdateRelease else result.release,
                            updateDownloadState = if (alreadyDismissed) it.updateDownloadState else UpdateDownloadState.Idle
                        )
                    }
                }
                is UpdateCheckResult.UpToDate -> {
                    navModalState.update {
                        it.copy(
                            latestAvailableRelease = null,
                            lastUpdateCheckStatus = "Versi v$appVersionName sudah terbaru"
                        )
                    }
                }
                is UpdateCheckResult.Unavailable -> {
                    navModalState.update {
                        it.copy(lastUpdateCheckStatus = result.reason)
                    }
                }
            }
        }
    }

    fun checkForUpdatesManual() {
        if (navModalState.value.isCheckingUpdates) return
        autoUpdateJob?.cancel()
        dismissedUpdateTag = null
        viewModelScope.launch {
            navModalState.update {
                it.copy(
                    isCheckingUpdates = true,
                    lastUpdateCheckStatus = "Memeriksa rilis terbaru di GitHub..."
                )
            }
            val result = repository.checkForGitHubUpdates(
                currentVersion = appVersionName,
                manual = true
            )
            hasCheckedUpdatesThisSession = true
            when (result) {
                is UpdateCheckResult.UpdateAvailable -> {
                    navModalState.update {
                        it.copy(
                            isCheckingUpdates = false,
                            latestAvailableRelease = result.release,
                            activeUpdateRelease = result.release,
                            lastUpdateCheckStatus = "Tersedia versi ${result.release.tagName}",
                            updateDownloadState = UpdateDownloadState.Idle
                        )
                    }
                }
                is UpdateCheckResult.UpToDate -> {
                    val status = "Vynce v$appVersionName sudah versi terbaru."
                    navModalState.update {
                        it.copy(
                            isCheckingUpdates = false,
                            latestAvailableRelease = null,
                            lastUpdateCheckStatus = status
                        )
                    }
                    showToast(status)
                }
                is UpdateCheckResult.Unavailable -> {
                    navModalState.update {
                        it.copy(
                            isCheckingUpdates = false,
                            lastUpdateCheckStatus = result.reason
                        )
                    }
                    showToast(result.reason)
                }
            }
        }
    }

    fun reopenAvailableUpdatePopup() {
        val available = navModalState.value.latestAvailableRelease ?: return
        dismissedUpdateTag = null
        navModalState.update {
            it.copy(
                activeUpdateRelease = available,
                updateDownloadState = UpdateDownloadState.Idle
            )
        }
    }

    fun startInAppUpdateInstall(
        cacheDir: File,
        onReadyToInstall: (File) -> Unit
    ) {
        val release = navModalState.value.activeUpdateRelease ?: return
        val apkUrl = release.apkDownloadUrl ?: return
        if (downloadJob?.isActive == true) return

        downloadJob = viewModelScope.launch {
            navModalState.update {
                it.copy(
                    updateDownloadState = UpdateDownloadState.Downloading(
                        downloadedBytes = 0L,
                        totalBytes = release.apkSizeBytes
                    )
                )
            }
            val targetDir = File(cacheDir, "updates")
            val fileName = release.apkFileName ?: "vynce-${release.tagName}.apk"
            when (
                val res = GitHubReleaseChecker.downloadApkWithProgress(
                    downloadUrl = apkUrl,
                    targetDir = targetDir,
                    fileName = fileName,
                    expectedSizeBytes = release.apkSizeBytes,
                    onProgress = { downloaded, total ->
                        navModalState.update {
                            it.copy(updateDownloadState = UpdateDownloadState.Downloading(downloaded, total))
                        }
                    }
                )
            ) {
                is ApkDownloadResult.Success -> {
                    navModalState.update {
                        it.copy(
                            updateDownloadState = UpdateDownloadState.ReadyToInstall(res.apkFile.absolutePath)
                        )
                    }
                    onReadyToInstall(res.apkFile)
                }
                is ApkDownloadResult.Failure -> {
                    navModalState.update {
                        it.copy(updateDownloadState = UpdateDownloadState.Failed(res.reason))
                    }
                }
            }
        }
    }

    fun dismissUpdatePopup() {
        downloadJob?.cancel()
        dismissedUpdateTag = navModalState.value.activeUpdateRelease?.tagName
        navModalState.update {
            it.copy(
                activeUpdateRelease = null,
                updateDownloadState = UpdateDownloadState.Idle
            )
        }
    }

    fun dismissStreakCelebration() {
        navModalState.update { it.copy(streakCelebrationDays = null) }
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(autoCheckUpdates = enabled) }
            if (enabled && navModalState.value.authStage == AuthStage.AUTHENTICATED) {
                triggerAutoUpdateCheckIfDue(bypassInterval = true)
            }
        }
    }

    fun setGithubRepo(repoSlug: String) {
        val cleaned = GitHubReleaseChecker.cleanRepoSlug(repoSlug)
        if (!cleaned.contains("/")) {
            showToast("Format repositori harus owner/repo.")
            return
        }
        viewModelScope.launch {
            dismissedUpdateTag = null
            navModalState.update {
                it.copy(
                    latestAvailableRelease = null,
                    activeUpdateRelease = null,
                    lastUpdateCheckStatus = null
                )
            }
            repository.updateSettings { it.copy(githubRepo = cleaned, lastUpdateCheckMs = 0L) }
            showToast("Sumber rilis diperbarui ke $cleaned.")
            if (navModalState.value.authStage == AuthStage.AUTHENTICATED) {
                checkForUpdatesManual()
            }
        }
    }

    fun lockSession() {
        VaultCrypto.clearSessionCache()
        downloadJob?.cancel()
        navModalState.update {
            it.copy(
                authStage = AuthStage.PIN_LOCK,
                activePage = PageId.DASHBOARD,
                quickAddOpen = false,
                transferOpen = false,
                notificationsOpen = false,
                streakOpen = false,
                nfcScannerOpen = false,
                nfcScanErrorResult = null,
                lastSyncedEmoneyOutcome = null,
                streakCelebrationDays = null,
                activeUpdateRelease = null,
                updateDownloadState = UpdateDownloadState.Idle
            )
        }
        refreshPinCooldownTicker()
    }

    fun eraseAllData() {
        viewModelScope.launch {
            AppIntegrityGuard.resetPinRateLimit()
            lockoutJob?.cancel()
            toastJob?.cancel()
            downloadJob?.cancel()
            _toastMessage.value = null
            repository.eraseAllData()
            navModalState.update { NavModalState(authStage = AuthStage.ONBOARDING) }
        }
    }

    fun setActivePage(page: PageId) {
        navModalState.update { it.copy(activePage = page) }
    }

    fun openQuickAdd(kind: TransactionKind = TransactionKind.INCOME, cardId: String = "") {
        val cards = uiState.value.cards
        val requestedCard = cardId.takeIf { it.isNotEmpty() }?.let { id -> cards.firstOrNull { it.id == id } }
        if (requestedCard?.frozen == true) {
            showToast("Kartu ${requestedCard.title} sedang dibekukan (Frozen). Buka freeze di Wallet terlebih dahulu.")
            return
        }
        val resolvedCardId = cardId.ifEmpty {
            cards.firstOrNull { !it.frozen }?.id ?: cards.firstOrNull()?.id.orEmpty()
        }
        navModalState.update {
            it.copy(
                quickAddOpen = true,
                quickAddInitialKind = kind,
                quickAddInitialCardId = resolvedCardId
            )
        }
    }

    fun closeQuickAdd() {
        navModalState.update { it.copy(quickAddOpen = false) }
    }

    fun setTransferOpen(open: Boolean) {
        navModalState.update { it.copy(transferOpen = open) }
    }

    fun setNotificationsOpen(open: Boolean) {
        navModalState.update { it.copy(notificationsOpen = open) }
    }

    fun setStreakOpen(open: Boolean) {
        navModalState.update { it.copy(streakOpen = open) }
    }

    fun showToast(message: String) {
        toastJob?.cancel()
        toastJob = viewModelScope.launch {
            _toastMessage.value = message
            delay(3000)
            _toastMessage.value = null
        }
    }

    fun addTransaction(
        kind: TransactionKind,
        amount: Double,
        title: String,
        category: SpendingCategory,
        cardId: String,
        customCategory: String? = null
    ) {
        viewModelScope.launch {
            when (
                val outcome = repository.addTransaction(
                    kind = kind,
                    amount = amount,
                    title = title,
                    category = category,
                    cardId = cardId,
                    customCategory = customCategory
                )
            ) {
                is WalletActionOutcome.BlockedFrozen -> {
                    showToast("Kartu ${outcome.cardTitle} sedang dibekukan (Frozen). Tidak dapat bertransaksi.")
                }
                else -> Unit
            }
        }
    }

    fun updateTransaction(
        txId: String,
        kind: TransactionKind,
        amount: Double,
        title: String,
        category: SpendingCategory,
        cardId: String,
        toCardId: String?,
        customCategory: String?
    ) {
        viewModelScope.launch {
            when (
                val outcome = repository.updateTransaction(
                    txId = txId,
                    kind = kind,
                    amount = amount,
                    title = title,
                    category = category,
                    cardId = cardId,
                    toCardId = toCardId,
                    customCategory = customCategory
                )
            ) {
                WalletActionOutcome.Success -> showToast("Transaksi berhasil diperbarui.")
                is WalletActionOutcome.BlockedFrozen -> {
                    showToast("Kartu ${outcome.cardTitle} sedang dibekukan (Frozen). Transaksi tidak dapat diubah.")
                }
                WalletActionOutcome.Rejected -> showToast("Transaksi tidak bisa diubah setelah lewat 24 jam.")
            }
        }
    }

    fun deleteTransaction(txId: String) {
        viewModelScope.launch {
            when (val outcome = repository.deleteTransaction(txId)) {
                WalletActionOutcome.Success -> showToast("Riwayat transaksi dihapus.")
                is WalletActionOutcome.BlockedFrozen -> {
                    showToast("Kartu ${outcome.cardTitle} sedang dibekukan (Frozen). Riwayat tidak dapat dihapus.")
                }
                WalletActionOutcome.Rejected -> Unit
            }
        }
    }

    fun addCustomCategory(kind: TransactionKind, name: String, icon: String = "label") {
        viewModelScope.launch {
            val created = repository.addCustomCategory(kind, name, icon)
            if (created != null) {
                showToast("Kategori \"${created.name}\" ditambahkan.")
            }
        }
    }

    fun updateCustomCategory(id: String, kind: TransactionKind, name: String, icon: String) {
        viewModelScope.launch {
            val updated = repository.updateCustomCategory(id, kind, name, icon)
            if (updated != null) {
                showToast("Kategori \"${updated.name}\" diperbarui.")
            }
        }
    }

    fun deleteCustomCategory(id: String) {
        viewModelScope.launch {
            repository.deleteCustomCategory(id)
            showToast("Kategori dihapus.")
        }
    }

    fun transferBetweenWallets(
        fromCardId: String,
        toCardId: String,
        amount: Double,
        note: String
    ) {
        viewModelScope.launch {
            when (val outcome = repository.transferBetweenWallets(fromCardId, toCardId, amount, note)) {
                WalletActionOutcome.Success -> showToast("Transfer selesai.")
                is WalletActionOutcome.BlockedFrozen -> {
                    showToast("Kartu ${outcome.cardTitle} sedang dibekukan (Frozen). Transfer dibatalkan.")
                }
                WalletActionOutcome.Rejected -> showToast("Transfer tidak valid.")
            }
        }
    }

    fun addWalletCard(
        type: WalletItemType,
        category: String,
        title: String,
        balance: Double,
        number: String,
        color: CardColorKey,
        icon: String,
        allocationGroup: AllocationGroup,
        currency: String = "IDR",
        customImagePath: String = "",
        customColorHex: String = "",
        onCreated: (WalletCard) -> Unit = {}
    ) {
        viewModelScope.launch {
            val card = repository.addWalletCard(
                type = type,
                category = category,
                title = title,
                balance = balance,
                number = number,
                color = color,
                icon = icon,
                allocationGroup = allocationGroup,
                currency = currency,
                customImagePath = customImagePath,
                customColorHex = customColorHex
            )
            onCreated(card)
        }
    }

    fun updateWalletCardArtwork(cardId: String, newImagePath: String) {
        viewModelScope.launch {
            val replacedPath = repository.updateWalletCardArtwork(cardId, newImagePath)
            if (!replacedPath.isNullOrBlank()) {
                CardArtworkStore.deletePath(replacedPath)
            }
            showToast(if (newImagePath.isBlank()) "Foto kartu dihapus." else "Foto kartu diperbarui.")
        }
    }

    fun updateWalletCard(
        cardId: String,
        type: WalletItemType,
        category: String,
        title: String,
        balance: Double,
        number: String,
        color: CardColorKey,
        icon: String,
        allocationGroup: AllocationGroup,
        currency: String,
        customImagePath: String,
        customColorHex: String
    ) {
        viewModelScope.launch {
            val replacedPath = repository.updateWalletCard(
                cardId = cardId,
                type = type,
                category = category,
                title = title,
                balance = balance,
                number = number,
                color = color,
                icon = icon,
                allocationGroup = allocationGroup,
                currency = currency,
                customImagePath = customImagePath,
                customColorHex = customColorHex
            )
            if (!replacedPath.isNullOrBlank()) {
                CardArtworkStore.deletePath(replacedPath)
            }
            showToast("Kartu diperbarui.")
        }
    }

    fun deleteWalletCard(cardId: String) {
        viewModelScope.launch {
            val removedArtworkPath = repository.deleteWalletCard(cardId)
            if (!removedArtworkPath.isNullOrBlank()) {
                CardArtworkStore.deletePath(removedArtworkPath)
            }
            showToast("Kartu dihapus dari wallet.")
        }
    }

    fun openNfcScanner() {
        navModalState.update {
            it.copy(
                nfcScannerOpen = true,
                nfcScanErrorResult = null,
                lastSyncedEmoneyOutcome = null
            )
        }
    }

    fun rescanNfc() {
        navModalState.update {
            it.copy(
                nfcScannerOpen = true,
                nfcScanErrorResult = null,
                lastSyncedEmoneyOutcome = null
            )
        }
    }

    fun closeNfcScanner() {
        navModalState.update {
            it.copy(
                nfcScannerOpen = false,
                nfcScanErrorResult = null,
                lastSyncedEmoneyOutcome = null
            )
        }
    }

    fun reportNfcConnectionLost(result: EmoneyScanResult) {
        navModalState.update {
            it.copy(
                nfcScannerOpen = true,
                nfcScanErrorResult = result,
                lastSyncedEmoneyOutcome = null
            )
        }
        showToast("Koneksi NFC terputus. Tempelkan ulang kartu tanpa digeser.")
    }

    fun syncNfcEmoneyScan(result: EmoneyScanResult, showDetectionSheet: Boolean = true) {
        if (result.connectionLost) {
            reportNfcConnectionLost(result)
            return
        }
        viewModelScope.launch {
            val outcome = repository.syncNfcEmoneyScan(result)
            if (outcome.blockedFrozen) {
                showToast("Kartu ${outcome.card.title} sedang dibekukan (Frozen). Buka freeze untuk sinkronisasi NFC.")
                return@launch
            }
            if (showDetectionSheet) {
                navModalState.update {
                    it.copy(
                        nfcScannerOpen = true,
                        nfcScanErrorResult = null,
                        lastSyncedEmoneyOutcome = outcome
                    )
                }
            }
            val latestTx = result.lastTransactions.firstOrNull()
            val actionLabel = if (outcome.createdNew) "ditambahkan" else "diperbarui"
            val balanceLabel = result.balanceIdr?.let { formatIdrCompact(it) } ?: "Chip terdeteksi"
            val txLabel = latestTx?.let { " · ${it.typeLabel} ${formatIdrCompact(it.amountIdr)}" }.orEmpty()
            showToast("${result.issuer.displayName} $actionLabel · $balanceLabel$txLabel")
        }
    }

    fun reorderCards(orderedIds: List<String>) {
        viewModelScope.launch {
            repository.reorderCards(orderedIds)
        }
    }

    fun toggleFreezeCard(cardId: String) {
        viewModelScope.launch {
            val toggled = repository.toggleFreezeCard(cardId)
            if (toggled != null) {
                val (title, isFrozen) = toggled
                if (isFrozen) {
                    showToast("$title dibekukan — semua transaksi & auto-pay diblokir.")
                } else {
                    showToast("$title aktif kembali dan siap bertransaksi.")
                }
            }
        }
    }

    fun topUpPot(potId: String, amount: Double, sourceCardId: String = "", note: String = "") {
        viewModelScope.launch {
            when (val outcome = repository.topUpPot(potId, amount, sourceCardId, note)) {
                WalletActionOutcome.Success -> showToast("Setoran tabungan berhasil.")
                is WalletActionOutcome.BlockedFrozen -> {
                    showToast("Kartu ${outcome.cardTitle} sedang dibekukan (Frozen). Pilih sumber lain.")
                }
                WalletActionOutcome.Rejected -> showToast("Setoran tabungan gagal diproses.")
            }
        }
    }

    fun createPot(
        name: String,
        goal: Double,
        targetDate: String,
        icon: String,
        accentColor: CardColorKey,
        autoSaveEnabled: Boolean = false,
        autoSaveMonthly: Double = 100.0,
        autoSaveSourceCardId: String = ""
    ) {
        viewModelScope.launch {
            repository.createPot(
                name = name,
                goal = goal,
                targetDate = targetDate,
                icon = icon,
                accentColor = accentColor,
                autoSaveEnabled = autoSaveEnabled,
                autoSaveMonthly = autoSaveMonthly,
                autoSaveSourceCardId = autoSaveSourceCardId
            )
            showToast("Target tabungan dibuat.")
        }
    }

    fun updatePot(
        potId: String,
        name: String,
        goal: Double,
        saved: Double,
        targetDate: String,
        icon: String,
        accentColor: CardColorKey,
        autoSaveEnabled: Boolean,
        autoSaveMonthly: Double,
        autoSaveSourceCardId: String
    ) {
        viewModelScope.launch {
            repository.updatePot(
                potId = potId,
                name = name,
                goal = goal,
                saved = saved,
                targetDate = targetDate,
                icon = icon,
                accentColor = accentColor,
                autoSaveEnabled = autoSaveEnabled,
                autoSaveMonthly = autoSaveMonthly,
                autoSaveSourceCardId = autoSaveSourceCardId
            )
            showToast("Target tabungan diperbarui.")
        }
    }

    fun deletePot(potId: String) {
        viewModelScope.launch {
            repository.deletePot(potId)
            showToast("Target tabungan dihapus.")
        }
    }

    fun reorderPots(orderedIds: List<String>) {
        viewModelScope.launch {
            repository.reorderPots(orderedIds)
        }
    }

    fun updatePotAutoSave(
        potId: String,
        enabled: Boolean,
        monthlyAmount: Double,
        sourceCardId: String? = null
    ) {
        viewModelScope.launch {
            repository.updatePotAutoSave(potId, enabled, monthlyAmount, sourceCardId)
        }
    }

    fun runAutoSaveForPot(potId: String) {
        viewModelScope.launch {
            when (val outcome = repository.runAutoSaveForPot(potId)) {
                WalletActionOutcome.Success -> showToast("Bayar otomatis tabungan berhasil dicatat.")
                is WalletActionOutcome.BlockedFrozen -> {
                    showToast("Kartu ${outcome.cardTitle} sedang dibekukan (Frozen). Auto-pay diblokir.")
                }
                WalletActionOutcome.Rejected -> showToast("Setoran auto-pay gagal atau saldo dompet tidak cukup.")
            }
        }
    }

    fun addDebt(
        kind: DebtKind,
        name: String,
        note: String,
        dueDate: String,
        amount: Double
    ) {
        viewModelScope.launch {
            repository.addDebt(kind, name, note, dueDate, amount)
        }
    }

    fun payDebtInstallment(debtId: String, amount: Double) {
        viewModelScope.launch {
            repository.payDebtInstallment(debtId, amount)
        }
    }

    fun settleDebt(debtId: String) {
        viewModelScope.launch {
            repository.settleDebt(debtId)
        }
    }

    fun deleteDebt(debtId: String) {
        viewModelScope.launch {
            repository.deleteDebt(debtId)
        }
    }

    fun addSubscription(
        name: String,
        brandKey: String,
        planLabel: String,
        amount: Double,
        cycle: SubscriptionCycle,
        subscribedDate: String,
        expiryDate: String,
        walletCardId: String,
        color: CardColorKey,
        autoRenew: Boolean,
        notes: String
    ) {
        viewModelScope.launch {
            val created = repository.addSubscription(
                name = name,
                brandKey = brandKey,
                planLabel = planLabel,
                amount = amount,
                cycle = cycle,
                subscribedDate = subscribedDate,
                expiryDate = expiryDate,
                walletCardId = walletCardId,
                color = color,
                autoRenew = autoRenew,
                notes = notes
            )
            if (created != null) {
                showToast("Langganan ${created.name} ditambahkan.")
            }
        }
    }

    fun updateSubscription(
        id: String,
        name: String,
        brandKey: String,
        planLabel: String,
        amount: Double,
        cycle: SubscriptionCycle,
        subscribedDate: String,
        expiryDate: String,
        walletCardId: String,
        color: CardColorKey,
        autoRenew: Boolean,
        active: Boolean,
        notes: String
    ) {
        viewModelScope.launch {
            val ok = repository.updateSubscription(
                id = id,
                name = name,
                brandKey = brandKey,
                planLabel = planLabel,
                amount = amount,
                cycle = cycle,
                subscribedDate = subscribedDate,
                expiryDate = expiryDate,
                walletCardId = walletCardId,
                color = color,
                autoRenew = autoRenew,
                active = active,
                notes = notes
            )
            if (ok) {
                showToast("Langganan diperbarui.")
            }
        }
    }

    fun deleteSubscription(id: String) {
        viewModelScope.launch {
            repository.deleteSubscription(id)
            showToast("Langganan dihapus.")
        }
    }

    fun toggleSubscriptionActive(id: String) {
        viewModelScope.launch {
            repository.toggleSubscriptionActive(id)
        }
    }

    fun reorderSubscriptions(orderedIds: List<String>) {
        viewModelScope.launch {
            repository.reorderSubscriptions(orderedIds)
        }
    }

    fun renewSubscription(id: String) {
        viewModelScope.launch {
            when (val outcome = repository.renewSubscription(id)) {
                WalletActionOutcome.Success -> showToast("Langganan diperpanjang & masa aktif diperbarui.")
                is WalletActionOutcome.BlockedFrozen -> {
                    showToast("Kartu ${outcome.cardTitle} sedang dibekukan (Frozen). Perpanjangan diblokir.")
                }
                WalletActionOutcome.Rejected -> showToast("Gagal memperpanjang langganan.")
            }
        }
    }

    fun updateProfile(
        name: String,
        username: String,
        email: String = "",
        phone: String = "",
        taxResidency: String = ""
    ) {
        viewModelScope.launch {
            repository.updateProfile(name, username, email, phone, taxResidency)
            showToast("Detail profil diperbarui.")
        }
    }

    fun changePin(
        currentPin: String,
        newPin: String,
        onResult: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val ok = repository.changePin(currentPin, newPin)
            if (ok) {
                AppIntegrityGuard.resetPinRateLimit()
                showToast("PIN keamanan berhasil diperbarui.")
            }
            onResult(ok)
        }
    }

    fun setTheme(theme: ThemeMode) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(theme = theme) }
        }
    }

    fun toggleTheme() {
        viewModelScope.launch {
            repository.updateSettings {
                it.copy(theme = if (it.theme == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK)
            }
        }
    }

    fun setPrimaryCurrency(currency: CurrencyCode) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(primaryCurrency = currency) }
            showToast("Primary currency set to ${currency.label}.")
        }
    }

    fun toggleTransactionAlerts() {
        viewModelScope.launch {
            repository.updateSettings { it.copy(transactionAlerts = !it.transactionAlerts) }
        }
    }

    fun toggleWeeklyDigest() {
        viewModelScope.launch {
            repository.updateSettings { it.copy(weeklyDigest = !it.weeklyDigest) }
        }
    }

    fun toggleDebtSavingsReminders() {
        viewModelScope.launch {
            repository.updateSettings { it.copy(debtSavingsReminders = !it.debtSavingsReminders) }
        }
    }

    fun togglePrivacyMode() {
        viewModelScope.launch {
            repository.updateSettings { it.copy(privacyMode = !it.privacyMode) }
        }
    }

    fun toggleHapticFeedback() {
        viewModelScope.launch {
            repository.updateSettings { it.copy(hapticFeedback = !it.hapticFeedback) }
        }
    }

    fun toggleAutoRecordReceiptScan() {
        viewModelScope.launch {
            repository.updateSettings { it.copy(autoRecordReceiptScan = !it.autoRecordReceiptScan) }
        }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch {
            repository.markAllNotificationsRead()
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch {
            repository.markNotificationRead(id)
        }
    }

    fun dismissNotification(id: String) {
        viewModelScope.launch {
            repository.dismissNotification(id)
        }
    }

    suspend fun getExportJson(): String = repository.exportJson()

    suspend fun getExportExcelBytes(): ByteArray = repository.exportExcelBytes()

    fun importBackupJson(rawJson: String) {
        viewModelScope.launch {
            repository.importJson(rawJson).fold(
                onSuccess = { count ->
                    showToast("Backup berhasil diimpor ($count catatan dipulihkan).")
                },
                onFailure = { err ->
                    showToast("Gagal impor backup: ${err.message ?: "format tidak valid"}")
                }
            )
        }
    }

    private fun formatIdrCompact(amountIdr: Long): String {
        val formatted = idrFormatter.get()?.format(amountIdr) ?: amountIdr.toString()
        return "Rp$formatted"
    }

    companion object {
        private val idrFormatter: ThreadLocal<NumberFormat> = ThreadLocal.withInitial {
            NumberFormat.getNumberInstance(Locale.US)
        }

        fun factory(repository: VynceRepository, appVersionName: String): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return VynceViewModel(repository, appVersionName) as T
                }
            }
    }
}
