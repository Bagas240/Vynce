package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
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
import com.example.model.CurrencyCode
import com.example.model.CustomCategory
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
import com.example.nfc.EmoneyIssuer
import com.example.nfc.EmoneyScanResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

data class EmoneySyncOutcome(
    val card: WalletCard,
    val createdNew: Boolean,
    val scanResult: EmoneyScanResult
)

class VynceRepository(
    private val database: VynceDatabase,
    private val appContext: Context? = null
) {
    private val dao = database.vynceDao()
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val initMutex = Mutex()
    private val _streakCelebrations = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    val streakCelebrations: SharedFlow<Int> = _streakCelebrations.asSharedFlow()

    @Volatile
    private var initialized = false

    val stateFlow: Flow<VyncePersistedState> = combine(
        dao.observeCards().map { list -> list.map { it.toDomain() } }.distinctUntilChanged(),
        dao.observeTransactions().map { list -> list.map { it.toDomain() } }.distinctUntilChanged(),
        dao.observePots().map { list -> list.map { it.toDomain() } }.distinctUntilChanged(),
        dao.observeDebts().map { list -> list.map { it.toDomain() } }.distinctUntilChanged(),
        dao.observeProfile().map { it?.toDomain() ?: VynceDefaults.initialProfile }.distinctUntilChanged(),
        dao.observeSettings().map { it?.toDomain() ?: VynceDefaults.initialSettings }.distinctUntilChanged(),
        dao.observeNotifications().map { list -> list.map { it.toDomain() } }.distinctUntilChanged(),
        dao.observeCustomCategories().map { list -> list.map { it.toDomain() } }.distinctUntilChanged()
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        VyncePersistedState(
            cards = values[0] as List<WalletCard>,
            transactions = values[1] as List<TransactionItem>,
            savingsPots = values[2] as List<SavingPot>,
            debts = values[3] as List<DebtRecord>,
            profile = values[4] as UserProfile,
            settings = values[5] as AppSettings,
            notifications = values[6] as List<NotificationItem>,
            customCategories = values[7] as List<CustomCategory>
        )
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    suspend fun ensureInitialized() {
        if (initialized) return
        initMutex.withLock {
            if (initialized) return
            database.withTransaction {
                if (dao.getProfileOnce() == null) {
                    dao.upsertProfile(VynceDefaults.initialProfile.toEntity())
                }
                val existingSettings = dao.getSettingsOnce()
                if (existingSettings == null) {
                    dao.upsertSettings(VynceDefaults.initialSettings.toEntity())
                } else {
                    val cleanedRepo = GitHubReleaseChecker.cleanRepoSlug(existingSettings.githubRepo)
                    if (cleanedRepo.equals("Bagas240/hhhhhhhhhhhhhhh", ignoreCase = true) ||
                        cleanedRepo.isBlank() ||
                        !cleanedRepo.contains("/")
                    ) {
                        dao.upsertSettings(existingSettings.copy(githubRepo = AppSettings.DEFAULT_GITHUB_REPO))
                    } else if (cleanedRepo != existingSettings.githubRepo) {
                        dao.upsertSettings(existingSettings.copy(githubRepo = cleanedRepo))
                    }
                }
                val existingCards = dao.getCardsOnce().map { it.toDomain() }
                if (existingCards.none {
                        it.id == VynceDefaults.DEFAULT_EMONEY_CARD_ID ||
                            it.category.equals("E-Money", ignoreCase = true) ||
                            it.category.equals("E-Money NFC", ignoreCase = true)
                    }
                ) {
                    dao.upsertCard(VynceDefaults.defaultEmoneyCard.toEntity(sortOrder = 0))
                }
            }
            initialized = true
        }
    }

    suspend fun eraseAllData() {
        VaultCrypto.clearSessionCache()
        initMutex.withLock {
            database.withTransaction {
                dao.clearCards()
                dao.clearTransactions()
                dao.clearPots()
                dao.clearDebts()
                dao.clearNotifications()
                dao.clearCustomCategories()
                dao.upsertProfile(VynceDefaults.initialProfile.toEntity())
                dao.upsertSettings(VynceDefaults.initialSettings.toEntity())
                dao.upsertCard(VynceDefaults.defaultEmoneyCard.toEntity(sortOrder = 0))
            }
            initialized = true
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

    private fun round2(value: Double): Double =
        if (value.isFinite()) round(value * 1_000_000.0) / 1_000_000.0 else 0.0

    private fun formatNotificationMoney(amountUsd: Double, currency: CurrencyCode): String {
        val converted = currency.fromUsdBase(abs(amountUsd))
        val formatted = if (currency == CurrencyCode.IDR) {
            zeroDecimalFormatter.get()?.format(converted) ?: String.format(Locale.US, "%.0f", converted)
        } else {
            twoDecimalFormatter.get()?.format(converted) ?: String.format(Locale.US, "%.2f", converted)
        }
        return "${currency.symbol}$formatted"
    }

    private fun uniqueId(prefix: String, now: Long): String =
        "${prefix}_${now}_${UUID.randomUUID().toString().take(6)}"

    suspend fun completeOnboarding(
        name: String,
        username: String,
        pin: String,
        preferredCurrency: CurrencyCode = CurrencyCode.IDR
    ) {
        val cleanName = name.trim()
        val cleanUsername = username.trim().trimStart('@').lowercase(Locale.US)
        if (cleanName.isEmpty() || cleanUsername.isEmpty() || pin.length < 4) return

        val (salt, hashBase64) = withContext(Dispatchers.Default) {
            val s = VaultCrypto.generateSaltBase64()
            val h = VaultCrypto.hashPin(pin, s)
            s to h
        }
        val today = LocalDate.now().toString()
        database.withTransaction {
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
            val currentSettings = dao.getSettingsOnce()?.toDomain() ?: VynceDefaults.initialSettings
            dao.upsertSettings(currentSettings.copy(primaryCurrency = preferredCurrency).toEntity())
            if (dao.getCardCount() == 0) {
                dao.upsertCard(VynceDefaults.defaultEmoneyCard.toEntity(sortOrder = 0))
            }
        }
        _streakCelebrations.tryEmit(1)
    }

    suspend fun verifyPin(pin: String): Boolean {
        val entity = dao.getProfileOnce() ?: return false
        if (!entity.onboarded) return false
        val matched = withContext(Dispatchers.Default) {
            VaultCrypto.verifyPin(pin, entity.pinHash, entity.pinSalt)
        }
        if (matched) {
            bumpStreakIfNeeded()?.let { days ->
                _streakCelebrations.tryEmit(days)
            }
        }
        return matched
    }

    suspend fun verifyRecoveryUsername(username: String): Boolean {
        val entity = dao.getProfileOnce() ?: return false
        val domain = entity.toDomain()
        val entered = username.trim().trimStart('@')
        return domain.onboarded && entered.isNotEmpty() && domain.username.equals(entered, ignoreCase = true)
    }

    suspend fun resetPinWithUsername(username: String, newPin: String): Boolean {
        val entered = username.trim().trimStart('@')
        if (entered.isEmpty() || newPin.length < 4) return false
        val (salt, hashBase64) = withContext(Dispatchers.Default) {
            val s = VaultCrypto.generateSaltBase64()
            val h = VaultCrypto.hashPin(newPin, s)
            s to h
        }
        return database.withTransaction {
            val entity = dao.getProfileOnce() ?: return@withTransaction false
            val domain = entity.toDomain()
            if (!domain.onboarded || !domain.username.equals(entered, ignoreCase = true)) {
                return@withTransaction false
            }
            dao.upsertProfile(entity.copy(pinHash = hashBase64, pinSalt = salt))
            true
        }
    }

    private suspend fun bumpStreakIfNeeded(): Int? {
        val today = LocalDate.now()
        val todayStr = today.toString()
        val current = dao.getProfileOnce() ?: return null
        val domain = current.toDomain()
        if (!domain.onboarded) return null
        if (domain.lastActiveDate != todayStr) {
            val lastDate = runCatching { LocalDate.parse(domain.lastActiveDate) }.getOrNull()
            val nextDays = if (lastDate == today.minusDays(1)) {
                max(1, domain.streakDays) + 1
            } else {
                1
            }
            dao.upsertProfile(
                current.copy(
                    streakDays = nextDays,
                    lastActiveDate = VaultCrypto.encrypt(todayStr)
                )
            )
            val now = System.currentTimeMillis()
            val dayLabel = if (nextDays == 1) "1 hari" else "$nextDays hari"
            val milestoneNotif = NotificationItem(
                id = uniqueId("n_streak", now),
                title = "Yey, selamat! Streak $dayLabel!",
                detail = if (nextDays in setOf(2, 3, 5, 7, 10, 14, 21, 30, 45)) {
                    "Mantap! Karakter streak kamu naik level ke tier baru di hari ke-$nextDays."
                } else {
                    "Streak kamu tetap menyala hari ini ($dayLabel berturut-turut)."
                },
                time = "Baru saja",
                read = false,
                icon = "flame",
                targetPage = PageId.DASHBOARD
            )
            dao.upsertNotification(milestoneNotif.toEntity(createdAt = now))
            return nextDays
        }
        return null
    }

    suspend fun addCustomCategory(
        kind: TransactionKind,
        name: String,
        icon: String = "label"
    ): CustomCategory? {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || kind == TransactionKind.TRANSFER) return null
        val defaultClash = SpendingCategory.entries.any { it.displayName.equals(cleanName, ignoreCase = true) }
        if (defaultClash) return null

        val now = System.currentTimeMillis()
        return database.withTransaction {
            val existing = dao.getCustomCategoriesOnce().map { it.toDomain() }
            val duplicate = existing.firstOrNull {
                it.kind == kind && it.name.equals(cleanName, ignoreCase = true)
            }
            if (duplicate != null) return@withTransaction duplicate
            val created = CustomCategory(
                id = uniqueId("cat", now),
                kind = kind,
                name = cleanName,
                icon = icon.ifBlank { "label" }
            )
            dao.upsertCustomCategory(created.toEntity(createdAt = now))
            created
        }
    }

    suspend fun deleteCustomCategory(categoryId: String) {
        dao.deleteCustomCategoryById(categoryId)
    }

    suspend fun addTransaction(
        kind: TransactionKind,
        amount: Double,
        title: String,
        category: SpendingCategory,
        cardId: String,
        customCategory: String? = null
    ) {
        if (!amount.isFinite()) return
        val cleanAmount = round2(abs(amount))
        if (!cleanAmount.isFinite() || cleanAmount <= 0.0) return

        val now = System.currentTimeMillis()
        val cleanCustom = customCategory?.trim()?.takeIf { it.isNotEmpty() }
        val icon = if (cleanCustom != null) {
            "label"
        } else {
            when (category) {
                SpendingCategory.HOUSING_UTILITIES -> "home_work"
                SpendingCategory.GROCERIES_DINING -> "shopping_bag"
                SpendingCategory.TRAVEL_TRANSIT -> "train"
                SpendingCategory.SUBSCRIPTIONS -> "credit_card"
                SpendingCategory.COFFEE_LEISURE -> "local_cafe"
                SpendingCategory.SALARY_TRANSFERS -> "account_balance"
                SpendingCategory.DIVIDENDS -> "trending_up"
            }
        }

        val resolvedTitle = title.trim().ifEmpty {
            if (kind == TransactionKind.INCOME) cleanCustom ?: "Incoming deposit"
            else cleanCustom ?: "Card expense"
        }

        database.withTransaction {
            val cards = dao.getCardsOnce()
            val targetCardEntity = cards.firstOrNull { it.id == cardId } ?: cards.firstOrNull() ?: return@withTransaction null
            val targetCardDomain = targetCardEntity.toDomain()
            val targetCardTitle = targetCardDomain.title
            val targetCardId = targetCardEntity.id

            val newTx = TransactionItem(
                id = uniqueId("t", now),
                kind = kind,
                title = resolvedTitle,
                subtitle = "${cleanCustom ?: category.displayName} · $targetCardTitle",
                amount = cleanAmount,
                category = category,
                cardId = targetCardId,
                icon = icon,
                timestamp = formatShortTxTimestamp(now),
                customCategory = cleanCustom,
                createdAtMillis = now
            )

            val settings = dao.getSettingsOnce()?.toDomain() ?: VynceDefaults.initialSettings
            val delta = if (kind == TransactionKind.INCOME) cleanAmount else -cleanAmount
            val nextBalance = max(0.0, round2(targetCardEntity.balance + delta))
            dao.upsertCard(targetCardEntity.copy(balance = nextBalance))
            dao.upsertTransaction(newTx.toEntity(createdAt = now))

            if (settings.transactionAlerts) {
                val sign = if (kind == TransactionKind.INCOME) "+" else "-"
                val formatted = formatNotificationMoney(cleanAmount, settings.primaryCurrency)
                val notification = NotificationItem(
                    id = uniqueId("n", now),
                    title = "${if (kind == TransactionKind.INCOME) "Income logged" else "Expense logged"}: $resolvedTitle",
                    detail = "$sign$formatted on $targetCardTitle",
                    time = "Just now",
                    read = false,
                    icon = if (kind == TransactionKind.INCOME) "arrow_downward" else "arrow_upward",
                    targetPage = PageId.DASHBOARD
                )
                dao.upsertNotification(notification.toEntity(createdAt = now))
            }
            bumpStreakIfNeeded()
        }?.let { _streakCelebrations.tryEmit(it) }
    }

    suspend fun transferBetweenWallets(
        fromCardId: String,
        toCardId: String,
        amount: Double,
        note: String
    ) {
        if (!amount.isFinite() || fromCardId == toCardId) return
        val cleanAmount = round2(abs(amount))
        if (!cleanAmount.isFinite() || cleanAmount <= 0.0) return

        val now = System.currentTimeMillis()
        database.withTransaction {
            val cards = dao.getCardsOnce()
            val fromCardEntity = cards.firstOrNull { it.id == fromCardId } ?: return@withTransaction null
            val toCardEntity = cards.firstOrNull { it.id == toCardId } ?: return@withTransaction null
            val fromCard = fromCardEntity.toDomain()
            val toCard = toCardEntity.toDomain()
            val settings = dao.getSettingsOnce()?.toDomain() ?: VynceDefaults.initialSettings

            val resolvedTitle = note.trim().ifEmpty { "Transfer to ${toCard.title}" }
            val newTx = TransactionItem(
                id = uniqueId("t", now),
                kind = TransactionKind.TRANSFER,
                title = resolvedTitle,
                subtitle = "${fromCard.title} → ${toCard.title}",
                amount = cleanAmount,
                category = SpendingCategory.SALARY_TRANSFERS,
                cardId = fromCard.id,
                toCardId = toCard.id,
                icon = "swap_horiz",
                timestamp = formatShortTxTimestamp(now),
                createdAtMillis = now
            )

            val nextFrom = max(0.0, round2(fromCardEntity.balance - cleanAmount))
            val nextTo = round2(toCardEntity.balance + cleanAmount)
            dao.upsertCard(fromCardEntity.copy(balance = nextFrom))
            dao.upsertCard(toCardEntity.copy(balance = nextTo))
            dao.upsertTransaction(newTx.toEntity(createdAt = now))

            if (settings.transactionAlerts) {
                val formatted = formatNotificationMoney(cleanAmount, settings.primaryCurrency)
                val notification = NotificationItem(
                    id = uniqueId("n", now),
                    title = "Wallet transfer completed",
                    detail = "$formatted moved from ${fromCard.title} to ${toCard.title}",
                    time = "Just now",
                    read = false,
                    icon = "swap_horiz",
                    targetPage = PageId.WALLET
                )
                dao.upsertNotification(notification.toEntity(createdAt = now))
            }
            bumpStreakIfNeeded()
        }?.let { _streakCelebrations.tryEmit(it) }
    }

    suspend fun updateTransaction(
        txId: String,
        kind: TransactionKind,
        amount: Double,
        title: String,
        category: SpendingCategory,
        cardId: String,
        toCardId: String?,
        customCategory: String?
    ): Boolean {
        if (!amount.isFinite()) return false
        val cleanAmount = round2(abs(amount))
        if (!cleanAmount.isFinite() || cleanAmount <= 0.0) return false
        if (kind == TransactionKind.TRANSFER && (toCardId.isNullOrBlank() || cardId == toCardId)) return false

        val now = System.currentTimeMillis()
        return database.withTransaction {
            val existingEntity = dao.getTransactionById(txId) ?: return@withTransaction false
            val existingDomain = existingEntity.toDomain()
            if (!existingDomain.isEditableAt(now)) {
                return@withTransaction false
            }

            val cardEntities = dao.getCardsOnce()
            val domainCards = cardEntities.map { it.toDomain() }
            val sourceCard = domainCards.firstOrNull { it.id == cardId } ?: return@withTransaction false
            val targetToCard = if (kind == TransactionKind.TRANSFER) {
                domainCards.firstOrNull { it.id == toCardId } ?: return@withTransaction false
            } else null

            val cleanCustom = if (kind == TransactionKind.TRANSFER) null else customCategory?.trim()?.takeIf { it.isNotEmpty() }
            val resolvedCategory = if (kind == TransactionKind.TRANSFER) SpendingCategory.SALARY_TRANSFERS else category
            val resolvedIcon = when {
                kind == TransactionKind.TRANSFER -> "swap_horiz"
                cleanCustom != null -> "label"
                else -> when (resolvedCategory) {
                    SpendingCategory.HOUSING_UTILITIES -> "home_work"
                    SpendingCategory.GROCERIES_DINING -> "shopping_bag"
                    SpendingCategory.TRAVEL_TRANSIT -> "train"
                    SpendingCategory.SUBSCRIPTIONS -> "credit_card"
                    SpendingCategory.COFFEE_LEISURE -> "local_cafe"
                    SpendingCategory.SALARY_TRANSFERS -> "account_balance"
                    SpendingCategory.DIVIDENDS -> "trending_up"
                }
            }
            val resolvedTitle = title.trim().ifEmpty {
                when (kind) {
                    TransactionKind.INCOME -> cleanCustom ?: "Incoming deposit"
                    TransactionKind.EXPENSE -> cleanCustom ?: "Card expense"
                    TransactionKind.TRANSFER -> "Transfer to ${targetToCard?.title.orEmpty()}"
                }
            }
            val resolvedSubtitle = if (kind == TransactionKind.TRANSFER) {
                "${sourceCard.title} → ${targetToCard?.title.orEmpty()}"
            } else {
                "${cleanCustom ?: resolvedCategory.displayName} · ${sourceCard.title}"
            }

            val updatedTx = existingDomain.copy(
                kind = kind,
                title = resolvedTitle,
                subtitle = resolvedSubtitle,
                amount = cleanAmount,
                category = resolvedCategory,
                cardId = sourceCard.id,
                toCardId = targetToCard?.id,
                icon = resolvedIcon,
                customCategory = cleanCustom
            )

            val reconciledBalances = reconcileCardBalancesForUpdate(
                cards = domainCards,
                oldTx = existingDomain,
                newTx = updatedTx
            )
            val modifiedEntities = cardEntities.mapNotNull { entity ->
                val nextBal = reconciledBalances[entity.id]
                if (nextBal != null && abs(nextBal - entity.balance) > 0.0000001) {
                    entity.copy(balance = nextBal)
                } else null
            }
            if (modifiedEntities.isNotEmpty()) {
                dao.upsertCards(modifiedEntities)
            }
            // Preserve original createdAt & timestamp so day/date remain locked
            dao.upsertTransaction(updatedTx.toEntity(createdAt = existingEntity.createdAt))
            true
        }
    }

    suspend fun deleteTransaction(txId: String): Boolean {
        return database.withTransaction {
            val existingEntity = dao.getTransactionById(txId) ?: return@withTransaction false
            val existingDomain = existingEntity.toDomain()
            val cardEntities = dao.getCardsOnce()
            val domainCards = cardEntities.map { it.toDomain() }
            val reconciledBalances = reconcileCardBalancesForDelete(domainCards, existingDomain)
            val modifiedEntities = cardEntities.mapNotNull { entity ->
                val nextBal = reconciledBalances[entity.id]
                if (nextBal != null && abs(nextBal - entity.balance) > 0.0000001) {
                    entity.copy(balance = nextBal)
                } else null
            }
            if (modifiedEntities.isNotEmpty()) {
                dao.upsertCards(modifiedEntities)
            }
            dao.deleteTransactionById(txId)
            true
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
        allocationGroup: AllocationGroup,
        currency: String = "IDR",
        customImagePath: String = "",
        customColorHex: String = ""
    ): WalletCard {
        val now = System.currentTimeMillis()
        val safeBalance = if (balance.isFinite()) max(0.0, round2(balance)) else 0.0
        val newCard = WalletCard(
            id = uniqueId("c", now),
            type = type,
            category = category,
            title = title.trim().ifEmpty { "Wallet" },
            currency = currency,
            balance = safeBalance,
            number = number.trim(),
            nfcUidHex = "",
            change = "+0.0%",
            color = color,
            icon = icon,
            frozen = false,
            allocationGroup = allocationGroup,
            customImagePath = customImagePath,
            customColorHex = customColorHex
        )
        val bumpedDays = database.withTransaction {
            val existingCount = dao.getCardCount()
            dao.upsertCard(newCard.toEntity(sortOrder = existingCount))
            bumpStreakIfNeeded()
        }
        bumpedDays?.let { _streakCelebrations.tryEmit(it) }
        return newCard
    }

    suspend fun updateWalletCardArtwork(cardId: String, newImagePath: String): String? {
        return database.withTransaction {
            val cards = dao.getCardsOnce()
            val entity = cards.firstOrNull { it.id == cardId } ?: return@withTransaction null
            val previousPath = VaultCrypto.decrypt(entity.customImagePath)
            val encodedPath = if (newImagePath.isBlank()) "" else VaultCrypto.encrypt(newImagePath)
            dao.upsertCard(entity.copy(customImagePath = encodedPath))
            previousPath.takeIf { it.isNotBlank() && it != newImagePath }
        }
    }

    suspend fun updateWalletCard(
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
    ): String? {
        val safeBalance = if (balance.isFinite()) max(0.0, round2(balance)) else 0.0
        return database.withTransaction {
            val cards = dao.getCardsOnce()
            val entity = cards.firstOrNull { it.id == cardId } ?: return@withTransaction null
            val existing = entity.toDomain()
            val updated = existing.copy(
                type = type,
                category = category.trim().ifEmpty { existing.category },
                title = title.trim().ifEmpty { existing.title },
                currency = currency.trim().ifEmpty { existing.currency },
                balance = safeBalance,
                number = number.trim(),
                color = color,
                icon = icon.ifBlank { existing.icon },
                allocationGroup = allocationGroup,
                customImagePath = customImagePath,
                customColorHex = customColorHex.trim()
            )
            dao.upsertCard(updated.toEntity(sortOrder = entity.sortOrder))
            existing.customImagePath.takeIf { it.isNotBlank() && it != customImagePath }
        }
    }

    suspend fun deleteWalletCard(cardId: String): String? {
        return database.withTransaction {
            val cards = dao.getCardsOnce()
            val entity = cards.firstOrNull { it.id == cardId } ?: return@withTransaction null
            val imagePath = VaultCrypto.decrypt(entity.customImagePath)
            dao.deleteCardById(cardId)
            imagePath.takeIf { it.isNotBlank() }
        }
    }

    suspend fun syncNfcEmoneyScan(scanResult: EmoneyScanResult): EmoneySyncOutcome {
        val now = System.currentTimeMillis()
        return database.withTransaction {
            val existingEntities = dao.getCardsOnce()
            val existingDomains = existingEntities.map { it.toDomain() }
            val outcome = resolveEmoneyCardSync(
                existingCards = existingDomains,
                scanResult = scanResult,
                nowMs = now
            )

            // Persist the created/updated card & place it at front of wallet deck for immediate visibility
            val targetSortOrder = if (outcome.createdNew) 0 else {
                existingEntities.firstOrNull { it.id == outcome.card.id }?.sortOrder ?: 0
            }
            if (outcome.createdNew) {
                val shifted = existingEntities.map { it.copy(sortOrder = it.sortOrder + 1) }
                if (shifted.isNotEmpty()) {
                    dao.upsertCards(shifted)
                }
            }
            dao.upsertCard(outcome.card.toEntity(sortOrder = targetSortOrder))

            val latestTx = scanResult.lastTransactions.firstOrNull()
            if (latestTx != null && latestTx.amountIdr > 0L) {
                val txAmountUsd = round2(CurrencyCode.IDR.toUsdBase(latestTx.amountIdr.toDouble()))
                val txKind = if (latestTx.typeLabel.contains("Top Up", ignoreCase = true)) {
                    TransactionKind.INCOME
                } else {
                    TransactionKind.EXPENSE
                }
                val existingCardTxs = dao.getRecentTransactionsForCard(outcome.card.id)
                val alreadyLogged = existingCardTxs.any {
                    val domain = it.toDomain()
                    domain.title == latestTx.typeLabel &&
                        abs(domain.amount - txAmountUsd) < 0.001 &&
                        domain.timestamp == latestTx.dateLabel
                }
                if (!alreadyLogged) {
                    val tx = TransactionItem(
                        id = uniqueId("t", now),
                        kind = txKind,
                        title = latestTx.typeLabel,
                        subtitle = "${scanResult.issuer.displayName} · ${latestTx.detail}",
                        amount = txAmountUsd,
                        category = if (txKind == TransactionKind.INCOME) {
                            SpendingCategory.SALARY_TRANSFERS
                        } else {
                            SpendingCategory.TRAVEL_TRANSIT
                        },
                        cardId = outcome.card.id,
                        icon = "contactless",
                        timestamp = latestTx.dateLabel
                    )
                    dao.upsertTransaction(tx.toEntity(createdAt = now))
                }
            }

            val settings = dao.getSettingsOnce()?.toDomain() ?: VynceDefaults.initialSettings
            if (settings.transactionAlerts) {
                val balLabel = scanResult.balanceIdr?.let {
                    formatNotificationMoney(CurrencyCode.IDR.toUsdBase(it.toDouble()), CurrencyCode.IDR)
                } ?: "Terdeteksi"
                val txNote = latestTx?.let { " · ${it.typeLabel}" } ?: ""
                val notification = NotificationItem(
                    id = uniqueId("n_nfc", now),
                    title = "${scanResult.issuer.displayName} ${if (outcome.createdNew) "ditambahkan" else "diperbarui"}",
                    detail = "$balLabel$txNote (${scanResult.cardNumber})",
                    time = "Just now",
                    read = false,
                    icon = "contactless",
                    targetPage = PageId.WALLET
                )
                dao.upsertNotification(notification.toEntity(createdAt = now))
            }

            val bumpedDays = bumpStreakIfNeeded()
            outcome to bumpedDays
        }.let { (outcome, bumpedDays) ->
            bumpedDays?.let { _streakCelebrations.tryEmit(it) }
            outcome
        }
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
        database.withTransaction {
            val cards = dao.getCardsOnce()
            val card = cards.firstOrNull { it.id == cardId } ?: return@withTransaction
            dao.upsertCard(card.copy(frozen = !card.frozen))
        }
    }

    suspend fun topUpPot(potId: String, amount: Double) {
        if (!amount.isFinite()) return
        val clean = round2(abs(amount))
        if (!clean.isFinite() || clean <= 0.0) return
        database.withTransaction {
            val existing = dao.getPotById(potId) ?: return@withTransaction null
            val nextSaved = round2(existing.saved + clean)
            dao.upsertPot(existing.copy(saved = nextSaved))
            bumpStreakIfNeeded()
        }?.let { _streakCelebrations.tryEmit(it) }
    }

    suspend fun createPot(
        name: String,
        goal: Double,
        targetDate: String,
        icon: String,
        accentColor: CardColorKey
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        val safeGoal = if (goal.isFinite()) max(1.0, round2(goal)) else 1.0
        val now = System.currentTimeMillis()
        val badgeColor = when (accentColor) {
            CardColorKey.CARD_MINT -> PotBadgeColor.MINT
            CardColorKey.CARD_SAND -> PotBadgeColor.SAND
            else -> PotBadgeColor.SECONDARY
        }
        val pot = SavingPot(
            id = uniqueId("p", now),
            name = cleanName,
            targetDate = targetDate.trim().ifEmpty { "Target Dec 2027" },
            saved = 0.0,
            goal = safeGoal,
            icon = icon,
            accentColor = accentColor,
            badgeColor = badgeColor,
            autoSaveEnabled = false,
            autoSaveMonthly = 100.0
        )
        database.withTransaction {
            dao.upsertPot(pot.toEntity(createdAt = now))
            bumpStreakIfNeeded()
        }?.let { _streakCelebrations.tryEmit(it) }
    }

    suspend fun updatePotAutoSave(potId: String, enabled: Boolean, monthlyAmount: Double) {
        val safeMonthly = if (monthlyAmount.isFinite()) max(10.0, round2(monthlyAmount)) else 100.0
        database.withTransaction {
            val existing = dao.getPotById(potId) ?: return@withTransaction
            dao.upsertPot(
                existing.copy(
                    autoSaveEnabled = enabled,
                    autoSaveMonthly = safeMonthly
                )
            )
        }
    }

    suspend fun addDebt(
        kind: DebtKind,
        name: String,
        note: String,
        dueDate: String,
        amount: Double
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || !amount.isFinite()) return
        val safeAmount = round2(abs(amount))
        if (!safeAmount.isFinite() || safeAmount <= 0.0) return
        val initials = computeInitials(cleanName)
        val now = System.currentTimeMillis()
        val debt = DebtRecord(
            id = uniqueId("d", now),
            kind = kind,
            name = cleanName,
            initials = initials,
            note = note.trim().ifEmpty { "Shared expense" },
            dueDate = dueDate.trim().ifEmpty { "Dec 30" },
            amount = safeAmount,
            paidAmount = 0.0,
            status = if (kind == DebtKind.PAYABLE) DebtStatus.SCHEDULED else DebtStatus.PENDING
        )
        database.withTransaction {
            dao.upsertDebt(debt.toEntity(createdAt = now))
            bumpStreakIfNeeded()
        }?.let { _streakCelebrations.tryEmit(it) }
    }

    suspend fun payDebtInstallment(debtId: String, paymentAmount: Double) {
        if (!paymentAmount.isFinite()) return
        val cleanPayment = round2(abs(paymentAmount))
        if (!cleanPayment.isFinite() || cleanPayment <= 0.0) return
        database.withTransaction {
            val existing = dao.getDebtById(debtId) ?: return@withTransaction null
            val nextPaid = min(existing.amount, round2(existing.paidAmount + cleanPayment))
            val isNowSettled = nextPaid >= existing.amount - 0.005
            val nextStatus = if (isNowSettled) {
                DebtStatus.SETTLED.displayName
            } else if (existing.status == DebtStatus.SETTLED.displayName) {
                DebtStatus.PENDING.displayName
            } else {
                existing.status
            }
            dao.upsertDebt(
                existing.copy(
                    paidAmount = if (isNowSettled) existing.amount else nextPaid,
                    status = nextStatus
                )
            )
            bumpStreakIfNeeded()
        }?.let { _streakCelebrations.tryEmit(it) }
    }

    suspend fun settleDebt(debtId: String) {
        database.withTransaction {
            val existing = dao.getDebtById(debtId) ?: return@withTransaction
            val wasSettled = existing.status == DebtStatus.SETTLED.displayName
            val nextStatus = if (wasSettled) DebtStatus.PENDING.displayName else DebtStatus.SETTLED.displayName
            val nextPaid = if (wasSettled) 0.0 else existing.amount
            dao.upsertDebt(existing.copy(status = nextStatus, paidAmount = nextPaid))
        }
    }

    suspend fun deleteDebt(debtId: String) {
        dao.deleteDebtById(debtId)
    }

    suspend fun updateProfile(
        name: String,
        username: String
    ) {
        database.withTransaction {
            val currentEntity = dao.getProfileOnce() ?: VynceDefaults.initialProfile.toEntity()
            val currentDomain = currentEntity.toDomain()
            val cleanName = name.trim().ifEmpty { currentDomain.name }
            val cleanUsername = username.trim().lowercase(Locale.US).ifEmpty { currentDomain.username }
            val updatedDomain = currentDomain.copy(
                name = cleanName,
                username = cleanUsername,
                initials = computeInitials(cleanName)
            )
            dao.upsertProfile(
                updatedDomain.toEntity(
                    pinHash = currentEntity.pinHash,
                    pinSalt = currentEntity.pinSalt
                )
            )
        }
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        database.withTransaction {
            val current = dao.getSettingsOnce()?.toDomain() ?: VynceDefaults.initialSettings
            dao.upsertSettings(transform(current).toEntity())
        }
    }

    suspend fun checkForGitHubUpdates(
        currentVersion: String,
        manual: Boolean,
        bypassInterval: Boolean = false
    ): UpdateCheckResult {
        val settings = dao.getSettingsOnce()?.toDomain() ?: VynceDefaults.initialSettings
        if (!manual && !settings.autoCheckUpdates) {
            return UpdateCheckResult.UpToDate(currentVersion)
        }
        val now = System.currentTimeMillis()
        if (!manual &&
            !bypassInterval &&
            settings.lastUpdateCheckMs in 1..now &&
            now - settings.lastUpdateCheckMs < GitHubReleaseChecker.CHECK_INTERVAL_MS
        ) {
            return UpdateCheckResult.UpToDate(currentVersion)
        }

        if (appContext != null) {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            if (cm != null) {
                val activeNetwork = cm.activeNetwork
                val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
                if (caps == null || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                    return UpdateCheckResult.Unavailable("Offline — tidak ada koneksi internet.")
                }
                if (!manual &&
                    cm.isActiveNetworkMetered &&
                    cm.restrictBackgroundStatus == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
                ) {
                    return UpdateCheckResult.UpToDate(currentVersion)
                }
            }
        }

        val targetRepo = GitHubReleaseChecker.cleanRepoSlug(settings.githubRepo)
            .ifBlank { AppSettings.DEFAULT_GITHUB_REPO }

        val result = GitHubReleaseChecker.checkLatestRelease(
            repoSlug = targetRepo,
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

    suspend fun exportJson(): String = withContext(Dispatchers.Default) {
        val snapshot = stateFlow.first()
        json.encodeToString(snapshot)
    }

    suspend fun importJson(rawJson: String): Result<Int> = withContext(Dispatchers.Default) {
        runCatching {
            val trimmed = rawJson.trim()
            require(trimmed.isNotEmpty()) { "File backup kosong." }
            require(trimmed.length <= 25_000_000) { "Ukuran file backup melebihi batas aman." }
            val parsed = parseBackupJson(trimmed)
            require(parsed.cards.size <= 500) { "Terlalu banyak kartu pada file backup." }
            require(parsed.transactions.size <= 50_000) { "Terlalu banyak transaksi pada file backup." }

            val now = System.currentTimeMillis()
            val normalizedCards = parsed.cards.map { card ->
                card.copy(
                    category = if (card.category.equals("E-Money NFC", ignoreCase = true)) "E-Money" else card.category,
                    title = if (card.title.equals("E-Money NFC", ignoreCase = true)) "E-Money" else card.title,
                    balance = if (card.balance.isFinite()) max(0.0, round2(card.balance)) else 0.0
                )
            }
            val normalizedSettings = parsed.settings.copy(
                githubRepo = parsed.settings.githubRepo.takeIf {
                    it.isNotBlank() && !it.equals("Bagas240/hhhhhhhhhhhhhhh", ignoreCase = true)
                } ?: AppSettings.DEFAULT_GITHUB_REPO
            )

            database.withTransaction {
                val existingProfile = dao.getProfileOnce()
                dao.clearCards()
                dao.clearTransactions()
                dao.clearPots()
                dao.clearDebts()
                dao.clearNotifications()
                dao.clearCustomCategories()

                if (normalizedCards.isEmpty()) {
                    dao.upsertCard(VynceDefaults.defaultEmoneyCard.toEntity(sortOrder = 0))
                } else {
                    dao.upsertCards(normalizedCards.mapIndexed { idx, card -> card.toEntity(sortOrder = idx) })
                }

                if (parsed.transactions.isNotEmpty()) {
                    dao.upsertTransactions(
                        parsed.transactions.mapIndexed { idx, tx ->
                            tx.toEntity(createdAt = now - idx)
                        }
                    )
                }
                if (parsed.savingsPots.isNotEmpty()) {
                    dao.upsertPots(
                        parsed.savingsPots.mapIndexed { idx, pot ->
                            pot.toEntity(createdAt = now - idx)
                        }
                    )
                }
                if (parsed.debts.isNotEmpty()) {
                    dao.upsertDebts(
                        parsed.debts.mapIndexed { idx, debt ->
                            debt.toEntity(createdAt = now - idx)
                        }
                    )
                }
                if (parsed.notifications.isNotEmpty()) {
                    dao.upsertNotifications(
                        parsed.notifications.mapIndexed { idx, notif ->
                            notif.toEntity(createdAt = now - idx)
                        }
                    )
                }
                if (parsed.customCategories.isNotEmpty()) {
                    dao.upsertCustomCategories(
                        parsed.customCategories.mapIndexed { idx, cat ->
                            cat.toEntity(createdAt = now + idx)
                        }
                    )
                }

                val restoredProfile = parsed.profile.copy(
                    onboarded = existingProfile?.onboarded ?: true,
                    initials = parsed.profile.initials.ifBlank { computeInitials(parsed.profile.name) }
                )
                dao.upsertProfile(
                    restoredProfile.toEntity(
                        pinHash = existingProfile?.pinHash.orEmpty(),
                        pinSalt = existingProfile?.pinSalt.orEmpty()
                    )
                )
                dao.upsertSettings(normalizedSettings.toEntity())
            }
            normalizedCards.size + parsed.transactions.size + parsed.savingsPots.size + parsed.debts.size
        }
    }

    suspend fun exportExcelBytes(): ByteArray = withContext(Dispatchers.Default) {
        val snapshot = stateFlow.first()
        ExcelWorkbookExporter.generateWorkbookBytes(snapshot)
    }

    companion object {
        private val WHITESPACE_REGEX = Regex("\\s+")
        private val INDONESIAN_LOCALE = Locale.forLanguageTag("id-ID")
        private val SHORT_TX_DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("dd MMM · HH:mm", INDONESIAN_LOCALE)
        private val backupJson = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        internal fun parseBackupJson(rawJson: String): VyncePersistedState =
            backupJson.decodeFromString(rawJson)

        internal fun formatShortTxTimestamp(epochMs: Long): String =
            Instant.ofEpochMilli(epochMs)
                .atZone(ZoneId.systemDefault())
                .format(SHORT_TX_DATE_TIME_FORMAT)

        internal fun reconcileCardBalancesForDelete(
            cards: List<WalletCard>,
            tx: TransactionItem
        ): Map<String, Double> {
            val map = cards.associate { it.id to it.balance }.toMutableMap()
            when (tx.kind) {
                TransactionKind.INCOME -> {
                    map[tx.cardId]?.let { bal ->
                        map[tx.cardId] = max(0.0, round(1_000_000.0 * (bal - tx.amount)) / 1_000_000.0)
                    }
                }
                TransactionKind.EXPENSE -> {
                    map[tx.cardId]?.let { bal ->
                        map[tx.cardId] = max(0.0, round(1_000_000.0 * (bal + tx.amount)) / 1_000_000.0)
                    }
                }
                TransactionKind.TRANSFER -> {
                    map[tx.cardId]?.let { bal ->
                        map[tx.cardId] = max(0.0, round(1_000_000.0 * (bal + tx.amount)) / 1_000_000.0)
                    }
                    tx.toCardId?.let { destId ->
                        map[destId]?.let { bal ->
                            map[destId] = max(0.0, round(1_000_000.0 * (bal - tx.amount)) / 1_000_000.0)
                        }
                    }
                }
            }
            return map
        }

        internal fun reconcileCardBalancesForUpdate(
            cards: List<WalletCard>,
            oldTx: TransactionItem,
            newTx: TransactionItem
        ): Map<String, Double> {
            val reverted = reconcileCardBalancesForDelete(cards, oldTx).toMutableMap()
            when (newTx.kind) {
                TransactionKind.INCOME -> {
                    reverted[newTx.cardId]?.let { bal ->
                        reverted[newTx.cardId] = max(0.0, round(1_000_000.0 * (bal + newTx.amount)) / 1_000_000.0)
                    }
                }
                TransactionKind.EXPENSE -> {
                    reverted[newTx.cardId]?.let { bal ->
                        reverted[newTx.cardId] = max(0.0, round(1_000_000.0 * (bal - newTx.amount)) / 1_000_000.0)
                    }
                }
                TransactionKind.TRANSFER -> {
                    reverted[newTx.cardId]?.let { bal ->
                        reverted[newTx.cardId] = max(0.0, round(1_000_000.0 * (bal - newTx.amount)) / 1_000_000.0)
                    }
                    newTx.toCardId?.let { destId ->
                        reverted[destId]?.let { bal ->
                            reverted[destId] = max(0.0, round(1_000_000.0 * (bal + newTx.amount)) / 1_000_000.0)
                        }
                    }
                }
            }
            return reverted
        }

        private val twoDecimalFormatter: ThreadLocal<NumberFormat> = ThreadLocal.withInitial {
            NumberFormat.getNumberInstance(Locale.US).apply {
                minimumFractionDigits = 2
                maximumFractionDigits = 2
            }
        }

        private val zeroDecimalFormatter: ThreadLocal<NumberFormat> = ThreadLocal.withInitial {
            NumberFormat.getNumberInstance(Locale.US).apply {
                minimumFractionDigits = 0
                maximumFractionDigits = 0
            }
        }

        /**
         * Matches a scanned NFC card by its unique UID or 16-digit card number.
         * If an existing card matches, it is updated in-place; else an unclaimed default
         * NFC slot is claimed; else a brand-new WalletCard entry is created automatically.
         */
        internal fun resolveEmoneyCardSync(
            existingCards: List<WalletCard>,
            scanResult: EmoneyScanResult,
            nowMs: Long = System.currentTimeMillis()
        ): EmoneySyncOutcome {
            val normalizedUid = scanResult.uidHex.trim().uppercase(Locale.US)
            val normalizedNumber = scanResult.cardNumber.trim()

            val byUid = if (normalizedUid.isNotBlank()) {
                existingCards.firstOrNull {
                    it.nfcUidHex.trim().equals(normalizedUid, ignoreCase = true)
                }
            } else null

            val byCardNumber = if (byUid == null && normalizedNumber.isNotBlank()) {
                existingCards.firstOrNull {
                    it.number.isNotBlank() && it.number.trim().equals(normalizedNumber, ignoreCase = true)
                }
            } else null

            val unclaimedDefault = if (byUid == null && byCardNumber == null) {
                existingCards.firstOrNull {
                    it.id == VynceDefaults.DEFAULT_EMONEY_CARD_ID &&
                        it.nfcUidHex.isBlank() &&
                        it.number.isBlank()
                }
            } else null

            val matched = byUid ?: byCardNumber ?: unclaimedDefault
            val createdNew = matched == null

            val syncedBalanceUsd = scanResult.balanceIdr?.let {
                val base = CurrencyCode.IDR.toUsdBase(it.toDouble())
                if (base.isFinite()) round(base * 1_000_000.0) / 1_000_000.0 else 0.0
            } ?: matched?.balance ?: 0.0

            val issuerColor = when (scanResult.issuer) {
                EmoneyIssuer.MANDIRI_EMONEY -> CardColorKey.CARD_MINT
                EmoneyIssuer.BCA_FLAZZ -> CardColorKey.CARD_FOREST
                EmoneyIssuer.BRI_BRIZZI -> CardColorKey.CARD_PLUM
                EmoneyIssuer.BNI_TAPCASH -> CardColorKey.CARD_SLATE
                else -> matched?.color ?: CardColorKey.CARD_MINT
            }

            val resolvedId = matched?.id
                ?: "c_nfc_${nowMs}_${UUID.randomUUID().toString().take(4)}"

            val syncedCard = WalletCard(
                id = resolvedId,
                type = WalletItemType.CARD,
                category = "E-Money",
                title = scanResult.issuer.displayName,
                currency = "IDR",
                balance = syncedBalanceUsd,
                number = normalizedNumber.ifBlank { matched?.number.orEmpty() },
                nfcUidHex = normalizedUid.ifBlank { matched?.nfcUidHex.orEmpty() },
                change = if (scanResult.balanceIdr != null) "NFC Synced" else "NFC Detected",
                color = if (createdNew) issuerColor else (matched?.color ?: issuerColor),
                icon = "contactless",
                frozen = matched?.frozen ?: false,
                allocationGroup = AllocationGroup.CASH,
                customImagePath = matched?.customImagePath.orEmpty(),
                customColorHex = matched?.customColorHex.orEmpty()
            )

            return EmoneySyncOutcome(
                card = syncedCard,
                createdNew = createdNew,
                scanResult = scanResult
            )
        }
    }
}
