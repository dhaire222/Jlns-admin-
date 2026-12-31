package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.JlTaskId
import com.example.data.JlTransaction
import com.example.data.JlsnRole
import com.example.data.LootDrawResult
import com.example.data.PlanTier
import com.example.data.RareShopCatalog
import com.example.data.RemainingCountdown
import com.example.data.SystemConfig
import com.example.localization.AppLanguage
import com.example.localization.EconomyStrings
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import com.example.ui.theme.StadiumGoldBright
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun JlWalletScreen(
    economyStrings: EconomyStrings,
    language: AppLanguage,
    balanceJl: Long,
    rareTokens: Long,
    drawTickets: Long,
    currentTier: PlanTier,
    currentRole: JlsnRole,
    expiresAtMs: Long?,
    nowMs: Long,
    claimedTaskKeys: Set<String>,
    receipts: List<JlTransaction>,
    ownedItemIds: Set<String>,
    lastDrawResult: LootDrawResult?,
    systemConfig: SystemConfig,
    displayModePaused: Boolean,
    soundConfirmEnabled: Boolean,
    taskRewardProvider: (JlTaskId) -> Long,
    planCostProvider: (PlanTier) -> Long,
    planDiscountPctProvider: (PlanTier) -> Long = { 0L },
    onClaimTask: (JlTaskId) -> Unit,
    onPurchasePlan: (PlanTier) -> Unit = {},
    onToggleDisplayModePaused: (Boolean) -> Unit,
    onToggleSoundConfirm: (Boolean) -> Unit,
    onBuyCustomItem: (itemId: String, cost: Long) -> Unit,
    onSpinDraw: () -> Unit,
    isOnline: Boolean = true,
    apexCustomization: com.example.ui.components.ApexCustomizationState = com.example.ui.components.ApexCustomizationState(),
    onSwitchApexSlot: (String) -> Unit = {},
    onSaveApexPreset: (slot: String, bubbleStyle: String, accentHex: String) -> Unit = { _, _, _ -> },
    jlnsPlusExpiresAtMs: Long = 0L,
    jlnsPlusFrozen: Boolean = false,
    jlnsPlusPriceProvider: (com.example.data.JlnsPlusPlan) -> Long = { it.defaultPriceJl },
    jlnsPlusGhostStory: Boolean = false,
    jlnsPlusGhostChat: Boolean = false,
    jlnsPlusStoryFont: String = "DEFAULT",
    jlnsPlusBioFont: String = "DEFAULT",
    jlnsPlusChatFont: String = "DEFAULT",
    jlnsPlusAppIconKey: String = "DEFAULT",
    onPurchaseJlnsPlus: (com.example.data.JlnsPlusPlan) -> Unit = {},
    onJlnsPlusGhostStoryChange: (Boolean) -> Unit = {},
    onJlnsPlusGhostChatChange: (Boolean) -> Unit = {},
    onJlnsPlusStoryFontChange: (String) -> Unit = {},
    onJlnsPlusBioFontChange: (String) -> Unit = {},
    onJlnsPlusChatFontChange: (String) -> Unit = {},
    onJlnsPlusAppIconChange: (com.example.data.JlnsPlusAppIcon) -> Unit = {},
    expiredStickyNotice: Boolean = false,
    vipActive: Boolean = false,
    subscriptionState: com.example.data.EffectiveSubscriptionState? = null,
    isPurchasing: Boolean = false,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val px = remember(language) { com.example.localization.profileExperienceStringsFor(language) }
    val jpStrings = remember(language) { com.example.localization.jlnsPlusStringsFor(language) }
    var activeTab by remember { mutableIntStateOf(0) }
    var pendingPurchaseTier by remember { mutableStateOf<PlanTier?>(null) }

    val effectiveSub = remember(subscriptionState, currentTier, expiresAtMs, jlnsPlusExpiresAtMs, jlnsPlusFrozen, nowMs) {
        subscriptionState ?: com.example.data.resolveEffectiveSubscriptionState(
            sub = null,
            tierOverride = currentTier,
            planExpiryOverrideMs = expiresAtMs ?: 0L,
            jpExpiryOverrideMs = jlnsPlusExpiresAtMs,
            jpFrozenOverride = jlnsPlusFrozen,
            nowMs = nowMs
        )
    }
    val resolvedTier = effectiveSub.activeTier
    val resolvedHeroExpiry = effectiveSub.effectiveHeroExpiresAtMs
    val countdown = remember(resolvedHeroExpiry, nowMs) { RemainingCountdown.fromExpiryMs(resolvedHeroExpiry, nowMs) }
    val heroPlanLabel = remember(resolvedTier, effectiveSub.isJlnsPlusActive, economyStrings) {
        when {
            effectiveSub.isJlnsPlusActive && resolvedTier == PlanTier.FREE -> "JLNS ++"
            effectiveSub.isJlnsPlusActive && resolvedTier != PlanTier.FREE -> "${economyStrings.planName(resolvedTier)} + JLNS ++"
            else -> economyStrings.planName(resolvedTier)
        }
    }

    // One-time subtle shimmer sweep on opening (lightweight, never loops infinitely)
    val sweepAlpha = remember { Animatable(if (displayModePaused) 0f else 0.35f) }
    LaunchedEffect(displayModePaused) {
        if (!displayModePaused) {
            sweepAlpha.animateTo(0.08f, animationSpec = tween(durationMillis = 850))
        }
    }

    val nextTier = remember(resolvedTier) {
        PlanTier.entries.firstOrNull { it.costJl > resolvedTier.costJl } ?: PlanTier.PRO_JL
    }
    val remainingToNext = (planCostProvider(nextTier) - balanceJl).coerceAtLeast(0L)
    val progressFraction = if (planCostProvider(nextTier) > 0L) {
        (balanceJl.toFloat() / planCostProvider(nextTier).toFloat()).coerceIn(0f, 1f)
    } else 1f

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("wallet_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                }
                Spacer(Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = economyStrings.walletTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = economyStrings.noRealMoneyNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Economy Frozen Banner
            if (systemConfig.economyFrozen) {
                Surface(color = HeartRed.copy(alpha = 0.16f), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Block, contentDescription = null, tint = HeartRed, modifier = Modifier.size(16.dp))
                        Text(economyStrings.economyFrozenBanner, style = MaterialTheme.typography.labelMedium, color = HeartRed, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (expiredStickyNotice || effectiveSub.hasExpiredHistory) {
                Surface(
                    color = StadiumGold.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth().testTag("wallet_expired_sticky_banner")
                ) {
                    Text(
                        text = px.perkExpiredStickyNotice,
                        style = MaterialTheme.typography.labelSmall,
                        color = StadiumGoldBright,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            // Hero Balance & Plan Card (1dp dark/gold border + one-time subtle glow)
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .border(
                        width = 1.dp,
                        color = if ((resolvedTier == PlanTier.PRO_JL || effectiveSub.isJlnsPlusActive) && !displayModePaused) StadiumGoldBright else MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(18.dp)
                    )
            ) {
                Column(
                    modifier = Modifier
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    StadiumGold.copy(alpha = sweepAlpha.value),
                                    Color.Transparent
                                )
                            )
                        )
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${economyStrings.currentPlanLabel}: $heroPlanLabel",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (effectiveSub.isAnyPaidOrPlusActive) StadiumGoldBright else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$balanceJl ${economyStrings.walletShort}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (countdown != null) {
                            Surface(
                                color = if (countdown.expired) HeartRed.copy(alpha = 0.2f) else StadiumGold.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Filled.Timer, contentDescription = null, tint = if (countdown.expired) HeartRed else StadiumGoldBright, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = if (countdown.expired) economyStrings.expiredLabel
                                        else String.format(economyStrings.countdownFormat, countdown.days, countdown.hours, countdown.minutes),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (countdown.expired) HeartRed else StadiumGoldBright
                                    )
                                }
                            }
                        }
                    }

                    // Role / isolation badges + strictly separated independent VIP badge
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (currentRole == JlsnRole.MODERATOR) {
                            TinyPill(economyStrings.modMultiplierBadge, LaneTeal)
                            TinyPill(economyStrings.modDiscountBadge, StadiumGold)
                        } else if (currentRole == JlsnRole.MEMBER) {
                            TinyPill(px.memberIsolationBadge, LaneTeal)
                        }
                        if (vipActive) {
                            TinyPill(jpStrings.independentVipBadge, StadiumGoldBright)
                        }
                    }

                    // Progress to next plan
                    if (remainingToNext > 0L) {
                        Text(
                            text = String.format(economyStrings.remainingForPlanFormat, remainingToNext),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LinearProgressIndicator(
                            progress = { progressFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${economyStrings.rareTokensLabel}: $rareTokens", style = MaterialTheme.typography.labelSmall, color = StadiumGoldBright)
                        Text("${economyStrings.drawTicketsLabel}: $drawTickets", style = MaterialTheme.typography.labelSmall, color = LaneTeal)
                    }
                }
            }

            // Top Tabs (NO bottom nav placement)
            val tabs = listOf(
                economyStrings.tabTasks to Icons.Filled.TaskAlt,
                economyStrings.tabPlans to Icons.Filled.Stars,
                economyStrings.tabReceipts to Icons.Filled.ReceiptLong,
                economyStrings.tabShop to Icons.Filled.Palette,
                economyStrings.tabLoot to Icons.Filled.Casino
            )
            ScrollableTabRow(
                selectedTabIndex = activeTab,
                containerColor = MaterialTheme.colorScheme.surface,
                edgePadding = 8.dp
            ) {
                tabs.forEachIndexed { idx, (label, icon) ->
                    Tab(
                        selected = activeTab == idx,
                        onClick = { activeTab = idx },
                        icon = { Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp)) },
                        text = { Text(label, maxLines = 1) },
                        modifier = Modifier.testTag("wallet_tab_$idx")
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().widthIn(max = 640.dp),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (activeTab) {
                        0 -> {
                            items(JlTaskId.entries, key = { it.key }) { task ->
                                val done = claimedTaskKeys.contains(task.key)
                                val reward = taskRewardProvider(task)
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, if (done) LaneTeal.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(economyStrings.taskTitle(task), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text("+$reward JL", style = MaterialTheme.typography.labelMedium, color = StadiumGoldBright, fontWeight = FontWeight.Bold)
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        if (done) {
                                            TinyPill(economyStrings.completedToday, LaneTeal)
                                        } else {
                                            Button(
                                                onClick = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    onClaimTask(task)
                                                },
                                                enabled = !systemConfig.economyFrozen && isOnline,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("claim_task_${task.key}")
                                            ) {
                                                Text(economyStrings.claimReward)
                                            }
                                        }
                                    }
                                }
                            }
                            item(key = "gift_card_policy") {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = if (currentRole == JlsnRole.COACH) HeartRed else StadiumGold)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(economyStrings.giftTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                text = if (currentRole == JlsnRole.COACH) economyStrings.giftCoachBlocked else economyStrings.giftHint,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (currentRole == JlsnRole.COACH) HeartRed else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        1 -> {
                            item(key = "display_pause_controls") {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(economyStrings.displayModePause, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                Text(economyStrings.displayModePauseHint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Switch(checked = displayModePaused, onCheckedChange = onToggleDisplayModePaused, modifier = Modifier.testTag("display_mode_pause_switch"))
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Icon(Icons.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Text(economyStrings.confirmSoundToggle, style = MaterialTheme.typography.bodyMedium)
                                            }
                                            Switch(checked = soundConfirmEnabled, onCheckedChange = onToggleSoundConfirm, modifier = Modifier.testTag("confirm_sound_switch"))
                                        }
                                        Text(economyStrings.reminder3dNotice, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            item(key = "cumulative_plans_summary_card") {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, StadiumGold.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                        .testTag("wallet_cumulative_plans_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(px.cumulativePerksTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = StadiumGoldBright)
                                        Text("• ${px.perkWeeklySummary}", style = MaterialTheme.typography.bodySmall)
                                        Text("• ${px.perkMonthlySummary}", style = MaterialTheme.typography.bodySmall)
                                        Text("• ${px.perkYearlySummary}", style = MaterialTheme.typography.bodySmall)
                                        Text("• ${px.perkJlnsPlusUnchanged}", style = MaterialTheme.typography.labelSmall, color = LaneTeal)
                                        Text("• ${px.perkVipAdminOnlySummary}", style = MaterialTheme.typography.labelSmall, color = StadiumGold)
                                    }
                                }
                            }
                            item(key = "jlns_plus_plans_card") {
                                com.example.ui.components.JlnsPlusPlansCard(
                                    s = jpStrings,
                                    balanceJl = balanceJl,
                                    expiresAtMs = effectiveSub.jlnsPlusExpiresAtMs,
                                    frozen = effectiveSub.jlnsPlusFrozen,
                                    priceForPlan = jlnsPlusPriceProvider,
                                    onPurchaseConfirmed = onPurchaseJlnsPlus,
                                    nowMs = nowMs,
                                    isPurchasing = isPurchasing
                                )
                            }
                            item(key = "jlns_plus_customization_card") {
                                com.example.ui.components.JlnsPlusCustomizationCard(
                                    s = jpStrings,
                                    active = effectiveSub.isJlnsPlusActive,
                                    ghostStory = jlnsPlusGhostStory,
                                    ghostChat = jlnsPlusGhostChat,
                                    storyFont = jlnsPlusStoryFont,
                                    bioFont = jlnsPlusBioFont,
                                    chatFont = jlnsPlusChatFont,
                                    appIconKey = jlnsPlusAppIconKey,
                                    onGhostStoryChange = onJlnsPlusGhostStoryChange,
                                    onGhostChatChange = onJlnsPlusGhostChatChange,
                                    onStoryFontChange = onJlnsPlusStoryFontChange,
                                    onBioFontChange = onJlnsPlusBioFontChange,
                                    onChatFontChange = onJlnsPlusChatFontChange,
                                    onAppIconChange = onJlnsPlusAppIconChange,
                                    lockReason = effectiveSub.jlnsPlusLockReason,
                                    onOpenPlans = {
                                        activeTab = 1
                                        scope.launch { listState.animateScrollToItem(2) }
                                    }
                                )
                            }
                            items(PlanTier.entries, key = { it.key }) { tier ->
                                val isCurrent = tier == resolvedTier
                                val isPaid = tier != PlanTier.FREE && tier.costJl > 0L
                                val effectiveCost = planCostProvider(tier)
                                val discountPct = planDiscountPctProvider(tier)
                                val missingJl = (effectiveCost - balanceJl).coerceAtLeast(0L)
                                val canAfford = balanceJl >= effectiveCost && !systemConfig.economyFrozen
                                val borderColor = when {
                                    tier == PlanTier.PRO_JL -> StadiumGoldBright
                                    isCurrent -> LaneTeal
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, borderColor, RoundedCornerShape(16.dp))
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(economyStrings.planName(tier), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = if (tier == PlanTier.PRO_JL) StadiumGoldBright else MaterialTheme.colorScheme.onSurface)
                                                if (isCurrent) {
                                                    TinyPill(economyStrings.currentPlanLabel, LaneTeal)
                                                }
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(if (effectiveCost == 0L) "0 JL" else "$effectiveCost JL", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                                if (isPaid && discountPct > 0L) {
                                                    Text(
                                                        text = "-$discountPct% (${tier.costJl} JL)",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = LaneTeal
                                                    )
                                                }
                                            }
                                        }
                                        Text(economyStrings.planDesc(tier), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (isPaid) {
                                            Text(
                                                text = String.format(economyStrings.planDurationDaysFormat, tier.durationDays),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = StadiumGoldBright
                                            )
                                            if (balanceJl >= effectiveCost) {
                                                Button(
                                                    onClick = { pendingPurchaseTier = tier },
                                                    enabled = canAfford && !isPurchasing,
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = if (tier == PlanTier.PRO_JL) StadiumGold else MaterialTheme.colorScheme.primary,
                                                        contentColor = if (tier == PlanTier.PRO_JL) Color(0xFF1A1405) else Color.White
                                                    ),
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(48.dp)
                                                        .testTag("buy_plan_btn_${tier.key.lowercase()}")
                                                ) {
                                                    Text(
                                                        text = if (isCurrent) economyStrings.earlyRenewJlBtn else economyStrings.buyNowJlBtn,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            } else {
                                                Text(
                                                    text = String.format(economyStrings.insufficientJlFormat, missingJl),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = HeartRed,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    OutlinedButton(
                                                        onClick = {},
                                                        enabled = false,
                                                        modifier = Modifier.weight(1f).height(48.dp)
                                                    ) {
                                                        Text(if (isCurrent) economyStrings.earlyRenewJlBtn else economyStrings.buyNowJlBtn)
                                                    }
                                                    Button(
                                                        onClick = { activeTab = 0 },
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(48.dp)
                                                            .testTag("goto_tasks_btn_${tier.key.lowercase()}")
                                                    ) {
                                                        Text(economyStrings.goToTasksBtn, maxLines = 1)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        2 -> {
                            if (receipts.isEmpty()) {
                                item(key = "receipts_empty") {
                                    Text(economyStrings.receiptsEmpty, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
                                }
                            } else {
                                items(receipts, key = { it.id }) { tx ->
                                    val timeLabel = tx.createdAt?.toDate()?.let {
                                        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(it)
                                    } ?: "—"
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                                    ) {
                                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(tx.reason, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                                Text("#${tx.referenceId.ifBlank { tx.id.take(6) }} • $timeLabel", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Text(
                                                text = (if (tx.delta >= 0) "+" else "") + "${tx.delta} JL",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (tx.delta >= 0) LaneTeal else HeartRed
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        3 -> {
                            item(key = "apex_preset_editor") {
                                val updStrings = remember(language) { com.example.localization.updatePackageStringsFor(language) }
                                com.example.ui.components.ApexPresetCustomizationCard(
                                    state = apexCustomization,
                                    strings = updStrings,
                                    onSwitchSlot = onSwitchApexSlot,
                                    onSavePreset = onSaveApexPreset
                                )
                            }
                            if (!systemConfig.rareTokenEnabled) {
                                item { Text(economyStrings.featureDisabledNotice, color = HeartRed, modifier = Modifier.padding(16.dp)) }
                            } else {
                                items(RareShopCatalog.items, key = { it.id }) { item ->
                                    val title = when (language) {
                                        AppLanguage.AR -> item.titleAr
                                        AppLanguage.FR -> item.titleFr
                                        AppLanguage.EN -> item.titleEn
                                    }
                                    val owned = ownedItemIds.contains(item.id)
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth().border(1.dp, Color(item.accentHex).copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                    ) {
                                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                                                Box(
                                                    modifier = Modifier.size(36.dp).clip(CircleShape).background(Color(item.accentHex).copy(alpha = 0.2f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(Icons.Filled.Diamond, contentDescription = null, tint = Color(item.accentHex), modifier = Modifier.size(20.dp))
                                                }
                                                Column {
                                                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                    Text("${item.costRareTokens} ${economyStrings.rareTokensLabel}", style = MaterialTheme.typography.labelSmall, color = StadiumGoldBright)
                                                }
                                            }
                                            if (owned) {
                                                TinyPill(economyStrings.ownedBadge, LaneTeal)
                                            } else {
                                                OutlinedButton(
                                                    onClick = { onBuyCustomItem(item.id, item.costRareTokens) },
                                                    enabled = isOnline && !systemConfig.economyFrozen,
                                                    modifier = Modifier.height(48.dp)
                                                ) {
                                                    Text(economyStrings.buyWithToken)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            item(key = "four_draws_summary_card") {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, LaneTeal.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                        .testTag("wallet_four_draws_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(px.fourDrawsTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = StadiumGoldBright)
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            com.example.data.DrawSectionType.entries.take(2).forEach { section ->
                                                Surface(
                                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                        Text(px.drawLabel(section), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        Text("$drawTickets", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = LaneTeal)
                                                    }
                                                }
                                            }
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            com.example.data.DrawSectionType.entries.drop(2).forEach { section ->
                                                Surface(
                                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                        Text(px.drawLabel(section), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        Text(
                                                            text = if (section == com.example.data.DrawSectionType.RARE_TOKEN) "$rareTokens" else "$drawTickets",
                                                            style = MaterialTheme.typography.titleMedium,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = StadiumGoldBright
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Text(px.drawsAdminGiftOnlyNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            item(key = "loot_card") {
                                if (!systemConfig.lootEnabled) {
                                    Text(economyStrings.featureDisabledNotice, color = HeartRed, modifier = Modifier.padding(16.dp))
                                } else {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth().border(1.dp, StadiumGold.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(18.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(Icons.Filled.Casino, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(40.dp))
                                            Text("${economyStrings.drawTicketsLabel}: $drawTickets", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text(economyStrings.noRealMoneyNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Button(
                                                onClick = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    onSpinDraw()
                                                },
                                                enabled = drawTickets > 0L && isOnline && !systemConfig.economyFrozen,
                                                colors = ButtonDefaults.buttonColors(containerColor = StadiumGold, contentColor = Color(0xFF1A1405)),
                                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("spin_loot_draw_btn")
                                            ) {
                                                Text(economyStrings.spinDrawButton, fontWeight = FontWeight.Bold)
                                            }
                                            if (lastDrawResult != null) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = LaneTeal, modifier = Modifier.size(18.dp))
                                                    Text(lastDrawResult.label, style = MaterialTheme.typography.labelLarge, color = LaneTeal, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Confirmation Dialog before any JL deduction or plan activation
    val confirmTier = pendingPurchaseTier
    if (confirmTier != null) {
        val finalCost = planCostProvider(confirmTier)
        val discountPct = planDiscountPctProvider(confirmTier)
        val remainingBalance = (balanceJl - finalCost).coerceAtLeast(0L)
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingPurchaseTier = null },
            title = { Text(economyStrings.confirmPurchaseTitle, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${economyStrings.planName(confirmTier)} • ${String.format(economyStrings.planDurationDaysFormat, confirmTier.durationDays)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = StadiumGoldBright
                    )
                    if (discountPct > 0L) {
                        Text(
                            text = "${economyStrings.discountAppliedLabel}: -$discountPct%",
                            style = MaterialTheme.typography.bodySmall,
                            color = LaneTeal
                        )
                    }
                    Text(
                        text = "${economyStrings.finalCostLabel}: $finalCost JL",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${economyStrings.remainingAfterPurchaseLabel}: $remainingBalance JL",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = economyStrings.noRealMoneyNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        val chosen = confirmTier
                        pendingPurchaseTier = null
                        onPurchasePlan(chosen)
                    },
                    enabled = balanceJl >= finalCost && !systemConfig.economyFrozen && isOnline && !isPurchasing,
                    modifier = Modifier.height(48.dp).testTag("confirm_purchase_jl_btn")
                ) {
                    Text(economyStrings.confirmPurchaseBtn, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { pendingPurchaseTier = null },
                    modifier = Modifier.height(48.dp).testTag("cancel_purchase_jl_btn")
                ) {
                    Text(economyStrings.cancelBtn)
                }
            }
        )
    }
}

@Composable
private fun TinyPill(text: String, accent: Color) {
    Surface(color = accent.copy(alpha = 0.16f), shape = RoundedCornerShape(999.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = accent,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
