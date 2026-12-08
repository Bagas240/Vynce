package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CardColorKey
import com.example.model.CurrencyCode
import com.example.model.SubscriptionBrand
import com.example.model.SubscriptionCycle
import com.example.model.SubscriptionItem
import com.example.model.SubscriptionStatus
import com.example.model.WalletCard
import com.example.model.computeNextSubscriptionExpiry
import com.example.model.evaluateSubscriptionStatus
import com.example.model.parseMoneyInput
import com.example.ui.VynceUiState
import com.example.ui.components.SubscriptionBrandLogo
import com.example.ui.components.VynceModalHeader
import com.example.ui.components.VyncePrimaryButton
import com.example.ui.components.VynceSurfaceCard
import com.example.ui.components.VynceSwitch
import com.example.ui.components.iosPressScale
import com.example.ui.components.resolveSubscriptionCardStyle
import com.example.ui.components.vynceCardWobbleReveal
import com.example.ui.components.vynceIcon
import com.example.ui.components.vynceStaggeredReveal
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.VynceTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import kotlin.math.roundToLong

@Composable
fun SubscriptionsScreen(
    uiState: VynceUiState,
    widthSizeClass: WindowWidthSizeClass,
    onAddSubscription: (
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
    ) -> Unit,
    onUpdateSubscription: (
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
    ) -> Unit,
    onDeleteSubscription: (String) -> Unit,
    onToggleSubscriptionActive: (String) -> Unit,
    onReorderSubscriptions: (List<String>) -> Unit,
    onRenewSubscription: (String) -> Unit
) {
    val isExpanded = widthSizeClass == WindowWidthSizeClass.Expanded
    val bottomPad = if (isExpanded) 24.dp else 112.dp
    val haptics = LocalHapticFeedback.current

    var isFanned by remember { mutableStateOf(false) }
    var newModalOpen by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<SubscriptionItem?>(null) }

    val subs = uiState.subscriptions
    val frontSub = subs.firstOrNull()

    val stats = remember(subs) {
        val activeSubs = subs.filter { it.active }
        val monthlyBurden = activeSubs.sumOf { sub ->
            when (sub.cycle) {
                SubscriptionCycle.WEEKLY -> sub.amount * 4.33
                SubscriptionCycle.MONTHLY -> sub.amount
                SubscriptionCycle.YEARLY -> sub.amount / 12.0
            }
        }
        val overdueOrDueSoon = activeSubs.count { sub ->
            val st = evaluateSubscriptionStatus(sub).status
            st == SubscriptionStatus.OVERDUE ||
                st == SubscriptionStatus.DUE_TODAY ||
                st == SubscriptionStatus.DUE_SOON
        }
        Triple(activeSubs.size, monthlyBurden, overdueOrDueSoon)
    }

    fun triggerHaptic() {
        if (uiState.settings.hapticFeedback) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    fun bringToFront(subId: String) {
        val ids = subs.map { it.id }
        if (ids.firstOrNull() == subId) return
        val next = listOf(subId) + ids.filter { it != subId }
        triggerHaptic()
        onReorderSubscriptions(next)
    }

    fun shuffleFrontToBack(frontId: String) {
        if (subs.size < 2) return
        val ids = subs.map { it.id }
        val next = ids.filter { it != frontId } + frontId
        triggerHaptic()
        onReorderSubscriptions(next)
    }

    fun swapPositions(fromIdx: Int, toIdx: Int) {
        if (fromIdx == toIdx || fromIdx !in subs.indices || toIdx !in subs.indices) return
        val reordered = subs.map { it.id }.toMutableList()
        val moved = reordered.removeAt(fromIdx)
        reordered.add(toIdx, moved)
        triggerHaptic()
        onReorderSubscriptions(reordered)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPad),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Langganan",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${stats.first} aktif · ${uiState.formatMoney(stats.second)}/bln",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("subscriptions_monthly_total")
                    )
                }

                val addInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = { newModalOpen = true },
                    interactionSource = addInteraction,
                    modifier = Modifier
                        .height(44.dp)
                        .iosPressScale(addInteraction, 0.94f)
                        .testTag("subscriptions_add_button"),
                    shape = CircleShape,
                    color = VynceTheme.colors.accent,
                    contentColor = VynceTheme.colors.onAccent
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon("add"),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Tambah",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val hasUrgent = stats.third > 0
                VynceSurfaceCard(
                    modifier = Modifier.weight(1f),
                    containerColor = if (hasUrgent) {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                    } else {
                        VynceTheme.colors.surfaceContainerLow
                    },
                    borderColor = if (hasUrgent) {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    cornerRadius = 24
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when {
                                subs.isEmpty() -> "Pantau jadwal tagihan & expired"
                                hasUrgent -> "${stats.third} langganan perlu dibayar / telat"
                                else -> "Semua tagihan aman terkendali"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hasUrgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${subs.size} kartu",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                val fanInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = {
                        triggerHaptic()
                        isFanned = !isFanned
                    },
                    interactionSource = fanInteraction,
                    modifier = Modifier
                        .height(44.dp)
                        .iosPressScale(fanInteraction, 0.94f)
                        .testTag("subscriptions_fan_toggle"),
                    shape = CircleShape,
                    color = VynceTheme.colors.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon(if (isFanned) "expand_less" else "expand_more"),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isFanned) "Stack" else "Fan",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }

        if (isExpanded) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(modifier = Modifier.weight(7f)) {
                        SubscriptionDeck(
                            visibleSubscriptions = subs,
                            isFanned = isFanned,
                            uiState = uiState,
                            onSetFanned = { next ->
                                if (isFanned != next) {
                                    triggerHaptic()
                                    isFanned = next
                                }
                            },
                            onBringToFront = ::bringToFront,
                            onShuffleFrontToBack = ::shuffleFrontToBack,
                            onSwapPositions = ::swapPositions,
                            onRenewSubscription = { sub -> onRenewSubscription(sub.id) },
                            onEditSubscription = { sub -> editTarget = sub },
                            onToggleActive = { sub -> onToggleSubscriptionActive(sub.id) },
                            onRequestAdd = { newModalOpen = true }
                        )
                    }

                    Column(
                        modifier = Modifier.weight(5f),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        if (frontSub != null) {
                            Box(modifier = Modifier.vynceCardWobbleReveal(index = 1)) {
                                SelectedSubscriptionDetailsCard(
                                    sub = frontSub,
                                    uiState = uiState,
                                    onRenew = { onRenewSubscription(frontSub.id) },
                                    onEdit = { editTarget = frontSub },
                                    onToggleActive = { onToggleSubscriptionActive(frontSub.id) }
                                )
                            }
                        }
                        if (subs.isNotEmpty()) {
                            Box(modifier = Modifier.vynceStaggeredReveal(2)) {
                                SubscriptionScheduleListCard(
                                    subs = subs,
                                    uiState = uiState,
                                    onSelectSub = ::bringToFront
                                )
                            }
                        }
                    }
                }
            }
        } else {
            item {
                SubscriptionDeck(
                    visibleSubscriptions = subs,
                    isFanned = isFanned,
                    uiState = uiState,
                    onSetFanned = { next ->
                        if (isFanned != next) {
                            triggerHaptic()
                            isFanned = next
                        }
                    },
                    onBringToFront = ::bringToFront,
                    onShuffleFrontToBack = ::shuffleFrontToBack,
                    onSwapPositions = ::swapPositions,
                    onRenewSubscription = { sub -> onRenewSubscription(sub.id) },
                    onEditSubscription = { sub -> editTarget = sub },
                    onToggleActive = { sub -> onToggleSubscriptionActive(sub.id) },
                    onRequestAdd = { newModalOpen = true }
                )
            }
            if (frontSub != null) {
                item {
                    Box(modifier = Modifier.vynceCardWobbleReveal(index = 1)) {
                        SelectedSubscriptionDetailsCard(
                            sub = frontSub,
                            uiState = uiState,
                            onRenew = { onRenewSubscription(frontSub.id) },
                            onEdit = { editTarget = frontSub },
                            onToggleActive = { onToggleSubscriptionActive(frontSub.id) }
                        )
                    }
                }
            }
            if (subs.isNotEmpty()) {
                item {
                    Box(modifier = Modifier.vynceStaggeredReveal(2)) {
                        SubscriptionScheduleListCard(
                            subs = subs,
                            uiState = uiState,
                            onSelectSub = ::bringToFront
                        )
                    }
                }
            }
        }
    }

    if (newModalOpen) {
        SubscriptionEditorSheet(
            editing = null,
            cards = uiState.cards,
            primaryCurrency = uiState.settings.primaryCurrency,
            onDismiss = { newModalOpen = false },
            onSave = { name, brandKey, planLabel, amountUsd, cycle, subDate, expDate, walletId, color, autoRenew, _, notes ->
                onAddSubscription(
                    name,
                    brandKey,
                    planLabel,
                    amountUsd,
                    cycle,
                    subDate,
                    expDate,
                    walletId,
                    color,
                    autoRenew,
                    notes
                )
                newModalOpen = false
            }
        )
    }

    editTarget?.let { target ->
        SubscriptionEditorSheet(
            editing = target,
            cards = uiState.cards,
            primaryCurrency = uiState.settings.primaryCurrency,
            onDismiss = { editTarget = null },
            onSave = { name, brandKey, planLabel, amountUsd, cycle, subDate, expDate, walletId, color, autoRenew, active, notes ->
                onUpdateSubscription(
                    target.id,
                    name,
                    brandKey,
                    planLabel,
                    amountUsd,
                    cycle,
                    subDate,
                    expDate,
                    walletId,
                    color,
                    autoRenew,
                    active,
                    notes
                )
                editTarget = null
            },
            onDelete = {
                onDeleteSubscription(target.id)
                editTarget = null
            }
        )
    }
}

@Composable
private fun SelectedSubscriptionDetailsCard(
    sub: SubscriptionItem,
    uiState: VynceUiState,
    onRenew: () -> Unit,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit
) {
    val statusInfo = remember(sub.expiryDate, sub.active) {
        evaluateSubscriptionStatus(sub)
    }
    val linkedCard = remember(sub.walletCardId, uiState.cards) {
        uiState.cards.firstOrNull { it.id == sub.walletCardId }
    }
    val statusColor = when (statusInfo.status) {
        SubscriptionStatus.OVERDUE -> MaterialTheme.colorScheme.error
        SubscriptionStatus.DUE_TODAY, SubscriptionStatus.DUE_SOON -> MaterialTheme.colorScheme.tertiary
        SubscriptionStatus.PAUSED -> MaterialTheme.colorScheme.onSurfaceVariant
        SubscriptionStatus.ACTIVE -> VynceTheme.colors.success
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
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SubscriptionBrandLogo(
                        brand = sub.resolvedBrand,
                        size = 42.dp,
                        onBrandCard = false
                    )
                    Column {
                        Text(
                            text = sub.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = statusInfo.detailText,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor
                        )
                    }
                }
                Text(
                    text = "${uiState.formatMoney(sub.amount)}${sub.cycle.shortLabel}",
                    style = MonoTextStyle.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                VynceSurfaceCard(
                    modifier = Modifier.weight(1f),
                    containerColor = VynceTheme.colors.surfaceContainerLow,
                    cornerRadius = 14
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Mulai langganan",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = sub.subscribedDate,
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                VynceSurfaceCard(
                    modifier = Modifier.weight(1f),
                    containerColor = VynceTheme.colors.surfaceContainerLow,
                    cornerRadius = 14
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Waktu expired",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = sub.expiryDate,
                            style = MonoTextStyle,
                            color = statusColor
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = linkedCard?.let { "Kartu: ${it.title}" } ?: "Sumber pembayaran: Manual / belum dipilih",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (sub.autoRenew) "Auto-renew ON" else "Manual",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (sub.autoRenew) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (sub.notes.isNotBlank()) {
                Text(
                    text = sub.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = onRenew,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("subscription_detail_renew_button"),
                    shape = CircleShape,
                    color = VynceTheme.colors.accent,
                    contentColor = VynceTheme.colors.onAccent
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Icon(
                            imageVector = vynceIcon("autorenew"),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = " Bayar / Perpanjang",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                Surface(
                    onClick = onEdit,
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("subscription_detail_edit_button"),
                    shape = CircleShape,
                    color = VynceTheme.colors.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon("edit"),
                            contentDescription = "Edit langganan",
                            modifier = Modifier.size(16.dp)
                        )
                        Text("Edit", style = MaterialTheme.typography.labelMedium)
                    }
                }
                Surface(
                    onClick = onToggleActive,
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("subscription_detail_toggle_button"),
                    shape = CircleShape,
                    color = VynceTheme.colors.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (sub.active) "Jeda" else "Aktif",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SubscriptionScheduleListCard(
    subs: List<SubscriptionItem>,
    uiState: VynceUiState,
    onSelectSub: (String) -> Unit
) {
    val sorted = remember(subs) {
        subs.sortedWith(
            compareBy<SubscriptionItem> {
                when (evaluateSubscriptionStatus(it).status) {
                    SubscriptionStatus.OVERDUE -> 0
                    SubscriptionStatus.DUE_TODAY -> 1
                    SubscriptionStatus.DUE_SOON -> 2
                    SubscriptionStatus.ACTIVE -> 3
                    SubscriptionStatus.PAUSED -> 4
                }
            }.thenBy { it.expiryDate }
        )
    }

    VynceSurfaceCard(
        containerColor = VynceTheme.colors.surfaceContainerLowest,
        cornerRadius = 20
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Jadwal & Status Expired",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Ketuk untuk fokus",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            sorted.forEachIndexed { idx, item ->
                val st = evaluateSubscriptionStatus(item)
                val badgeColor = when (st.status) {
                    SubscriptionStatus.OVERDUE -> MaterialTheme.colorScheme.error
                    SubscriptionStatus.DUE_TODAY, SubscriptionStatus.DUE_SOON -> MaterialTheme.colorScheme.tertiary
                    SubscriptionStatus.PAUSED -> MaterialTheme.colorScheme.onSurfaceVariant
                    SubscriptionStatus.ACTIVE -> VynceTheme.colors.success
                }
                if (idx > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectSub(item.id) }
                        .padding(vertical = 6.dp)
                        .testTag("subscription_schedule_row_${item.id}"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SubscriptionBrandLogo(
                            brand = item.resolvedBrand,
                            size = 34.dp,
                            onBrandCard = false
                        )
                        Column {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${st.badgeText} · ${item.expiryDate}",
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = "${uiState.formatMoney(item.amount)}${item.cycle.shortLabel}",
                        style = MonoTextStyle.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubscriptionEditorSheet(
    editing: SubscriptionItem?,
    cards: List<WalletCard>,
    primaryCurrency: CurrencyCode,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        brandKey: String,
        planLabel: String,
        amountUsd: Double,
        cycle: SubscriptionCycle,
        subscribedDate: String,
        expiryDate: String,
        walletCardId: String,
        color: CardColorKey,
        autoRenew: Boolean,
        active: Boolean,
        notes: String
    ) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val today = remember { LocalDate.now() }

    var name by remember { mutableStateOf(editing?.name.orEmpty()) }
    var manualBrandOverride by remember {
        mutableStateOf(
            editing != null && SubscriptionBrand.fromKey(editing.brandKey) != SubscriptionBrand.detectFromName(editing.name)
        )
    }
    var selectedBrand by remember {
        mutableStateOf(editing?.resolvedBrand ?: SubscriptionBrand.CUSTOM)
    }
    var planLabel by remember { mutableStateOf(editing?.planLabel.orEmpty()) }
    var amountInput by remember {
        val initial = editing?.amount?.let { usd ->
            val converted = primaryCurrency.fromUsdBase(usd)
            if (primaryCurrency == CurrencyCode.IDR) {
                converted.roundToLong().toString()
            } else {
                String.format(Locale.US, "%.2f", converted)
            }
        }.orEmpty()
        mutableStateOf(initial)
    }
    var selectedCycle by remember { mutableStateOf(editing?.cycle ?: SubscriptionCycle.MONTHLY) }
    var subscribedDate by remember { mutableStateOf(editing?.subscribedDate ?: today.toString()) }
    var expiryDate by remember {
        mutableStateOf(
            editing?.expiryDate ?: computeNextSubscriptionExpiry(today, SubscriptionCycle.MONTHLY).toString()
        )
    }
    var walletCardId by remember {
        mutableStateOf(
            editing?.walletCardId
                ?: cards.firstOrNull { !it.frozen }?.id
                ?: cards.firstOrNull()?.id.orEmpty()
        )
    }
    var selectedColor by remember { mutableStateOf(editing?.color ?: CardColorKey.CARD_SLATE) }
    var autoRenew by remember { mutableStateOf(editing?.autoRenew ?: true) }
    var active by remember { mutableStateOf(editing?.active ?: true) }
    var notes by remember { mutableStateOf(editing?.notes.orEmpty()) }

    var showStartDatePicker by remember { mutableStateOf(false) }
    var showExpiryDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val previewStyle = resolveSubscriptionCardStyle(brand = selectedBrand, fallbackColorKey = selectedColor)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = VynceTheme.colors.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            VynceModalHeader(
                title = if (editing == null) "Tambah Langganan" else "Edit Langganan",
                onClose = onDismiss,
                closeTag = "subscription_modal_close"
            )

            // Live brand card preview
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp),
                shape = RoundedCornerShape(18.dp),
                color = previewStyle.primaryColor,
                border = BorderStroke(1.dp, previewStyle.borderColor)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Use live gradient via style
                    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(brush = previewStyle.brush)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            SubscriptionBrandLogo(brand = selectedBrand, size = 40.dp, onBrandCard = true)
                            Column {
                                Text(
                                    text = name.ifBlank {
                                        if (selectedBrand == SubscriptionBrand.CUSTOM) "Nama Layanan" else selectedBrand.displayName
                                    },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = previewStyle.fgColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (selectedBrand == SubscriptionBrand.CUSTOM) {
                                        "Warna kustom · ${selectedCycle.label}"
                                    } else {
                                        "Otomatis tema ${selectedBrand.displayName}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = previewStyle.fgColor.copy(alpha = 0.84f)
                                )
                            }
                        }
                        Text(
                            text = "Exp $expiryDate",
                            style = MonoTextStyle,
                            color = previewStyle.fgColor.copy(alpha = 0.90f)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { updated ->
                    name = updated
                    if (!manualBrandOverride) {
                        selectedBrand = SubscriptionBrand.detectFromName(updated)
                    }
                },
                label = { Text("Nama langganan (mis. Spotify, YouTube Music, Netflix)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("subscription_name_input")
            )

            Text(
                text = "Logo & Warna Otomatis",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (SubscriptionBrand.selectableBrands + SubscriptionBrand.CUSTOM).forEach { brandOption ->
                    val selected = selectedBrand == brandOption
                    Surface(
                        onClick = {
                            selectedBrand = brandOption
                            manualBrandOverride = true
                            if (name.isBlank() && brandOption != SubscriptionBrand.CUSTOM) {
                                name = brandOption.displayName
                            }
                        },
                        shape = CircleShape,
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else VynceTheme.colors.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.testTag("subscription_brand_chip_${brandOption.key}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SubscriptionBrandLogo(
                                brand = brandOption,
                                size = 22.dp,
                                onBrandCard = false
                            )
                            Text(
                                text = brandOption.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }
                }
            }

            if (selectedBrand == SubscriptionBrand.CUSTOM) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Warna kartu",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    WALLET_SWATCHES.forEach { (key, _) ->
                        val isSelected = selectedColor == key
                        val colorSample = Color(
                            when (key) {
                                CardColorKey.CARD_MINT -> 0xFF59A4F5
                                CardColorKey.CARD_FOREST -> 0xFF1F6ED4
                                CardColorKey.CARD_SAND -> 0xFFE7EFF7
                                CardColorKey.CARD_SLATE -> 0xFF2B4C73
                                CardColorKey.CARD_SAGE -> 0xFF9AC9FA
                                CardColorKey.CARD_PLUM -> 0xFF355699
                            }
                        )
                        Surface(
                            onClick = { selectedColor = key },
                            shape = CircleShape,
                            color = colorSample,
                            border = BorderStroke(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.size(30.dp)
                        ) {}
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it },
                    label = { Text("Biaya (${primaryCurrency.name})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("subscription_amount_input")
                )
                OutlinedTextField(
                    value = planLabel,
                    onValueChange = { planLabel = it },
                    label = { Text("Paket") },
                    placeholder = { Text("Premium") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("subscription_plan_input")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SubscriptionCycle.entries.forEach { cycle ->
                    val activeCycle = selectedCycle == cycle
                    Surface(
                        onClick = {
                            selectedCycle = cycle
                            runCatching { LocalDate.parse(subscribedDate.trim()) }.getOrNull()?.let { start ->
                                expiryDate = computeNextSubscriptionExpiry(start, cycle).toString()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("subscription_cycle_${cycle.name.lowercase()}"),
                        shape = CircleShape,
                        color = if (activeCycle) MaterialTheme.colorScheme.primaryContainer else VynceTheme.colors.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (activeCycle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = cycle.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (activeCycle) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = subscribedDate,
                    onValueChange = { subscribedDate = it },
                    label = { Text("Langganan kapan") },
                    placeholder = { Text("YYYY-MM-DD") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = { showStartDatePicker = true }) {
                            Icon(
                                imageVector = vynceIcon("event_repeat"),
                                contentDescription = "Pilih tanggal mulai"
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("subscription_start_date_input")
                )
                OutlinedTextField(
                    value = expiryDate,
                    onValueChange = { expiryDate = it },
                    label = { Text("Expired kapan") },
                    placeholder = { Text("YYYY-MM-DD") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = { showExpiryDatePicker = true }) {
                            Icon(
                                imageVector = vynceIcon("event_repeat"),
                                contentDescription = "Pilih tanggal expired"
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("subscription_expiry_date_input")
                )
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val baseDate = runCatching { LocalDate.parse(subscribedDate.trim()) }.getOrNull() ?: today
                QuickDateChip("Mulai hari ini") {
                    subscribedDate = today.toString()
                    expiryDate = computeNextSubscriptionExpiry(today, selectedCycle).toString()
                }
                QuickDateChip("+7 hari") {
                    expiryDate = baseDate.plusWeeks(1).toString()
                }
                QuickDateChip("+1 bulan") {
                    expiryDate = baseDate.plusMonths(1).toString()
                }
                QuickDateChip("+1 tahun") {
                    expiryDate = baseDate.plusYears(1).toString()
                }
            }

            if (cards.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Kartu sumber pembayaran",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        cards.forEach { card ->
                            val selected = walletCardId == card.id
                            Surface(
                                onClick = {
                                    if (!card.frozen) {
                                        walletCardId = card.id
                                    }
                                },
                                enabled = !card.frozen,
                                shape = CircleShape,
                                color = when {
                                    selected -> MaterialTheme.colorScheme.primaryContainer
                                    card.frozen -> VynceTheme.colors.surfaceContainerHigh
                                    else -> VynceTheme.colors.surfaceContainerLow
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Text(
                                    text = if (card.frozen) "${card.title} (Frozen)" else card.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = when {
                                        selected -> MaterialTheme.colorScheme.onPrimaryContainer
                                        card.frozen -> MaterialTheme.colorScheme.onSurfaceVariant
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                    if (cards.any { it.id == walletCardId && it.frozen }) {
                        Text(
                            text = "Kartu pembayar sedang dibekukan (Frozen). Pilih kartu lain agar perpanjangan tidak terblokir.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Perpanjangan otomatis",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Tandai langganan ini berulang otomatis tiap siklus",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                VynceSwitch(checked = autoRenew, onCheckedChange = { autoRenew = it })
            }

            if (editing != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Status langganan aktif",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    VynceSwitch(checked = active, onCheckedChange = { active = it })
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Catatan (opsional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            errorMsg?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            VyncePrimaryButton(
                text = if (editing == null) "Simpan Langganan" else "Simpan Perubahan",
                onClick = {
                    val trimmedName = name.trim()
                    val parsedAmount = parseMoneyInput(amountInput, primaryCurrency)
                    val validStart = runCatching { LocalDate.parse(subscribedDate.trim()) }.getOrNull()
                    val validExpiry = runCatching { LocalDate.parse(expiryDate.trim()) }.getOrNull()
                    when {
                        trimmedName.isEmpty() -> errorMsg = "Nama langganan wajib diisi."
                        parsedAmount == null || parsedAmount <= 0.0 -> errorMsg = "Masukkan biaya langganan yang valid."
                        validStart == null -> errorMsg = "Format tanggal mulai harus YYYY-MM-DD."
                        validExpiry == null -> errorMsg = "Format tanggal expired harus YYYY-MM-DD."
                        else -> {
                            errorMsg = null
                            onSave(
                                trimmedName,
                                selectedBrand.key,
                                planLabel.trim(),
                                primaryCurrency.toUsdBase(parsedAmount),
                                selectedCycle,
                                validStart.toString(),
                                validExpiry.toString(),
                                walletCardId,
                                selectedColor,
                                autoRenew,
                                active,
                                notes.trim()
                            )
                        }
                    }
                },
                modifier = Modifier.testTag("subscription_save_button")
            )

            if (onDelete != null) {
                TextButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("subscription_delete_button")
                ) {
                    Icon(
                        imageVector = vynceIcon("delete_outline"),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = " Hapus Langganan",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }

    if (showStartDatePicker) {
        SubscriptionDatePickerDialog(
            initialDate = subscribedDate,
            onDismiss = { showStartDatePicker = false },
            onConfirm = { picked ->
                subscribedDate = picked
                showStartDatePicker = false
            }
        )
    }

    if (showExpiryDatePicker) {
        SubscriptionDatePickerDialog(
            initialDate = expiryDate,
            onDismiss = { showExpiryDatePicker = false },
            onConfirm = { picked ->
                expiryDate = picked
                showExpiryDatePicker = false
            }
        )
    }

    if (showDeleteConfirm && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Hapus Langganan?") },
            text = { Text("Kartu langganan ${editing?.name.orEmpty()} akan dihapus dari daftar Anda.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    }
                ) {
                    Text("Hapus", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun QuickDateChip(
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = VynceTheme.colors.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubscriptionDatePickerDialog(
    initialDate: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val initialMillis = remember(initialDate) {
        val parsed = runCatching { LocalDate.parse(initialDate.trim()) }.getOrNull() ?: LocalDate.now()
        parsed.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = pickerState.selectedDateMillis
                    if (millis != null) {
                        val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        onConfirm(picked.toString())
                    } else {
                        onDismiss()
                    }
                }
            ) {
                Text("Pilih")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    ) {
        DatePicker(state = pickerState)
    }
}
