package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.SpendingCategory
import com.example.model.TransactionItem
import com.example.model.TransactionKind
import com.example.ui.VynceUiState
import com.example.ui.components.VyncePillTabRow
import com.example.ui.components.VynceSurfaceCard
import com.example.ui.components.fractionalHeight
import com.example.ui.components.fractionalWidth
import com.example.ui.components.iosPressScale
import com.example.ui.components.vynceIcon
import com.example.ui.components.vynceStaggeredReveal
import com.example.ui.theme.VynceTheme
import kotlin.math.max
import kotlin.math.roundToInt

private data class AnalyticsComputedData(
    val expenseCount: Int,
    val totalSpent: Double,
    val totalInflow: Double,
    val netSaved: Double,
    val saveRatePct: Int,
    val bars: List<BarPoint>,
    val categoryRows: List<Triple<CategorySpec, Double, Int>>
)

private enum class AnalyticsViewKey(val id: String, val label: String) {
    RECENT("recent", "Recent"),
    ALL("all", "All-time")
}

private data class BarPoint(
    val label: String,
    val amount: Double,
    val pct: Int
)

private data class CategorySpec(
    val key: String,
    val displayName: String,
    val icon: String,
    val barColor: @Composable () -> Color
)

private val BUILTIN_CATEGORY_SPECS = mapOf(
    SpendingCategory.HOUSING_UTILITIES.displayName to CategorySpec(
        key = SpendingCategory.HOUSING_UTILITIES.name,
        displayName = SpendingCategory.HOUSING_UTILITIES.displayName,
        icon = "home_work",
        barColor = { VynceTheme.colors.cardForest }
    ),
    SpendingCategory.GROCERIES_DINING.displayName to CategorySpec(
        key = SpendingCategory.GROCERIES_DINING.name,
        displayName = SpendingCategory.GROCERIES_DINING.displayName,
        icon = "shopping_bag",
        barColor = { VynceTheme.colors.accent }
    ),
    SpendingCategory.TRAVEL_TRANSIT.displayName to CategorySpec(
        key = SpendingCategory.TRAVEL_TRANSIT.name,
        displayName = SpendingCategory.TRAVEL_TRANSIT.displayName,
        icon = "train",
        barColor = { VynceTheme.colors.cardSage }
    ),
    SpendingCategory.SUBSCRIPTIONS.displayName to CategorySpec(
        key = SpendingCategory.SUBSCRIPTIONS.name,
        displayName = SpendingCategory.SUBSCRIPTIONS.displayName,
        icon = "credit_card",
        barColor = { VynceTheme.colors.cardSlate }
    ),
    SpendingCategory.COFFEE_LEISURE.displayName to CategorySpec(
        key = SpendingCategory.COFFEE_LEISURE.name,
        displayName = SpendingCategory.COFFEE_LEISURE.displayName,
        icon = "local_cafe",
        barColor = { VynceTheme.colors.cardPlum }
    )
)

private fun resolveCategorySpec(categoryName: String, colorIndex: Int): CategorySpec {
    return BUILTIN_CATEGORY_SPECS[categoryName] ?: CategorySpec(
        key = "custom_$categoryName",
        displayName = categoryName,
        icon = "label",
        barColor = {
            when (colorIndex % 5) {
                0 -> VynceTheme.colors.accent
                1 -> VynceTheme.colors.cardForest
                2 -> VynceTheme.colors.cardSage
                3 -> VynceTheme.colors.cardSlate
                else -> VynceTheme.colors.cardPlum
            }
        }
    )
}

@Composable
fun AnalyticsScreen(
    uiState: VynceUiState,
    widthSizeClass: WindowWidthSizeClass
) {
    val isExpanded = widthSizeClass == WindowWidthSizeClass.Expanded
    val bottomPad = if (isExpanded) 24.dp else 112.dp
    val haptics = LocalHapticFeedback.current

    var viewMode by remember { mutableStateOf(AnalyticsViewKey.RECENT) }
    val selectedBarByMode = remember {
        mutableStateMapOf(
            AnalyticsViewKey.RECENT to 0,
            AnalyticsViewKey.ALL to 0
        )
    }

    val scopedTransactions = remember(uiState.transactions, viewMode) {
        val nonTransfer = uiState.transactions.filter { it.kind != TransactionKind.TRANSFER }
        when (viewMode) {
            AnalyticsViewKey.RECENT -> nonTransfer.take(20)
            AnalyticsViewKey.ALL -> nonTransfer
        }
    }

    val computed = remember(scopedTransactions) {
        val recentExpenses = ArrayList<TransactionItem>(6)
        val byCat = linkedMapOf<String, Double>()
        var expenseCount = 0
        var totalSpent = 0.0
        var totalInflow = 0.0

        for (tx in scopedTransactions) {
            when (tx.kind) {
                TransactionKind.EXPENSE -> {
                    expenseCount++
                    totalSpent += tx.amount
                    val catName = tx.effectiveCategoryName
                    byCat[catName] = (byCat[catName] ?: 0.0) + tx.amount
                    if (recentExpenses.size < 6) {
                        recentExpenses.add(tx)
                    }
                }
                TransactionKind.INCOME -> {
                    totalInflow += tx.amount
                }
                TransactionKind.TRANSFER -> Unit
            }
        }

        val netSaved = max(0.0, totalInflow - totalSpent)
        val saveRatePct = if (totalInflow > 0.0) {
            ((netSaved / totalInflow) * 100.0).roundToInt().coerceIn(0, 100)
        } else 0

        val bars = if (recentExpenses.isEmpty()) {
            emptyList()
        } else {
            val slice = recentExpenses.asReversed()
            val peak = slice.maxOf { it.amount }.coerceAtLeast(1.0)
            slice.map { tx ->
                BarPoint(
                    label = tx.title.trim().take(6).ifEmpty { "Entry" },
                    amount = tx.amount,
                    pct = ((tx.amount / peak) * 100.0).roundToInt().coerceIn(14, 100)
                )
            }
        }

        val active = byCat.entries
            .filter { it.value > 0.0 }
            .sortedByDescending { it.value }
            .mapIndexed { idx, (name, amount) ->
                resolveCategorySpec(name, idx) to amount
            }
        val sumAmount = active.sumOf { it.second }.takeIf { it > 0.0 } ?: 1.0
        val categoryRows = active.map { (spec, amount) ->
            val pct = max(4, ((amount / sumAmount) * 100.0).roundToInt())
            Triple(spec, amount, pct)
        }

        AnalyticsComputedData(
            expenseCount = expenseCount,
            totalSpent = totalSpent,
            totalInflow = totalInflow,
            netSaved = netSaved,
            saveRatePct = saveRatePct,
            bars = bars,
            categoryRows = categoryRows
        )
    }

    val bars = computed.bars
    val categoryRows = computed.categoryRows
    val activeBarIndex = if (bars.isEmpty()) 0 else (selectedBarByMode[viewMode] ?: bars.lastIndex).coerceIn(0, bars.lastIndex)
    val highlightedAmount = bars.getOrNull(activeBarIndex)?.amount ?: 0.0
    val topCategory = categoryRows.firstOrNull()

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
                                text = "Total spent",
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
                            text = if (computed.expenseCount == 0) "No expenses yet" else "Across ${categoryRows.size} categories",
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
                            text = "${uiState.formatMoney(computed.totalInflow)} inflow",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (isExpanded) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        SpendingCadenceCard(
                            caption = if (bars.isEmpty()) "Record expenses to plot spending" else "Latest ${bars.size} expense entries",
                            highlightedAmount = uiState.formatMoney(highlightedAmount),
                            bars = bars,
                            activeBarIndex = activeBarIndex,
                            onSelectBar = { idx ->
                                if (uiState.settings.hapticFeedback) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                selectedBarByMode[viewMode] = idx
                            }
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        CategoriesBreakdownCard(
                            uiState = uiState,
                            categoryRows = categoryRows
                        )
                    }
                }
            }
        } else {
            item {
                SpendingCadenceCard(
                    caption = if (bars.isEmpty()) "Record expenses to plot spending" else "Latest ${bars.size} expense entries",
                    highlightedAmount = uiState.formatMoney(highlightedAmount),
                    bars = bars,
                    activeBarIndex = activeBarIndex,
                    onSelectBar = { idx ->
                        if (uiState.settings.hapticFeedback) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        selectedBarByMode[viewMode] = idx
                    }
                )
            }
            item {
                CategoriesBreakdownCard(
                    uiState = uiState,
                    categoryRows = categoryRows
                )
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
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
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (scopedTransactions.isEmpty()) "No insights yet"
                            else "Cashflow summary",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = when {
                                scopedTransactions.isEmpty() -> {
                                    "Add a wallet and log income or expense entries to see real-time category trends."
                                }
                                topCategory != null -> {
                                    "Top spend is ${topCategory.first.displayName} (${uiState.formatMoney(topCategory.second)}, ${topCategory.third}% of expenses) with a ${computed.saveRatePct}% savings rate."
                                }
                                else -> {
                                    "You have ${uiState.formatMoney(computed.totalInflow)} recorded inflow with no expenses logged yet."
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpendingCadenceCard(
    caption: String,
    highlightedAmount: String,
    bars: List<BarPoint>,
    activeBarIndex: Int,
    onSelectBar: (Int) -> Unit
) {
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Spending cadence",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = highlightedAmount,
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("analytics_highlighted_bar_amount")
                )
            }

            if (bars.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No expense activity recorded yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(164.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    bars.forEachIndexed { idx, bar ->
                        val isActive = idx == activeBarIndex
                        val barInteraction = remember { MutableInteractionSource() }
                        val fractionState = animateFloatAsState(
                            targetValue = (bar.pct / 100f).coerceIn(0.12f, 1f),
                            animationSpec = spring(
                                dampingRatio = 0.74f,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "barFraction_$idx"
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
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fractionalHeight(fractionState, minFraction = 0.12f)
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
        }
    }
}

@Composable
private fun CategoriesBreakdownCard(
    uiState: VynceUiState,
    categoryRows: List<Triple<CategorySpec, Double, Int>>
) {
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
                    text = "Categories",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${categoryRows.size} active",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (categoryRows.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Categories appear once you log expenses.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    categoryRows.forEach { (spec, amount, pct) ->
                        val animatedCatPctState = animateFloatAsState(
                            targetValue = (pct / 100f).coerceIn(0.04f, 1f),
                            animationSpec = spring(
                                dampingRatio = 0.76f,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "catPct_${spec.key}"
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
                                        imageVector = vynceIcon(spec.icon),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = spec.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = uiState.formatMoney(amount),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape)
                                    .background(VynceTheme.colors.surfaceContainer)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fractionalWidth(animatedCatPctState, minFraction = 0.04f)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(spec.barColor())
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
