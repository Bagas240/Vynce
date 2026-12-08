package com.example.ui.screens

import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CardColorKey
import com.example.model.CurrencyCode
import com.example.model.PotTransaction
import com.example.model.SavingPot
import com.example.model.WalletCard
import com.example.model.parseMoneyInput
import com.example.ui.VynceUiState
import com.example.ui.components.VynceModalHeader
import com.example.ui.components.VyncePrimaryButton
import com.example.ui.components.VynceSurfaceCard
import com.example.ui.components.VynceSwitch
import com.example.ui.components.fractionalWidth
import com.example.ui.components.iosPressScale
import com.example.ui.components.vynceIcon
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.VynceTheme
import com.example.ui.theme.containerAndContentColors
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.round
import kotlin.math.roundToInt

private val POT_ICON_OPTIONS = listOf(
    "shield" to "Dana Darurat",
    "flight_takeoff" to "Liburan",
    "home_work" to "Rumah",
    "laptop_mac" to "Gadget",
    "school" to "Pendidikan",
    "directions_car" to "Kendaraan"
)

private val POT_ACCENT_COLORS = listOf(
    CardColorKey.CARD_FOREST,
    CardColorKey.CARD_MINT,
    CardColorKey.CARD_PLUM,
    CardColorKey.CARD_SLATE,
    CardColorKey.CARD_SAGE,
    CardColorKey.CARD_SAND
)

private val IDR_TOP_UP_PRESETS = listOf(
    "50.000" to "+Rp50rb",
    "100.000" to "+Rp100rb",
    "500.000" to "+Rp500rb"
)

private fun formatPotAmountForInput(amountUsd: Double, currency: CurrencyCode): String {
    val converted = currency.fromUsdBase(amountUsd)
    if (!converted.isFinite()) return ""
    return if (currency == CurrencyCode.IDR) {
        val rounded = round(converted)
        if (abs(converted - rounded) < 0.01) {
            String.format(Locale.US, "%.0f", rounded)
        } else {
            String.format(Locale.US, "%.2f", converted)
        }
    } else {
        String.format(Locale.US, "%.2f", converted)
    }
}

@Composable
internal fun SelectedPotDetailsCard(
    pot: SavingPot,
    potHistoryCount: Int,
    uiState: VynceUiState,
    onTopUp: () -> Unit,
    onEdit: () -> Unit,
    onOpenHistory: () -> Unit,
    onRunAutoSaveNow: () -> Unit
) {
    val pct = min(100, ((pot.saved / pot.goal.coerceAtLeast(1.0)) * 100.0).roundToInt())
    val remaining = (pot.goal - pot.saved).coerceAtLeast(0.0)
    val sourceCard = remember(pot.autoSaveSourceCardId, uiState.cards) {
        uiState.cards.firstOrNull { it.id == pot.autoSaveSourceCardId }
    }
    val progressState = animateFloatAsState(
        targetValue = (pot.saved / pot.goal.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow),
        label = "selectedPotBar_${pot.id}"
    )

    VynceSurfaceCard(
        containerColor = VynceTheme.colors.surfaceContainerLowest,
        cornerRadius = 20
    ) {
        Column(
            modifier = Modifier
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = 0.82f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "POT AKTIF · ${pot.targetDate.uppercase(Locale.US)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = pot.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(VynceTheme.colors.surfaceContainer)
            ) {
                Box(
                    modifier = Modifier
                        .fractionalWidth(progressState, minFraction = if (pot.saved > 0.0) 0.04f else 0f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(VynceTheme.colors.accent)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = VynceTheme.colors.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Terkumpul",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = uiState.formatMoney(pot.saved),
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            color = VynceTheme.colors.success,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = VynceTheme.colors.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Sisa Target",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = uiState.formatMoney(remaining),
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VynceTheme.colors.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon("autorenew"),
                            contentDescription = null,
                            tint = if (pot.autoSaveEnabled) VynceTheme.colors.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (pot.autoSaveEnabled) {
                                    "Bayar otomatis aktif · ${uiState.formatMoney(pot.autoSaveMonthly)}/bln"
                                } else {
                                    "Bayar otomatis nonaktif"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (pot.autoSaveEnabled) {
                                    "Sumber: ${sourceCard?.title ?: "Setoran langsung"} · Tiap tanggal 1"
                                } else {
                                    "Aktifkan lewat menu Edit atau Auto-save"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (pot.autoSaveEnabled && remaining > 0.0) {
                        Surface(
                            onClick = onRunAutoSaveNow,
                            shape = CircleShape,
                            color = VynceTheme.colors.accent.copy(alpha = 0.14f),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("savings_selected_run_autopay")
                        ) {
                            Text(
                                text = "Bayar skrg",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = VynceTheme.colors.accent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val topUpInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = onTopUp,
                    interactionSource = topUpInteraction,
                    modifier = Modifier
                        .weight(1.1f)
                        .height(48.dp)
                        .iosPressScale(topUpInteraction, 0.95f)
                        .testTag("savings_selected_topup_button"),
                    shape = CircleShape,
                    color = VynceTheme.colors.accent,
                    contentColor = VynceTheme.colors.onAccent
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon("add"),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Top up",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                val editInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = onEdit,
                    interactionSource = editInteraction,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .iosPressScale(editInteraction, 0.95f)
                        .testTag("savings_selected_edit_button"),
                    shape = CircleShape,
                    color = VynceTheme.colors.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon("edit"),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Edit",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                val historyInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = onOpenHistory,
                    interactionSource = historyInteraction,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .iosPressScale(historyInteraction, 0.95f)
                        .testTag("savings_selected_history_button"),
                    shape = CircleShape,
                    color = VynceTheme.colors.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon("receipt_long"),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (potHistoryCount > 0) "Riwayat ($potHistoryCount)" else "Riwayat",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun TopUpPotSheet(
    pot: SavingPot,
    cards: List<WalletCard>,
    primaryCurrency: CurrencyCode,
    onDismiss: () -> Unit,
    onAddFunds: (amountUsd: Double, sourceCardId: String, note: String) -> Unit
) {
    val presets = remember(primaryCurrency) {
        if (primaryCurrency == CurrencyCode.IDR) {
            IDR_TOP_UP_PRESETS
        } else {
            listOf(
                "50" to "+${primaryCurrency.symbol}50",
                "100" to "+${primaryCurrency.symbol}100",
                "250" to "+${primaryCurrency.symbol}250"
            )
        }
    }
    var amountText by remember(pot.id, primaryCurrency) {
        mutableStateOf(if (primaryCurrency == CurrencyCode.IDR) "100.000" else "100")
    }
    var selectedSourceCardId by remember(pot.id) {
        val defaultSrc = pot.autoSaveSourceCardId.takeIf { id ->
            cards.none { it.id == id && it.frozen }
        }.orEmpty()
        mutableStateOf(defaultSrc)
    }
    var noteText by remember(pot.id) { mutableStateOf("") }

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
            VynceModalHeader(
                title = "Top up ${pot.name}",
                onClose = onDismiss,
                closeTag = "topup_close_button"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { (presetVal, presetLabel) ->
                    val selected = amountText == presetVal
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .clickable { amountText = presetVal }
                            .testTag("topup_preset_$presetVal"),
                        shape = CircleShape,
                        color = if (selected) VynceTheme.colors.accent
                        else VynceTheme.colors.surfaceContainerLow,
                        border = if (selected) null
                        else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = presetLabel,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (selected) VynceTheme.colors.onAccent
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("Nominal setoran (${primaryCurrency.name})") },
                singleLine = true,
                textStyle = MonoTextStyle,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("topup_amount_input")
            )

            if (cards.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Sumber dana (opsional)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SourceWalletChip(
                            label = "Tanpa potong dompet",
                            selected = selectedSourceCardId.isBlank(),
                            onClick = { selectedSourceCardId = "" }
                        )
                        cards.forEach { card ->
                            SourceWalletChip(
                                label = if (card.frozen) "${card.title} (Frozen)" else card.title,
                                selected = selectedSourceCardId == card.id,
                                onClick = {
                                    if (!card.frozen) {
                                        selectedSourceCardId = card.id
                                    }
                                }
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("Catatan setoran (opsional)") },
                placeholder = { Text("cth. Sisihan gaji minggu ini") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("topup_note_input")
            )

            val parsedAmount = remember(amountText, primaryCurrency) {
                parseMoneyInput(amountText, primaryCurrency)
            }
            val selectedFrozenCard = remember(selectedSourceCardId, cards) {
                cards.firstOrNull { it.id == selectedSourceCardId && it.frozen }
            }
            if (selectedFrozenCard != null) {
                Text(
                    text = "Kartu ${selectedFrozenCard.title} sedang dibekukan (Frozen). Pilih sumber lain.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            VyncePrimaryButton(
                text = if (selectedFrozenCard != null) "Kartu dibekukan (Frozen)" else "Tambah dana tabungan",
                containerColor = VynceTheme.colors.accent,
                contentColor = VynceTheme.colors.onAccent,
                enabled = selectedFrozenCard == null && parsedAmount != null && parsedAmount > 0.0,
                onClick = {
                    val amt = parsedAmount ?: return@VyncePrimaryButton
                    onAddFunds(primaryCurrency.toUsdBase(amt), selectedSourceCardId, noteText.trim())
                },
                modifier = Modifier.testTag("topup_submit_button")
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun PotEditorSheet(
    editingPot: SavingPot?,
    cards: List<WalletCard>,
    primaryCurrency: CurrencyCode,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        goalUsd: Double,
        savedUsd: Double,
        targetDate: String,
        icon: String,
        accentColor: CardColorKey,
        autoSaveEnabled: Boolean,
        autoSaveMonthlyUsd: Double,
        autoSaveSourceCardId: String
    ) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val isEdit = editingPot != null
    var name by remember(editingPot?.id) { mutableStateOf(editingPot?.name.orEmpty()) }
    var goalText by remember(editingPot?.id, primaryCurrency) {
        mutableStateOf(editingPot?.let { formatPotAmountForInput(it.goal, primaryCurrency) }.orEmpty())
    }
    var savedText by remember(editingPot?.id, primaryCurrency) {
        mutableStateOf(editingPot?.let { formatPotAmountForInput(it.saved, primaryCurrency) } ?: "0")
    }
    var targetDate by remember(editingPot?.id) {
        mutableStateOf(editingPot?.targetDate ?: "Target Dec 2027")
    }
    var selectedIcon by remember(editingPot?.id) { mutableStateOf(editingPot?.icon ?: "shield") }
    var selectedColor by remember(editingPot?.id) {
        mutableStateOf(editingPot?.accentColor ?: CardColorKey.CARD_FOREST)
    }
    var autoSaveEnabled by remember(editingPot?.id) {
        mutableStateOf(editingPot?.autoSaveEnabled ?: false)
    }
    var autoSaveMonthlyText by remember(editingPot?.id, primaryCurrency) {
        mutableStateOf(
            editingPot?.let { formatPotAmountForInput(it.autoSaveMonthly, primaryCurrency) }
                ?: if (primaryCurrency == CurrencyCode.IDR) "500.000" else "100"
        )
    }
    var autoSaveSourceCardId by remember(editingPot?.id) {
        mutableStateOf(editingPot?.autoSaveSourceCardId.orEmpty())
    }
    var confirmDeleteOpen by remember(editingPot?.id) { mutableStateOf(false) }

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
            VynceModalHeader(
                title = if (isEdit) "Edit target tabungan" else "Target tabungan baru",
                onClose = onDismiss,
                closeTag = "pot_editor_close_button"
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nama target") },
                placeholder = { Text("cth. Dana Darurat, Liburan Jepang") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pot_editor_name_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = goalText,
                    onValueChange = { goalText = it },
                    label = { Text("Target uang (${primaryCurrency.name})") },
                    placeholder = { Text(if (primaryCurrency == CurrencyCode.IDR) "5.000.000" else "4000") },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pot_editor_goal_input")
                )
                OutlinedTextField(
                    value = targetDate,
                    onValueChange = { targetDate = it },
                    label = { Text("Tanggal target") },
                    placeholder = { Text("Target Dec 2027") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pot_editor_date_input")
                )
            }

            if (isEdit) {
                OutlinedTextField(
                    value = savedText,
                    onValueChange = { savedText = it },
                    label = { Text("Dana terkumpul saat ini (${primaryCurrency.name})") },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pot_editor_saved_input")
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Ikon pot",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    POT_ICON_OPTIONS.forEach { (iconKey, label) ->
                        val active = selectedIcon == iconKey
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.primaryContainer
                                    else VynceTheme.colors.surfaceContainerLow
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    shape = CircleShape
                                )
                                .clickable { selectedIcon = iconKey }
                                .testTag("pot_editor_icon_$iconKey"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = vynceIcon(iconKey),
                                contentDescription = label,
                                tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Warna kartu pot",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    POT_ACCENT_COLORS.forEach { col ->
                        val (bg, _) = col.containerAndContentColors()
                        val active = selectedColor == col
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(bg)
                                .border(
                                    width = if (active) 2.5.dp else 1.dp,
                                    color = if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = col }
                                .testTag("pot_editor_color_${col.key}")
                        )
                    }
                }
            }

            VynceSurfaceCard(
                containerColor = VynceTheme.colors.surfaceContainerLow,
                cornerRadius = 16
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Bayar otomatis (Auto-pay)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Sisihkan dana rutin otomatis tiap bulan",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        VynceSwitch(
                            checked = autoSaveEnabled,
                            onCheckedChange = { autoSaveEnabled = it },
                            modifier = Modifier.testTag("pot_editor_autosave_switch")
                        )
                    }

                    if (autoSaveEnabled) {
                        OutlinedTextField(
                            value = autoSaveMonthlyText,
                            onValueChange = { autoSaveMonthlyText = it },
                            label = { Text("Nominal auto-pay / bulan (${primaryCurrency.name})") },
                            singleLine = true,
                            textStyle = MonoTextStyle,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pot_editor_autosave_amount_input")
                        )

                        if (cards.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Dompet sumber auto-pay",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SourceWalletChip(
                                        label = "Tanpa potong dompet",
                                        selected = autoSaveSourceCardId.isBlank(),
                                        onClick = { autoSaveSourceCardId = "" }
                                    )
                                    cards.forEach { card ->
                                        SourceWalletChip(
                                            label = if (card.frozen) "${card.title} (Frozen)" else card.title,
                                            selected = autoSaveSourceCardId == card.id,
                                            onClick = {
                                                if (!card.frozen) {
                                                    autoSaveSourceCardId = card.id
                                                }
                                            }
                                        )
                                    }
                                }
                                if (cards.any { it.id == autoSaveSourceCardId && it.frozen }) {
                                    Text(
                                        text = "Kartu sumber ini sedang dibekukan (Frozen) dan tidak bisa mengeksekusi auto-pay.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val parsedGoal = remember(goalText, primaryCurrency) {
                parseMoneyInput(goalText, primaryCurrency)
            }
            val parsedSaved = remember(savedText, primaryCurrency) {
                parseMoneyInput(savedText, primaryCurrency) ?: 0.0
            }
            val parsedMonthly = remember(autoSaveMonthlyText, primaryCurrency) {
                parseMoneyInput(autoSaveMonthlyText, primaryCurrency)
            }
            val minGoal = if (primaryCurrency == CurrencyCode.IDR) 10_000.0 else 10.0
            val monthlyValid = !autoSaveEnabled || (parsedMonthly != null && parsedMonthly > 0.0)

            VyncePrimaryButton(
                text = if (isEdit) "Simpan perubahan" else "Buat target tabungan",
                containerColor = VynceTheme.colors.accent,
                contentColor = VynceTheme.colors.onAccent,
                enabled = name.isNotBlank() &&
                    parsedGoal != null &&
                    parsedGoal >= minGoal &&
                    parsedSaved >= 0.0 &&
                    monthlyValid,
                onClick = {
                    val goalVal = parsedGoal ?: return@VyncePrimaryButton
                    val monthlyUsd = if (autoSaveEnabled) {
                        primaryCurrency.toUsdBase(parsedMonthly ?: 0.0)
                    } else {
                        editingPot?.autoSaveMonthly ?: 100.0
                    }
                    onSave(
                        name.trim(),
                        primaryCurrency.toUsdBase(goalVal),
                        if (isEdit) primaryCurrency.toUsdBase(parsedSaved.coerceAtLeast(0.0)) else 0.0,
                        targetDate.trim(),
                        selectedIcon,
                        selectedColor,
                        autoSaveEnabled,
                        monthlyUsd,
                        autoSaveSourceCardId
                    )
                },
                modifier = Modifier.testTag("pot_editor_submit_button")
            )

            if (isEdit && onDelete != null) {
                Surface(
                    onClick = { confirmDeleteOpen = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("pot_editor_delete_button"),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    contentColor = MaterialTheme.colorScheme.error,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon("delete_outline"),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Hapus target tabungan",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }

    if (confirmDeleteOpen && onDelete != null && editingPot != null) {
        AlertDialog(
            onDismissRequest = { confirmDeleteOpen = false },
            containerColor = VynceTheme.colors.surfaceContainerLowest,
            title = {
                Text(
                    text = "Hapus pot \"${editingPot.name}\"?",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "Target tabungan dan seluruh riwayat setorannya akan dihapus permanen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDeleteOpen = false
                        onDelete()
                    },
                    modifier = Modifier.testTag("pot_editor_delete_confirm")
                ) {
                    Text(
                        text = "Hapus",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteOpen = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun SourceWalletChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else VynceTheme.colors.surfaceContainerLowest,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AutoSaveSheet(
    pots: List<SavingPot>,
    uiState: VynceUiState,
    onDismiss: () -> Unit,
    onToggle: (SavingPot, Boolean) -> Unit,
    onEditPot: (SavingPot) -> Unit,
    onRunAutoSaveNow: (SavingPot) -> Unit
) {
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
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            VynceModalHeader(
                title = "Bayar otomatis (Auto-pay)",
                onClose = onDismiss,
                closeTag = "autosave_close_button"
            )

            Text(
                text = "Aktifkan atau nonaktifkan setoran otomatis bulanan setiap tanggal 1, atau ketuk pot untuk ubah nominal dan dompet sumber.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            VynceSurfaceCard(
                containerColor = VynceTheme.colors.surfaceContainerLowest,
                cornerRadius = 16
            ) {
                if (pots.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Belum ada target tabungan.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp)
                    ) {
                        itemsIndexed(pots, key = { _, pot -> pot.id }) { index, pot ->
                            val sourceTitle = uiState.cards.firstOrNull { it.id == pot.autoSaveSourceCardId }?.title
                            val canPayNow = pot.autoSaveEnabled && pot.saved < pot.goal
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onEditPot(pot) }
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = pot.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val srcSuffix = sourceTitle?.let { " · $it" }.orEmpty()
                                    Text(
                                        text = "${uiState.formatMoney(pot.autoSaveMonthly)}/bln$srcSuffix",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (canPayNow) {
                                    Surface(
                                        onClick = { onRunAutoSaveNow(pot) },
                                        shape = CircleShape,
                                        color = VynceTheme.colors.accent.copy(alpha = 0.14f),
                                        modifier = Modifier.testTag("autosave_pay_now_${pot.id}")
                                    ) {
                                        Text(
                                            text = "Bayar",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = VynceTheme.colors.accent,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                                VynceSwitch(
                                    checked = pot.autoSaveEnabled,
                                    onCheckedChange = { checked -> onToggle(pot, checked) },
                                    modifier = Modifier.testTag("autosave_switch_${pot.id}")
                                )
                            }
                            if (index < pots.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PotHistorySheet(
    pot: SavingPot,
    transactions: List<PotTransaction>,
    uiState: VynceUiState,
    onDismiss: () -> Unit,
    onTopUpFromHistory: () -> Unit
) {
    val potEntries = remember(pot.id, transactions) {
        transactions.filter { it.potId == pot.id }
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
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            VynceModalHeader(
                title = "Riwayat ${pot.name}",
                onClose = onDismiss,
                closeTag = "pot_history_close_button"
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VynceTheme.colors.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Total terkumpul",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${uiState.formatMoney(pot.saved)} / ${uiState.formatMoney(pot.goal)}",
                            style = MonoTextStyle.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = "${potEntries.size} transaksi",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (potEntries.isEmpty()) {
                VynceSurfaceCard(
                    containerColor = VynceTheme.colors.surfaceContainerLow,
                    cornerRadius = 16
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Belum ada riwayat setoran",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Setoran manual maupun auto-pay bulanan untuk pot ini akan tampil rapi di sini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        VyncePrimaryButton(
                            text = "+ Top up sekarang",
                            containerColor = VynceTheme.colors.accent,
                            contentColor = VynceTheme.colors.onAccent,
                            onClick = onTopUpFromHistory,
                            modifier = Modifier.testTag("pot_history_empty_topup")
                        )
                    }
                }
            } else {
                VynceSurfaceCard(
                    containerColor = VynceTheme.colors.surfaceContainerLowest,
                    cornerRadius = 16
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp)
                    ) {
                        itemsIndexed(potEntries, key = { _, ptx -> ptx.id }) { idx, ptx ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (ptx.isAutoSave) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.secondaryContainer
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = vynceIcon(if (ptx.isAutoSave) "autorenew" else "arrow_downward"),
                                        contentDescription = null,
                                        tint = if (ptx.isAutoSave) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ptx.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sourceText = ptx.sourceLabel.ifBlank {
                                        if (ptx.isAutoSave) "Auto-pay" else "Manual"
                                    }
                                    Text(
                                        text = "$sourceText · ${ptx.timestamp}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "+${uiState.formatMoney(ptx.amount)}",
                                        style = MonoTextStyle.copy(fontWeight = FontWeight.SemiBold),
                                        color = VynceTheme.colors.success
                                    )
                                    Text(
                                        text = if (ptx.isAutoSave) "Auto-pay" else "Manual",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (idx < potEntries.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
