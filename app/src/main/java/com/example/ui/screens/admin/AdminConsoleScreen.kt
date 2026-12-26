package com.example.ui.screens.admin

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.AccountStatus
import com.example.data.AthleteProfile
import com.example.data.AuditLogEntry
import com.example.data.CoachAnnouncement
import com.example.data.JlsnRole
import com.example.data.JoinRequest
import com.example.data.ModerationReport
import com.example.data.VerificationRequest
import com.example.localization.AdminStrings
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold

@Composable
fun AdminConsoleScreen(
    adminStrings: AdminStrings,
    hasLiveAccess: Boolean,
    isDemoMode: Boolean,
    currentUserRole: JlsnRole,
    members: List<AthleteProfile>,
    rolesMap: Map<String, JlsnRole>,
    verificationRequests: List<VerificationRequest>,
    joinRequests: List<JoinRequest>,
    reports: List<ModerationReport>,
    auditLogs: List<AuditLogEntry>,
    announcements: List<CoachAnnouncement>,
    isBusy: Boolean,
    onToggleDemoMode: (Boolean) -> Unit,
    onAssignRole: (targetUid: String, targetName: String, newRole: JlsnRole) -> Unit,
    onReviewVerification: (VerificationRequest, status: String, reason: String) -> Unit,
    onReviewJoin: (JoinRequest, status: String, reason: String) -> Unit,
    onHandleReport: (ModerationReport, action: String, note: String, warnings: Long) -> Unit,
    onUpdateMemberStatus: (targetUid: String, targetName: String, status: AccountStatus, reason: String) -> Unit,
    onExportCsv: (List<AthleteProfile>) -> Unit,
    onPublishBulletin: (title: String, body: String, priority: String, pinned: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    var activeTab by remember { mutableIntStateOf(0) }

    val pendingVerifyCount = verificationRequests.count { it.status == "PENDING" || it.status == "REVIEW" }
    val pendingJoinCount = joinRequests.count { it.status == "PENDING" || it.status == "REVIEW" }
    val openReportsCount = reports.count { it.status == "OPEN" }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("admin_console_back")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                }
                Spacer(Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = adminStrings.adminConsoleTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isDemoMode) adminStrings.roleAdmin else adminStrings.roleLabel(currentUserRole),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Science,
                        contentDescription = adminStrings.demoModeToggleTitle,
                        tint = if (isDemoMode) StadiumGold else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Switch(
                        checked = isDemoMode,
                        onCheckedChange = onToggleDemoMode,
                        modifier = Modifier.testTag("admin_header_demo_switch")
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (!hasLiveAccess && !isDemoMode) {
                AdminAccessRestrictedView(
                    adminStrings = adminStrings,
                    onEnablePreview = { onToggleDemoMode(true) }
                )
            } else {
                // Demo preview banner
                if (isDemoMode) {
                    Surface(
                        color = StadiumGold.copy(alpha = 0.16f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Science, contentDescription = null, tint = StadiumGold, modifier = Modifier.size(16.dp))
                            Text(
                                text = adminStrings.demoModeBanner,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = StadiumGold
                            )
                        }
                    }
                }

                // Compact KPI Summary Strip
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        AdminKpiChip(
                            label = adminStrings.tabMembers,
                            value = members.size.toString(),
                            accent = MaterialTheme.colorScheme.primary
                        )
                    }
                    item {
                        AdminKpiChip(
                            label = adminStrings.tabVerification,
                            value = (pendingVerifyCount + pendingJoinCount).toString(),
                            accent = StadiumGold
                        )
                    }
                    item {
                        AdminKpiChip(
                            label = adminStrings.tabModeration,
                            value = openReportsCount.toString(),
                            accent = if (openReportsCount > 0) HeartRed else LaneTeal
                        )
                    }
                    item {
                        AdminKpiChip(
                            label = adminStrings.tabAudit,
                            value = auditLogs.size.toString(),
                            accent = LaneTeal
                        )
                    }
                }

                val tabs = listOf(
                    Triple(adminStrings.tabRoles, Icons.Filled.AdminPanelSettings, 0),
                    Triple(adminStrings.tabVerification, Icons.Filled.VerifiedUser, pendingVerifyCount + pendingJoinCount),
                    Triple(adminStrings.tabModeration, Icons.Filled.Flag, openReportsCount),
                    Triple(adminStrings.tabMembers, Icons.Filled.Groups, 0),
                    Triple(adminStrings.tabAudit, Icons.Filled.History, 0),
                    Triple(adminStrings.tabBulletins, Icons.Filled.Campaign, 0)
                )

                ScrollableTabRow(
                    selectedTabIndex = activeTab,
                    containerColor = MaterialTheme.colorScheme.surface,
                    edgePadding = 8.dp
                ) {
                    tabs.forEachIndexed { idx, (label, icon, badge) ->
                        Tab(
                            selected = activeTab == idx,
                            onClick = { activeTab = idx },
                            icon = { Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp)) },
                            text = {
                                Text(
                                    text = if (badge > 0) "$label ($badge)" else label,
                                    maxLines = 1,
                                    fontWeight = if (activeTab == idx) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            modifier = Modifier.testTag("admin_tab_$idx")
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 700.dp)
                    ) {
                        when (activeTab) {
                            0 -> AdminRolesTab(
                                adminStrings = adminStrings,
                                members = members,
                                rolesMap = rolesMap,
                                isBusy = isBusy,
                                onAssignRole = onAssignRole
                            )
                            1 -> AdminVerificationTab(
                                adminStrings = adminStrings,
                                verificationRequests = verificationRequests,
                                joinRequests = joinRequests,
                                isBusy = isBusy,
                                onReviewVerification = onReviewVerification,
                                onReviewJoin = onReviewJoin
                            )
                            2 -> AdminModerationTab(
                                adminStrings = adminStrings,
                                reports = reports,
                                members = members,
                                isBusy = isBusy,
                                onHandleReport = onHandleReport
                            )
                            3 -> AdminMembersTab(
                                adminStrings = adminStrings,
                                members = members,
                                rolesMap = rolesMap,
                                isBusy = isBusy,
                                onUpdateStatus = onUpdateMemberStatus,
                                onExportCsv = onExportCsv
                            )
                            4 -> AdminAuditLogTab(
                                adminStrings = adminStrings,
                                logs = auditLogs
                            )
                            else -> AdminBulletinsTab(
                                adminStrings = adminStrings,
                                announcements = announcements,
                                isBusy = isBusy,
                                onPublishBulletin = onPublishBulletin
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminKpiChip(label: String, value: String, accent: Color) {
    Surface(
        color = accent.copy(alpha = 0.14f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun AdminAccessRestrictedView(
    adminStrings: AdminStrings,
    onEnablePreview: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = adminStrings.accessRestrictedTitle,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = adminStrings.accessRestrictedBody,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onEnablePreview,
            colors = ButtonDefaults.buttonColors(
                containerColor = StadiumGold,
                contentColor = Color(0xFF1A1405)
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .height(48.dp)
                .testTag("admin_enable_demo_btn")
        ) {
            Icon(Icons.Filled.Science, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(adminStrings.enablePreviewButton, fontWeight = FontWeight.Bold)
        }
    }
}
