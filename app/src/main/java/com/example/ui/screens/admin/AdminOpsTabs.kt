package com.example.ui.screens.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.example.data.ModerationReport
import com.example.data.TrackDiscipline
import com.example.localization.AdminStrings
import com.example.localization.LocalAppStrings
import com.example.ui.components.AthleteAvatar
import com.example.ui.components.VerifiedJlsnBadge
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import com.example.viewmodel.AdminViewModel

@Composable
fun AdminModerationTab(
    adminStrings: AdminStrings,
    reports: List<ModerationReport>,
    members: List<AthleteProfile>,
    isBusy: Boolean,
    onHandleReport: (ModerationReport, action: String, note: String, warnings: Long) -> Unit
) {
    var pendingAction by remember { mutableStateOf<Pair<ModerationReport, String>?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (reports.isEmpty()) {
            item(key = "mod_empty") {
                EmptyAdminState(Icons.Filled.Flag, adminStrings.moderationEmpty)
            }
        } else {
            items(reports, key = { it.id }) { report ->
                val (badgeColor, badgeText) = when (report.status) {
                    "DISMISSED" -> LaneTeal to adminStrings.statusDismissed
                    "HIDDEN" -> StadiumGold to adminStrings.statusHidden
                    "DELETED" -> HeartRed to adminStrings.statusDeleted
                    "WARNED" -> MaterialTheme.colorScheme.primary to adminStrings.statusWarned
                    else -> HeartRed to adminStrings.statusOpen
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, badgeColor.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${report.targetType} • ${report.targetAuthorName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(color = badgeColor.copy(alpha = 0.16f), shape = RoundedCornerShape(999.dp)) {
                                Text(
                                    badgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeColor,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = report.targetPreview,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${adminStrings.reportReasonLabel}: ${report.reason} • ${adminStrings.reportedByLabel} ${report.reporterName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!report.moderatorNote.isNullOrBlank()) {
                            Text(
                                text = "${adminStrings.moderationNoteLabel}: ${report.moderatorNote}",
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor
                            )
                        }
                        val authorWarnings = members.firstOrNull {
                            it.userId == report.targetAuthorUid || it.id == report.targetAuthorUid
                        }?.warningsCount ?: 0L

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                OutlinedButton(
                                    onClick = { onHandleReport(report, "DISMISS", "", authorWarnings) },
                                    enabled = !isBusy && report.status == "OPEN",
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(adminStrings.actionDismiss)
                                }
                            }
                            item {
                                OutlinedButton(
                                    onClick = { onHandleReport(report, "HIDE", "", authorWarnings) },
                                    enabled = !isBusy && report.status == "OPEN",
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Filled.VisibilityOff, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(adminStrings.actionHide)
                                }
                            }
                            item {
                                OutlinedButton(
                                    onClick = { pendingAction = report to "WARN" },
                                    enabled = !isBusy && report.status == "OPEN",
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Warning, contentDescription = null, tint = StadiumGold, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(adminStrings.actionWarn, color = StadiumGold)
                                }
                            }
                            item {
                                Button(
                                    onClick = { onHandleReport(report, "DELETE", "", authorWarnings) },
                                    enabled = !isBusy && report.status == "OPEN",
                                    colors = ButtonDefaults.buttonColors(containerColor = HeartRed, contentColor = Color.White),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(adminStrings.actionDelete)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingAction?.let { (report, action) ->
        val authorWarnings = members.firstOrNull {
            it.userId == report.targetAuthorUid || it.id == report.targetAuthorUid
        }?.warningsCount ?: 0L
        ReasonInputDialog(
            title = adminStrings.actionWarn,
            adminStrings = adminStrings,
            onConfirm = { note ->
                onHandleReport(report, action, note, authorWarnings)
                pendingAction = null
            },
            onDismiss = { pendingAction = null }
        )
    }
}

@Composable
fun AdminMembersTab(
    adminStrings: AdminStrings,
    members: List<AthleteProfile>,
    rolesMap: Map<String, JlsnRole>,
    isBusy: Boolean,
    onUpdateStatus: (targetUid: String, targetName: String, status: AccountStatus, reason: String) -> Unit,
    onExportCsv: (List<AthleteProfile>) -> Unit
) {
    val appStrings = LocalAppStrings.current
    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<AccountStatus?>(null) }

    val filtered = remember(members, query, statusFilter) {
        val q = query.trim().lowercase()
        members.filter { m ->
            val st = AccountStatus.fromKey(m.accountStatus)
            val matchesStatus = statusFilter == null || st == statusFilter
            val matchesQuery = q.isBlank() ||
                m.displayName.lowercase().contains(q) ||
                m.handle.lowercase().contains(q) ||
                m.specialty.lowercase().contains(q)
            matchesStatus && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "members_controls") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(adminStrings.searchMembersPlaceholder, maxLines = 1) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("admin_members_search")
                    )
                    Button(
                        onClick = { onExportCsv(filtered) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(52.dp).testTag("admin_export_csv_btn")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = adminStrings.exportCsv, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("CSV", fontWeight = FontWeight.Bold)
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = statusFilter == null,
                            onClick = { statusFilter = null },
                            label = { Text("${appStrings.allDisciplines} (${members.size})") }
                        )
                    }
                    items(AccountStatus.entries) { st ->
                        FilterChip(
                            selected = statusFilter == st,
                            onClick = { statusFilter = if (statusFilter == st) null else st },
                            label = { Text(adminStrings.accountStatusLabel(st)) }
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item(key = "members_empty") {
                EmptyAdminState(Icons.Filled.Search, adminStrings.noMatchingMembers)
            }
        } else {
            items(filtered, key = { "mem_${it.userId.ifBlank { it.id }}" }) { member ->
                val uid = member.userId.ifBlank { member.id }
                val role = rolesMap[uid] ?: JlsnRole.MEMBER
                val status = AccountStatus.fromKey(member.accountStatus)
                val statusColor = when (status) {
                    AccountStatus.ACTIVE -> LaneTeal
                    AccountStatus.SUSPENDED -> StadiumGold
                    AccountStatus.REMOVED -> HeartRed
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AthleteAvatar(
                                name = member.displayName.ifBlank { "J" },
                                avatarPreset = member.avatarPreset,
                                avatarBase64 = member.avatarBase64,
                                size = 44.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(member.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    if (member.verifiedBadge) VerifiedJlsnBadge()
                                }
                                Text(
                                    text = "@${member.handle} • ${appStrings.disciplineLabel(TrackDiscipline.fromKey(member.specialty))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(color = statusColor.copy(alpha = 0.16f), shape = RoundedCornerShape(999.dp)) {
                                Text(
                                    adminStrings.accountStatusLabel(status),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            RoleBadge(adminStrings.roleLabel(role), role)
                            if (member.warningsCount > 0L) {
                                Surface(color = HeartRed.copy(alpha = 0.14f), shape = RoundedCornerShape(999.dp)) {
                                    Text(
                                        adminStrings.warningsBadge(member.warningsCount),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = HeartRed,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                OutlinedButton(
                                    onClick = { onUpdateStatus(uid, member.displayName, AccountStatus.ACTIVE, "") },
                                    enabled = !isBusy && status != AccountStatus.ACTIVE,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = LaneTeal, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(adminStrings.actionActivate)
                                }
                            }
                            item {
                                OutlinedButton(
                                    onClick = { onUpdateStatus(uid, member.displayName, AccountStatus.SUSPENDED, "Temp suspension") },
                                    enabled = !isBusy && status != AccountStatus.SUSPENDED,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Block, contentDescription = null, tint = StadiumGold, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(adminStrings.actionSuspend, color = StadiumGold)
                                }
                            }
                            item {
                                OutlinedButton(
                                    onClick = { onUpdateStatus(uid, member.displayName, AccountStatus.REMOVED, "Removed from team") },
                                    enabled = !isBusy && status != AccountStatus.REMOVED,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Filled.PersonRemove, contentDescription = null, tint = HeartRed, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(adminStrings.actionRemove, color = HeartRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminAuditLogTab(
    adminStrings: AdminStrings,
    logs: List<AuditLogEntry>
) {
    val lang = LocalAppStrings.current.language
    var selectedCategory by remember { mutableStateOf("ALL") }
    val categories = remember(lang) {
        listOf(
            "ALL" to when (lang) {
                com.example.localization.AppLanguage.AR -> "الكل"
                com.example.localization.AppLanguage.FR -> "Tous"
                com.example.localization.AppLanguage.EN -> "All"
            },
            "LIFECYCLE" to when (lang) {
                com.example.localization.AppLanguage.AR -> "دورة الحياة"
                com.example.localization.AppLanguage.FR -> "Cycle"
                com.example.localization.AppLanguage.EN -> "Lifecycle"
            },
            "GUID" to "GUID",
            "TREASURY" to when (lang) {
                com.example.localization.AppLanguage.AR -> "الخزينة"
                com.example.localization.AppLanguage.FR -> "Trésorerie"
                com.example.localization.AppLanguage.EN -> "Treasury"
            },
            "PICODE" to "picode",
            "REQUESTS" to when (lang) {
                com.example.localization.AppLanguage.AR -> "الطلبات"
                com.example.localization.AppLanguage.FR -> "Demandes"
                com.example.localization.AppLanguage.EN -> "Requests"
            }
        )
    }
    val filteredLogs = remember(logs, selectedCategory) {
        if (selectedCategory == "ALL") logs
        else logs.filter { entry ->
            val blob = "${entry.actionType} ${entry.targetLabel} ${entry.details.orEmpty()}".uppercase()
            when (selectedCategory) {
                "LIFECYCLE" -> blob.contains("TEAM_CLOSE") || blob.contains("TEAM_REOPEN") || blob.contains("TEAM_DELETE") || blob.contains("LIFECYCLE")
                "GUID" -> blob.contains("GUID")
                "TREASURY" -> blob.contains("TREASURY") || blob.contains("JL") || blob.contains("APEX") || blob.contains("PACKAGE")
                "PICODE" -> blob.contains("PICODE") || blob.contains("GATE")
                "REQUESTS" -> blob.contains("REQUEST") || blob.contains("TEAM_CREATE")
                else -> true
            }
        }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "audit_filter_chips") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories, key = { it.first }) { (key, label) ->
                    FilterChip(
                        selected = selectedCategory == key,
                        onClick = { selectedCategory = key },
                        label = { Text(label, maxLines = 1) },
                        modifier = Modifier.testTag("audit_filter_${key.lowercase()}")
                    )
                }
            }
        }
        if (filteredLogs.isEmpty()) {
            item(key = "audit_empty") {
                EmptyAdminState(Icons.Filled.History, adminStrings.auditEmpty)
            }
        } else {
            items(filteredLogs, key = { it.id.ifBlank { "${it.actionType}_${it.targetLabel}" } }) { log ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = adminStrings.actionTypeLabel(log.actionType),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = AdminViewModel.formatAuditDate(log.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${adminStrings.auditTargetLabel}: ${log.targetLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${adminStrings.auditActorLabel}: ${log.actorName} (${log.actorRole})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!log.details.isNullOrBlank()) {
                                Text(
                                    text = log.details,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminBulletinsTab(
    adminStrings: AdminStrings,
    announcements: List<CoachAnnouncement>,
    isBusy: Boolean,
    onPublishBulletin: (title: String, body: String, priority: String, pinned: Boolean) -> Unit
) {
    val appStrings = LocalAppStrings.current
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var isUrgent by remember { mutableStateOf(false) }
    var pinToTop by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "bulletin_composer") {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, StadiumGold.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Campaign, contentDescription = null, tint = StadiumGold)
                        Text(adminStrings.publishBulletin, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { if (it.length <= 80) title = it },
                        label = { Text(appStrings.announcementTitleLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_bulletin_title")
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { if (it.length <= 500) body = it },
                        label = { Text(appStrings.announcementBodyLabel) },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("admin_bulletin_body")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !isUrgent,
                            onClick = { isUrgent = false },
                            label = { Text(appStrings.priorityNormal) }
                        )
                        FilterChip(
                            selected = isUrgent,
                            onClick = { isUrgent = true },
                            label = { Text(appStrings.priorityUrgent) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.PushPin, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Text(adminStrings.pinBulletinLabel, style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(checked = pinToTop, onCheckedChange = { pinToTop = it })
                    }
                    Button(
                        onClick = {
                            onPublishBulletin(title.trim(), body.trim(), if (isUrgent) "URGENT" else "NORMAL", pinToTop)
                            title = ""
                            body = ""
                        },
                        enabled = !isBusy && title.trim().length >= 2 && body.trim().length >= 2,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_publish_bulletin_btn")
                    ) {
                        Icon(Icons.Filled.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(adminStrings.publishBulletin, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        items(announcements, key = { "bul_${it.id}" }) { ann ->
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (ann.pinned) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(16.dp)
                    )
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(color = StadiumGold.copy(alpha = 0.2f), shape = RoundedCornerShape(999.dp)) {
                            Text(
                                adminStrings.officialBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = StadiumGold,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        if (ann.pinned) {
                            Icon(Icons.Filled.PushPin, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            adminStrings.readersCount(ann.readCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = LaneTeal,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(ann.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(ann.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun EmptyAdminState(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(40.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}
