package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.JlnsPlusAppIcon
import com.example.data.JlnsPlusFontStyle
import com.example.data.JlnsPlusPlan
import com.example.data.KairoIconPreset
import com.example.data.KairoTextColorPreset
import com.example.data.PlanLockReason
import com.example.data.StoryViewerEntry
import com.example.data.isJlnsPlusActive
import com.example.data.remainingJlnsPlusDays
import com.example.localization.AppLanguage
import com.example.localization.JlnsPlusStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val GoldAccent = Color(0xFFF5B841)
private val EmberAccent = Color(0xFFFF6A1A)
private val DeepCardBg = Color(0xFF12151C)

@Composable
fun fontStyleLabel(style: JlnsPlusFontStyle, s: JlnsPlusStrings): String = when (style) {
    JlnsPlusFontStyle.DEFAULT -> s.fontDefault
    JlnsPlusFontStyle.SERIF -> s.fontSerif
    JlnsPlusFontStyle.MONO -> s.fontMono
    JlnsPlusFontStyle.CURSIVE -> s.fontCursive
    JlnsPlusFontStyle.ITALIC -> s.fontItalic
    JlnsPlusFontStyle.BOLD -> s.fontBold
}

@Composable
fun JlnsPlusPlansCard(
    s: JlnsPlusStrings,
    balanceJl: Long,
    expiresAtMs: Long,
    frozen: Boolean,
    priceForPlan: (JlnsPlusPlan) -> Long,
    onPurchaseConfirmed: (JlnsPlusPlan) -> Unit,
    nowMs: Long = System.currentTimeMillis(),
    isPurchasing: Boolean = false,
    modifier: Modifier = Modifier
) {
    val active = isJlnsPlusActive(expiresAtMs, frozen, nowMs)
    val isExpired = !frozen && expiresAtMs > 0L && expiresAtMs <= nowMs
    val daysLeft = remainingJlnsPlusDays(expiresAtMs, nowMs)
    var pendingPlan by remember { mutableStateOf<JlnsPlusPlan?>(null) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = DeepCardBg,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(listOf(GoldAccent.copy(alpha = 0.7f), EmberAccent.copy(alpha = 0.45f)))
        )
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(GoldAccent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = GoldAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = s.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = GoldAccent
                        )
                        Text(
                            text = s.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                val (statusText, statusColor) = when {
                    frozen -> s.statusFrozen to MaterialTheme.colorScheme.error
                    active -> s.statusActive to Color(0xFF34D399)
                    isExpired -> s.statusExpired to MaterialTheme.colorScheme.error
                    else -> s.statusInactive to MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusColor.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = if (active && !frozen) "$statusText · ${String.format(s.daysLeftFormat, daysLeft)}" else statusText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            JlnsPlusPlan.entries.forEach { plan ->
                val price = priceForPlan(plan)
                val planTitle = when (plan) {
                    JlnsPlusPlan.DAYS_7 -> s.plan7dTitle
                    JlnsPlusPlan.DAYS_30 -> s.plan30dTitle
                    JlnsPlusPlan.DAYS_90 -> s.plan90dTitle
                }
                val affordable = balanceJl >= price && !frozen
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, if (plan == JlnsPlusPlan.DAYS_30) GoldAccent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = planTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "\u200E$price JL\u200E",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = EmberAccent
                            )
                        }
                        Button(
                            onClick = { pendingPlan = plan },
                            enabled = !frozen && !isPurchasing,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("jlns_plus_plan_${plan.id}"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (affordable) EmberAccent else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (affordable) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = when {
                                    active -> s.extendBtn
                                    isExpired -> s.renewBtn
                                    else -> s.activateBtn
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = s.manualJlOnlyNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = s.noAdminPrivilegesNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                )
            }
        }
    }

    pendingPlan?.let { plan ->
        val price = priceForPlan(plan)
        AlertDialog(
            onDismissRequest = { pendingPlan = null },
            title = { Text(s.confirmPurchaseTitle, fontWeight = FontWeight.Bold) },
            text = { Text(String.format(s.confirmPurchaseBodyFormat, price, plan.days)) },
            confirmButton = {
                Button(
                    onClick = {
                        pendingPlan = null
                        onPurchaseConfirmed(plan)
                    },
                    enabled = !isPurchasing,
                    modifier = Modifier.testTag("jlns_plus_confirm_purchase_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = EmberAccent)
                ) {
                    Text(s.confirmBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingPlan = null }) {
                    Text(s.cancelBtn)
                }
            }
        )
    }
}

@Composable
fun JlnsPlusCustomizationCard(
    s: JlnsPlusStrings,
    active: Boolean,
    ghostStory: Boolean,
    ghostChat: Boolean,
    storyFont: String,
    bioFont: String,
    chatFont: String,
    appIconKey: String,
    onGhostStoryChange: (Boolean) -> Unit,
    onGhostChatChange: (Boolean) -> Unit,
    onStoryFontChange: (String) -> Unit,
    onBioFontChange: (String) -> Unit,
    onChatFontChange: (String) -> Unit,
    onAppIconChange: (JlnsPlusAppIcon) -> Unit,
    onOpenPlans: () -> Unit,
    lockReason: PlanLockReason = if (active) PlanLockReason.NONE else PlanLockReason.NOT_ACTIVATED,
    language: AppLanguage = AppLanguage.AR,
    kairoBadgeIconKey: String = "NONE",
    kairoTextColorKey: String = "DEFAULT",
    onKairoBadgeIconChange: (KairoIconPreset) -> Unit = {},
    onKairoTextColorChange: (KairoTextColorPreset) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = DeepCardBg,
        border = BorderStroke(1.dp, if (active) GoldAccent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (active) Icons.Filled.AutoAwesome else Icons.Filled.Lock,
                        contentDescription = null,
                        tint = if (active) GoldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = s.settingsTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (active) GoldAccent else MaterialTheme.colorScheme.onSurface
                    )
                }
                if (!active) {
                    OutlinedButton(
                        onClick = onOpenPlans,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("jlns_plus_unlock_btn")
                    ) {
                        Text(
                            text = if (lockReason == PlanLockReason.EXPIRED) s.renewBtn else s.openPlansBtn,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            if (!active) {
                val (reasonHint, reasonColor) = when (lockReason) {
                    PlanLockReason.FROZEN -> s.lockFrozenHint to MaterialTheme.colorScheme.error
                    PlanLockReason.EXPIRED -> s.lockExpiredHint to MaterialTheme.colorScheme.error
                    PlanLockReason.NOT_ACTIVATED,
                    PlanLockReason.NONE -> s.lockNotActivatedHint to GoldAccent
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("jlns_plus_lock_reason_banner"),
                    shape = RoundedCornerShape(12.dp),
                    color = reasonColor.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, reasonColor.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = reasonColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = reasonHint,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = reasonColor
                        )
                    }
                }
            }

            // Ghost Story View Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(s.ghostStoryTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(s.ghostStoryDesc, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = active && ghostStory,
                    onCheckedChange = { if (active) onGhostStoryChange(it) },
                    enabled = active,
                    modifier = Modifier.testTag("jlns_plus_ghost_story_switch"),
                    colors = SwitchDefaults.colors(checkedTrackColor = EmberAccent)
                )
            }

            // Ghost Chat Preview Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(s.ghostChatTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(s.ghostChatDesc, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = active && ghostChat,
                    onCheckedChange = { if (active) onGhostChatChange(it) },
                    enabled = active,
                    modifier = Modifier.testTag("jlns_plus_ghost_chat_switch"),
                    colors = SwitchDefaults.colors(checkedTrackColor = EmberAccent)
                )
            }

            // Story, Bio, and Chat Fonts
            FontSelectorRow(s.storyFontLabel, storyFont, active, s) { key ->
                if (active) onStoryFontChange(key) else onOpenPlans()
            }
            FontSelectorRow(s.bioFontLabel, bioFont, active, s) { key ->
                if (active) onBioFontChange(key) else onOpenPlans()
            }
            FontSelectorRow(s.chatFontLabel, chatFont, active, s) { key ->
                if (active) onChatFontChange(key) else onOpenPlans()
            }

            // Alternate App Icon Picker
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(s.appIconLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val icons = listOf(
                        Triple(JlnsPlusAppIcon.DEFAULT, s.iconDefaultLabel, Color(0xFF171F2A)),
                        Triple(JlnsPlusAppIcon.GOLD, s.iconGoldLabel, GoldAccent),
                        Triple(JlnsPlusAppIcon.EMBER, s.iconEmberLabel, EmberAccent)
                    )
                    icons.forEach { (entry, label, swatch) ->
                        val selected = appIconKey.equals(entry.key, ignoreCase = true)
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) GoldAccent else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    if (active || entry == JlnsPlusAppIcon.DEFAULT) {
                                        onAppIconChange(entry)
                                    } else {
                                        onOpenPlans()
                                    }
                                }
                                .testTag("jlns_plus_icon_${entry.key.lowercase()}"),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (selected) 0.55f else 0.25f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (selected) {
                                    Spacer(Modifier.width(2.dp))
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Kairo++ 12-Icon Badge Library (Profile & Header badge switcher)
            // Server/DB note: persist users/{uid}.kairoBadgeIcon and validate active Kairo++ entitlement server-side.
            KairoIconPackSelectorSection(
                language = language,
                isKairoPlusPlus = active,
                selectedKey = kairoBadgeIconKey,
                onSelect = onKairoBadgeIconChange,
                onUpgradeClick = onOpenPlans
            )

            // Kairo++ 5 Writing Text Color Presets (all scripts: Arabic, Latin, Hangul)
            // Server/DB note: persist users/{uid}.textColorPreset and validate active Kairo++ entitlement server-side.
            KairoTextColorPresetSelectorRow(
                language = language,
                isKairoPlusPlus = active,
                selectedKey = kairoTextColorKey,
                onSelect = onKairoTextColorChange,
                onUpgradeClick = onOpenPlans
            )
        }
    }
}

@Composable
private fun FontSelectorRow(
    label: String,
    selectedKey: String,
    active: Boolean,
    s: JlnsPlusStrings,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            JlnsPlusFontStyle.entries.forEach { style ->
                val isSelected = selectedKey.equals(style.key, ignoreCase = true)
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelect(style.key) },
                    enabled = active || style == JlnsPlusFontStyle.DEFAULT,
                    label = {
                        Text(
                            text = fontStyleLabel(style, s),
                            fontFamily = style.fontFamily,
                            fontWeight = style.fontWeight,
                            fontStyle = style.fontStyle,
                            maxLines = 1
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmberAccent.copy(alpha = 0.22f),
                        selectedLabelColor = GoldAccent
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
    }
}

@Composable
fun JlnsPlusStoryViewersDialog(
    s: JlnsPlusStrings,
    viewers: List<StoryViewerEntry>,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val dateFmt = remember { SimpleDateFormat("dd/MM HH:mm:ss", Locale.US) }
    val filtered = remember(viewers, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) viewers
        else viewers.filter {
            it.fullName.lowercase().contains(q) || it.username.lowercase().contains(q)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = DeepCardBg,
            border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${s.viewersTitle} (${viewers.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = GoldAccent
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("story_viewers_close_btn")) {
                        Icon(Icons.Filled.Close, contentDescription = s.cancelBtn)
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(s.viewersSearchHint) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("story_viewers_search_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                if (filtered.isEmpty()) {
                    Text(
                        text = s.viewersEmpty,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 18.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filtered, key = { it.viewerUid }) { entry ->
                            val tsText = entry.watchedAt?.toDate()?.let { "\u200E${dateFmt.format(it)}\u200E" } ?: "—"
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = entry.fullName.ifBlank { entry.username },
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (entry.superLiked) {
                                                Icon(
                                                    Icons.Filled.Star,
                                                    contentDescription = s.superLikedLabel,
                                                    tint = GoldAccent,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "@${entry.username} · $tsText",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = EmberAccent.copy(alpha = 0.16f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Filled.Repeat, contentDescription = null, tint = EmberAccent, modifier = Modifier.size(12.dp))
                                            Text(
                                                text = String.format(s.rewatchFormat, entry.rewatchCount),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = EmberAccent
                                            )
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

@Composable
fun JlnsPlusGhostPreviewDialog(
    s: JlnsPlusStrings,
    peerName: String,
    previewText: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.VisibilityOff, contentDescription = null, tint = GoldAccent) },
        title = { Text("${s.ghostPreviewTitle} · $peerName", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = previewText.ifBlank { s.ghostPreviewEmpty },
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Text(
                    text = s.ghostPreviewNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = GoldAccent
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(s.cancelBtn)
            }
        }
    )
}
