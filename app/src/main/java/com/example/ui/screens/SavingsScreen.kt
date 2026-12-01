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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.model.CardColorKey
import com.example.model.CurrencyCode
import com.example.model.PotBadgeColor
import com.example.model.SavingPot
import com.example.model.parseMoneyInput
import com.example.ui.VynceUiState
import com.example.ui.components.VynceHeroCard
import com.example.ui.components.VynceModalHeader
import com.example.ui.components.VyncePrimaryButton
import com.example.ui.components.VynceSurfaceCard
import com.example.ui.components.VynceSwitch
import com.example.ui.components.fractionalWidth
import com.example.ui.components.iosPressScale
import com.example.ui.components.vynceCardWobbleReveal
import com.example.ui.components.vynceIcon
import com.example.ui.components.vynceStaggeredReveal
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.VynceTheme
import com.example.ui.theme.containerAndContentColors
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

private val POT_ICON_OPTIONS = listOf(
    "shield" to "Shield",
    "flight_takeoff" to "Travel",
    "home_work" to "Home",
    "laptop_mac" to "Tech",
    "school" to "Education",
    "directions_car" to "Vehicle"
)

private val POT_ACCENT_COLORS = listOf(
    CardColorKey.CARD_FOREST,
    CardColorKey.CARD_MINT,
    CardColorKey.CARD_PLUM
)

private val IDR_TOP_UP_PRESETS = listOf(
    "50.000" to "+Rp50rb",
    "100.000" to "+Rp100rb",
    "500.000" to "+Rp500rb"
)

@Composable
fun SavingsScreen(
    uiState: VynceUiState,
    widthSizeClass: WindowWidthSizeClass,
    onTopUpPot: (String, Double) -> Unit,
    onCreatePot: (String, Double, String, String, CardColorKey) -> Unit,
    onUpdatePotAutoSave: (String, Boolean, Double) -> Unit
) {
    val isExpanded = widthSizeClass == WindowWidthSizeClass.Expanded
    val bottomPad = if (isExpanded) 24.dp else 112.dp

    var topUpTarget by remember { mutableStateOf<SavingPot?>(null) }
    var newPotOpen by remember { mutableStateOf(false) }
    var autoSaveOpen by remember { mutableStateOf(false) }

    val summary = remember(uiState.savingsPots) {
        val totalSaved = uiState.savingsPots.sumOf { it.saved }
        val totalGoal = uiState.savingsPots.sumOf { it.goal }.takeIf { it > 0.0 } ?: 1.0
        val pct = String.format(Locale.US, "%.1f", (totalSaved / totalGoal) * 100.0)
        Triple(totalSaved, totalGoal, pct)
    }

    val animatedTotalSavedState = animateFloatAsState(
        targetValue = summary.first.toFloat(),
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessLow
        ),
        label = "savingsTotalAnimated"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPad),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            VynceHeroCard(modifier = Modifier.vynceStaggeredReveal(0)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Total saved",
                        style = MaterialTheme.typography.labelMedium,
                        color = VynceTheme.colors.heroSubtext
                    )
                    Surface(
                        shape = CircleShape,
                        color = VynceTheme.colors.accent,
                        contentColor = VynceTheme.colors.onAccent
                    ) {
                        Text(
                            text = "${uiState.savingsPots.size} active pots",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AnimatedTotalSavedText(
                        animatedTotalSavedState = animatedTotalSavedState,
                        uiState = uiState
                    )
                    Text(
                        text = if (uiState.savingsPots.isEmpty()) {
                            "Create a saving pot to track your goals"
                        } else {
                            "${summary.third}% of ${uiState.formatMoney(summary.second)} combined goal"
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = VynceTheme.colors.heroSubtext
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val newPotInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = { newPotOpen = true },
                        interactionSource = newPotInteraction,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .iosPressScale(newPotInteraction, 0.95f)
                            .testTag("savings_new_pot_button"),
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
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "New pot",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }

                    val autoSaveInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = { autoSaveOpen = true },
                        interactionSource = autoSaveInteraction,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .iosPressScale(autoSaveInteraction, 0.95f)
                            .testTag("savings_auto_save_button"),
                        shape = CircleShape,
                        color = VynceTheme.colors.cardSlate,
                        contentColor = VynceTheme.colors.onCardSlate
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = vynceIcon("autorenew"),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Auto-save",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Saving pots",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Tabungan",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (uiState.savingsPots.isEmpty()) {
                    VynceSurfaceCard(
                        containerColor = VynceTheme.colors.surfaceContainerLowest,
                        cornerRadius = 20
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No saving pots yet. Tap + New pot above to start.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else if (isExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        uiState.savingsPots.chunked(2).forEachIndexed { rowIdx, pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                pair.forEachIndexed { colIdx, pot ->
                                    SavingPotCard(
                                        pot = pot,
                                        uiState = uiState,
                                        onTopUpClick = { topUpTarget = pot },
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
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        uiState.savingsPots.forEachIndexed { idx, pot ->
                            SavingPotCard(
                                pot = pot,
                                uiState = uiState,
                                onTopUpClick = { topUpTarget = pot },
                                modifier = Modifier.vynceCardWobbleReveal(index = idx)
                            )
                        }
                    }
                }
            }
        }
    }

    topUpTarget?.let { target ->
        TopUpPotSheet(
            pot = target,
            primaryCurrency = uiState.settings.primaryCurrency,
            onDismiss = { topUpTarget = null },
            onAddFunds = { amount ->
                onTopUpPot(target.id, amount)
                topUpTarget = null
            }
        )
    }

    if (newPotOpen) {
        NewPotSheet(
            primaryCurrency = uiState.settings.primaryCurrency,
            onDismiss = { newPotOpen = false },
            onCreate = { name, goal, targetDate, icon, color ->
                onCreatePot(name, goal, targetDate, icon, color)
                newPotOpen = false
            }
        )
    }

    if (autoSaveOpen) {
        AutoSaveSheet(
            pots = uiState.savingsPots,
            uiState = uiState,
            onDismiss = { autoSaveOpen = false },
            onToggle = { pot, enabled ->
                onUpdatePotAutoSave(pot.id, enabled, pot.autoSaveMonthly)
            }
        )
    }
}

@Composable
private fun SavingPotCard(
    pot: SavingPot,
    uiState: VynceUiState,
    onTopUpClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pct = min(100, ((pot.saved / pot.goal.coerceAtLeast(1.0)) * 100.0).roundToInt())
    val isLowPct = pct < 30
    val animatedSavedState = animateFloatAsState(
        targetValue = pot.saved.toFloat(),
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessLow
        ),
        label = "potSaved_${pot.id}"
    )
    val animatedFractionState = animateFloatAsState(
        targetValue = (pct / 100f).coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "potProgress_${pot.id}"
    )

    val (badgeBg, badgeFg) = when (pot.badgeColor) {
        PotBadgeColor.MINT -> VynceTheme.colors.cardMint to VynceTheme.colors.onCardMint
        PotBadgeColor.SAND -> VynceTheme.colors.cardSand to VynceTheme.colors.onCardSand
        PotBadgeColor.SECONDARY -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    }

    val barColor = when (pot.accentColor) {
        CardColorKey.CARD_MINT -> VynceTheme.colors.accent
        CardColorKey.CARD_PLUM -> VynceTheme.colors.cardPlum
        CardColorKey.CARD_SLATE, CardColorKey.CARD_SAND -> VynceTheme.colors.cardSlate
        CardColorKey.CARD_SAGE -> VynceTheme.colors.cardSage
        CardColorKey.CARD_FOREST -> VynceTheme.colors.cardForest
    }

    VynceSurfaceCard(
        modifier = modifier.testTag("saving_pot_card_${pot.id}"),
        containerColor = VynceTheme.colors.surfaceContainerLowest,
        cornerRadius = 20
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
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
                            .background(badgeBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = vynceIcon(pot.icon),
                            contentDescription = null,
                            tint = badgeFg,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pot.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = pot.targetDate + if (pot.autoSaveEnabled) " · Auto ${uiState.formatMoney(pot.autoSaveMonthly)}/mo" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = if (isLowPct) VynceTheme.colors.surfaceContainer
                    else MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = if (isLowPct) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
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
                        .fractionalWidth(animatedFractionState)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(barColor)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedPotBalanceText(
                    animatedSavedState = animatedSavedState,
                    goal = pot.goal,
                    uiState = uiState,
                    modifier = Modifier.weight(1f)
                )

                val topUpInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = onTopUpClick,
                    interactionSource = topUpInteraction,
                    modifier = Modifier
                        .height(36.dp)
                        .iosPressScale(topUpInteraction, 0.93f)
                        .testTag("pot_top_up_${pot.id}"),
                    shape = CircleShape,
                    color = VynceTheme.colors.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+ Top up",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopUpPotSheet(
    pot: SavingPot,
    primaryCurrency: CurrencyCode,
    onDismiss: () -> Unit,
    onAddFunds: (Double) -> Unit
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
                label = { Text("Amount (${primaryCurrency.name})") },
                singleLine = true,
                textStyle = MonoTextStyle,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("topup_amount_input")
            )

            val parsedAmount = remember(amountText, primaryCurrency) {
                parseMoneyInput(amountText, primaryCurrency)
            }
            VyncePrimaryButton(
                text = "Add funds",
                enabled = parsedAmount != null && parsedAmount > 0.0,
                onClick = {
                    val amt = parsedAmount ?: return@VyncePrimaryButton
                    onAddFunds(primaryCurrency.toUsdBase(amt))
                },
                modifier = Modifier.testTag("topup_submit_button")
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewPotSheet(
    primaryCurrency: CurrencyCode,
    onDismiss: () -> Unit,
    onCreate: (String, Double, String, String, CardColorKey) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var goal by remember { mutableStateOf("") }
    var targetDate by remember { mutableStateOf("Target Dec 2027") }
    var selectedIcon by remember { mutableStateOf("shield") }
    var selectedColor by remember { mutableStateOf(CardColorKey.CARD_FOREST) }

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
                title = "New saving pot",
                onClose = onDismiss,
                closeTag = "new_pot_close_button"
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Pot name") },
                placeholder = { Text("e.g. Lisbon Sabbatical") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_pot_name_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = goal,
                    onValueChange = { goal = it },
                    label = { Text("Target goal (${primaryCurrency.name})") },
                    placeholder = { Text(if (primaryCurrency == CurrencyCode.IDR) "5.000.000" else "4000.00") },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("new_pot_goal_input")
                )
                OutlinedTextField(
                    value = targetDate,
                    onValueChange = { targetDate = it },
                    label = { Text("Target date") },
                    placeholder = { Text("Target Dec 2027") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("new_pot_date_input")
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Icon & bar color",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        POT_ICON_OPTIONS.forEach { (iconKey, label) ->
                            val active = selectedIcon == iconKey
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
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
                                    .testTag("new_pot_icon_$iconKey"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = vynceIcon(iconKey),
                                    contentDescription = label,
                                    tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        POT_ACCENT_COLORS.forEach { col ->
                            val (bg, _) = col.containerAndContentColors()
                            val active = selectedColor == col
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(bg)
                                    .border(
                                        width = if (active) 2.5.dp else 1.dp,
                                        color = if (active) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant,
                                        shape = CircleShape
                                    )
                                    .clickable { selectedColor = col }
                            )
                        }
                    }
                }
            }

            val parsedGoal = remember(goal, primaryCurrency) {
                parseMoneyInput(goal, primaryCurrency)
            }
            val minGoal = if (primaryCurrency == CurrencyCode.IDR) 10000.0 else 10.0
            VyncePrimaryButton(
                text = "Create saving pot",
                containerColor = VynceTheme.colors.accent,
                contentColor = VynceTheme.colors.onAccent,
                enabled = name.isNotBlank() && parsedGoal != null && parsedGoal >= minGoal,
                onClick = {
                    val goalVal = parsedGoal ?: return@VyncePrimaryButton
                    onCreate(name, primaryCurrency.toUsdBase(goalVal), targetDate, selectedIcon, selectedColor)
                },
                modifier = Modifier.testTag("new_pot_submit_button")
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AutoSaveSheet(
    pots: List<SavingPot>,
    uiState: VynceUiState,
    onDismiss: () -> Unit,
    onToggle: (SavingPot, Boolean) -> Unit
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
                title = "Monthly auto-save",
                onClose = onDismiss,
                closeTag = "autosave_close_button"
            )

            VynceSurfaceCard(
                containerColor = VynceTheme.colors.surfaceContainerLowest,
                cornerRadius = 16
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                ) {
                    itemsIndexed(pots, key = { _, pot -> pot.id }) { index, pot ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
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
                                Text(
                                    text = "${uiState.formatMoney(pot.autoSaveMonthly)}/month on the 1st",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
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

@Composable
private fun AnimatedTotalSavedText(
    animatedTotalSavedState: State<Float>,
    uiState: VynceUiState
) {
    Text(
        text = uiState.formatMoney(animatedTotalSavedState.value.toDouble()),
        style = MaterialTheme.typography.displayLarge.copy(
            fontFeatureSettings = "tnum"
        ),
        color = VynceTheme.colors.onHeroContainer,
        modifier = Modifier.testTag("savings_total_saved")
    )
}

@Composable
private fun AnimatedPotBalanceText(
    animatedSavedState: State<Float>,
    goal: Double,
    uiState: VynceUiState,
    modifier: Modifier = Modifier
) {
    val surfaceColor = MaterialTheme.colorScheme.onSurface
    val variantColor = MaterialTheme.colorScheme.onSurfaceVariant
    val goalFormatted = remember(goal, uiState.settings.primaryCurrency, uiState.settings.privacyMode) {
        uiState.formatMoney(goal)
    }
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = surfaceColor)) {
                append(uiState.formatMoney(animatedSavedState.value.toDouble()))
            }
            append(" ")
            withStyle(SpanStyle(color = variantColor)) {
                append("/ $goalFormatted")
            }
        },
        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
        modifier = modifier,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}
