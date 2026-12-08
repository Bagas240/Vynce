package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CustomCategory
import com.example.model.DebtKind
import com.example.model.DebtRecord
import com.example.model.DebtStatus
import com.example.model.PotTransaction
import com.example.model.SavingPot
import com.example.model.SpendingCategory
import com.example.model.SubscriptionBrand
import com.example.model.SubscriptionCycle
import com.example.model.SubscriptionItem
import com.example.model.SubscriptionStatus
import com.example.model.SubscriptionStatusInfo
import com.example.model.TransactionItem
import com.example.model.TransactionKind
import com.example.model.WalletCard
import com.example.model.evaluateSubscriptionStatus
import com.example.ui.VynceUiState
import com.example.ui.components.SubscriptionBrandLogo
import com.example.ui.components.VynceHeroCard
import com.example.ui.components.VynceSurfaceCard
import com.example.ui.components.fractionalHeight
import com.example.ui.components.fractionalWidth
import com.example.ui.components.iosPressScale
import com.example.ui.components.vynceIcon
import com.example.ui.theme.VynceTheme
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class AnalyticsViewKey(val id: String, val label: String) {
    WEEK("week", "7 Hari"),
    MONTH_30("month_30", "30 Hari"),
    THIS_MONTH("this_month", "Bulan Ini"),
    ALL("all", "Semua")
}

enum class CadenceChartMode(val id: String, val label: String) {
    SPENDING("spending", "Pengeluaran"),
    CASHFLOW("cashflow", "Masuk vs Keluar")
}

data class BarPoint(
    val label: String,
    val subtitle: String,
    val amount: Double,
    val secondaryAmount: Double = 0.0,
    val pct: Int,
    val secondaryPct: Int = 0
)

data class TradingCandlePoint(
    val label: String,
    val openFlow: Double,
    val highFlow: Double,
    val lowFlow: Double,
    val closeFlow: Double,
    val inflow: Double,
    val outflow: Double,
    val txCount: Int
) {
    val isBullish: Boolean get() = closeFlow >= openFlow
    val netChange: Double get() = closeFlow - openFlow
}

data class CategoryBreakdownRow(
    val key: String,
    val displayName: String,
    val icon: String,
    val colorIndex: Int,
    val amount: Double,
    val txCount: Int,
    val pct: Int
)

data class WalletFlowSummary(
    val cardId: String,
    val title: String,
    val subtitle: String,
    val bankOrCategory: String,
    val icon: String,
    val frozen: Boolean,
    val currentBalance: Double,
    val inflow: Double,
    val outflow: Double,
    val transferVolume: Double,
    val txCount: Int,
    val outflowSharePct: Int
) {
    val totalActivityVolume: Double get() = inflow + outflow + transferVolume
}

data class SubscriptionAnalyticsRow(
    val id: String,
    val name: String,
    val brand: SubscriptionBrand,
    val cycleLabel: String,
    val rawAmount: Double,
    val monthlyEquivalent: Double,
    val expiryDate: String,
    val statusInfo: SubscriptionStatusInfo,
    val walletTitle: String,
    val sharePct: Int
)

data class SubscriptionAnalyticsSummary(
    val totalCount: Int = 0,
    val activeCount: Int = 0,
    val pausedCount: Int = 0,
    val dueSoonOrOverdueCount: Int = 0,
    val monthlyBurn: Double = 0.0,
    val yearlyProjection: Double = 0.0,
    val shareOfExpensePct: Int = 0,
    val rows: List<SubscriptionAnalyticsRow> = emptyList()
)

data class AnalyticsComputedData(
    val expenseCount: Int,
    val incomeCount: Int,
    val transferCount: Int,
    val totalSpent: Double,
    val totalInflow: Double,
    val totalTransferred: Double,
    val netCashflow: Double,
    val netSaved: Double,
    val saveRatePct: Int,
    val expenseRatioPct: Int,
    val avgDailySpend: Double,
    val avgDailyIncome: Double,
    val avgPerExpense: Double,
    val largestExpense: TransactionItem?,
    val topExpenseCategory: CategoryBreakdownRow?,
    val topIncomeCategory: CategoryBreakdownRow?,
    val mostUsedWallet: WalletFlowSummary?,
    val topSpendWallet: WalletFlowSummary?,
    val spendingBars: List<BarPoint>,
    val cashflowBars: List<BarPoint>,
    val tradingCandles: List<TradingCandlePoint>,
    val expenseCategories: List<CategoryBreakdownRow>,
    val incomeCategories: List<CategoryBreakdownRow>,
    val walletFlows: List<WalletFlowSummary>,
    val totalSavingsSaved: Double,
    val totalSavingsGoal: Double,
    val activeSavingsPotCount: Int,
    val savingsContributionTotal: Double,
    val openReceivable: Double,
    val openPayable: Double,
    val openDebtCount: Int,
    val settledDebtCount: Int,
    val subscriptionStats: SubscriptionAnalyticsSummary
)

object AnalyticsCalculator {
    private val dayLabelFormatter = DateTimeFormatter.ofPattern("dd/MM", Locale.forLanguageTag("id-ID"))

    fun filterByPeriod(
        transactions: List<TransactionItem>,
        period: AnalyticsViewKey,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<TransactionItem> {
        if (period == AnalyticsViewKey.ALL) return transactions
        val nowDate = Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate()
        val currentMonth = YearMonth.from(nowDate)
        val sevenDaysAgoMs = nowMs - 7L * 86_400_000L
        val thirtyDaysAgoMs = nowMs - 30L * 86_400_000L

        return transactions.filter { tx ->
            val ts = tx.createdAtMillis
            if (ts <= 0L) return@filter false
            when (period) {
                AnalyticsViewKey.WEEK -> ts >= sevenDaysAgoMs
                AnalyticsViewKey.MONTH_30 -> ts >= thirtyDaysAgoMs
                AnalyticsViewKey.THIS_MONTH -> {
                    val txMonth = YearMonth.from(Instant.ofEpochMilli(ts).atZone(zoneId).toLocalDate())
                    txMonth == currentMonth
                }
                AnalyticsViewKey.ALL -> true
            }
        }
    }

    fun compute(
        scopedTransactions: List<TransactionItem>,
        cards: List<WalletCard>,
        savingsPots: List<SavingPot>,
        debts: List<DebtRecord>,
        period: AnalyticsViewKey,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        customCategories: List<CustomCategory> = emptyList(),
        subscriptions: List<SubscriptionItem> = emptyList(),
        potTransactions: List<PotTransaction> = emptyList()
    ): AnalyticsComputedData {
        var expenseCount = 0
        var incomeCount = 0
        var transferCount = 0
        var totalSpent = 0.0
        var totalInflow = 0.0
        var totalTransferred = 0.0
        var largestExpense: TransactionItem? = null

        val recentExpenses = mutableListOf<TransactionItem>()
        val expenseByCat = linkedMapOf<String, Pair<Double, Int>>()
        val incomeByCat = linkedMapOf<String, Pair<Double, Int>>()
        val activeExpenseDays = hashSetOf<LocalDate>()

        val cardInflow = hashMapOf<String, Double>()
        val cardOutflow = hashMapOf<String, Double>()
        val cardTransfer = hashMapOf<String, Double>()
        val cardTxCount = hashMapOf<String, Int>()

        val dailyBuckets = linkedMapOf<LocalDate, Pair<Double, Double>>()

        for (tx in scopedTransactions) {
            val txDate = if (tx.createdAtMillis > 0L) {
                Instant.ofEpochMilli(tx.createdAtMillis).atZone(zoneId).toLocalDate()
            } else null

            when (tx.kind) {
                TransactionKind.EXPENSE -> {
                    expenseCount++
                    totalSpent += tx.amount
                    if (largestExpense == null || tx.amount > largestExpense.amount) {
                        largestExpense = tx
                    }
                    val catName = tx.effectiveCategoryName
                    val prev = expenseByCat[catName] ?: (0.0 to 0)
                    expenseByCat[catName] = (prev.first + tx.amount) to (prev.second + 1)
                    if (recentExpenses.size < 7) recentExpenses.add(tx)
                    if (txDate != null) {
                        activeExpenseDays.add(txDate)
                        val bucket = dailyBuckets[txDate] ?: (0.0 to 0.0)
                        dailyBuckets[txDate] = bucket.first to (bucket.second + tx.amount)
                    }
                    cardOutflow[tx.cardId] = (cardOutflow[tx.cardId] ?: 0.0) + tx.amount
                    cardTxCount[tx.cardId] = (cardTxCount[tx.cardId] ?: 0) + 1
                }
                TransactionKind.INCOME -> {
                    incomeCount++
                    totalInflow += tx.amount
                    val catName = tx.effectiveCategoryName
                    val prev = incomeByCat[catName] ?: (0.0 to 0)
                    incomeByCat[catName] = (prev.first + tx.amount) to (prev.second + 1)
                    if (txDate != null) {
                        val bucket = dailyBuckets[txDate] ?: (0.0 to 0.0)
                        dailyBuckets[txDate] = (bucket.first + tx.amount) to bucket.second
                    }
                    cardInflow[tx.cardId] = (cardInflow[tx.cardId] ?: 0.0) + tx.amount
                    cardTxCount[tx.cardId] = (cardTxCount[tx.cardId] ?: 0) + 1
                }
                TransactionKind.TRANSFER -> {
                    transferCount++
                    totalTransferred += tx.amount
                    cardTransfer[tx.cardId] = (cardTransfer[tx.cardId] ?: 0.0) + tx.amount
                    cardTxCount[tx.cardId] = (cardTxCount[tx.cardId] ?: 0) + 1
                    tx.toCardId?.let { destId ->
                        cardTransfer[destId] = (cardTransfer[destId] ?: 0.0) + tx.amount
                        cardTxCount[destId] = (cardTxCount[destId] ?: 0) + 1
                    }
                }
            }
        }

        val netCashflow = totalInflow - totalSpent
        val netSaved = max(0.0, netCashflow)
        val saveRatePct = if (totalInflow > 0.0) {
            ((netSaved / totalInflow) * 100.0).roundToInt().coerceIn(0, 100)
        } else 0
        val expenseRatioPct = if (totalInflow > 0.0) {
            ((totalSpent / totalInflow) * 100.0).roundToInt().coerceAtLeast(0)
        } else if (totalSpent > 0.0) 100 else 0

        val periodDays = when (period) {
            AnalyticsViewKey.WEEK -> 7
            AnalyticsViewKey.MONTH_30 -> 30
            AnalyticsViewKey.THIS_MONTH -> Instant.ofEpochMilli(nowMs).atZone(zoneId).dayOfMonth.coerceAtLeast(1)
            AnalyticsViewKey.ALL -> max(1, activeExpenseDays.size)
        }
        val avgDailySpend = if (totalSpent > 0.0) totalSpent / periodDays.toDouble() else 0.0
        val avgDailyIncome = if (totalInflow > 0.0) totalInflow / periodDays.toDouble() else 0.0
        val avgPerExpense = if (expenseCount > 0) totalSpent / expenseCount.toDouble() else 0.0

        val spendingBars = if (recentExpenses.isEmpty()) {
            emptyList()
        } else {
            val slice = recentExpenses.asReversed()
            val peak = slice.maxOf { it.amount }.coerceAtLeast(1.0)
            slice.map { tx ->
                BarPoint(
                    label = tx.title.trim().take(6).ifEmpty { "Item" },
                    subtitle = tx.title,
                    amount = tx.amount,
                    pct = ((tx.amount / peak) * 100.0).roundToInt().coerceIn(14, 100)
                )
            }
        }

        val sortedDates = dailyBuckets.keys.sorted().takeLast(6)
        val cashflowBars = if (sortedDates.isEmpty()) {
            if (totalInflow > 0.0 || totalSpent > 0.0) {
                val peak = max(totalInflow, totalSpent).coerceAtLeast(1.0)
                listOf(
                    BarPoint(
                        label = "Total",
                        subtitle = "Akumulasi Masuk vs Keluar",
                        amount = totalInflow,
                        secondaryAmount = totalSpent,
                        pct = ((totalInflow / peak) * 100.0).roundToInt().coerceIn(if (totalInflow > 0) 14 else 0, 100),
                        secondaryPct = ((totalSpent / peak) * 100.0).roundToInt().coerceIn(if (totalSpent > 0) 14 else 0, 100)
                    )
                )
            } else {
                emptyList()
            }
        } else {
            val peak = sortedDates.maxOf { d ->
                val pair = dailyBuckets[d]!!
                max(pair.first, pair.second)
            }.coerceAtLeast(1.0)
            sortedDates.map { date ->
                val (inc, exp) = dailyBuckets[date]!!
                BarPoint(
                    label = date.format(dayLabelFormatter),
                    subtitle = "Masuk vs Keluar (${date.format(dayLabelFormatter)})",
                    amount = inc,
                    secondaryAmount = exp,
                    pct = ((inc / peak) * 100.0).roundToInt().coerceIn(if (inc > 0) 12 else 0, 100),
                    secondaryPct = ((exp / peak) * 100.0).roundToInt().coerceIn(if (exp > 0) 12 else 0, 100)
                )
            }
        }

        val tradingCandles = buildTradingCandles(scopedTransactions, zoneId)
        val expenseCategories = buildCategoryRows(expenseByCat, totalSpent, customCategories)
        val incomeCategories = buildCategoryRows(incomeByCat, totalInflow, customCategories)

        val walletFlows = cards.map { card ->
            val out = cardOutflow[card.id] ?: 0.0
            val inc = cardInflow[card.id] ?: 0.0
            val trf = cardTransfer[card.id] ?: 0.0
            val cnt = cardTxCount[card.id] ?: 0
            val share = if (totalSpent > 0.0 && out > 0.0) {
                ((out / totalSpent) * 100.0).roundToInt().coerceIn(1, 100)
            } else 0
            WalletFlowSummary(
                cardId = card.id,
                title = card.title,
                subtitle = if (card.number.isNotBlank()) "${card.category} · ${card.number}" else card.category,
                bankOrCategory = card.category,
                icon = card.icon,
                frozen = card.frozen,
                currentBalance = card.balance,
                inflow = inc,
                outflow = out,
                transferVolume = trf,
                txCount = cnt,
                outflowSharePct = share
            )
        }.sortedWith(compareByDescending<WalletFlowSummary> { it.totalActivityVolume }.thenByDescending { it.currentBalance })

        val mostUsedWallet = walletFlows
            .filter { it.txCount > 0 || it.totalActivityVolume > 0.0 }
            .maxWithOrNull(compareBy<WalletFlowSummary> { it.txCount }.thenBy { it.totalActivityVolume })
        val topSpendWallet = walletFlows
            .filter { it.outflow > 0.0 }
            .maxByOrNull { it.outflow }

        val totalSavingsSaved = savingsPots.sumOf { it.saved }
        val totalSavingsGoal = savingsPots.sumOf { it.goal }
        val savingsContributionTotal = potTransactions
            .filter { it.amount > 0.0 }
            .sumOf { it.amount }
            .takeIf { it > 0.0 } ?: totalSavingsSaved

        val openDebts = debts.filter { it.status != DebtStatus.SETTLED }
        val settledDebtCount = debts.count { it.status == DebtStatus.SETTLED }
        val openReceivable = openDebts.filter { it.kind == DebtKind.RECEIVABLE }
            .sumOf { max(0.0, it.amount - it.paidAmount) }
        val openPayable = openDebts.filter { it.kind == DebtKind.PAYABLE }
            .sumOf { max(0.0, it.amount - it.paidAmount) }

        val todayDate = Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate()
        val cardTitleMap = cards.associateBy({ it.id }, { it.title })
        val subscriptionStats = computeSubscriptionSummary(
            subscriptions = subscriptions,
            cardTitleMap = cardTitleMap,
            todayDate = todayDate,
            totalSpent = totalSpent
        )

        return AnalyticsComputedData(
            expenseCount = expenseCount,
            incomeCount = incomeCount,
            transferCount = transferCount,
            totalSpent = totalSpent,
            totalInflow = totalInflow,
            totalTransferred = totalTransferred,
            netCashflow = netCashflow,
            netSaved = netSaved,
            saveRatePct = saveRatePct,
            expenseRatioPct = expenseRatioPct,
            avgDailySpend = avgDailySpend,
            avgDailyIncome = avgDailyIncome,
            avgPerExpense = avgPerExpense,
            largestExpense = largestExpense,
            topExpenseCategory = expenseCategories.firstOrNull(),
            topIncomeCategory = incomeCategories.firstOrNull(),
            mostUsedWallet = mostUsedWallet,
            topSpendWallet = topSpendWallet,
            spendingBars = spendingBars,
            cashflowBars = cashflowBars,
            tradingCandles = tradingCandles,
            expenseCategories = expenseCategories,
            incomeCategories = incomeCategories,
            walletFlows = walletFlows,
            totalSavingsSaved = totalSavingsSaved,
            totalSavingsGoal = totalSavingsGoal,
            activeSavingsPotCount = savingsPots.size,
            savingsContributionTotal = savingsContributionTotal,
            openReceivable = openReceivable,
            openPayable = openPayable,
            openDebtCount = openDebts.size,
            settledDebtCount = settledDebtCount,
            subscriptionStats = subscriptionStats
        )
    }

    private fun buildTradingCandles(
        scopedTransactions: List<TransactionItem>,
        zoneId: ZoneId
    ): List<TradingCandlePoint> {
        val flowTxs = scopedTransactions
            .filter { it.kind == TransactionKind.INCOME || it.kind == TransactionKind.EXPENSE }
            .sortedBy { it.createdAtMillis }
        if (flowTxs.isEmpty()) return emptyList()

        val hasTimestamps = flowTxs.any { it.createdAtMillis > 0L }
        val buckets: List<Pair<String, List<TransactionItem>>> = if (hasTimestamps) {
            val byDate = linkedMapOf<LocalDate, MutableList<TransactionItem>>()
            flowTxs.forEach { tx ->
                val d = if (tx.createdAtMillis > 0L) {
                    Instant.ofEpochMilli(tx.createdAtMillis).atZone(zoneId).toLocalDate()
                } else LocalDate.now(zoneId)
                byDate.getOrPut(d) { mutableListOf() }.add(tx)
            }
            val entries = byDate.entries.toList().takeLast(7)
            if (entries.size >= 2) {
                entries.map { it.key.format(dayLabelFormatter) to it.value }
            } else {
                flowTxs.takeLast(14).chunked(max(1, (flowTxs.size + 4) / 5)).mapIndexed { idx, chunk ->
                    "S${idx + 1}" to chunk
                }
            }
        } else {
            flowTxs.takeLast(14).chunked(max(1, (flowTxs.size + 4) / 5)).mapIndexed { idx, chunk ->
                "S${idx + 1}" to chunk
            }
        }

        var runningBalance = 0.0
        return buckets.map { (label, list) ->
            val open = runningBalance
            var high = open
            var low = open
            var inflow = 0.0
            var outflow = 0.0
            for (tx in list) {
                when (tx.kind) {
                    TransactionKind.INCOME -> {
                        inflow += tx.amount
                        runningBalance += tx.amount
                    }
                    TransactionKind.EXPENSE -> {
                        outflow += tx.amount
                        runningBalance -= tx.amount
                    }
                    TransactionKind.TRANSFER -> Unit
                }
                if (runningBalance > high) high = runningBalance
                if (runningBalance < low) low = runningBalance
            }
            TradingCandlePoint(
                label = label,
                openFlow = open,
                highFlow = high,
                lowFlow = low,
                closeFlow = runningBalance,
                inflow = inflow,
                outflow = outflow,
                txCount = list.size
            )
        }
    }

    private fun computeSubscriptionSummary(
        subscriptions: List<SubscriptionItem>,
        cardTitleMap: Map<String, String>,
        todayDate: LocalDate,
        totalSpent: Double
    ): SubscriptionAnalyticsSummary {
        if (subscriptions.isEmpty()) return SubscriptionAnalyticsSummary()
        var activeCount = 0
        var pausedCount = 0
        var dueSoonOrOverdueCount = 0
        var monthlyBurn = 0.0

        val rawRows = subscriptions.map { sub ->
            val monthlyEq = when (sub.cycle) {
                SubscriptionCycle.WEEKLY -> sub.amount * 4.33
                SubscriptionCycle.MONTHLY -> sub.amount
                SubscriptionCycle.YEARLY -> sub.amount / 12.0
            }
            val statusInfo = evaluateSubscriptionStatus(sub, today = todayDate)
            if (sub.active) {
                activeCount++
                monthlyBurn += monthlyEq
                if (statusInfo.status == SubscriptionStatus.OVERDUE ||
                    statusInfo.status == SubscriptionStatus.DUE_TODAY ||
                    statusInfo.status == SubscriptionStatus.DUE_SOON
                ) {
                    dueSoonOrOverdueCount++
                }
            } else {
                pausedCount++
            }
            Triple(sub, monthlyEq, statusInfo)
        }

        val denom = monthlyBurn.takeIf { it > 0.0 } ?: 1.0
        val rows = rawRows
            .sortedWith(compareByDescending<Triple<SubscriptionItem, Double, SubscriptionStatusInfo>> { it.first.active }.thenByDescending { it.second })
            .map { (sub, monthlyEq, statusInfo) ->
                val share = if (sub.active && monthlyBurn > 0.0) {
                    ((monthlyEq / denom) * 100.0).roundToInt().coerceIn(1, 100)
                } else 0
                SubscriptionAnalyticsRow(
                    id = sub.id,
                    name = sub.name,
                    brand = sub.resolvedBrand,
                    cycleLabel = sub.cycle.label,
                    rawAmount = sub.amount,
                    monthlyEquivalent = monthlyEq,
                    expiryDate = sub.expiryDate,
                    statusInfo = statusInfo,
                    walletTitle = cardTitleMap[sub.walletCardId] ?: "Belum ditautkan",
                    sharePct = share
                )
            }

        val shareOfExpensePct = if (totalSpent > 0.0 && monthlyBurn > 0.0) {
            ((monthlyBurn / totalSpent) * 100.0).roundToInt().coerceIn(0, 100)
        } else 0

        return SubscriptionAnalyticsSummary(
            totalCount = subscriptions.size,
            activeCount = activeCount,
            pausedCount = pausedCount,
            dueSoonOrOverdueCount = dueSoonOrOverdueCount,
            monthlyBurn = monthlyBurn,
            yearlyProjection = monthlyBurn * 12.0,
            shareOfExpensePct = shareOfExpensePct,
            rows = rows
        )
    }

    private fun buildCategoryRows(
        source: Map<String, Pair<Double, Int>>,
        total: Double,
        customCategories: List<CustomCategory>
    ): List<CategoryBreakdownRow> {
        val denom = total.takeIf { it > 0.0 } ?: 1.0
        return source.entries
            .filter { it.value.first > 0.0 }
            .sortedByDescending { it.value.first }
            .mapIndexed { idx, (name, pair) ->
                val (amount, count) = pair
                val pct = ((amount / denom) * 100.0).roundToInt().coerceIn(1, 100)
                CategoryBreakdownRow(
                    key = name,
                    displayName = name,
                    icon = categoryIconForName(name, customCategories),
                    colorIndex = idx,
                    amount = amount,
                    txCount = count,
                    pct = pct
                )
            }
    }

    private fun categoryIconForName(
        name: String,
        customCategories: List<CustomCategory>
    ): String {
        val customIcon = customCategories
            .firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?.icon
            ?.takeIf { it.isNotBlank() }
        if (customIcon != null) return customIcon

        return SpendingCategory.entries
            .firstOrNull { it.displayName == name }
            ?.defaultIconName()
            ?: "label"
    }
}

@Composable
fun categoryChartColor(index: Int): Color {
    return when (index % 6) {
        0 -> VynceTheme.colors.accent
        1 -> VynceTheme.colors.cardForest
        2 -> VynceTheme.colors.cardSage
        3 -> VynceTheme.colors.cardSlate
        4 -> VynceTheme.colors.cardPlum
        else -> MaterialTheme.colorScheme.primary
    }
}

@Composable
fun CashflowHealthHeroCard(
    uiState: VynceUiState,
    computed: AnalyticsComputedData,
    modifier: Modifier = Modifier
) {
    val hasData = computed.totalInflow > 0.0 || computed.totalSpent > 0.0
    val healthLabel = when {
        !hasData -> "Belum Ada Data"
        computed.netCashflow > 0.0 && computed.saveRatePct >= 20 -> "Surplus Sehat"
        computed.netCashflow >= 0.0 -> "Arus Kas Seimbang"
        else -> "Defisit"
    }
    val totalFlow = (computed.totalInflow + computed.totalSpent).coerceAtLeast(1.0)
    val inflowShare = if (hasData) (computed.totalInflow / totalFlow).toFloat().coerceIn(0.05f, 0.95f) else 0.5f
    val animatedInflowFraction = animateFloatAsState(
        targetValue = if (computed.totalInflow <= 0.0 && computed.totalSpent > 0.0) 0f else inflowShare,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "inflowShare"
    )

    VynceHeroCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Ringkasan Arus Kas",
                style = MaterialTheme.typography.labelMedium,
                color = VynceTheme.colors.heroSubtext
            )
            Surface(
                shape = CircleShape,
                color = when {
                    !hasData -> VynceTheme.colors.onHeroContainer.copy(alpha = 0.14f)
                    computed.netCashflow >= 0.0 -> VynceTheme.colors.accent
                    else -> MaterialTheme.colorScheme.errorContainer
                },
                contentColor = when {
                    !hasData -> VynceTheme.colors.onHeroContainer
                    computed.netCashflow >= 0.0 -> VynceTheme.colors.onAccent
                    else -> MaterialTheme.colorScheme.onErrorContainer
                }
            ) {
                Text(
                    text = healthLabel,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = uiState.formatMoney(computed.netCashflow, signed = true),
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = VynceTheme.colors.onHeroContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("analytics_cashflow_net")
            )
            Text(
                text = if (!hasData) {
                    "Catat pemasukan & pengeluaran untuk melihat analisis rasio kas."
                } else {
                    "Rasio keluar ${computed.expenseRatioPct}% dari pemasukan · ${computed.saveRatePct}% tersisa"
                },
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = VynceTheme.colors.heroSubtext
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(VynceTheme.colors.onHeroContainer.copy(alpha = 0.18f))
            ) {
                if (hasData) {
                    Box(
                        modifier = Modifier
                            .fractionalWidth(animatedInflowFraction, minFraction = 0.0f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(VynceTheme.colors.accent)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Pemasukan (${computed.incomeCount}x)",
                        style = MaterialTheme.typography.labelSmall,
                        color = VynceTheme.colors.heroSubtext
                    )
                    Text(
                        text = uiState.formatMoney(computed.totalInflow),
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = VynceTheme.colors.onHeroContainer
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Pengeluaran (${computed.expenseCount}x)",
                        style = MaterialTheme.typography.labelSmall,
                        color = VynceTheme.colors.heroSubtext
                    )
                    Text(
                        text = uiState.formatMoney(computed.totalSpent),
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = VynceTheme.colors.onHeroContainer
                    )
                }
            }
        }
    }
}

@Composable
fun QuickMetricsStrip(
    uiState: VynceUiState,
    computed: AnalyticsComputedData
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        QuickMetricTile(
            label = "Rata-rata / hari",
            value = uiState.formatMoney(computed.avgDailySpend),
            sub = "Keluar harian",
            modifier = Modifier.weight(1f)
        )
        QuickMetricTile(
            label = "Langganan / bln",
            value = uiState.formatMoney(computed.subscriptionStats.monthlyBurn),
            sub = "${computed.subscriptionStats.activeCount} aplikasi aktif",
            modifier = Modifier.weight(1f)
        )
        QuickMetricTile(
            label = "Terbesar",
            value = computed.largestExpense?.let { uiState.formatMoney(it.amount) } ?: "-",
            sub = computed.largestExpense?.title ?: "Belum ada",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun QuickMetricTile(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier
) {
    VynceSurfaceCard(
        modifier = modifier,
        containerColor = VynceTheme.colors.surfaceContainerLowest,
        cornerRadius = 18
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PeriodDetailSummaryCard(
    periodLabel: String,
    uiState: VynceUiState,
    computed: AnalyticsComputedData
) {
    val topExpCat = computed.topExpenseCategory
    val topIncCat = computed.topIncomeCategory
    val topWallet = computed.mostUsedWallet
    val topSpendWallet = computed.topSpendWallet
    val subStats = computed.subscriptionStats

    VynceSurfaceCard(
        containerColor = VynceTheme.colors.surfaceContainerLowest,
        cornerRadius = 20,
        modifier = Modifier.testTag("analytics_period_detail_card")
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Detail Periode · $periodLabel",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Ringkasan kategori, kartu bank, tabungan, hutang & langganan",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            DetailHighlightRow(
                icon = topExpCat?.icon ?: "shopping_bag",
                label = "Kategori keluar terbanyak",
                value = topExpCat?.let { "${it.displayName} (${it.pct}%)" } ?: "Belum ada",
                sub = topExpCat?.let { "${uiState.formatMoney(it.amount)} · ${it.txCount}x transaksi" }
                    ?: "Catat pengeluaran di periode ini"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            DetailHighlightRow(
                icon = topWallet?.icon ?: "credit_card",
                label = "Dompet / Bank paling sering dipakai",
                value = topWallet?.title ?: "Belum ada aktivitas",
                sub = topWallet?.let {
                    "${it.bankOrCategory} · ${it.txCount}x transaksi · ${uiState.formatMoney(it.totalActivityVolume)} volume"
                } ?: "Belum ada kartu aktif pada periode ini"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            DetailHighlightRow(
                icon = topSpendWallet?.icon ?: "account_balance",
                label = "Sumber pengeluaran tertinggi",
                value = topSpendWallet?.let { "${it.title} (${it.outflowSharePct}%)" } ?: "Belum ada",
                sub = topSpendWallet?.let {
                    "${it.bankOrCategory} · Keluar ${uiState.formatMoney(it.outflow)}"
                } ?: "Belum ada pengeluaran dari kartu"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            DetailHighlightRow(
                icon = topIncCat?.icon ?: "trending_up",
                label = "Sumber pemasukan utama",
                value = topIncCat?.let { "${it.displayName} (${it.pct}%)" } ?: "Belum ada",
                sub = topIncCat?.let {
                    "${uiState.formatMoney(it.amount)} · Rata-rata masuk ${uiState.formatMoney(computed.avgDailyIncome)}/hari"
                } ?: "Belum ada pemasukan tercatat"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            DetailHighlightRow(
                icon = "subscriptions",
                label = "Beban langganan aplikasi",
                value = "${uiState.formatMoney(subStats.monthlyBurn)} / bln",
                sub = "${subStats.activeCount} aktif · ${subStats.dueSoonOrOverdueCount} perlu perhatian · ${uiState.formatMoney(subStats.yearlyProjection)}/thn"
            )
        }
    }
}

@Composable
private fun DetailHighlightRow(
    icon: String,
    label: String,
    value: String,
    sub: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(VynceTheme.colors.surfaceContainerLow),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = vynceIcon(icon),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TradingCashflowChartCard(
    uiState: VynceUiState,
    candles: List<TradingCandlePoint>,
    onSelectCandleHaptic: () -> Unit = {}
) {
    var selectedIdx by remember(candles) {
        mutableIntStateOf((candles.size - 1).coerceAtLeast(0))
    }
    val activeCandle = candles.getOrNull(selectedIdx)
    val bullishColor = VynceTheme.colors.success
    val bearishColor = MaterialTheme.colorScheme.error
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val trendColor = VynceTheme.colors.accent
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) }

    VynceSurfaceCard(
        containerColor = VynceTheme.colors.surfaceContainerLowest,
        cornerRadius = 20,
        modifier = Modifier.testTag("analytics_trading_chart_card")
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Grafik Trading Arus Kas",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = activeCandle?.let {
                            "Sesi ${it.label} · ${it.txCount} trx · Ketuk candle untuk detail"
                        } ?: "Catat pemasukan/pengeluaran untuk grafik candlestick",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (activeCandle != null) {
                    Surface(
                        shape = CircleShape,
                        color = if (activeCandle.isBullish) bullishColor.copy(alpha = 0.16f) else bearishColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = uiState.formatMoney(activeCandle.netChange, signed = true),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (activeCandle.isBullish) bullishColor else bearishColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (candles.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Belum ada pergerakan kas pada periode ini.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                // OHLC Inspector Header Strip
                if (activeCandle != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(VynceTheme.colors.surfaceContainerLow)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        OhlcStat("OPEN", uiState.formatMoney(activeCandle.openFlow, signed = true))
                        OhlcStat("HIGH", uiState.formatMoney(activeCandle.highFlow, signed = true))
                        OhlcStat("LOW", uiState.formatMoney(activeCandle.lowFlow, signed = true))
                        OhlcStat(
                            "CLOSE",
                            uiState.formatMoney(activeCandle.closeFlow, signed = true),
                            highlight = if (activeCandle.isBullish) bullishColor else bearishColor
                        )
                    }
                }

                // Candlestick + Trendline + Volume Chart Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val minVal = candles.minOf { min(it.lowFlow, min(it.openFlow, it.closeFlow)) }
                        val maxVal = candles.maxOf { max(it.highFlow, max(it.openFlow, it.closeFlow)) }
                        val rawSpan = maxVal - minVal
                        val padSpan = if (rawSpan < 1e-6) max(abs(maxVal) * 0.25, 10.0) else rawSpan * 0.14
                        val yMin = minVal - padSpan
                        val yMax = maxVal + padSpan
                        val yRange = (yMax - yMin).coerceAtLeast(1.0)

                        val priceAreaTop = 8.dp.toPx()
                        val priceAreaHeight = size.height * 0.72f
                        val volAreaTop = priceAreaTop + priceAreaHeight + 10.dp.toPx()
                        val volAreaHeight = (size.height - volAreaTop - 4.dp.toPx()).coerceAtLeast(16.dp.toPx())

                        fun yFor(value: Double): Float {
                            val norm = ((value - yMin) / yRange).toFloat().coerceIn(0f, 1f)
                            return priceAreaTop + priceAreaHeight * (1f - norm)
                        }

                        // Horizontal dashed reference lines
                        for (g in 0..3) {
                            val gy = priceAreaTop + priceAreaHeight * (g / 3f)
                            drawLine(
                                color = gridColor,
                                start = Offset(0f, gy),
                                end = Offset(size.width, gy),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = dashEffect
                            )
                        }
                        if (0.0 in yMin..yMax) {
                            val zy = yFor(0.0)
                            drawLine(
                                color = trendColor.copy(alpha = 0.4f),
                                start = Offset(0f, zy),
                                end = Offset(size.width, zy),
                                strokeWidth = 1.2.dp.toPx()
                            )
                        }

                        val slotW = size.width / candles.size.coerceAtLeast(1)
                        val bodyW = (slotW * 0.42f).coerceIn(8.dp.toPx(), 24.dp.toPx())
                        val maxVolume = candles.maxOf { it.inflow + it.outflow }.coerceAtLeast(1.0)
                        val trendPath = Path()

                        candles.forEachIndexed { idx, c ->
                            val cx = slotW * idx + slotW / 2f
                            val candleColor = if (c.isBullish) bullishColor else bearishColor
                            val isSelected = idx == selectedIdx

                            if (isSelected) {
                                drawRoundRect(
                                    color = candleColor.copy(alpha = 0.08f),
                                    topLeft = Offset(slotW * idx + 2.dp.toPx(), 0f),
                                    size = Size(slotW - 4.dp.toPx(), size.height),
                                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                                )
                            }

                            // Wick
                            val yHigh = yFor(c.highFlow)
                            val yLow = yFor(c.lowFlow)
                            drawLine(
                                color = candleColor,
                                start = Offset(cx, yHigh),
                                end = Offset(cx, yLow),
                                strokeWidth = if (isSelected) 2.4.dp.toPx() else 1.8.dp.toPx(),
                                cap = StrokeCap.Round
                            )

                            // Body
                            val yOpen = yFor(c.openFlow)
                            val yClose = yFor(c.closeFlow)
                            val bodyTop = min(yOpen, yClose)
                            val bodyBottom = max(yOpen, yClose)
                            val bodyHeight = max(4.dp.toPx(), bodyBottom - bodyTop)
                            drawRoundRect(
                                color = candleColor,
                                topLeft = Offset(cx - bodyW / 2f, bodyTop),
                                size = Size(bodyW, bodyHeight),
                                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                            )

                            // Trendline vertex
                            if (idx == 0) trendPath.moveTo(cx, yClose) else trendPath.lineTo(cx, yClose)

                            // Volume bar underneath
                            val volH = (((c.inflow + c.outflow) / maxVolume).toFloat().coerceIn(0.08f, 1f)) * volAreaHeight
                            drawRoundRect(
                                color = candleColor.copy(alpha = if (isSelected) 0.85f else 0.35f),
                                topLeft = Offset(cx - bodyW * 0.42f, volAreaTop + (volAreaHeight - volH)),
                                size = Size(bodyW * 0.84f, volH),
                                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                            )
                        }

                        drawPath(
                            path = trendPath,
                            color = trendColor.copy(alpha = 0.85f),
                            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }

                    // Invisible tap slots aligned over candles for exact touch inspection
                    Row(modifier = Modifier.fillMaxSize()) {
                        candles.forEachIndexed { idx, c ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        selectedIdx = idx
                                        onSelectCandleHaptic()
                                    }
                                    .testTag("analytics_candle_${c.label}")
                            )
                        }
                    }
                }

                // X-axis labels
                Row(modifier = Modifier.fillMaxWidth()) {
                    candles.forEachIndexed { idx, c ->
                        val isSelected = idx == selectedIdx
                        Text(
                            text = c.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }

                activeCandle?.let { c ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        LegendDot(color = bullishColor, label = "Naik (+${uiState.formatMoney(c.inflow)})")
                        LegendDot(color = bearishColor, label = "Turun (-${uiState.formatMoney(c.outflow)})")
                    }
                }
            }
        }
    }
}

@Composable
private fun OhlcStat(
    title: String,
    value: String,
    highlight: Color? = null
) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = highlight ?: MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
fun SubscriptionsAnalyticsCard(
    uiState: VynceUiState,
    summary: SubscriptionAnalyticsSummary
) {
    val trackColor = VynceTheme.colors.surfaceContainer
    val activeRows = remember(summary.rows) { summary.rows.filter { it.sharePct > 0 } }
    val sliceColors = remember(activeRows) {
        activeRows.map { row ->
            if (row.brand == SubscriptionBrand.CUSTOM) Color(0xFF6B7280) else Color(row.brand.primaryHex)
        }
    }

    VynceSurfaceCard(
        containerColor = VynceTheme.colors.surfaceContainerLowest,
        cornerRadius = 20,
        modifier = Modifier.testTag("analytics_subscriptions_card")
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Analisis Langganan Aplikasi",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${summary.activeCount} aktif · ${summary.pausedCount} dijeda · ${summary.shareOfExpensePct}% vs belanja",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (summary.dueSoonOrOverdueCount > 0) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = "${summary.dueSoonOrOverdueCount} tempo",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (summary.rows.isEmpty()) {
                Text(
                    text = "Belum ada langganan aplikasi yang dicatat. Tambahkan di menu Langganan untuk melihat proyeksi tagihan bulanan & tahunan.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                if (activeRows.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(116.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val strokePx = 16.dp.toPx()
                                val inset = strokePx / 2f
                                val arcSize = Size(size.width - strokePx, size.height - strokePx)
                                val topLeft = Offset(inset, inset)

                                drawArc(
                                    color = trackColor,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokePx)
                                )

                                val denom = summary.monthlyBurn.takeIf { it > 0.0 } ?: 1.0
                                val gapDeg = if (activeRows.size > 1) 4f else 0f
                                var startAngle = -90f
                                activeRows.forEachIndexed { idx, row ->
                                    val rawSweep = ((row.monthlyEquivalent / denom) * 360.0).toFloat()
                                    val sweep = max(6f, rawSweep - gapDeg)
                                    drawArc(
                                        color = sliceColors[idx],
                                        startAngle = startAngle,
                                        sweepAngle = sweep,
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                                    )
                                    startAngle += rawSweep
                                }
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "Bulanan",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = uiState.formatMoney(summary.monthlyBurn),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Proyeksi Tahunan",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = uiState.formatMoney(summary.yearlyProjection),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            activeRows.take(3).forEachIndexed { idx, row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(sliceColors[idx])
                                        )
                                        Text(
                                            text = row.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "${row.sharePct}%",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    summary.rows.forEachIndexed { idx, row ->
                        key(row.id) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SubscriptionBrandLogo(
                                        brand = row.brand,
                                        size = 36.dp,
                                        onBrandCard = false
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = row.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${row.walletTitle} · ${row.statusInfo.badgeText}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when (row.statusInfo.status) {
                                                SubscriptionStatus.OVERDUE -> MaterialTheme.colorScheme.error
                                                SubscriptionStatus.DUE_TODAY, SubscriptionStatus.DUE_SOON -> VynceTheme.colors.accent
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = uiState.formatMoney(row.rawAmount),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = row.cycleLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (idx < summary.rows.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(top = 10.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InteractiveCadenceCard(
    uiState: VynceUiState,
    chartMode: CadenceChartMode,
    onSelectChartMode: (CadenceChartMode) -> Unit,
    bars: List<BarPoint>,
    activeBarIndex: Int,
    onSelectBar: (Int) -> Unit
) {
    val activePoint = bars.getOrNull(activeBarIndex)
    val highlightedText = when {
        activePoint == null -> uiState.formatMoney(0.0)
        chartMode == CadenceChartMode.SPENDING -> uiState.formatMoney(activePoint.amount)
        else -> "+${uiState.formatMoney(activePoint.amount)} / -${uiState.formatMoney(activePoint.secondaryAmount)}"
    }

    VynceSurfaceCard(
        containerColor = VynceTheme.colors.surfaceContainerLowest,
        cornerRadius = 20
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (chartMode == CadenceChartMode.SPENDING) "Grafik Batang Pengeluaran" else "Grafik Batang Arus Kas",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = activePoint?.subtitle ?: "Catat transaksi untuk melihat grafik",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = highlightedText,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("analytics_highlighted_bar_amount")
                )
            }

            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(VynceTheme.colors.surfaceContainer)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CadenceChartMode.entries.forEach { mode ->
                    val selected = chartMode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                            .clickable { onSelectChartMode(mode) }
                            .padding(vertical = 7.dp)
                            .testTag("analytics_chart_mode_${mode.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (bars.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Belum ada aktivitas transaksi pada periode ini.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(168.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    bars.forEachIndexed { idx, bar ->
                        key(chartMode, idx, bar.label) {
                            val isActive = idx == activeBarIndex
                            val barInteraction = remember { MutableInteractionSource() }
                            val primaryFraction = animateFloatAsState(
                                targetValue = (bar.pct / 100f).coerceIn(0f, 1f),
                                animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow),
                                label = "primaryBar_$idx"
                            )
                            val secondaryFraction = animateFloatAsState(
                                targetValue = (bar.secondaryPct / 100f).coerceIn(0f, 1f),
                                animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow),
                                label = "secondaryBar_$idx"
                            )

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .iosPressScale(barInteraction, 0.94f)
                                    .clickable(interactionSource = barInteraction, indication = null) {
                                        onSelectBar(idx)
                                    }
                                    .testTag("analytics_bar_${bar.label}"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                if (chartMode == CadenceChartMode.SPENDING) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                        contentAlignment = Alignment.BottomCenter
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .fractionalHeight(primaryFraction, minFraction = 0.12f)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(
                                                    if (isActive) VynceTheme.colors.accent
                                                    else MaterialTheme.colorScheme.primaryContainer
                                                )
                                                .then(
                                                    if (isActive) Modifier.border(
                                                        1.dp,
                                                        MaterialTheme.colorScheme.primary,
                                                        RoundedCornerShape(6.dp)
                                                    ) else Modifier
                                                )
                                        )
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                                        verticalAlignment = Alignment.Bottom
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fractionalHeight(primaryFraction, minFraction = if (bar.amount > 0) 0.10f else 0.03f)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(VynceTheme.colors.success.copy(alpha = if (isActive) 1f else 0.72f))
                                        )
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fractionalHeight(secondaryFraction, minFraction = if (bar.secondaryAmount > 0) 0.10f else 0.03f)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(VynceTheme.colors.accent.copy(alpha = if (isActive) 1f else 0.75f))
                                        )
                                    }
                                }

                                Text(
                                    text = bar.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (isActive) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }
                        }
                    }
                }

                if (chartMode == CadenceChartMode.CASHFLOW) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LegendDot(color = VynceTheme.colors.success, label = "Pemasukan")
                        LegendDot(color = VynceTheme.colors.accent, label = "Pengeluaran")
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun CategoryDonutAndListCard(
    title: String,
    emptyText: String,
    uiState: VynceUiState,
    totalAmount: Double,
    rows: List<CategoryBreakdownRow>
) {
    val accentColor = VynceTheme.colors.accent
    val forestColor = VynceTheme.colors.cardForest
    val sageColor = VynceTheme.colors.cardSage
    val slateColor = VynceTheme.colors.cardSlate
    val plumColor = VynceTheme.colors.cardPlum
    val primaryColor = MaterialTheme.colorScheme.primary
    val sliceColors = remember(rows, accentColor, forestColor, sageColor, slateColor, plumColor, primaryColor) {
        rows.map { row ->
            when (row.colorIndex % 6) {
                0 -> accentColor
                1 -> forestColor
                2 -> sageColor
                3 -> slateColor
                4 -> plumColor
                else -> primaryColor
            }
        }
    }
    val trackColor = VynceTheme.colors.surfaceContainer

    VynceSurfaceCard(
        containerColor = VynceTheme.colors.surfaceContainerLowest,
        cornerRadius = 20
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${rows.size} kategori",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (rows.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = emptyText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(124.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokePx = 18.dp.toPx()
                            val inset = strokePx / 2f
                            val arcSize = Size(size.width - strokePx, size.height - strokePx)
                            val topLeft = Offset(inset, inset)

                            drawArc(
                                color = trackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokePx)
                            )

                            val denom = totalAmount.takeIf { it > 0.0 } ?: 1.0
                            val gapDeg = if (rows.size > 1) 4f else 0f
                            var startAngle = -90f
                            rows.forEachIndexed { idx, row ->
                                val rawSweep = ((row.amount / denom) * 360.0).toFloat()
                                val sweep = max(6f, rawSweep - gapDeg)
                                drawArc(
                                    color = sliceColors[idx],
                                    startAngle = startAngle,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                                )
                                startAngle += rawSweep
                            }
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Terbesar",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${rows.first().pct}%",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = rows.first().displayName.take(9),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rows.take(4).forEachIndexed { idx, row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(sliceColors[idx])
                                    )
                                    Text(
                                        text = row.displayName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${row.pct}%",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    rows.forEachIndexed { idx, row ->
                        key(row.key) {
                            val color = sliceColors[idx]
                            val animatedCatPctState = animateFloatAsState(
                                targetValue = (row.pct / 100f).coerceIn(0.04f, 1f),
                                animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow),
                                label = "catPct_${row.key}"
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = vynceIcon(row.icon),
                                            contentDescription = null,
                                            tint = color,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = row.displayName,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${row.txCount} transaksi · ${row.pct}%",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Text(
                                        text = uiState.formatMoney(row.amount),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(CircleShape)
                                        .background(VynceTheme.colors.surfaceContainer)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fractionalWidth(animatedCatPctState, minFraction = 0.04f)
                                            .fillMaxHeight()
                                            .clip(CircleShape)
                                            .background(color)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WalletFlowBreakdownCard(
    uiState: VynceUiState,
    walletFlows: List<WalletFlowSummary>
) {
    val activeFlows = remember(walletFlows) { walletFlows.filter { it.totalActivityVolume > 0.0 } }
    val totalActivity = remember(activeFlows) { activeFlows.sumOf { it.totalActivityVolume }.coerceAtLeast(1.0) }
    val trackColor = VynceTheme.colors.surfaceContainer
    val sliceColors = listOf(
        VynceTheme.colors.accent,
        VynceTheme.colors.cardForest,
        VynceTheme.colors.cardSage,
        VynceTheme.colors.cardSlate,
        VynceTheme.colors.cardPlum,
        MaterialTheme.colorScheme.primary
    )

    VynceSurfaceCard(
        containerColor = VynceTheme.colors.surfaceContainerLowest,
        cornerRadius = 20
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Arus Dana per Kartu & Bank",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Distribusi pemakaian kantong & saldo aktif",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "${walletFlows.size} dompet",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (activeFlows.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(92.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokePx = 14.dp.toPx()
                            val inset = strokePx / 2f
                            val arcSize = Size(size.width - strokePx, size.height - strokePx)
                            val topLeft = Offset(inset, inset)
                            drawArc(
                                color = trackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokePx)
                            )
                            val gapDeg = if (activeFlows.size > 1) 4f else 0f
                            var start = -90f
                            activeFlows.forEachIndexed { idx, flow ->
                                val raw = ((flow.totalActivityVolume / totalActivity) * 360.0).toFloat()
                                val sweep = max(6f, raw - gapDeg)
                                drawArc(
                                    color = sliceColors[idx % sliceColors.size],
                                    startAngle = start,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                                )
                                start += raw
                            }
                        }
                        Text(
                            text = "${activeFlows.first().txCount}x",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        activeFlows.take(3).forEachIndexed { idx, flow ->
                            val share = ((flow.totalActivityVolume / totalActivity) * 100.0).roundToInt().coerceIn(1, 100)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(sliceColors[idx % sliceColors.size])
                                    )
                                    Text(
                                        text = "${flow.title} (${flow.bankOrCategory})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "$share%",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            if (walletFlows.isEmpty()) {
                Text(
                    text = "Tambahkan dompet atau kartu untuk memantau arus dana per sumber.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                walletFlows.forEachIndexed { idx, flow ->
                    key(flow.cardId) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(VynceTheme.colors.surfaceContainerLow),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = vynceIcon(if (flow.frozen) "lock" else flow.icon),
                                            contentDescription = null,
                                            tint = if (flow.frozen) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = flow.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (flow.frozen) {
                                                Text(
                                                    text = "FROZEN",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${flow.subtitle} · ${flow.txCount} aktivitas",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Text(
                                    text = uiState.formatMoney(flow.currentBalance),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Masuk ${uiState.formatMoney(flow.inflow)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = VynceTheme.colors.success
                                )
                                Text(
                                    text = "Keluar ${uiState.formatMoney(flow.outflow)} (${flow.outflowSharePct}%)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (idx < walletFlows.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AssetsAndDebtsSnapshotCard(
    uiState: VynceUiState,
    computed: AnalyticsComputedData
) {
    val savingsProgressPct = if (computed.totalSavingsGoal > 0.0) {
        ((computed.totalSavingsSaved / computed.totalSavingsGoal) * 100.0).roundToInt().coerceIn(0, 100)
    } else 0
    val netLiquidityAfterDebt = uiState.netWorthUSD + computed.openReceivable - computed.openPayable

    VynceSurfaceCard(
        containerColor = VynceTheme.colors.surfaceContainerLowest,
        cornerRadius = 20
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Posisi Aset, Tabungan, Hutang & Langganan",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            SnapshotRow(
                icon = "account_balance_wallet",
                label = "Total saldo likuid (${computed.walletFlows.size} kartu)",
                value = uiState.formatMoney(uiState.netWorthUSD),
                valueColor = MaterialTheme.colorScheme.onSurface
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SnapshotRow(
                icon = "savings",
                label = "Tabungan (${computed.activeSavingsPotCount} target · $savingsProgressPct%)",
                value = uiState.formatMoney(computed.totalSavingsSaved),
                valueColor = MaterialTheme.colorScheme.primary
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SnapshotRow(
                icon = "arrow_downward",
                label = "Piutang aktif (${computed.openDebtCount} terbuka)",
                value = "+${uiState.formatMoney(computed.openReceivable)}",
                valueColor = VynceTheme.colors.success
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SnapshotRow(
                icon = "arrow_upward",
                label = "Hutang aktif (${computed.settledDebtCount} lunas)",
                value = "-${uiState.formatMoney(computed.openPayable)}",
                valueColor = if (computed.openPayable > 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SnapshotRow(
                icon = "subscriptions",
                label = "Komitmen langganan (${computed.subscriptionStats.activeCount} aktif/bln)",
                value = "-${uiState.formatMoney(computed.subscriptionStats.monthlyBurn)}",
                valueColor = MaterialTheme.colorScheme.onSurface
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SnapshotRow(
                icon = "shield",
                label = "Kekayaan bersih proyeksi",
                value = uiState.formatMoney(netLiquidityAfterDebt),
                valueColor = if (netLiquidityAfterDebt >= 0.0) VynceTheme.colors.success else MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun SnapshotRow(
    icon: String,
    label: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = vynceIcon(icon),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = valueColor
        )
    }
}
