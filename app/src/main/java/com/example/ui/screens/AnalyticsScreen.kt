package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.VynceUiState
import com.example.ui.components.VyncePillTabRow
import com.example.ui.components.VynceSurfaceCard
import com.example.ui.components.vynceStaggeredReveal
import com.example.ui.theme.VynceTheme

@Composable
fun AnalyticsScreen(
    uiState: VynceUiState,
    widthSizeClass: WindowWidthSizeClass
) {
    val isExpanded = widthSizeClass == WindowWidthSizeClass.Expanded
    val bottomPad = if (isExpanded) 24.dp else 112.dp
    val haptics = LocalHapticFeedback.current

    var viewMode by remember { mutableStateOf(AnalyticsViewKey.MONTH_30) }
    var chartMode by remember { mutableStateOf(CadenceChartMode.SPENDING) }
    val selectedBarByKey = remember { mutableStateMapOf<String, Int>() }

    val nowMs = remember(uiState.transactions, uiState.subscriptions, viewMode) { System.currentTimeMillis() }
    val scopedTransactions = remember(uiState.transactions, viewMode, nowMs) {
        AnalyticsCalculator.filterByPeriod(uiState.transactions, viewMode, nowMs)
    }

    val computed = remember(
        scopedTransactions,
        uiState.cards,
        uiState.savingsPots,
        uiState.debts,
        uiState.customCategories,
        uiState.subscriptions,
        uiState.potTransactions,
        viewMode,
        nowMs
    ) {
        AnalyticsCalculator.compute(
            scopedTransactions = scopedTransactions,
            cards = uiState.cards,
            savingsPots = uiState.savingsPots,
            debts = uiState.debts,
            period = viewMode,
            nowMs = nowMs,
            customCategories = uiState.customCategories,
            subscriptions = uiState.subscriptions,
            potTransactions = uiState.potTransactions
        )
    }

    val bars = if (chartMode == CadenceChartMode.SPENDING) computed.spendingBars else computed.cashflowBars
    val selectionKey = "${viewMode.id}_${chartMode.id}"
    val activeBarIndex = if (bars.isEmpty()) 0 else (selectedBarByKey[selectionKey] ?: bars.lastIndex).coerceIn(0, bars.lastIndex)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPad),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Analytics",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                VyncePillTabRow(
                    items = AnalyticsViewKey.entries.map { it.id to it.label },
                    selectedId = viewMode.id,
                    onSelect = { nextId ->
                        viewMode = AnalyticsViewKey.entries.first { it.id == nextId }
                    },
                    tagPrefix = "analytics_period"
                )
            }
        }

        item {
            CashflowHealthHeroCard(
                uiState = uiState,
                computed = computed,
                modifier = Modifier.vynceStaggeredReveal(0)
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .vynceStaggeredReveal(1),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                VynceSurfaceCard(
                    modifier = Modifier.weight(1f),
                    containerColor = VynceTheme.colors.surfaceContainerLowest,
                    cornerRadius = 20
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Total keluar",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "${computed.expenseCount} exp",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = uiState.formatMoney(computed.totalSpent),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("analytics_total_spent")
                        )
                        Text(
                            text = if (computed.expenseCount == 0) "Belum ada pengeluaran"
                            else "Across ${computed.expenseCategories.size} kategori",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                VynceSurfaceCard(
                    modifier = Modifier.weight(1f),
                    containerColor = VynceTheme.colors.surfaceContainerLowest,
                    cornerRadius = 20
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Net saved",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                shape = CircleShape,
                                color = VynceTheme.colors.accent,
                                contentColor = VynceTheme.colors.onAccent
                            ) {
                                Text(
                                    text = "${computed.saveRatePct}%",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = uiState.formatMoney(computed.netSaved),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("analytics_net_saved")
                        )
                        Text(
                            text = "${uiState.formatMoney(computed.totalInflow)} pemasukan",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            QuickMetricsStrip(
                uiState = uiState,
                computed = computed
            )
        }

        item {
            PeriodDetailSummaryCard(
                periodLabel = viewMode.label,
                uiState = uiState,
                computed = computed
            )
        }

        if (isExpanded) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        TradingCashflowChartCard(
                            uiState = uiState,
                            candles = computed.tradingCandles,
                            onSelectCandleHaptic = {
                                if (uiState.settings.hapticFeedback) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        InteractiveCadenceCard(
                            uiState = uiState,
                            chartMode = chartMode,
                            onSelectChartMode = { chartMode = it },
                            bars = bars,
                            activeBarIndex = activeBarIndex,
                            onSelectBar = { idx ->
                                if (uiState.settings.hapticFeedback) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                selectedBarByKey[selectionKey] = idx
                            }
                        )
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        CategoryDonutAndListCard(
                            title = "Rincian pengeluaran",
                            emptyText = "Kategori pengeluaran akan tampil setelah kamu mencatat transaksi.",
                            uiState = uiState,
                            totalAmount = computed.totalSpent,
                            rows = computed.expenseCategories
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        SubscriptionsAnalyticsCard(
                            uiState = uiState,
                            summary = computed.subscriptionStats
                        )
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        WalletFlowBreakdownCard(
                            uiState = uiState,
                            walletFlows = computed.walletFlows
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        if (computed.incomeCategories.isNotEmpty()) {
                            CategoryDonutAndListCard(
                                title = "Sumber pemasukan",
                                emptyText = "Belum ada pemasukan tercatat pada periode ini.",
                                uiState = uiState,
                                totalAmount = computed.totalInflow,
                                rows = computed.incomeCategories
                            )
                        }
                        AssetsAndDebtsSnapshotCard(
                            uiState = uiState,
                            computed = computed
                        )
                    }
                }
            }
        } else {
            item {
                TradingCashflowChartCard(
                    uiState = uiState,
                    candles = computed.tradingCandles,
                    onSelectCandleHaptic = {
                        if (uiState.settings.hapticFeedback) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                )
            }
            item {
                InteractiveCadenceCard(
                    uiState = uiState,
                    chartMode = chartMode,
                    onSelectChartMode = { chartMode = it },
                    bars = bars,
                    activeBarIndex = activeBarIndex,
                    onSelectBar = { idx ->
                        if (uiState.settings.hapticFeedback) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        selectedBarByKey[selectionKey] = idx
                    }
                )
            }
            item {
                CategoryDonutAndListCard(
                    title = "Rincian pengeluaran",
                    emptyText = "Kategori pengeluaran akan tampil setelah kamu mencatat transaksi.",
                    uiState = uiState,
                    totalAmount = computed.totalSpent,
                    rows = computed.expenseCategories
                )
            }
            if (computed.incomeCategories.isNotEmpty()) {
                item {
                    CategoryDonutAndListCard(
                        title = "Sumber pemasukan",
                        emptyText = "Belum ada pemasukan tercatat pada periode ini.",
                        uiState = uiState,
                        totalAmount = computed.totalInflow,
                        rows = computed.incomeCategories
                    )
                }
            }
            item {
                SubscriptionsAnalyticsCard(
                    uiState = uiState,
                    summary = computed.subscriptionStats
                )
            }
            item {
                WalletFlowBreakdownCard(
                    uiState = uiState,
                    walletFlows = computed.walletFlows
                )
            }
            item {
                AssetsAndDebtsSnapshotCard(
                    uiState = uiState,
                    computed = computed
                )
            }
        }
    }
}
