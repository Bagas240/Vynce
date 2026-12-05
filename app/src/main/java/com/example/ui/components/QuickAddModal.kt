package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import com.example.model.CurrencyCode
import com.example.model.CustomCategory
import com.example.model.SpendingCategory
import com.example.model.TransactionKind
import com.example.model.WalletCard
import com.example.model.parseMoneyInput
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.VynceTheme
import androidx.compose.ui.unit.dp

private val TRANSACTION_KIND_OPTIONS = listOf(
    TransactionKind.INCOME to "Income",
    TransactionKind.EXPENSE to "Expense"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddModal(
    open: Boolean,
    initialKind: TransactionKind,
    initialCardId: String,
    cards: List<WalletCard>,
    customCategories: List<CustomCategory> = emptyList(),
    primaryCurrency: CurrencyCode = CurrencyCode.IDR,
    onDismiss: () -> Unit,
    onAddCustomCategory: (TransactionKind, String) -> Unit = { _, _ -> },
    onDeleteCustomCategory: (String) -> Unit = {},
    onSave: (TransactionKind, Double, String, SpendingCategory, String, String?) -> Unit,
    onNavigateToWallet: () -> Unit = {}
) {
    if (!open) return

    var kind by remember(open, initialKind) { mutableStateOf(initialKind) }
    var amountText by remember(open) { mutableStateOf("") }
    var titleText by remember(open) { mutableStateOf("") }
    var cardId by remember(open, initialCardId) {
        mutableStateOf(initialCardId.ifEmpty { cards.firstOrNull()?.id ?: "" })
    }
    var category by remember(open, initialKind) {
        mutableStateOf(
            if (initialKind == TransactionKind.INCOME) SpendingCategory.SALARY_TRANSFERS
            else SpendingCategory.GROCERIES_DINING
        )
    }
    var selectedCustomCategory by remember(open, initialKind) { mutableStateOf<String?>(null) }
    var addingCustomCategory by remember(open) { mutableStateOf(false) }
    var newCategoryInput by remember(open) { mutableStateOf("") }

    LaunchedEffect(open, cards) {
        if (open && cards.isNotEmpty() && cards.none { it.id == cardId }) {
            cardId = cards.first().id
        }
    }

    val availableCategories = if (kind == TransactionKind.INCOME) {
        SpendingCategory.incomeCategories
    } else {
        SpendingCategory.expenseCategories
    }
    val matchingCustomCategories = remember(customCategories, kind) {
        customCategories.filter { it.kind == kind }
    }

    val selectedCard = cards.firstOrNull { it.id == cardId } ?: cards.firstOrNull()
    var accountExpanded by remember { mutableStateOf(false) }
    var categoryExpanded by remember { mutableStateOf(false) }
    val activeCategoryLabel = selectedCustomCategory ?: category.displayName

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
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = 0.82f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            VynceModalHeader(
                title = "Log transaction",
                onClose = onDismiss,
                closeTag = "quick_add_close_button"
            )

            Surface(
                onClick = {
                    onDismiss()
                    onNavigateToWallet()
                },
                shape = RoundedCornerShape(12.dp),
                color = VynceTheme.colors.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_add_wallet_shortcut")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ingin tambah kartu / wallet baru?",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Buka Wallet →",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (cards.isEmpty()) {
                VynceSurfaceCard(
                    containerColor = VynceTheme.colors.surfaceContainerLow,
                    cornerRadius = 16
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "No wallets yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Add a wallet card or asset first so your income and expenses update a real balance.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                VyncePrimaryButton(
                    text = "Open Wallet",
                    onClick = {
                        onDismiss()
                        onNavigateToWallet()
                    },
                    modifier = Modifier.testTag("quick_add_open_wallet_button")
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TRANSACTION_KIND_OPTIONS.forEach { (optionKind, label) ->
                        val selected = kind == optionKind
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .clickable {
                                    kind = optionKind
                                    selectedCustomCategory = null
                                    addingCustomCategory = false
                                    category = if (optionKind == TransactionKind.INCOME) {
                                        SpendingCategory.SALARY_TRANSFERS
                                    } else {
                                        SpendingCategory.GROCERIES_DINING
                                    }
                                }
                                .testTag("quick_add_kind_${optionKind.value}"),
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
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (${primaryCurrency.name})") },
                    placeholder = { Text(if (primaryCurrency == CurrencyCode.IDR) "50.000" else "0.00") },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_add_amount_input")
                )

                OutlinedTextField(
                    value = titleText,
                    onValueChange = { titleText = it },
                    label = { Text("Transaction title / note") },
                    placeholder = {
                        Text(if (kind == TransactionKind.INCOME) "e.g. Gaji / Top up" else "e.g. Makan / Tol / Belanja")
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_add_title_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ExposedDropdownMenuBox(
                        expanded = accountExpanded,
                        onExpandedChange = { accountExpanded = it },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = selectedCard?.title ?: "",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Wallet / Card") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = accountExpanded) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("quick_add_account_select")
                        )
                        ExposedDropdownMenu(
                            expanded = accountExpanded,
                            onDismissRequest = { accountExpanded = false }
                        ) {
                            cards.forEach { card ->
                                DropdownMenuItem(
                                    text = { Text(card.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    onClick = {
                                        cardId = card.id
                                        accountExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    ExposedDropdownMenuBox(
                        expanded = categoryExpanded,
                        onExpandedChange = { categoryExpanded = it },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = activeCategoryLabel,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Category") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("quick_add_category_select")
                        )
                        ExposedDropdownMenu(
                            expanded = categoryExpanded,
                            onDismissRequest = { categoryExpanded = false }
                        ) {
                            availableCategories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    onClick = {
                                        category = cat
                                        selectedCustomCategory = null
                                        categoryExpanded = false
                                    }
                                )
                            }
                            if (matchingCustomCategories.isNotEmpty()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                matchingCustomCategories.forEach { custom ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = custom.name,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = vynceIcon(custom.icon),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        trailingIcon = {
                                            IconButton(
                                                onClick = {
                                                    if (selectedCustomCategory == custom.name) {
                                                        selectedCustomCategory = null
                                                    }
                                                    onDeleteCustomCategory(custom.id)
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = vynceIcon("delete_outline"),
                                                    contentDescription = "Delete ${custom.name}",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        },
                                        onClick = {
                                            selectedCustomCategory = custom.name
                                            categoryExpanded = false
                                        }
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Add custom category",
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = vynceIcon("add"),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    categoryExpanded = false
                                    addingCustomCategory = true
                                },
                                modifier = Modifier.testTag("quick_add_new_category_item")
                            )
                        }
                    }
                }

                if (addingCustomCategory) {
                    VynceSurfaceCard(
                        containerColor = VynceTheme.colors.surfaceContainerLow,
                        cornerRadius = 16
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = newCategoryInput,
                                onValueChange = { newCategoryInput = it },
                                label = {
                                    Text(
                                        if (kind == TransactionKind.INCOME) "New income category"
                                        else "New expense category"
                                    )
                                },
                                placeholder = {
                                    Text(
                                        if (kind == TransactionKind.INCOME) "e.g. Freelance, Bonus"
                                        else "e.g. Kesehatan, Hobi"
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("quick_add_custom_cat_input")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = {
                                        addingCustomCategory = false
                                        newCategoryInput = ""
                                    }
                                ) {
                                    Text("Cancel")
                                }
                                Surface(
                                    onClick = {
                                        val trimmed = newCategoryInput.trim()
                                        if (trimmed.isNotEmpty()) {
                                            onAddCustomCategory(kind, trimmed)
                                            selectedCustomCategory = trimmed
                                            newCategoryInput = ""
                                            addingCustomCategory = false
                                        }
                                    },
                                    enabled = newCategoryInput.isNotBlank(),
                                    shape = CircleShape,
                                    color = if (newCategoryInput.isNotBlank()) VynceTheme.colors.accent
                                    else VynceTheme.colors.surfaceContainerHigh,
                                    contentColor = if (newCategoryInput.isNotBlank()) VynceTheme.colors.onAccent
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("quick_add_custom_cat_save")
                                ) {
                                    Text(
                                        text = "Add category",
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                val parsedAmount = remember(amountText, primaryCurrency) {
                    parseMoneyInput(amountText, primaryCurrency)
                }
                val targetCardId = selectedCard?.id ?: ""
                VyncePrimaryButton(
                    text = "Save entry",
                    enabled = targetCardId.isNotEmpty() && parsedAmount != null && parsedAmount > 0.0,
                    onClick = {
                        val num = parsedAmount ?: return@VyncePrimaryButton
                        val amountUsdBase = primaryCurrency.toUsdBase(num)
                        val fallbackTitle = selectedCustomCategory ?: if (kind == TransactionKind.INCOME) {
                            "Income"
                        } else {
                            category.displayName
                        }
                        val finalTitle = titleText.trim().ifEmpty { fallbackTitle }
                        onSave(kind, amountUsdBase, finalTitle, category, targetCardId, selectedCustomCategory)
                        onDismiss()
                    },
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .testTag("quick_add_save_button")
                )
            }
        }
    }
}
