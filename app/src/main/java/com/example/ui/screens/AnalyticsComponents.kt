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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CustomCategory
import com.example.model.DebtKind
import com.example.model.DebtRecord
import com.example.model.DebtStatus
import com.example.model.SavingPot
import com.example.model.SpendingCategory
import com.example.model.TransactionItem
import com.example.model.TransactionKind
import com.example.model.WalletCard
import com.example.ui.VynceUiState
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
    val icon: String,
    val currentBalance: Double,
    val inflow: Double,
    val outflow: Double,
    val transferVolume: Double,
    val txCount: Int,
    val outflowSharePct: Int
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
    val avgPerExpense: Double,
    val largestExpense: TransactionItem?,
    val spendingBars: List<BarPoint>,
    val cashflowBars: List<BarPoint>,
    val expenseCategories: List<CategoryBreakdownRow>,
    val incomeCategories: List<CategoryBreakdownRow>,
    val walletFlows: List<WalletFlowSummary>,
    val totalSavingsSaved: Double,
    val totalSavingsGoal: Double,
    val openReceivable: Double,
    val openPayable: Double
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
        customCategories: List<CustomCategory> = emptyList()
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
                icon = card.icon,
                currentBalance = card.balance,
                inflow = inc,
                outflow = out,
                transferVolume = trf,
                txCount = cnt,
                outflowSharePct = share
            )
        }.sortedWith(compareByDescending<WalletFlowSummary> { it.outflow + it.inflow + it.transferVolume }.thenByDescending { it.currentBalance })

        val totalSavingsSaved = savingsPots.sumOf { it.saved }
        val totalSavingsGoal = savingsPots.sumOf { it.goal }
        val openReceivable = debts.filter { it.kind == DebtKind.RECEIVABLE && it.status != DebtStatus.SETTLED }
            .sumOf { max(0.0, it.amount - it.paidAmount) }
        val openPayable = debts.filter { it.kind == DebtKind.PAYABLE && it.status != DebtStatus.SETTLED }
            .sumOf { max(0.0, it.amount - it.paidAmount) }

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
            avgPerExpense = avgPerExpense,
            largestExpense = largestExpense,
            spendingBars = spendingBars,
            cashflowBars = cashflowBars,
            expenseCategories = expenseCategories,
            incomeCategories = incomeCategories,
            walletFlows = walletFlows,
            totalSavingsSaved = totalSavingsSaved,
            totalSavingsGoal = totalSavingsGoal,
            openReceivable = openReceivable,
            openPayable = openPayable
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
            sub = "Pengeluaran harian",
            modifier = Modifier.weight(1f)
        )
        QuickMetricTile(
            label = "Rata-rata / trx",
            value = uiState.formatMoney(computed.avgPerExpense),
            sub = "${computed.expenseCount} pengeluaran",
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
                        text = if (chartMode == CadenceChartMode.SPENDING) "Pola pengeluaran" else "Grafik arus kas",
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
    val sliceColors = rows.map { categoryChartColor(it.colorIndex) }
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
                                text = "Total",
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
                                text = "Terbesar",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                Text(
                    text = "Arus dana per kartu",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${walletFlows.size} dompet",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                                        imageVector = vynceIcon(flow.icon),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = flow.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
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
                text = "Posisi aset, tabungan & hutang",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            SnapshotRow(
                icon = "account_balance_wallet",
                label = "Total saldo likuid",
                value = uiState.formatMoney(uiState.netWorthUSD),
                valueColor = MaterialTheme.colorScheme.onSurface
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SnapshotRow(
                icon = "savings",
                label = "Target tabungan ($savingsProgressPct%)",
                value = uiState.formatMoney(computed.totalSavingsSaved),
                valueColor = MaterialTheme.colorScheme.primary
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SnapshotRow(
                icon = "arrow_downward",
                label = "Piutang aktif (akan diterima)",
                value = "+${uiState.formatMoney(computed.openReceivable)}",
                valueColor = VynceTheme.colors.success
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SnapshotRow(
                icon = "arrow_upward",
                label = "Hutang aktif (kewajiban)",
                value = "-${uiState.formatMoney(computed.openPayable)}",
                valueColor = if (computed.openPayable > 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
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

@Composable
fun ActionableInsightsCard(
    uiState: VynceUiState,
    computed: AnalyticsComputedData
) {
    val insights = remember(computed, uiState.settings.primaryCurrency, uiState.settings.privacyMode) {
        buildList {
            val topCat = computed.expenseCategories.firstOrNull()
            if (topCat != null) {
                add(
                    "Kategori terbesar adalah ${topCat.displayName} sebesar ${uiState.formatMoney(topCat.amount)} (${topCat.pct}% dari total pengeluaran, ${topCat.txCount}x transaksi)."
                )
            }
            if (computed.totalInflow > 0.0) {
                when {
                    computed.netCashflow < 0.0 -> add(
                        "Pengeluaran melampaui pemasukan sebesar ${uiState.formatMoney(abs(computed.netCashflow))}. Pertimbangkan mengurangi pos ${topCat?.displayName ?: "non-esensial"}."
                    )
                    computed.saveRatePct >= 25 -> add(
                        "Rasio tabungan sangat baik (${computed.saveRatePct}%). Sisa kas ${uiState.formatMoney(computed.netSaved)} siap dialokasikan ke pos tabungan."
                    )
                    else -> add(
                        "Rasio simpan saat ini ${computed.saveRatePct}%. Naikkan minimal ke 20% untuk cadangan darurat lebih kuat."
                    )
                }
            } else if (computed.totalSpent > 0.0) {
                add("Belum ada pemasukan tercatat pada periode ini. Catat pemasukan agar rasio arus kas dapat dihitung akurat.")
            }
            computed.largestExpense?.let { maxTx ->
                val share = if (computed.totalSpent > 0.0) ((maxTx.amount / computed.totalSpent) * 100.0).roundToInt() else 0
                add("Transaksi keluar terbesar adalah \"${maxTx.title}\" (${uiState.formatMoney(maxTx.amount)}, menyumbang $share% pengeluaran).")
            }
            if (computed.openPayable > 0.0) {
                add("Terdapat kewajiban hutang terbuka sebesar ${uiState.formatMoney(computed.openPayable)} yang perlu dijadwalkan pembayarannya.")
            }
            if (isEmpty()) {
                add("Catat pemasukan dan pengeluaran dari tombol cepat atau dompet agar analisis m-banking tampil otomatis.")
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = vynceIcon("lightbulb"),
                        contentDescription = null,
                        tint = VynceTheme.colors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = "Insight keuangan cerdas",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }

            insights.forEach { bullet ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = bullet,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
    }
}
