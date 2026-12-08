package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.PageId
import com.example.model.SubscriptionCycle
import com.example.model.SubscriptionItem
import com.example.model.SubscriptionStatus
import com.example.model.TransactionItem
import com.example.model.TransactionKind
import com.example.model.WalletCard
import com.example.model.evaluateSubscriptionStatus
import com.example.ui.VynceUiState
import com.example.ui.components.SubscriptionBrandLogo
import com.example.ui.components.VynceHeroCard
import com.example.ui.components.VynceSurfaceCard
import com.example.ui.components.iosPressScale
import com.example.ui.components.vynceCardWobbleReveal
import com.example.ui.components.vynceIcon
import com.example.ui.components.vynceStaggeredReveal
import com.example.ui.theme.VynceTheme

@Composable
fun DashboardScreen(
    uiState: VynceUiState,
    widthSizeClass: WindowWidthSizeClass,
    onNavigate: (PageId) -> Unit,
    onOpenQuickAdd: (TransactionKind) -> Unit,
    onOpenTransfer: () -> Unit,
    onTogglePrivacy: () -> Unit,
    onSelectTransaction: (TransactionItem) -> Unit
) {
    val isExpanded = widthSizeClass == WindowWidthSizeClass.Expanded
    val bottomPad = if (isExpanded) 24.dp else 112.dp
    val snapshotCards = remember(uiState.cards) { uiState.cards.take(4) }
    val recentTransactions = remember(uiState.transactions) { uiState.transactions.take(7) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPad),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        if (isExpanded) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(7f),
                        verticalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        DashboardHeroCard(
                            uiState = uiState,
                            onOpenQuickAdd = onOpenQuickAdd,
                            onOpenTransfer = onOpenTransfer,
                            onTogglePrivacy = onTogglePrivacy,
                            modifier = Modifier.vynceStaggeredReveal(0)
                        )
                        SubscriptionsSnapshotSection(
                            uiState = uiState,
                            subscriptions = uiState.subscriptions,
                            onOpenSubscriptions = { onNavigate(PageId.SUBSCRIPTIONS) },
                            modifier = Modifier.vynceStaggeredReveal(1)
                        )
                        BalancesSnapshotSection(
                            uiState = uiState,
                            snapshotCards = snapshotCards,
                            onManageWallet = { onNavigate(PageId.WALLET) },
                            modifier = Modifier.vynceStaggeredReveal(2)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(5f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        RecentTransactionsSection(
                            uiState = uiState,
                            transactions = recentTransactions,
                            onSeeInsights = { onNavigate(PageId.ANALYTICS) },
                            onSelectTransaction = onSelectTransaction,
                            modifier = Modifier.vynceStaggeredReveal(3)
                        )
                    }
                }
            }
        } else {
            item {
                DashboardHeroCard(
                    uiState = uiState,
                    onOpenQuickAdd = onOpenQuickAdd,
                    onOpenTransfer = onOpenTransfer,
                    onTogglePrivacy = onTogglePrivacy,
                    modifier = Modifier.vynceStaggeredReveal(0)
                )
            }
            item {
                SubscriptionsSnapshotSection(
                    uiState = uiState,
                    subscriptions = uiState.subscriptions,
                    onOpenSubscriptions = { onNavigate(PageId.SUBSCRIPTIONS) },
                    modifier = Modifier.vynceStaggeredReveal(1)
                )
            }
            item {
                BalancesSnapshotSection(
                    uiState = uiState,
                    snapshotCards = snapshotCards,
                    onManageWallet = { onNavigate(PageId.WALLET) },
                    modifier = Modifier.vynceStaggeredReveal(2)
                )
            }
            item {
                RecentTransactionsSection(
                    uiState = uiState,
                    transactions = recentTransactions,
                    onSeeInsights = { onNavigate(PageId.ANALYTICS) },
                    onSelectTransaction = onSelectTransaction,
                    modifier = Modifier.vynceStaggeredReveal(3)
                )
            }
        }
    }
}

@Composable
private fun DashboardHeroCard(
    uiState: VynceUiState,
    onOpenQuickAdd: (TransactionKind) -> Unit,
    onOpenTransfer: () -> Unit,
    onTogglePrivacy: () -> Unit,
    modifier: Modifier = Modifier
) {
    val netFlow = remember(uiState.transactions) {
        var total = 0.0
        for (tx in uiState.transactions) {
            when (tx.kind) {
                TransactionKind.INCOME -> total += tx.amount
                TransactionKind.EXPENSE -> total -= tx.amount
                TransactionKind.TRANSFER -> Unit
            }
        }
        total
    }
    val hasActivity = uiState.cards.isNotEmpty() || uiState.transactions.isNotEmpty()
    val accountsLabel = if (uiState.cards.size == 1) "1 account" else "${uiState.cards.size} accounts"

    VynceHeroCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Total net worth",
                style = MaterialTheme.typography.labelMedium,
                color = VynceTheme.colors.heroSubtext
            )
            Surface(
                shape = CircleShape,
                color = VynceTheme.colors.accent,
                contentColor = VynceTheme.colors.onAccent
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = vynceIcon("account_balance_wallet"),
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = accountsLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum"
                        )
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = uiState.formatMoney(uiState.netWorthUSD),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = VynceTheme.colors.onHeroContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .testTag("dashboard_net_worth")
                )
                IconButton(
                    onClick = onTogglePrivacy,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(VynceTheme.colors.onHeroContainer.copy(alpha = 0.14f))
                        .testTag("dashboard_privacy_toggle")
                ) {
                    Icon(
                        imageVector = vynceIcon(
                            if (uiState.settings.privacyMode) "visibility_off" else "visibility"
                        ),
                        contentDescription = if (uiState.settings.privacyMode) {
                            "Show nominal balances"
                        } else {
                            "Hide nominal balances"
                        },
                        tint = VynceTheme.colors.onHeroContainer,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            Text(
                text = if (!hasActivity) {
                    "Add a wallet card or transaction to begin"
                } else {
                    "${uiState.formatMoney(netFlow, signed = true)} recorded net cashflow"
                },
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFeatureSettings = "tnum"
                ),
                color = VynceTheme.colors.heroSubtext
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val incomeInteraction = remember { MutableInteractionSource() }
            Surface(
                onClick = { onOpenQuickAdd(TransactionKind.INCOME) },
                interactionSource = incomeInteraction,
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .iosPressScale(incomeInteraction, 0.95f)
                    .testTag("dashboard_income_button"),
                shape = CircleShape,
                color = VynceTheme.colors.accent,
                contentColor = VynceTheme.colors.onAccent
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = vynceIcon("arrow_downward"),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Income",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            val expenseInteraction = remember { MutableInteractionSource() }
            Surface(
                onClick = { onOpenQuickAdd(TransactionKind.EXPENSE) },
                interactionSource = expenseInteraction,
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .iosPressScale(expenseInteraction, 0.95f)
                    .testTag("dashboard_expense_button"),
                shape = CircleShape,
                color = VynceTheme.colors.cardSlate,
                contentColor = VynceTheme.colors.onCardSlate
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = vynceIcon("arrow_upward"),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Expense",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            val transferInteraction = remember { MutableInteractionSource() }
            Surface(
                onClick = onOpenTransfer,
                interactionSource = transferInteraction,
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .iosPressScale(transferInteraction, 0.95f)
                    .testTag("dashboard_transfer_button"),
                shape = CircleShape,
                color = VynceTheme.colors.onHeroContainer.copy(alpha = 0.10f),
                contentColor = VynceTheme.colors.onHeroContainer,
                border = BorderStroke(1.dp, VynceTheme.colors.onHeroContainer.copy(alpha = 0.20f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = vynceIcon("swap_horiz"),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Transfer",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SubscriptionsSnapshotSection(
    uiState: VynceUiState,
    subscriptions: List<SubscriptionItem>,
    onOpenSubscriptions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeSubs = remember(subscriptions) { subscriptions.filter { it.active } }
    val monthlyCost = remember(activeSubs) {
        activeSubs.sumOf { sub ->
            when (sub.cycle) {
                SubscriptionCycle.WEEKLY -> sub.amount * 4.33
                SubscriptionCycle.MONTHLY -> sub.amount
                SubscriptionCycle.YEARLY -> sub.amount / 12.0
            }
        }
    }
    val urgentCount = remember(activeSubs) {
        activeSubs.count { sub ->
            val st = evaluateSubscriptionStatus(sub).status
            st == SubscriptionStatus.OVERDUE ||
                st == SubscriptionStatus.DUE_TODAY ||
                st == SubscriptionStatus.DUE_SOON
        }
    }

    VynceSurfaceCard(
        containerColor = VynceTheme.colors.surfaceContainerLowest,
        cornerRadius = 20,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenSubscriptions)
            .testTag("dashboard_subscriptions_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (subscriptions.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(VynceTheme.colors.surfaceContainerLow),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = vynceIcon("subscriptions"),
                            contentDescription = "Langganan",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                        subscriptions.take(3).forEach { sub ->
                            SubscriptionBrandLogo(
                                brand = sub.resolvedBrand,
                                size = 34.dp,
                                onBrandCard = false
                            )
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Langganan",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = when {
                            subscriptions.isEmpty() -> "Catat Spotify, YouTube, Apple Music & expired"
                            urgentCount > 0 -> "$urgentCount jatuh tempo / telat · ${uiState.formatMoney(monthlyCost)}/bln"
                            else -> "${activeSubs.size} aktif · ${uiState.formatMoney(monthlyCost)}/bln"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = if (urgentCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (subscriptions.isEmpty()) "Atur" else "Kartu",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    imageVector = vynceIcon("chevron_right"),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun BalancesSnapshotSection(
    uiState: VynceUiState,
    snapshotCards: List<WalletCard>,
    onManageWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Your balances",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            TextButton(
                onClick = onManageWallet,
                modifier = Modifier.testTag("dashboard_manage_wallet_button")
            ) {
                Text(
                    text = if (snapshotCards.isEmpty()) "Add wallet" else "Manage wallet",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        if (snapshotCards.isEmpty()) {
            VynceSurfaceCard(
                containerColor = VynceTheme.colors.surfaceContainerLowest,
                cornerRadius = 20
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(VynceTheme.colors.surfaceContainerLow),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = vynceIcon("account_balance_wallet"),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "No wallets added yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Open Wallet to create your first card, bank, or investment account.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                snapshotCards.chunked(2).forEachIndexed { rowIdx, pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEachIndexed { colIdx, card ->
                            BalanceSnapshotCard(
                                card = card,
                                uiState = uiState,
                                onClick = onManageWallet,
                                modifier = Modifier
                                    .weight(1f)
                                    .vynceCardWobbleReveal(index = rowIdx * 2 + colIdx)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BalanceSnapshotCard(
    card: WalletCard,
    uiState: VynceUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val displayAmount = if (card.currency == "EUR") {
        uiState.formatMoney(card.balance, currencyOverride = "EUR")
    } else {
        uiState.formatMoney(card.balance)
    }
    val badgeLabel = if (card.frozen) "Frozen" else card.change.ifBlank { card.category }
    val isPositiveChange = !card.frozen && card.change.startsWith("+")
    val subtitle = if (card.number.isNotBlank()) "${card.title} · ${card.number}" else card.title
    val interaction = remember { MutableInteractionSource() }

    Surface(
        onClick = onClick,
        interactionSource = interaction,
        modifier = modifier
            .height(126.dp)
            .iosPressScale(interaction, 0.96f)
            .testTag("dashboard_balance_card_${card.id}"),
        shape = RoundedCornerShape(20.dp),
        color = VynceTheme.colors.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(VynceTheme.colors.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = vynceIcon(if (card.frozen) "lock" else card.icon),
                        contentDescription = card.title,
                        tint = if (card.frozen) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Text(
                    text = badgeLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = when {
                        card.frozen -> MaterialTheme.colorScheme.error
                        isPositiveChange -> VynceTheme.colors.success
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column {
                Text(
                    text = displayAmount,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RecentTransactionsSection(
    uiState: VynceUiState,
    transactions: List<TransactionItem>,
    onSeeInsights: () -> Unit,
    onSelectTransaction: (TransactionItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Recent transactions",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            val insightsInteraction = remember { MutableInteractionSource() }
            Surface(
                onClick = onSeeInsights,
                interactionSource = insightsInteraction,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .iosPressScale(insightsInteraction, 0.95f)
                    .testTag("dashboard_see_insights_button"),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = vynceIcon("insights"),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "See insights",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Icon(
                        imageVector = vynceIcon("chevron_right"),
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        VynceSurfaceCard(
            containerColor = VynceTheme.colors.surfaceContainerLowest,
            cornerRadius = 20
        ) {
            if (transactions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No transactions recorded yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                transactions.forEachIndexed { index, tx ->
                    val isIncome = tx.kind == TransactionKind.INCOME
                    val isTransfer = tx.kind == TransactionKind.TRANSFER
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectTransaction(tx) }
                            .padding(16.dp)
                            .testTag("transaction_row_${tx.id}"),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isIncome -> MaterialTheme.colorScheme.secondaryContainer
                                        isTransfer -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                        else -> VynceTheme.colors.surfaceContainerLow
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = vynceIcon(tx.icon),
                                contentDescription = null,
                                tint = when {
                                    isIncome -> MaterialTheme.colorScheme.onSecondaryContainer
                                    isTransfer -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tx.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = tx.subtitle,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isTransfer) {
                                    "⇄ ${uiState.formatMoney(tx.amount)}"
                                } else {
                                    uiState.formatMoney(
                                        if (isIncome) tx.amount else -tx.amount,
                                        signed = true
                                    )
                                },
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = when {
                                    isIncome -> VynceTheme.colors.success
                                    isTransfer -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                            )
                            Icon(
                                imageVector = vynceIcon("chevron_right"),
                                contentDescription = "Lihat detail transaksi",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    if (index < transactions.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}
