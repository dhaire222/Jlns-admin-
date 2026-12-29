package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AthleteProfile
import com.example.data.CosmeticTitle
import com.example.data.FollowRequestEntry
import com.example.data.FollowerEntry
import com.example.data.JlTransaction
import com.example.data.ProfileVisitorEntry
import com.example.data.ReferralEntry
import com.example.data.referralCodeForUid
import com.example.localization.SocialVaultStrings
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import com.example.ui.theme.StadiumGoldBright
import java.text.SimpleDateFormat
import java.util.Locale

private val HairlineGold = StadiumGoldBright.copy(alpha = 0.55f)
private val LuxurySurfaceDark = Color(0xFF13151B)

/**
 * Subtle touch-driven tilt with ZERO blur and ZERO continuous background animation.
 * Automatically disabled in Power Save mode or when user disables luxury motion.
 */
fun Modifier.luxuryTiltCard(enabled: Boolean): Modifier = composed {
    if (!enabled) return@composed this
    var targetRx by remember { mutableFloatStateOf(0f) }
    var targetRy by remember { mutableFloatStateOf(0f) }
    val rx by animateFloatAsState(targetValue = targetRx, animationSpec = tween(160), label = "tiltRx")
    val ry by animateFloatAsState(targetValue = targetRy, animationSpec = tween(160), label = "tiltRy")

    this
        .graphicsLayer {
            rotationX = rx
            rotationY = ry
            cameraDistance = 12f * density
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val cx = size.width / 2f
                val cy = size.height / 2f
                fun updateTilt(x: Float, y: Float) {
                    if (cx > 0f && cy > 0f) {
                        targetRy = (((x - cx) / cx) * 4.5f).coerceIn(-5f, 5f)
                        targetRx = (-((y - cy) / cy) * 3.5f).coerceIn(-4f, 4f)
                    }
                }
                updateTilt(down.position.x, down.position.y)
                do {
                    val event = awaitPointerEvent()
                    val active = event.changes.firstOrNull { it.id == down.id }
                    if (active != null && active.pressed) {
                        updateTilt(active.position.x, active.position.y)
                    }
                } while (event.changes.any { it.pressed })
                targetRx = 0f
                targetRy = 0f
            }
        }
}

/**
 * Personal Referral Card inside Profile / Rewards.
 * Shows personal invite code, Copy + Share buttons, and live KPI counters.
 */
@Composable
fun ReferralInviteCard(
    s: SocialVaultStrings,
    currentUserId: String,
    referrals: List<ReferralEntry>,
    tiltEnabled: Boolean,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val myCode = remember(currentUserId) { referralCodeForUid(currentUserId) }
    val pendingCount = remember(referrals) { referrals.count { it.status == "PENDING" } }
    val qualifiedCount = remember(referrals) { referrals.count { it.status == "QUALIFIED" } }
    val earnedApex = remember(referrals) {
        referrals.filter { it.status == "QUALIFIED" }.sumOf { it.rewardApexTkn }
    }

    Surface(
        color = LuxurySurfaceDark,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.8.dp, HairlineGold),
        modifier = modifier
            .fillMaxWidth()
            .luxuryTiltCard(tiltEnabled)
            .testTag("referral_invite_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(20.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = s.referralCardTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = StadiumGoldBright
                    )
                    Text(
                        text = s.referralCardSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(0.75.dp, StadiumGold.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(s.referralCodeLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = myCode,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = StadiumGoldBright
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("JLSN Referral", myCode))
                                onMessage(s.referralCopiedMsg)
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp).testTag("referral_copy_btn")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = s.referralCopyBtn, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.referralCopyBtn, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                        Button(
                            onClick = {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "JLNS TRACK — ${s.referralCodeLabel}: $myCode")
                                }
                                context.startActivity(Intent.createChooser(shareIntent, s.referralShareBtn))
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = StadiumGold, contentColor = Color(0xFF1A1405)),
                            modifier = Modifier.height(48.dp).testTag("referral_share_btn")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = s.referralShareBtn, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReferralStatPill(label = s.referralPendingStat, value = pendingCount.toString(), accent = StadiumGold, modifier = Modifier.weight(1f))
                ReferralStatPill(label = s.referralQualifiedStat, value = qualifiedCount.toString(), accent = LaneTeal, modifier = Modifier.weight(1f))
                ReferralStatPill(label = s.referralEarnedStat, value = earnedApex.toString(), accent = StadiumGoldBright, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ReferralStatPill(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        color = accent.copy(alpha = 0.11f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = accent)
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * Luxury «الخزنة» (Vault) tab content inside ProfileScreen:
 * - Read-only JL receipts
 * - JLNS ++ status & active period
 * - Apex TKN referral reward log
 * - Switchable Cosmetic Titles (ZERO admin/mod/balance privileges)
 */
@Composable
fun VaultSectionContent(
    s: SocialVaultStrings,
    transactions: List<JlTransaction>,
    referrals: List<ReferralEntry>,
    jlnsPlusActive: Boolean,
    jlnsPlusRemainingDays: Long,
    selectedCosmeticTitle: CosmeticTitle,
    tiltEnabled: Boolean,
    onSelectCosmeticTitle: (CosmeticTitle) -> Unit
) {
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Cosmetic Titles Selector (Zero privileges)
        Surface(
            color = LuxurySurfaceDark,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.8.dp, HairlineGold),
            modifier = Modifier.fillMaxWidth().luxuryTiltCard(tiltEnabled).testTag("vault_cosmetic_titles_card")
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(18.dp))
                    Text(s.cosmeticTitlesTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = StadiumGoldBright)
                }
                Text(s.cosmeticTitlesNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CosmeticTitle.entries, key = { it.key }) { title ->
                        FilterChip(
                            selected = selectedCosmeticTitle == title,
                            onClick = { onSelectCosmeticTitle(title) },
                            label = { Text(s.cosmeticTitleLabel(title), maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("cosmetic_title_${title.key.lowercase()}")
                        )
                    }
                }
            }
        }

        // JLNS ++ Periods Card
        Surface(
            color = LuxurySurfaceDark,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.8.dp, if (jlnsPlusActive) StadiumGoldBright.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().luxuryTiltCard(tiltEnabled)
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(s.vaultJlnsPlusTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (jlnsPlusActive) "ACTIVE • ${jlnsPlusRemainingDays}d" else "—",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (jlnsPlusActive) StadiumGoldBright else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                }
                Icon(Icons.Filled.Diamond, contentDescription = null, tint = if (jlnsPlusActive) StadiumGoldBright else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Read-only Apex TKN Referral Log
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(s.vaultApexRewardsTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = StadiumGold)
                if (referrals.isEmpty()) {
                    Text(s.vaultEmpty, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    referrals.take(15).forEach { entry ->
                        val statusColor = when (entry.status) {
                            "QUALIFIED" -> LaneTeal
                            "FROZEN", "REVOKED" -> HeartRed
                            else -> StadiumGold
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.invitedName.ifBlank { entry.invitedUid.take(8) }, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text(entry.status, style = MaterialTheme.typography.labelSmall, color = statusColor)
                            }
                            Text(
                                text = "+${entry.rewardApexTkn} TKN",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = statusColor
                            )
                        }
                    }
                }
            }
        }

        // Read-only JL Receipts
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = LaneTeal, modifier = Modifier.size(18.dp))
                    Text(s.vaultReceiptsTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Text(s.vaultReadOnlyNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (transactions.isEmpty()) {
                    Text(s.vaultEmpty, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    transactions.take(20).forEach { tx ->
                        val dateText = tx.createdAt?.toDate()?.let { dateFmt.format(it) }.orEmpty()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tx.reason.ifBlank { tx.type }, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (dateText.isNotBlank()) {
                                    Text(dateText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text(
                                text = (if (tx.delta >= 0) "+" else "") + tx.delta.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (tx.delta >= 0) LaneTeal else HeartRed
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    }
                }
            }
        }
    }
}

/**
 * Searchable Followers / Following modal dialog + Private Account Follow Requests inbox.
 */
@Composable
fun FollowersAndRequestsDialog(
    s: SocialVaultStrings,
    title: String,
    followers: List<FollowerEntry>?,
    followingProfiles: List<AthleteProfile>?,
    pendingRequests: List<FollowRequestEntry>,
    onRespondRequest: (FollowRequestEntry, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    val q = search.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text(s.searchMembersHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (pendingRequests.isNotEmpty()) {
                    Text(s.followRequestsTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = StadiumGold)
                    pendingRequests.forEach { req ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(req.requesterName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                Text("@${req.requesterHandle}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(onClick = { onRespondRequest(req, true) }) {
                                    Icon(Icons.Filled.Check, contentDescription = s.acceptBtn, tint = LaneTeal)
                                }
                                IconButton(onClick = { onRespondRequest(req, false) }) {
                                    Icon(Icons.Filled.Close, contentDescription = s.rejectBtn, tint = HeartRed)
                                }
                            }
                        }
                    }
                    HorizontalDivider()
                }
                LazyColumn(modifier = Modifier.heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (followers != null) {
                        val filtered = followers.filter {
                            q.isBlank() || it.followerName.contains(q, true) || it.followerHandle.contains(q, true)
                        }
                        if (filtered.isEmpty()) {
                            item { Text(s.noFollowersYet, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        } else {
                            items(filtered, key = { it.followerUid }) { f ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AthleteAvatar(name = f.followerName.ifBlank { "J" }, avatarPreset = "flame", size = 34.dp, hasStoryRing = false)
                                    Column {
                                        Text(f.followerName.ifBlank { f.followerUid.take(6) }, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                        Text("@${f.followerHandle}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    } else if (followingProfiles != null) {
                        val filtered = followingProfiles.filter {
                            q.isBlank() || it.displayName.contains(q, true) || it.handle.contains(q, true)
                        }
                        if (filtered.isEmpty()) {
                            item { Text(s.noFollowingYet, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        } else {
                            items(filtered, key = { it.userId.ifBlank { it.id } }) { p ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AthleteAvatar(name = p.displayName.ifBlank { "J" }, avatarPreset = p.avatarPreset, avatarBase64 = p.avatarBase64, size = 34.dp, hasStoryRing = false)
                                    Column {
                                        Text(p.displayName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                        Text("@${p.handle}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("OK") }
        }
    )
}

/**
 * «من زار ملفي» Profile Visitors Dialog.
 * Owner-only, respects JLNS ++ Ghost Mode & privacy disable toggle.
 */
@Composable
fun ProfileVisitorsDialog(
    s: SocialVaultStrings,
    visitors: List<ProfileVisitorEntry>,
    visitorLogEnabled: Boolean,
    onClearLog: () -> Unit,
    onDismiss: () -> Unit
) {
    val fmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Visibility, contentDescription = null, tint = StadiumGoldBright)
                Text(s.visitorsTitle, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(s.visitorsGhostNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!visitorLogEnabled) {
                    Text(s.visitorsHiddenMsg, style = MaterialTheme.typography.bodySmall, color = StadiumGold)
                } else if (visitors.isEmpty()) {
                    Text(s.visitorsEmpty, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(visitors, key = { it.visitorUid }) { v ->
                            val timeStr = v.visitedAt?.toDate()?.let { fmt.format(it) }.orEmpty()
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                    AthleteAvatar(name = v.visitorName.ifBlank { "J" }, avatarPreset = "flame", size = 34.dp, hasStoryRing = false)
                                    Column {
                                        Text(v.visitorName.ifBlank { v.visitorUid.take(6) }, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                        Text("@${v.visitorHandle}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                if (timeStr.isNotBlank()) {
                                    Text(timeStr, style = MaterialTheme.typography.labelSmall, color = StadiumGold)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (visitors.isNotEmpty()) {
                    TextButton(onClick = onClearLog) {
                        Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = HeartRed)
                        Spacer(Modifier.width(4.dp))
                        Text("Clear", color = HeartRed)
                    }
                }
                TextButton(onClick = onDismiss) { Text("OK") }
            }
        }
    )
}
