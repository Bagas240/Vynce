package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.rememberProfileAvatar
import kotlinx.coroutines.flow.StateFlow
import com.example.model.PageId
import com.example.model.StreakTier
import com.example.model.ThemeMode
import com.example.model.TransactionKind
import com.example.ui.VynceUiState
import com.example.ui.theme.StreakBlack
import com.example.ui.theme.StreakNovaBadgeBg
import com.example.ui.theme.StreakPurple
import com.example.ui.theme.StreakRed
import com.example.ui.theme.StreakWhite
import com.example.ui.theme.StreakYellow
import com.example.ui.theme.VynceTheme

private data class NavEntry(
    val id: PageId,
    val label: String,
    val icon: String
)

private val MOBILE_NAV_ITEMS = listOf(
    NavEntry(PageId.DASHBOARD, "Home", "home"),
    NavEntry(PageId.WALLET, "Wallet", "account_balance_wallet"),
    NavEntry(PageId.DEBTS, "Debts", "receipt_long"),
    NavEntry(PageId.SAVINGS, "Savings", "savings")
)

private val EXPANDED_NAV_ITEMS = listOf(
    NavEntry(PageId.DASHBOARD, "Dashboard", "home"),
    NavEntry(PageId.WALLET, "Wallet", "account_balance_wallet"),
    NavEntry(PageId.ANALYTICS, "Analytics", "bar_chart"),
    NavEntry(PageId.DEBTS, "Debts", "receipt_long"),
    NavEntry(PageId.SAVINGS, "Savings", "savings"),
    NavEntry(PageId.SETTINGS, "Settings", "settings")
)

fun streakFlameColor(tier: StreakTier): Color = when (tier) {
    StreakTier.EMBER -> StreakYellow
    StreakTier.BLAZE -> StreakRed
    StreakTier.PLASMA -> StreakPurple
    StreakTier.OBSIDIAN -> StreakBlack
    StreakTier.NOVA -> StreakWhite
}

@Composable
fun AppShell(
    uiState: VynceUiState,
    toastMessageFlow: StateFlow<String?>,
    widthSizeClass: WindowWidthSizeClass,
    onSelectPage: (PageId) -> Unit,
    onOpenQuickAdd: (TransactionKind) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenStreak: () -> Unit,
    onToggleTheme: () -> Unit,
    onTogglePrivacy: () -> Unit,
    content: @Composable () -> Unit
) {
    val isExpanded = widthSizeClass == WindowWidthSizeClass.Expanded

    if (uiState.activePage != PageId.DASHBOARD) {
        BackHandler {
            onSelectPage(PageId.DASHBOARD)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VynceTheme.backgroundBrush)
    ) {
        if (isExpanded) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                ExpandedNavigationSidebar(
                    uiState = uiState,
                    onSelectPage = onSelectPage,
                    onOpenQuickAdd = { onOpenQuickAdd(TransactionKind.EXPENSE) },
                    onToggleTheme = onToggleTheme
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    ExpandedUtilityBar(
                        activePage = uiState.activePage,
                        privacyMode = uiState.settings.privacyMode,
                        streakDays = uiState.profile.streakDays,
                        unreadCount = uiState.unreadCount,
                        onTogglePrivacy = onTogglePrivacy,
                        onOpenStreak = onOpenStreak,
                        onOpenNotifications = onOpenNotifications
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        content()
                    }
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 20.dp)
                        .widthIn(max = 600.dp)
                        .align(Alignment.TopCenter),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Spacer(modifier = Modifier.height(2.dp))
                    CompactTopHeader(
                        uiState = uiState,
                        onSelectPage = onSelectPage,
                        onOpenStreak = onOpenStreak,
                        onOpenNotifications = onOpenNotifications
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        content()
                    }
                }

                FloatingBottomNavBar(
                    activePage = uiState.activePage,
                    hapticEnabled = uiState.settings.hapticFeedback,
                    onSelectPage = onSelectPage,
                    onOpenQuickAdd = { onOpenQuickAdd(TransactionKind.INCOME) },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                )
            }
        }

        GlobalToastOverlay(
            toastMessageFlow = toastMessageFlow,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 64.dp, start = 20.dp, end = 20.dp)
        )
    }
}

@Composable
private fun GlobalToastOverlay(
    toastMessageFlow: StateFlow<String?>,
    modifier: Modifier = Modifier
) {
    val toastMessage by toastMessageFlow.collectAsStateWithLifecycle()
    AnimatedVisibility(
        visible = toastMessage != null,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = modifier
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            shadowElevation = 4.dp,
            modifier = Modifier.testTag("global_toast_pill")
        ) {
            Text(
                text = toastMessage.orEmpty(),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun CompactTopHeader(
    uiState: VynceUiState,
    onSelectPage: (PageId) -> Unit,
    onOpenStreak: () -> Unit,
    onOpenNotifications: () -> Unit
) {
    if (uiState.activePage == PageId.SETTINGS) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onSelectPage(PageId.DASHBOARD) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(VynceTheme.colors.surfaceContainerLowest)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                        .testTag("settings_back_button")
                ) {
                    Icon(
                        imageVector = vynceIcon("arrow_back"),
                        contentDescription = "Back to Dashboard",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "Vynce",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val profileInteraction = remember { MutableInteractionSource() }
            val avatarBitmap = rememberProfileAvatar()
            VynceAvatarBadge(
                initials = uiState.profile.initials,
                avatarBitmap = avatarBitmap,
                size = 44.dp,
                cornerRadius = 22.dp,
                fontSize = 14.sp,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .iosPressScale(profileInteraction, 0.93f)
                    .clickable(interactionSource = profileInteraction, indication = null) {
                        onSelectPage(PageId.SETTINGS)
                    }
                    .testTag("profile_settings_button")
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StreakFlameBadge(
                    days = uiState.profile.streakDays,
                    onClick = onOpenStreak
                )

                Box {
                    val notifInteraction = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = onOpenNotifications,
                        interactionSource = notifInteraction,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(44.dp)
                            .iosPressScale(notifInteraction, 0.93f)
                            .clip(CircleShape)
                            .background(VynceTheme.colors.surfaceContainerLowest)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                            .testTag("notifications_button")
                    ) {
                        Icon(
                            imageVector = vynceIcon("notifications"),
                            contentDescription = "Notifications",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (uiState.unreadCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 2.dp, y = (-2).dp)
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = uiState.unreadCount.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StreakFlameBadge(
    days: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tier = StreakTier.fromDays(days)
    val unlitColor = MaterialTheme.colorScheme.onSurfaceVariant
    val flameColor by animateColorAsState(
        targetValue = if (days <= 0) unlitColor else streakFlameColor(tier),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "flameColor"
    )
    val interaction = remember { MutableInteractionSource() }
    val isDarkFlame = days > 0 && tier == StreakTier.OBSIDIAN
    val isWhiteFlame = days > 0 && tier == StreakTier.NOVA

    Surface(
        onClick = onClick,
        interactionSource = interaction,
        modifier = modifier
            .height(40.dp)
            .iosPressScale(interaction, 0.94f)
            .testTag("header_streak_badge"),
        shape = CircleShape,
        color = when {
            isWhiteFlame -> StreakNovaBadgeBg
            else -> VynceTheme.colors.surfaceContainerLowest
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isWhiteFlame) VynceTheme.colors.accent
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(28.dp)) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                days <= 0 -> VynceTheme.colors.surfaceContainer
                                isDarkFlame -> Color.White.copy(alpha = 0.85f)
                                isWhiteFlame -> Color.White.copy(alpha = 0.16f)
                                else -> flameColor.copy(alpha = 0.18f)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    StreakFlameCharacter(
                        days = days,
                        tier = tier,
                        modifier = Modifier.size(21.dp),
                        compact = true,
                        animate = false
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(VynceTheme.colors.accent)
                        .border(1.5.dp, VynceTheme.colors.surfaceContainerLowest, CircleShape)
                )
            }
            Text(
                text = "$days hari",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (isWhiteFlame) Color.White else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun slotIndexToPage(slotIndex: Int): PageId? = when (slotIndex) {
    0 -> PageId.DASHBOARD
    1 -> PageId.WALLET
    3 -> PageId.DEBTS
    4 -> PageId.SAVINGS
    else -> null
}

@Composable
private fun FloatingBottomNavBar(
    activePage: PageId,
    hapticEnabled: Boolean,
    onSelectPage: (PageId) -> Unit,
    onOpenQuickAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    // 5 equal slots: [0=Home, 1=Wallet, 2=QuickAdd, 3=Debts, 4=Savings]
    val activeSlotIndex = when (activePage) {
        PageId.DASHBOARD -> 0
        PageId.WALLET -> 1
        PageId.DEBTS -> 3
        PageId.SAVINGS -> 4
        else -> -1
    }

    val isDark = VynceTheme.colors.isDark
    val haptics = LocalHapticFeedback.current
    var rowWidthPx by remember { mutableIntStateOf(0) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubSlotFloat by remember { mutableFloatStateOf(activeSlotIndex.coerceAtLeast(0).toFloat()) }
    var hoveredPage by remember { mutableStateOf<PageId?>(null) }

    val navBarColor = if (isDark) VynceTheme.colors.surfaceContainerLowest else MaterialTheme.colorScheme.primaryContainer
    val navBarBorder = if (isDark) MaterialTheme.colorScheme.outlineVariant else Color.White.copy(alpha = 0.14f)
    val activePillColor = if (isDark) Color(0xFFF2F4F7) else VynceTheme.colors.accent

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 392.dp),
        shape = CircleShape,
        color = navBarColor,
        border = BorderStroke(1.dp, navBarBorder),
        shadowElevation = if (isDark) 6.dp else 8.dp
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp)
                .onSizeChanged { rowWidthPx = it.width }
                .pointerInput(activeSlotIndex, hapticEnabled) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var currentX = down.position.x
                        val dragStart = awaitHorizontalTouchSlopOrCancellation(down.id) { change, overSlop ->
                            change.consume()
                            currentX = change.position.x + overSlop
                        }
                        if (dragStart != null && rowWidthPx > 0) {
                            val slotWidthPx = rowWidthPx.toFloat() / 5f
                            isScrubbing = true
                            val initialSlot = (currentX / slotWidthPx).toInt().coerceIn(0, 4)
                            scrubSlotFloat = (currentX / slotWidthPx - 0.5f).coerceIn(0f, 4f)
                            var lastHovered = slotIndexToPage(initialSlot)
                            hoveredPage = lastHovered

                            val completed = horizontalDrag(dragStart.id) { change ->
                                val dx = change.positionChange().x
                                if (dx != 0f) change.consume()
                                currentX = change.position.x
                                scrubSlotFloat = (currentX / slotWidthPx - 0.5f).coerceIn(0f, 4f)
                                val nearestSlot = (currentX / slotWidthPx).toInt().coerceIn(0, 4)
                                val nextHovered = slotIndexToPage(nearestSlot)
                                if (nextHovered != lastHovered) {
                                    lastHovered = nextHovered
                                    hoveredPage = nextHovered
                                    if (hapticEnabled && nextHovered != null) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            }

                            val commitPage = lastHovered
                            isScrubbing = false
                            hoveredPage = null
                            if (completed && commitPage != null && commitPage != activePage) {
                                onSelectPage(commitPage)
                            }
                        }
                    }
                }
        ) {
            val slotWidth = maxWidth / 5f
            val showIndicator = isScrubbing || activeSlotIndex >= 0
            val slotWidthPx = rowWidthPx.toFloat() / 5f
            val targetXPx = when {
                isScrubbing -> scrubSlotFloat.coerceIn(0f, 4f) * slotWidthPx
                activeSlotIndex >= 0 -> activeSlotIndex * slotWidthPx
                else -> 0f
            }
            val animatedXPx = animateFloatAsState(
                targetValue = targetXPx,
                animationSpec = spring(
                    dampingRatio = if (isScrubbing) 0.92f else 0.78f,
                    stiffness = if (isScrubbing) Spring.StiffnessHigh else Spring.StiffnessMediumLow
                ),
                label = "navPillX"
            )
            val indicatorScale = animateFloatAsState(
                targetValue = if (isScrubbing) 1.07f else 1f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                label = "navPillScale"
            )
            val indicatorAlpha = animateFloatAsState(
                targetValue = if (showIndicator) 1f else 0f,
                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                label = "navPillAlpha"
            )

            // Smooth GPU-accelerated sliding active pill behind the selected/hovered tab
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        translationX = if (isScrubbing) targetXPx else animatedXPx.value
                        val s = indicatorScale.value
                        scaleX = s
                        scaleY = s
                        alpha = indicatorAlpha.value
                    }
                    .width(slotWidth)
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(activePillColor)
            )

            val previewPage = if (isScrubbing) (hoveredPage ?: activePage) else activePage
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MOBILE_NAV_ITEMS.take(2).forEach { item ->
                    BottomNavItem(
                        item = item,
                        selected = previewPage == item.id,
                        isDarkNav = isDark,
                        onClick = { onSelectPage(item.id) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    val fabInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = onOpenQuickAdd,
                        interactionSource = fabInteraction,
                        modifier = Modifier
                            .size(48.dp)
                            .iosPressScale(fabInteraction, 0.9f)
                            .testTag("bottom_quick_add_button"),
                        shape = CircleShape,
                        color = VynceTheme.colors.accent,
                        contentColor = VynceTheme.colors.onAccent,
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.surface)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = vynceIcon("add"),
                                contentDescription = "Quick add income or expense",
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                MOBILE_NAV_ITEMS.drop(2).forEach { item ->
                    BottomNavItem(
                        item = item,
                        selected = previewPage == item.id,
                        isDarkNav = isDark,
                        onClick = { onSelectPage(item.id) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomNavItem(
    item: NavEntry,
    selected: Boolean,
    isDarkNav: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val selectedTint = if (isDarkNav) Color(0xFF14161A) else VynceTheme.colors.onAccent
    val unselectedTint = if (isDarkNav) MaterialTheme.colorScheme.onSurfaceVariant else VynceTheme.colors.heroSubtext
    val contentColor by animateColorAsState(
        targetValue = if (selected) selectedTint else unselectedTint,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "navItemColor"
    )
    val iconScale = animateFloatAsState(
        targetValue = if (selected) 1.12f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium),
        label = "navIconScale"
    )
    val iconKickTilt = remember { Animatable(0f) }
    LaunchedEffect(selected) {
        if (selected) {
            iconKickTilt.snapTo(-12f)
            iconKickTilt.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMedium)
            )
        } else {
            iconKickTilt.snapTo(0f)
        }
    }

    Column(
        modifier = modifier
            .height(48.dp)
            .iosPressScale(interaction, 0.92f)
            .clip(CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(horizontal = 4.dp)
            .testTag("nav_${item.id.route}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = vynceIcon(item.icon, filled = selected),
            contentDescription = item.label,
            tint = contentColor,
            modifier = Modifier
                .size(19.dp)
                .graphicsLayer {
                    val s = iconScale.value
                    scaleX = s
                    scaleY = s
                    rotationZ = iconKickTilt.value
                }
        )
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ExpandedNavigationSidebar(
    uiState: VynceUiState,
    onSelectPage: (PageId) -> Unit,
    onOpenQuickAdd: () -> Unit,
    onToggleTheme: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(248.dp)
            .fillMaxHeight()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectPage(PageId.DASHBOARD) }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = uiState.profile.initials,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Text(
                    text = "Vynce",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                EXPANDED_NAV_ITEMS.forEach { item ->
                    val isActive = uiState.activePage == item.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(
                                if (isActive) MaterialTheme.colorScheme.primaryContainer
                                else Color.Transparent
                            )
                            .clickable { onSelectPage(item.id) }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("sidebar_nav_${item.id.route}"),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon(item.icon, filled = isActive),
                            contentDescription = item.label,
                            tint = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Surface(
                onClick = onOpenQuickAdd,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sidebar_quick_add"),
                shape = CircleShape,
                color = VynceTheme.colors.accent,
                contentColor = VynceTheme.colors.onAccent
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = vynceIcon("add"),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Quick add",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        VynceSurfaceCard(
            containerColor = VynceTheme.colors.surfaceContainerLow,
            cornerRadius = 20
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onSelectPage(PageId.SETTINGS) },
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val sidebarAvatar = rememberProfileAvatar()
                    VynceAvatarBadge(
                        initials = uiState.profile.initials,
                        avatarBitmap = sidebarAvatar,
                        size = 38.dp,
                        cornerRadius = 19.dp,
                        fontSize = 13.sp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = uiState.profile.name,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${uiState.settings.primaryCurrency.name} · ${if (uiState.settings.privacyMode) "Masked" else "Standard"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(VynceTheme.colors.surfaceContainerHigh)
                ) {
                    Icon(
                        imageVector = vynceIcon(
                            if (uiState.settings.theme == ThemeMode.DARK) "light_mode" else "dark_mode"
                        ),
                        contentDescription = "Toggle theme",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpandedUtilityBar(
    activePage: PageId,
    privacyMode: Boolean,
    streakDays: Int,
    unreadCount: Int,
    onTogglePrivacy: () -> Unit,
    onOpenStreak: () -> Unit,
    onOpenNotifications: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Vynce",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "/",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = if (activePage == PageId.DASHBOARD) "Overview"
                else activePage.route.replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StreakFlameBadge(days = streakDays, onClick = onOpenStreak)

            Surface(
                onClick = onTogglePrivacy,
                shape = CircleShape,
                color = VynceTheme.colors.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = vynceIcon(if (privacyMode) "visibility" else "visibility_off"),
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = if (privacyMode) "Show balances" else "Mask balances",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            Box {
                IconButton(
                    onClick = onOpenNotifications,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(VynceTheme.colors.surfaceContainerLowest)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                ) {
                    Icon(
                        imageVector = vynceIcon("notifications"),
                        contentDescription = "Notifications",
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (unreadCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 2.dp, y = (-2).dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = unreadCount.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        }
    }
}
