package com.example.data

import androidx.room.withTransaction
import com.example.data.export.ExcelWorkbookExporter
import com.example.data.local.AppSettingsEntity
import com.example.data.local.DebtRecordEntity
import com.example.data.local.NotificationEntity
import com.example.data.local.SavingPotEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserProfileEntity
import com.example.data.local.VynceDatabase
import com.example.data.local.WalletCardEntity
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.data.security.VaultCrypto
import com.example.data.update.GitHubReleaseChecker
import com.example.data.update.UpdateCheckResult
import com.example.model.AllocationGroup
import com.example.model.AppSettings
import com.example.model.CardColorKey
import com.example.model.DebtKind
import com.example.model.DebtRecord
import com.example.model.DebtStatus
import com.example.model.NotificationItem
import com.example.model.PageId
import com.example.model.PotBadgeColor
import com.example.model.SavingPot
import com.example.model.SpendingCategory
import com.example.model.TransactionItem
import com.example.model.TransactionKind
import com.example.model.UserProfile
import com.example.model.VyncePersistedState
import com.example.model.WalletCard
import com.example.model.WalletItemType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class VynceRepository(private val database: VynceDatabase) {
    private val dao = database.vynceDao()
    private val json = Json { prettyPrint = true }

    val stateFlow: Flow<VyncePersistedState> = combine(
        dao.observeCards(),
        dao.observeTransactions(),
        dao.observePots(),
        dao.observeDebts(),
        dao.observeProfile(),
        dao.observeSettings(),
        dao.observeNotifications()
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val cards = (values[0] as List<WalletCardEntity>).map { it.toDomain() }
        @Suppress("UNCHECKED_CAST")
        val transactions = (values[1] as List<TransactionEntity>).map { it.toDomain() }
        @Suppress("UNCHECKED_CAST")
        val pots = (values[2] as List<SavingPotEntity>).map { it.toDomain() }
        @Suppress("UNCHECKED_CAST")
        val debts = (values[3] as List<DebtRecordEntity>).map { it.toDomain() }
        val profile = (values[4] as? UserProfileEntity)?.toDomain()
            ?: VynceDefaults.initialProfile
        val settings = (values[5] as? AppSettingsEntity)?.toDomain()
            ?: VynceDefaults.initialSettings
        @Suppress("UNCHECKED_CAST")
        val notifications = (values[6] as List<NotificationEntity>).map { it.toDomain() }

        VyncePersistedState(
            cards = cards,
            transactions = transactions,
            savingsPots = pots,
            debts = debts,
            profile = profile,
            settings = settings,
            notifications = notifications
        )
    }

    suspend fun ensureInitialized() {
        database.withTransaction {
            if (dao.getProfileOnce() == null) {
                dao.upsertProfile(VynceDefaults.initialProfile.toEntity())
            }
            if (dao.getSettingsOnce() == null) {
                dao.upsertSettings(VynceDefaults.initialSettings.toEntity())
            }
        }
    }

    suspend fun eraseAllData() {
        database.withTransaction {
            dao.clearCards()
            dao.clearTransactions()
            dao.clearPots()
            dao.clearDebts()
            dao.clearNotifications()
            dao.upsertProfile(VynceDefaults.initialProfile.toEntity())
            dao.upsertSettings(VynceDefaults.initialSettings.toEntity())
        }
    }

    private fun computeInitials(name: String): String {
        val clean = name.trim()
        val parts = clean.split(WHITESPACE_REGEX).filter { it.isNotEmpty() }
        return when {
            parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase(Locale.US)
            clean.length >= 2 -> clean.take(2).uppercase(Locale.US)
            clean.isNotEmpty() -> clean.uppercase(Locale.US)
            else -> "VN"
        }
    }

    suspend fun completeOnboarding(name: String, username: String, pin: String) {
        val cleanName = name.trim()
        val cleanUsername = username.trim().lowercase(Locale.US)
        if (cleanName.isEmpty() || cleanUsername.isEmpty() || pin.length < 4) return

        val salt = VaultCrypto.generateSaltBase64()
        val hashBase64 = VaultCrypto.hashPin(pin, salt)
        val today = LocalDate.now().toString()
        val existing = dao.getProfileOnce()?.toDomain()
        val updated = UserProfile(
            name = cleanName,
            username = cleanUsername,
            email = existing?.email ?: "",
            initials = computeInitials(cleanName),
            phone = existing?.phone ?: "",
            taxResidency = existing?.taxResidency ?: "",
            verified = true,
            onboarded = true,
            streakDays = 1,
            lastActiveDate = today
        ).toEntity(pinHash = hashBase64, pinSalt = salt)

        dao.upsertProfile(updated)
    }

    suspend fun verifyPin(pin: String): Boolean {
        val entity = dao.getProfileOnce() ?: return false
        if (!entity.onboarded) return false
        val matched = VaultCrypto.verifyPin(pin, entity.pinHash, entity.pinSalt)
        if (matched) {
            bumpStreakIfNeeded()
        }
        return matched
    }

    suspend fun verifyRecoveryUsername(username: String): Boolean {
        val entity = dao.getProfileOnce() ?: return false
        val entered = username.trim()
        return entity.onboarded && entered.isNotEmpty() && entity.username.equals(entered, ignoreCase = true)
    }

    suspend fun resetPinWithUsername(username: String, newPin: String): Boolean {
        val entity = dao.getProfileOnce() ?: return false
        val entered = username.trim()
        if (!entity.onboarded || entered.isEmpty() || !entity.username.equals(entered, ignoreCase = true)) {
            return false
        }
        if (newPin.length < 4) return false
        val salt = VaultCrypto.generateSaltBase64()
        val hashBase64 = VaultCrypto.hashPin(newPin, salt)
        dao.upsertProfile(entity.copy(pinHash = hashBase64, pinSalt = salt))
        return true
    }

    private suspend fun bumpStreakIfNeeded() {
        val today = LocalDate.now().toString()
        val current = dao.getProfileOnce() ?: return
        if (!current.onboarded) return
        if (current.lastActiveDate != today) {
            val nextDays = if (current.lastActiveDate.isEmpty()) 1 else current.streakDays + 1
            dao.upsertProfile(
                current.copy(
                    streakDays = nextDays,
                    lastActiveDate = today
                )
            )
        }
    }

    suspend fun addTransaction(
        kind: TransactionKind,
        amount: Double,
        title: String,
        category: SpendingCategory,
        cardId: String
    ) {
        val cleanAmount = abs(amount)
        if (cleanAmount <= 0.0 || cleanAmount.isNaN()) return

        val now = System.currentTimeMillis()
        val cards = dao.getCardsOnce()
        val targetCardEntity = cards.firstOrNull { it.id == cardId } ?: cards.firstOrNull() ?: return
        val targetCardDomain = targetCardEntity.toDomain()
        val targetCardTitle = targetCardDomain.title
        val targetCardId = targetCardEntity.id

        val icon = when (category) {
            SpendingCategory.HOUSING_UTILITIES -> "home_work"
            SpendingCategory.GROCERIES_DINING -> "shopping_bag"
            SpendingCategory.TRAVEL_TRANSIT -> "train"
            SpendingCategory.SUBSCRIPTIONS -> "credit_card"
            SpendingCategory.COFFEE_LEISURE -> "local_cafe"
            SpendingCategory.SALARY_TRANSFERS -> "account_balance"
            SpendingCategory.DIVIDENDS -> "trending_up"
        }

        val resolvedTitle = title.trim().ifEmpty {
            if (kind == TransactionKind.INCOME) "Incoming deposit" else "Card expense"
        }

        val newTx = TransactionItem(
            id = "t_$now",
            kind = kind,
            title = resolvedTitle,
            subtitle = "Just now · $targetCardTitle",
            amount = cleanAmount,
            category = category,
            cardId = targetCardId,
            icon = icon,
            timestamp = "Just now"
        )

        val settings = dao.getSettingsOnce()?.toDomain() ?: VynceDefaults.initialSettings

        database.withTransaction {
            val delta = if (kind == TransactionKind.INCOME) cleanAmount else -cleanAmount
            val nextBalance = max(0.0, ((targetCardEntity.balance + delta) * 100.0).roundToInt() / 100.0)
            dao.upsertCard(targetCardEntity.copy(balance = nextBalance))
            dao.upsertTransaction(newTx.toEntity(createdAt = now))

            if (settings.transactionAlerts) {
                val sign = if (kind == TransactionKind.INCOME) "+" else "-"
                val formatted = String.format(Locale.US, "%.2f", cleanAmount)
                val notification = NotificationItem(
                    id = "n_$now",
                    title = "${if (kind == TransactionKind.INCOME) "Income logged" else "Expense logged"}: $resolvedTitle",
                    detail = "$sign$$formatted on $targetCardTitle",
                    time = "Just now",
                    read = false,
                    icon = if (kind == TransactionKind.INCOME) "arrow_downward" else "arrow_upward",
                    targetPage = PageId.DASHBOARD
                )
                dao.upsertNotification(notification.toEntity(createdAt = now))
            }
            bumpStreakIfNeeded()
        }
    }

    suspend fun transferBetweenWallets(
        fromCardId: String,
        toCardId: String,
        amount: Double,
        note: String
    ) {
        val cleanAmount = abs(amount)
        if (cleanAmount <= 0.0 || cleanAmount.isNaN() || fromCardId == toCardId) return

        val now = System.currentTimeMillis()
        val cards = dao.getCardsOnce()
        val fromCardEntity = cards.firstOrNull { it.id == fromCardId } ?: return
        val toCardEntity = cards.firstOrNull { it.id == toCardId } ?: return
        val fromCard = fromCardEntity.toDomain()
        val toCard = toCardEntity.toDomain()
        val settings = dao.getSettingsOnce()?.toDomain() ?: VynceDefaults.initialSettings

        val resolvedTitle = note.trim().ifEmpty { "Transfer to ${toCard.title}" }
        val newTx = TransactionItem(
            id = "t_$now",
            kind = TransactionKind.TRANSFER,
            title = resolvedTitle,
            subtitle = "${fromCard.title} → ${toCard.title}",
            amount = cleanAmount,
            category = SpendingCategory.SALARY_TRANSFERS,
            cardId = fromCard.id,
            toCardId = toCard.id,
            icon = "swap_horiz",
            timestamp = "Just now"
        )

        database.withTransaction {
            val nextFrom = max(0.0, ((fromCardEntity.balance - cleanAmount) * 100.0).roundToInt() / 100.0)
            val nextTo = ((toCardEntity.balance + cleanAmount) * 100.0).roundToInt() / 100.0
            dao.upsertCard(fromCardEntity.copy(balance = nextFrom))
            dao.upsertCard(toCardEntity.copy(balance = nextTo))
            dao.upsertTransaction(newTx.toEntity(createdAt = now))

            if (settings.transactionAlerts) {
                val formatted = String.format(Locale.US, "%.2f", cleanAmount)
                val notification = NotificationItem(
                    id = "n_$now",
                    title = "Wallet transfer completed",
                    detail = "$$formatted moved from ${fromCard.title} to ${toCard.title}",
                    time = "Just now",
                    read = false,
                    icon = "swap_horiz",
                    targetPage = PageId.WALLET
                )
                dao.upsertNotification(notification.toEntity(createdAt = now))
            }
            bumpStreakIfNeeded()
        }
    }

    suspend fun addWalletCard(
        type: WalletItemType,
        category: String,
        title: String,
        balance: Double,
        number: String,
        color: CardColorKey,
        icon: String,
        allocationGroup: AllocationGroup
    ): WalletCard {
        val now = System.currentTimeMillis()
        val existingCount = dao.getCardCount()
        val newCard = WalletCard(
            id = "c_$now",
            type = type,
            category = category,
            title = title.trim(),
            currency = "USD",
            balance = max(0.0, balance),
            number = number,
            change = "+0.0%",
            color = color,
            icon = icon,
            frozen = false,
            allocationGroup = allocationGroup
        )
        dao.upsertCard(newCard.toEntity(sortOrder = existingCount))
        bumpStreakIfNeeded()
        return newCard
    }

    suspend fun reorderCards(orderedIds: List<String>) {
        val current = dao.getCardsOnce().associateBy { it.id }
        val updated = orderedIds.mapIndexedNotNull { index, id ->
            current[id]?.copy(sortOrder = index)
        }
        if (updated.isNotEmpty()) {
            dao.upsertCards(updated)
        }
    }

    suspend fun toggleFreezeCard(cardId: String) {
        val cards = dao.getCardsOnce()
        val card = cards.firstOrNull { it.id == cardId } ?: return
        dao.upsertCard(card.copy(frozen = !card.frozen))
    }

    suspend fun topUpPot(potId: String, amount: Double) {
        val clean = abs(amount)
        if (clean <= 0.0 || clean.isNaN()) return
        val existing = dao.getPotById(potId) ?: return
        val nextSaved = ((existing.saved + clean) * 100.0).roundToInt() / 100.0
        database.withTransaction {
            dao.upsertPot(existing.copy(saved = nextSaved))
            bumpStreakIfNeeded()
        }
    }

    suspend fun createPot(
        name: String,
        goal: Double,
        targetDate: String,
        icon: String,
        accentColor: CardColorKey
    ) {
        val now = System.currentTimeMillis()
        val badgeColor = when (accentColor) {
            CardColorKey.CARD_MINT -> PotBadgeColor.MINT
            CardColorKey.CARD_SAND -> PotBadgeColor.SAND
            else -> PotBadgeColor.SECONDARY
        }
        val pot = SavingPot(
            id = "p_$now",
            name = name.trim(),
            targetDate = targetDate.trim().ifEmpty { "Target Dec 2027" },
            saved = 0.0,
            goal = max(1.0, goal),
            icon = icon,
            accentColor = accentColor,
            badgeColor = badgeColor,
            autoSaveEnabled = false,
            autoSaveMonthly = 100.0
        )
        dao.upsertPot(pot.toEntity(createdAt = now))
        bumpStreakIfNeeded()
    }

    suspend fun updatePotAutoSave(potId: String, enabled: Boolean, monthlyAmount: Double) {
        val existing = dao.getPotById(potId) ?: return
        dao.upsertPot(
            existing.copy(
                autoSaveEnabled = enabled,
                autoSaveMonthly = max(10.0, monthlyAmount)
            )
        )
    }

    suspend fun addDebt(
        kind: DebtKind,
        name: String,
        note: String,
        dueDate: String,
        amount: Double
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        val initials = computeInitials(cleanName)
        val now = System.currentTimeMillis()
        val debt = DebtRecord(
            id = "d_$now",
            kind = kind,
            name = cleanName,
            initials = initials,
            note = note.trim().ifEmpty { "Shared expense" },
            dueDate = dueDate.trim().ifEmpty { "Dec 30" },
            amount = abs(amount),
            paidAmount = 0.0,
            status = if (kind == DebtKind.PAYABLE) DebtStatus.SCHEDULED else DebtStatus.PENDING
        )
        dao.upsertDebt(debt.toEntity(createdAt = now))
        bumpStreakIfNeeded()
    }

    suspend fun payDebtInstallment(debtId: String, paymentAmount: Double) {
        val cleanPayment = abs(paymentAmount)
        if (cleanPayment <= 0.0 || cleanPayment.isNaN()) return
        val existing = dao.getDebtById(debtId) ?: return
        val nextPaid = min(
            existing.amount,
            ((existing.paidAmount + cleanPayment) * 100.0).roundToInt() / 100.0
        )
        val isNowSettled = nextPaid >= existing.amount - 0.005
        val nextStatus = if (isNowSettled) {
            DebtStatus.SETTLED.displayName
        } else if (existing.status == DebtStatus.SETTLED.displayName) {
            DebtStatus.PENDING.displayName
        } else {
            existing.status
        }
        database.withTransaction {
            dao.upsertDebt(
                existing.copy(
                    paidAmount = if (isNowSettled) existing.amount else nextPaid,
                    status = nextStatus
                )
            )
            bumpStreakIfNeeded()
        }
    }

    suspend fun settleDebt(debtId: String) {
        val existing = dao.getDebtById(debtId) ?: return
        val wasSettled = existing.status == DebtStatus.SETTLED.displayName
        val nextStatus = if (wasSettled) DebtStatus.PENDING.displayName else DebtStatus.SETTLED.displayName
        val nextPaid = if (wasSettled) 0.0 else existing.amount
        dao.upsertDebt(existing.copy(status = nextStatus, paidAmount = nextPaid))
    }

    suspend fun deleteDebt(debtId: String) {
        dao.deleteDebtById(debtId)
    }

    suspend fun updateProfile(
        name: String,
        username: String,
        email: String,
        phone: String,
        taxResidency: String
    ) {
        val currentEntity = dao.getProfileOnce() ?: VynceDefaults.initialProfile.toEntity()
        val currentDomain = currentEntity.toDomain()
        val cleanName = name.trim().ifEmpty { currentDomain.name }
        val cleanUsername = username.trim().lowercase(Locale.US).ifEmpty { currentDomain.username }
        val updatedDomain = currentDomain.copy(
            name = cleanName,
            username = cleanUsername,
            email = email.trim(),
            phone = phone.trim(),
            taxResidency = taxResidency.trim(),
            initials = computeInitials(cleanName)
        )
        dao.upsertProfile(
            updatedDomain.toEntity(
                pinHash = currentEntity.pinHash,
                pinSalt = currentEntity.pinSalt
            )
        )
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val current = dao.getSettingsOnce()?.toDomain() ?: VynceDefaults.initialSettings
        dao.upsertSettings(transform(current).toEntity())
    }

    suspend fun checkForGitHubUpdates(
        currentVersion: String,
        manual: Boolean
    ): UpdateCheckResult {
        val settings = dao.getSettingsOnce()?.toDomain() ?: VynceDefaults.initialSettings
        if (!manual && !settings.autoCheckUpdates) {
            return UpdateCheckResult.UpToDate(currentVersion)
        }
        val now = System.currentTimeMillis()
        if (!manual && now - settings.lastUpdateCheckMs < GitHubReleaseChecker.CHECK_INTERVAL_MS) {
            return UpdateCheckResult.UpToDate(currentVersion)
        }

        val result = GitHubReleaseChecker.checkLatestRelease(
            repoSlug = settings.githubRepo,
            currentVersion = currentVersion
        )

        if (result !is UpdateCheckResult.Unavailable) {
            dao.upsertSettings(settings.copy(lastUpdateCheckMs = now).toEntity())
        }

        if (result is UpdateCheckResult.UpdateAvailable) {
            val notifId = "n_update_${result.release.tagName}"
            if (dao.getNotificationById(notifId) == null) {
                val notification = NotificationItem(
                    id = notifId,
                    title = "Update available: ${result.release.tagName}",
                    detail = "${result.release.releaseName} is ready on GitHub. Choose Update now to install or Later to dismiss.",
                    time = "New release",
                    read = false,
                    icon = "system_update",
                    targetPage = PageId.SETTINGS,
                    actionUrl = result.release.releaseUrl,
                    actionLabel = "Update now"
                )
                dao.upsertNotification(notification.toEntity(createdAt = now))
            }
        }
        return result
    }

    suspend fun markAllNotificationsRead() {
        dao.markAllNotificationsRead()
    }

    suspend fun markNotificationRead(id: String) {
        dao.markNotificationRead(id)
    }

    suspend fun dismissNotification(id: String) {
        dao.deleteNotificationById(id)
    }

    suspend fun exportJson(): String {
        val snapshot = stateFlow.first()
        return json.encodeToString(snapshot)
    }

    suspend fun exportExcelBytes(): ByteArray {
        val snapshot = stateFlow.first()
        return ExcelWorkbookExporter.generateWorkbookBytes(snapshot)
    }

    companion object {
        private val WHITESPACE_REGEX = Regex("\\s+")
    }
}
