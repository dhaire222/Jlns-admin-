package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DrawOutcomeKind
import com.example.data.DrawPoolKind
import com.example.data.DrawRollResult
import com.example.data.DrawTicketSection
import com.example.data.DrawToggleFlags
import com.example.data.JlsnRole
import com.example.data.ScopedDrawPolicy
import com.example.data.ScopedDrawsRepository
import com.example.data.ScopedTicketSnapshot
import com.example.data.SuperAdminPolicy
import com.example.localization.AppLanguage
import com.example.localization.expandedHubStringsFor
import com.example.localization.scopedDrawsStringsFor
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import com.example.ui.theme.StadiumGoldBright
import kotlinx.coroutines.launch

/**
 * Lightweight, Zero Cross-Leakage Four Independent Draws screen (Africa/Algiers timezone).
 *
 * - For `member`: hides ALL team/GUID/sports draws and tabs; shows ONLY `member_draw`.
 * - Enforces 4 independent admin toggles (`jourDrawEnabled`, `fridayDrawEnabled`, `winLossDrawEnabled`, `rareTokenEnabled`).
 * - Executes every spin inside an atomic Firestore Transaction with Idempotency Key + `audit_logs`.
 * - Zero user-to-user ticket gifting/transfer/sell/share UI exists anywhere.
 */
@Composable
fun ScopedFourDrawsScreen(
    selectedLanguage: AppLanguage,
    currentUid: String,
    actorDisplayName: String,
    userRole: JlsnRole,
    isTeamManagerFlag: Boolean,
    isVerifiedAdmin: Boolean,
    teamGuid: String,
    fallbackBalanceJl: Long,
    fallbackDrawTickets: Long,
    fallbackRareTokens: Long,
    isTeamClosed: Boolean,
    drawFlags: DrawToggleFlags,
    onApplyLocalDrawResult: (DrawRollResult) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hx = remember(selectedLanguage) { expandedHubStringsFor(selectedLanguage) }
    val sds = remember(selectedLanguage) { scopedDrawsStringsFor(selectedLanguage) }
    val drawsRepo = remember(context) { ScopedDrawsRepository(context) }

    val liveSnapshot by remember(currentUid) {
        drawsRepo.observeScopedWallet(currentUid)
    }.collectAsState(
        initial = ScopedTicketSnapshot(
            balanceJl = fallbackBalanceJl,
            rareTokens = fallbackRareTokens
        )
    )

    val canShowGuid = remember(userRole, isTeamManagerFlag, teamGuid, isVerifiedAdmin) {
        ScopedDrawPolicy.canShowTeamGuid(userRole, isTeamManagerFlag, teamGuid, isVerifiedAdmin)
    }

    val visibleSections = remember(userRole, isTeamManagerFlag, canShowGuid, isVerifiedAdmin, liveSnapshot) {
        ScopedDrawPolicy.visibleSectionsForUser(
            role = userRole,
            isTeamManagerFlag = isTeamManagerFlag,
            hasActiveTeamGuid = canShowGuid && teamGuid.isNotBlank(),
            isVerifiedAdmin = isVerifiedAdmin,
            snapshot = liveSnapshot
        )
    }

    var activeSection by remember(visibleSections) {
        mutableStateOf(visibleSections.firstOrNull() ?: DrawTicketSection.MEMBER_DRAW)
    }
    var busyPool by remember { mutableStateOf<DrawPoolKind?>(null) }
    var lastMessage by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // text, isError

    val todayAlgiers = remember { ScopedDrawPolicy.algiersDateKey() }
    val jourOpen = remember { ScopedDrawPolicy.isJourOpenAlgiers() }
    val fridayOpen = remember { ScopedDrawPolicy.isFridayOpenAlgiers() }

    val effectiveBalanceJl = maxOf(liveSnapshot.balanceJl, fallbackBalanceJl)
    val effectiveRare = maxOf(liveSnapshot.rareTokens, fallbackRareTokens)
    val jourTickets = liveSnapshot.ticketsFor(activeSection, DrawPoolKind.JOUR)
    val winLossTickets = liveSnapshot.ticketsFor(activeSection, DrawPoolKind.WIN_LOSS)
    val rareTickets = liveSnapshot.ticketsFor(activeSection, DrawPoolKind.RARE_TOKEN)
    val totalSectionTickets = liveSnapshot.totalTicketsInSection(activeSection)
    val jourFreeAvailable = jourOpen && liveSnapshot.lastJourFreeDate != todayAlgiers
    val fridayFreeAvailable = fridayOpen && liveSnapshot.lastFridayFreeDate != todayAlgiers
    val isTeamScopeLocked = isTeamClosed && activeSection == DrawTicketSection.TEAM_DRAW
    val isExcludedAdmin = currentUid == SuperAdminPolicy.SUPER_ADMIN_UID

    fun performSpin(pool: DrawPoolKind, useTicket: Boolean) {
        if (busyPool != null) return
        busyPool = pool
        scope.launch {
            val res = drawsRepo.executeDrawTransaction(
                uid = currentUid,
                actorName = actorDisplayName,
                actorRole = userRole,
                isTeamManagerFlag = isTeamManagerFlag,
                requestedSection = activeSection,
                pool = pool,
                useTicketIfAvailable = useTicket,
                isTeamClosed = isTeamClosed
            )
            busyPool = null
            res.onSuccess { out ->
                val err = out.error
                if (err != null) {
                    lastMessage = sds.errorMessage(err) to true
                } else {
                    lastMessage = out.detail to false
                    onApplyLocalDrawResult(
                        DrawRollResult(
                            kind = out.outcomeKind,
                            jlDelta = out.jlDelta,
                            rareTokenDelta = out.rareTokenDelta,
                            ticketDelta = out.ticketDelta,
                            label = out.detail
                        )
                    )
                }
            }.onFailure {
                lastMessage = sds.errorMessage(com.example.data.ScopedDrawError.TRANSACTION_FAILED) to true
            }
        }
    }

    Surface(
        color = Color(0xFF0F1115),
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("four_draws_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Compact Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF181B22))
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("draws_back_btn")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Icon(Icons.Filled.Casino, contentDescription = null, tint = Color(0xFFFF6B2C), modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(hx.drawsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.weight(1f))
                if (canShowGuid && teamGuid.isNotBlank()) {
                    Surface(
                        color = LaneTeal.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.padding(end = 8.dp).testTag("draws_team_guid_badge")
                    ) {
                        Text(
                            text = "${sds.teamGuidBadgePrefix}: $teamGuid",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = LaneTeal,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            HorizontalDivider(color = Color(0xFF262A34))

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Scoped Balance & Timezone Summary Card
                item(key = "header_balances") {
                    Surface(
                        color = Color(0xFF181B22),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0xFFFF6B2C).copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.Schedule, contentDescription = null, tint = Color(0xFFFF6B2C), modifier = Modifier.size(16.dp))
                                Text(hx.drawsAlgiersTzNote, style = MaterialTheme.typography.labelMedium, color = StadiumGoldBright, fontWeight = FontWeight.Bold)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("$effectiveBalanceJl JL", color = Color.White, fontWeight = FontWeight.ExtraBold)
                                Text(String.format(sds.ticketCountFormat, totalSectionTickets), color = LaneTeal, fontWeight = FontWeight.Bold)
                                Text("TKN: $effectiveRare", color = StadiumGoldBright, fontWeight = FontWeight.Bold)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.Shield, contentDescription = null, tint = Color(0xFFFF6B2C), modifier = Modifier.size(14.dp))
                                Text(sds.noTransferNotice, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f))
                            }
                            if (isExcludedAdmin) {
                                Text(sds.errorMessage(com.example.data.ScopedDrawError.ADMIN_EXCLUDED), style = MaterialTheme.typography.labelMedium, color = StadiumGold)
                            }
                            if (isTeamScopeLocked) {
                                Text(sds.errorMessage(com.example.data.ScopedDrawError.TEAM_CLOSED), style = MaterialTheme.typography.labelMedium, color = HeartRed, fontWeight = FontWeight.Bold)
                            }
                            lastMessage?.let { (txt, isErr) ->
                                Surface(
                                    color = (if (isErr) HeartRed else LaneTeal).copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = txt,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isErr) HeartRed else LaneTeal,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Section selector chips (HIDDEN completely for single-section `member` role!)
                if (visibleSections.size > 1) {
                    item(key = "section_chips") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(visibleSections, key = { it.key }) { sec ->
                                FilterChip(
                                    selected = activeSection == sec,
                                    onClick = { activeSection = sec },
                                    label = { Text(sds.sectionName(sec), maxLines = 1) },
                                    modifier = Modifier.testTag("draw_section_${sec.key}")
                                )
                            }
                        }
                    }
                }

                // 1. JOUR DRAW (Sun–Thu free + section tickets, Fri/Sat Rest Badge)
                item(key = "draw_jour") {
                    val enabled = drawFlags.jourEnabled && !isTeamScopeLocked && !isExcludedAdmin && jourOpen
                    ScopedDrawCard(
                        title = hx.drawsJourTitle,
                        badgeText = if (!drawFlags.jourEnabled) "OFF" else if (jourOpen) sds.openNowBadge else sds.restDayBadge,
                        badgeColor = if (!drawFlags.jourEnabled) HeartRed else if (jourOpen) LaneTeal else StadiumGold,
                        subtitle = "${if (jourOpen) hx.drawsJourOpen else hx.drawsJourRest}\n${sds.jourOddsNote}",
                        ticketCounterText = "${sds.poolName(DrawPoolKind.JOUR)}: $jourTickets • ${if (jourFreeAvailable) sds.freeSpinAvailable else sds.freeSpinUsedToday}",
                        accent = if (jourOpen) LaneTeal else StadiumGold,
                        primaryBtnLabel = if (jourFreeAvailable) sds.spinFreeBtn else sds.useTicketBtn,
                        primaryEnabled = enabled && (jourFreeAvailable || jourTickets > 0L) && busyPool == null,
                        secondaryBtnLabel = if (jourFreeAvailable && jourTickets > 0L) "${sds.useTicketBtn} ($jourTickets)" else null,
                        secondaryEnabled = enabled && jourTickets > 0L && busyPool == null,
                        testTag = "draw_jour_btn",
                        onPrimary = { performSpin(DrawPoolKind.JOUR, useTicket = !jourFreeAvailable) },
                        onSecondary = { performSpin(DrawPoolKind.JOUR, useTicket = true) }
                    )
                }

                // 2. FRIDAY DRAW (Fridays ONLY Africa/Algiers, exact 100.00% weights, zero tickets generated)
                item(key = "draw_friday") {
                    val enabled = drawFlags.fridayEnabled && !isTeamScopeLocked && !isExcludedAdmin && fridayOpen && fridayFreeAvailable
                    ScopedDrawCard(
                        title = hx.drawsFridayTitle,
                        badgeText = if (!drawFlags.fridayEnabled) "OFF" else if (fridayOpen) sds.openNowBadge else sds.restDayBadge,
                        badgeColor = if (!drawFlags.fridayEnabled) HeartRed else if (fridayOpen) LaneTeal else StadiumGold,
                        subtitle = "${if (fridayOpen) hx.drawsFridayOpen else hx.drawsFridayClosed}\n${sds.fridayOddsExact}",
                        ticketCounterText = if (fridayFreeAvailable) sds.freeSpinAvailable else if (fridayOpen) sds.freeSpinUsedToday else hx.drawsFridayClosed,
                        accent = StadiumGoldBright,
                        primaryBtnLabel = sds.spinFreeBtn,
                        primaryEnabled = enabled && busyPool == null,
                        secondaryBtnLabel = null,
                        secondaryEnabled = false,
                        testTag = "draw_friday_btn",
                        onPrimary = { performSpin(DrawPoolKind.FRIDAY, useTicket = false) },
                        onSecondary = {}
                    )
                }

                // 3. WIN / LOSS DRAW (Tickets ONLY, requires >= 100 JL balance to prevent negative)
                item(key = "draw_win_loss") {
                    val hasMinJl = effectiveBalanceJl >= ScopedDrawPolicy.WIN_LOSS_MIN_BALANCE_JL
                    val enabled = drawFlags.winLossEnabled && !isTeamScopeLocked && !isExcludedAdmin && winLossTickets > 0L && hasMinJl
                    ScopedDrawCard(
                        title = hx.drawsWinLossTitle,
                        badgeText = if (!drawFlags.winLossEnabled) "OFF" else sds.nonTransferableBadge,
                        badgeColor = if (!drawFlags.winLossEnabled) HeartRed else Color(0xFFFF6B2C),
                        subtitle = sds.winLossBalanceWarning,
                        ticketCounterText = String.format(sds.ticketCountFormat, winLossTickets),
                        accent = Color(0xFFFF6B2C),
                        primaryBtnLabel = sds.useTicketBtn,
                        primaryEnabled = enabled && busyPool == null,
                        secondaryBtnLabel = null,
                        secondaryEnabled = false,
                        testTag = "draw_winloss_btn",
                        onPrimary = { performSpin(DrawPoolKind.WIN_LOSS, useTicket = true) },
                        onSecondary = {}
                    )
                }

                // 4. RARE TOKEN DRAW (Tickets ONLY, integer 0..5 max, isolated from JL balance)
                item(key = "draw_rare_token") {
                    val enabled = drawFlags.rareTokenEnabled && !isTeamScopeLocked && !isExcludedAdmin && rareTickets > 0L
                    ScopedDrawCard(
                        title = hx.drawsRareTokenTitle,
                        badgeText = if (!drawFlags.rareTokenEnabled) "OFF" else "0–5 TKN",
                        badgeColor = if (!drawFlags.rareTokenEnabled) HeartRed else LaneTeal,
                        subtitle = sds.rareTokenIsolationNote,
                        ticketCounterText = String.format(sds.ticketCountFormat, rareTickets),
                        accent = LaneTeal,
                        primaryBtnLabel = sds.useTicketBtn,
                        primaryEnabled = enabled && busyPool == null,
                        secondaryBtnLabel = null,
                        secondaryEnabled = false,
                        testTag = "draw_rare_btn",
                        onPrimary = { performSpin(DrawPoolKind.RARE_TOKEN, useTicket = true) },
                        onSecondary = {}
                    )
                }
            }
        }
    }
}

@Composable
private fun ScopedDrawCard(
    title: String,
    badgeText: String,
    badgeColor: Color,
    subtitle: String,
    ticketCounterText: String,
    accent: Color,
    primaryBtnLabel: String,
    primaryEnabled: Boolean,
    secondaryBtnLabel: String?,
    secondaryEnabled: Boolean,
    testTag: String,
    onPrimary: () -> Unit,
    onSecondary: () -> Unit
) {
    Surface(
        color = Color(0xFF181B22),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = accent, modifier = Modifier.weight(1f))
                Surface(
                    color = badgeColor.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.78f))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.ConfirmationNumber, contentDescription = null, tint = LaneTeal, modifier = Modifier.size(16.dp))
                Text(ticketCounterText, style = MaterialTheme.typography.labelMedium, color = LaneTeal, fontWeight = FontWeight.SemiBold)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onPrimary,
                    enabled = primaryEnabled,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF6B2C), contentColor = Color(0xFF0F1115)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag(testTag)
                ) {
                    if (!primaryEnabled) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(primaryBtnLabel, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                if (secondaryBtnLabel != null) {
                    OutlinedButton(
                        onClick = onSecondary,
                        enabled = secondaryEnabled,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(secondaryBtnLabel, maxLines = 1)
                    }
                }
            }
        }
    }
}
