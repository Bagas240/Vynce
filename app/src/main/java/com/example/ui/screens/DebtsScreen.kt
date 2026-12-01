package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CurrencyCode
import com.example.model.DebtKind
import com.example.model.DebtRecord
import com.example.model.DebtStatus
import com.example.model.parseMoneyInput
import kotlin.math.roundToLong
import com.example.ui.VynceUiState
import com.example.ui.components.VynceModalHeader
import com.example.ui.components.VyncePillTabRow
import com.example.ui.components.VyncePrimaryButton
import com.example.ui.components.VynceSurfaceCard
import com.example.ui.components.fractionalWidth
import com.example.ui.components.iosPressScale
import com.example.ui.components.vynceCardWobbleReveal
import com.example.ui.components.vynceIcon
import com.example.ui.components.vynceStaggeredReveal
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.VynceTheme
import java.util.Locale

private val DEBT_KIND_OPTIONS = listOf(
    DebtKind.RECEIVABLE to "Owed to you",
    DebtKind.PAYABLE to "You owe"
)

private enum class DebtFilter(val id: String, val label: String) {
    ALL("all", "All"),
    RECEIVABLE("receivable", "Owed to you"),
    PAYABLE("payable", "You owe")
}

@Composable
fun DebtsScreen(
    uiState: VynceUiState,
    widthSizeClass: WindowWidthSizeClass,
    onAddDebt: (DebtKind, String, String, String, Double) -> Unit,
    onPayInstallment: (String, Double) -> Unit,
    onSettleDebt: (String) -> Unit,
    onDeleteDebt: (String) -> Unit
) {
    val isExpanded = widthSizeClass == WindowWidthSizeClass.Expanded
    val bottomPad = if (isExpanded) 24.dp else 112.dp

    var filter by remember { mutableStateOf(DebtFilter.ALL) }
    var recordOpen by remember { mutableStateOf(false) }
    var selectedDebtId by remember { mutableStateOf<String?>(null) }

    val summary = remember(uiState.debts) {
        val receivables = uiState.debts.filter {
            it.kind == DebtKind.RECEIVABLE && it.status != DebtStatus.SETTLED
        }
        val payables = uiState.debts.filter {
            it.kind == DebtKind.PAYABLE && it.status != DebtStatus.SETTLED
        }
        Pair(
            receivables.sumOf { it.remainingAmount } to receivables.size,
            payables.sumOf { it.remainingAmount } to payables.size
        )
    }

    val filteredDebts = remember(uiState.debts, filter) {
        when (filter) {
            DebtFilter.ALL -> uiState.debts
            DebtFilter.RECEIVABLE -> uiState.debts.filter { it.kind == DebtKind.RECEIVABLE }
            DebtFilter.PAYABLE -> uiState.debts.filter { it.kind == DebtKind.PAYABLE }
        }
    }

    val selectedDebt = remember(uiState.debts, selectedDebtId) {
        selectedDebtId?.let { id -> uiState.debts.firstOrNull { it.id == id } }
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
                        text = "Debts",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Track money owed, installments & settlements",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val recordInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = { recordOpen = true },
                    interactionSource = recordInteraction,
                    modifier = Modifier
                        .height(44.dp)
                        .iosPressScale(recordInteraction, 0.94f)
                        .testTag("debts_record_button"),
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
                            text = "Record",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .vynceStaggeredReveal(1),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val receivableSum = summary.first.first
                val receivableCount = summary.first.second
                val payableSum = summary.second.first
                val payableCount = summary.second.second

                VynceSurfaceCard(
                    modifier = Modifier
                        .weight(1f)
                        .vynceCardWobbleReveal(index = 0),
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
                                text = "Owed to you",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "$receivableCount ${if (receivableCount == 1) "person" else "people"}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = VynceTheme.colors.success,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = uiState.formatMoney(receivableSum, signed = true),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = VynceTheme.colors.success,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("debts_receivable_sum")
                        )
                        Text(
                            text = "Remaining Piutang",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                VynceSurfaceCard(
                    modifier = Modifier
                        .weight(1f)
                        .vynceCardWobbleReveal(index = 1),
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
                                text = "You owe",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Text(
                                    text = "$payableCount ${if (payableCount == 1) "person" else "people"}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = uiState.formatMoney(-payableSum, signed = true),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("debts_payable_sum")
                        )
                        Text(
                            text = "Remaining Hutang",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            VyncePillTabRow(
                items = DebtFilter.entries.map { it.id to it.label },
                selectedId = filter.id,
                onSelect = { nextId ->
                    filter = DebtFilter.entries.first { it.id == nextId }
                },
                tagPrefix = "debts_filter"
            )
        }

        item {
            VynceSurfaceCard(
                modifier = Modifier
                    .vynceCardWobbleReveal(index = 2, triggerKey = filter)
                    .animateContentSize(
                        animationSpec = spring(
                            dampingRatio = 0.84f,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ),
                containerColor = VynceTheme.colors.surfaceContainerLowest,
                cornerRadius = 20
            ) {
                if (filteredDebts.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No records in this view.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    filteredDebts.forEachIndexed { index, debt ->
                        val isReceivable = debt.kind == DebtKind.RECEIVABLE
                        val isSettled = debt.status == DebtStatus.SETTLED
                        val hasPartial = debt.paidAmount > 0.0 && !isSettled
                        val paidFractionState = animateFloatAsState(
                            targetValue = if (debt.amount > 0.0) {
                                (debt.paidAmount / debt.amount).toFloat().coerceIn(0f, 1f)
                            } else 0f,
                            animationSpec = spring(
                                dampingRatio = 0.76f,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "debtProgress_${debt.id}"
                        )
                        val (statusBg, statusFg) = when (debt.status) {
                            DebtStatus.DUE_SOON -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                            DebtStatus.SCHEDULED -> VynceTheme.colors.surfaceContainer to MaterialTheme.colorScheme.onSurfaceVariant
                            DebtStatus.SETTLED -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f) to VynceTheme.colors.success
                            DebtStatus.PENDING -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(if (isSettled) 0.65f else 1f)
                                .clickable { selectedDebtId = debt.id }
                                .padding(16.dp)
                                .testTag("debt_row_${debt.id}"),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isReceivable) MaterialTheme.colorScheme.secondaryContainer
                                            else VynceTheme.colors.cardSand
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = debt.initials,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isReceivable) MaterialTheme.colorScheme.onSecondaryContainer
                                        else VynceTheme.colors.onCardSand
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = debt.name,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            textDecoration = if (isSettled) TextDecoration.LineThrough else TextDecoration.None
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (hasPartial) {
                                            "${debt.note} · Paid ${uiState.formatMoney(debt.paidAmount)} of ${uiState.formatMoney(debt.amount)}"
                                        } else {
                                            "${debt.note} · Due ${debt.dueDate}"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    val displayBalance = if (isSettled) debt.amount else debt.remainingAmount
                                    Text(
                                        text = uiState.formatMoney(
                                            if (isReceivable) displayBalance else -displayBalance,
                                            signed = true
                                        ),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = when {
                                            isSettled -> MaterialTheme.colorScheme.onSurfaceVariant
                                            isReceivable -> VynceTheme.colors.success
                                            else -> MaterialTheme.colorScheme.error
                                        }
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = statusBg
                                    ) {
                                        Text(
                                            text = if (hasPartial) "Partial" else debt.status.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = statusFg,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            if (hasPartial) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(VynceTheme.colors.surfaceContainer)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fractionalWidth(paidFractionState, minFraction = 0.04f)
                                            .fillMaxHeight()
                                            .clip(CircleShape)
                                            .background(
                                                if (isReceivable) VynceTheme.colors.success
                                                else MaterialTheme.colorScheme.primary
                                            )
                                    )
                                }
                            }
                        }

                        if (index < filteredDebts.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }

    if (recordOpen) {
        RecordDebtSheet(
            primaryCurrency = uiState.settings.primaryCurrency,
            onDismiss = { recordOpen = false },
            onSave = { kind, name, note, dueDate, amount ->
                onAddDebt(kind, name, note, dueDate, amount)
                recordOpen = false
            }
        )
    }

    selectedDebt?.let { debt ->
        DebtDetailSheet(
            debt = debt,
            uiState = uiState,
            onDismiss = { selectedDebtId = null },
            onPayInstallment = { amt ->
                onPayInstallment(debt.id, amt)
            },
            onToggleSettle = {
                onSettleDebt(debt.id)
                selectedDebtId = null
            },
            onDelete = {
                onDeleteDebt(debt.id)
                selectedDebtId = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecordDebtSheet(
    primaryCurrency: CurrencyCode,
    onDismiss: () -> Unit,
    onSave: (DebtKind, String, String, String, Double) -> Unit
) {
    var kind by remember { mutableStateOf(DebtKind.RECEIVABLE) }
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf("Dec 22") }
    var note by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VynceTheme.colors.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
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
                title = "Record debt",
                onClose = onDismiss,
                closeTag = "record_debt_close"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DEBT_KIND_OPTIONS.forEach { (optionKind, label) ->
                    val selected = kind == optionKind
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .clickable { kind = optionKind }
                            .testTag("record_debt_kind_${optionKind.value}"),
                        shape = CircleShape,
                        color = if (selected) VynceTheme.colors.accent
                        else VynceTheme.colors.surfaceContainerLow,
                        border = if (selected) null
                        else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) VynceTheme.colors.onAccent
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Person") },
                placeholder = { Text("e.g. Elena Vance") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("record_debt_name_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount (${primaryCurrency.name})") },
                    placeholder = { Text(if (primaryCurrency == CurrencyCode.IDR) "250.000" else "120.00") },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("record_debt_amount_input")
                )
                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it },
                    label = { Text("Due date") },
                    placeholder = { Text("Dec 22") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("record_debt_due_input")
                )
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Reason / note") },
                placeholder = { Text("e.g. Hotel split") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("record_debt_note_input")
            )

            val parsedAmount = remember(amount, primaryCurrency) {
                parseMoneyInput(amount, primaryCurrency)
            }
            val minDebt = if (primaryCurrency == CurrencyCode.IDR) 1000.0 else 1.0
            VyncePrimaryButton(
                text = "Save record",
                enabled = name.isNotBlank() && parsedAmount != null && parsedAmount >= minDebt,
                onClick = {
                    val amt = parsedAmount ?: return@VyncePrimaryButton
                    onSave(kind, name, note, dueDate, primaryCurrency.toUsdBase(amt))
                },
                modifier = Modifier
                    .padding(top = 4.dp)
                    .testTag("record_debt_save_button")
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DebtDetailSheet(
    debt: DebtRecord,
    uiState: VynceUiState,
    onDismiss: () -> Unit,
    onPayInstallment: (Double) -> Unit,
    onToggleSettle: () -> Unit,
    onDelete: () -> Unit
) {
    val currency = uiState.settings.primaryCurrency
    val isReceivable = debt.kind == DebtKind.RECEIVABLE
    val isSettled = debt.status == DebtStatus.SETTLED
    fun formatPresetInput(amountUSD: Double): String {
        val converted = currency.fromUsdBase(amountUSD)
        return if (currency == CurrencyCode.IDR) {
            converted.roundToLong().toString()
        } else {
            String.format(Locale.US, "%.2f", converted)
        }
    }
    var installmentInput by remember(debt.id, debt.remainingAmount, currency) {
        mutableStateOf(
            if (debt.remainingAmount > 0.0) formatPresetInput(debt.remainingAmount / 2.0)
            else ""
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VynceTheme.colors.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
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
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = debt.initials,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Column {
                        Text(
                            text = debt.name,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${debt.note} · Due ${debt.dueDate}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("debt_detail_close"),
                    shape = CircleShape,
                    color = VynceTheme.colors.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = vynceIcon("close"),
                            contentDescription = "Close detail",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = VynceTheme.colors.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isReceivable) "Remaining owed to you" else "Remaining you owe",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = uiState.formatMoney(
                                if (isReceivable) debt.remainingAmount else -debt.remainingAmount,
                                signed = true
                            ),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (isReceivable) VynceTheme.colors.success
                            else MaterialTheme.colorScheme.error
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Paid: ${uiState.formatMoney(debt.paidAmount)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Total: ${uiState.formatMoney(debt.amount)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (!isSettled && debt.remainingAmount > 0.0) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Pay installment (Nyicil)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    val installmentPresets = remember(debt.remainingAmount) {
                        listOf(
                            "25%" to (debt.remainingAmount * 0.25),
                            "50%" to (debt.remainingAmount * 0.50),
                            "All" to debt.remainingAmount
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        installmentPresets.forEach { (label, presetVal) ->
                            Surface(
                                onClick = {
                                    installmentInput = formatPresetInput(presetVal)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .testTag("debt_installment_preset_$label"),
                                shape = CircleShape,
                                color = VynceTheme.colors.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = installmentInput,
                            onValueChange = { installmentInput = it },
                            label = { Text("Installment (${currency.name})") },
                            singleLine = true,
                            textStyle = MonoTextStyle,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("debt_installment_input")
                        )

                        val parsedInstallment = remember(installmentInput, currency) {
                            parseMoneyInput(installmentInput, currency)
                        }
                        val validInstallment = parsedInstallment != null && parsedInstallment > 0.0
                        Surface(
                            onClick = {
                                val amt = parsedInstallment ?: return@Surface
                                onPayInstallment(currency.toUsdBase(amt))
                            },
                            enabled = validInstallment,
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("debt_installment_submit"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (validInstallment) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Pay part",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = onToggleSettle,
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .testTag("debt_settle_button"),
                    shape = CircleShape,
                    color = VynceTheme.colors.accent,
                    contentColor = VynceTheme.colors.onAccent
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (isSettled) "Reopen" else "Mark settled",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                Surface(
                    onClick = onDelete,
                    modifier = Modifier
                        .height(46.dp)
                        .testTag("debt_delete_button"),
                    shape = CircleShape,
                    color = VynceTheme.colors.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Delete",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}
