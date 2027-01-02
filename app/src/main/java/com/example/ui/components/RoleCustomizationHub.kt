package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CustomizationAccessPolicy
import com.example.data.CustomizationCatalog
import com.example.data.CustomizationItemType
import com.example.data.CustomizationSection
import com.example.data.CustomizationStateSnapshot
import com.example.data.ScopedCustomizationItem
import com.example.localization.AppLanguage
import com.example.localization.customizationStringsFor
import com.example.ui.theme.LaneTealBright
import com.example.ui.theme.StadiumGoldBright

private val StopwatchSplitColors = listOf(
    "sw_gold" to 0xFFF5C451L,
    "sw_orange" to 0xFFFF6B2CL,
    "sw_teal" to 0xFF34D399L,
    "sw_sky" to 0xFF38BDF8L
)

/**
 * RBAC-scoped customization hub embedded inside the JL Wallet «التخصيص» tab.
 *
 * - ZERO cross-leakage: `member` sees strictly Member items & social titles.
 * - Verified `jlns-admin` can preview & customize ALL 4 sections.
 * - Unified Apex TKN badge & numeric cost hidden automatically once owned.
 * - Instant Preview dialog with touch-only light reflection sheen (no Blur, no background jobs).
 * - Sticky State preserved locally across restarts and subscription expiry.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoleCustomizationHub(
    language: AppLanguage,
    allowedSections: List<CustomizationSection>,
    rareTokens: Long,
    ownedItemIds: Set<String>,
    snapshot: CustomizationStateSnapshot,
    teamGuid: String?,
    isOnline: Boolean,
    economyFrozen: Boolean,
    onBuyItem: (ScopedCustomizationItem) -> Unit,
    onActivateItem: (ScopedCustomizationItem) -> Unit,
    onSelectSecondaryTitle: (String) -> Unit,
    onUpdateStopwatchSettings: (splitColorId: String, highContrast: Boolean, altBeep: Boolean) -> Unit
) {
    val s = remember(language) { customizationStringsFor(language) }
    val safeSections = remember(allowedSections) {
        allowedSections.ifEmpty { listOf(CustomizationSection.MEMBER) }
    }
    var selectedSection by remember(safeSections) {
        mutableStateOf(safeSections.first())
    }
    var previewItem by remember { mutableStateOf<ScopedCustomizationItem?>(null) }
    var confirmBuyItem by remember { mutableStateOf<ScopedCustomizationItem?>(null) }

    val sectionItems = remember(selectedSection) {
        CustomizationCatalog.itemsForSection(selectedSection)
    }
    val sectionTitles = remember(selectedSection) {
        CustomizationCatalog.titlesForSection(selectedSection)
    }

    fun isItemActive(item: ScopedCustomizationItem): Boolean = when (item.type) {
        CustomizationItemType.THEME -> snapshot.activeThemeId == item.id
        CustomizationItemType.FRAME -> snapshot.activeFrameId == item.id
        CustomizationItemType.BUBBLE, CustomizationItemType.CHANNEL_STYLE -> snapshot.activeBubbleId == item.id
        CustomizationItemType.WALLPAPER -> snapshot.activeWallpaperId == item.id
        CustomizationItemType.EMOJI_PACK -> snapshot.activeEmojiPackId == item.id
        else -> snapshot.activeThemeId == item.id || snapshot.activeFrameId == item.id
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Unified Apex TKN Header & Sticky Note
        Surface(
            color = CardSurfaceDark,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, CardBorderDark)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = s.sectionLabel(selectedSection),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    ApexTknBadge(amount = rareTokens, label = s.apexTknBrand)
                }
                Text(
                    text = s.stickyNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF94A3B8)
                )
            }
        }

        // Section switcher (shown ONLY if user has access to > 1 section — e.g. jlns-admin sees all 4)
        if (safeSections.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(safeSections, key = { it.key }) { sec ->
                    val icon = when (sec) {
                        CustomizationSection.MEMBER -> Icons.Filled.Person
                        CustomizationSection.ATHLETE_COACH -> Icons.Filled.Speed
                        CustomizationSection.TEAM_MANAGER -> Icons.Filled.Groups
                        CustomizationSection.MODERATOR -> Icons.Filled.Shield
                    }
                    FilterChip(
                        selected = selectedSection == sec,
                        onClick = { selectedSection = sec },
                        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(s.sectionLabel(sec), maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CardOrange.copy(alpha = 0.24f),
                            selectedLabelColor = CardOrange,
                            selectedLeadingIconColor = CardOrange
                        ),
                        modifier = Modifier.height(48.dp).testTag("custom_section_${sec.key}")
                    )
                }
            }
        }

        // Section-specific notice badges
        if (selectedSection == CustomizationSection.TEAM_MANAGER) {
            val guidDisp = CustomizationAccessPolicy.formatTeamGuidDisplay(teamGuid) ?: "01–99"
            Surface(
                color = CardOrange.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, CardOrange.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Groups, contentDescription = null, tint = CardOrange, modifier = Modifier.size(18.dp))
                    Text(
                        text = "GUID: $guidDisp • ${s.guidDisplayOnlyNote}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = Color(0xFFE2E8F0)
                    )
                }
            }
        } else if (selectedSection == CustomizationSection.MODERATOR) {
            Surface(
                color = Color(0xFF14B8A6).copy(alpha = 0.12f),
                border = BorderStroke(1.dp, Color(0xFF14B8A6).copy(alpha = 0.45f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = Color(0xFF2DD4BF), modifier = Modifier.size(18.dp))
                    Text(
                        text = s.modCosmeticOnlyNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFCCFBF1)
                    )
                }
            }
        }

        // Scoped Customization Items List
        sectionItems.forEach { item ->
            val owned = ownedItemIds.contains(item.id)
            val active = owned && isItemActive(item)
            val accent = Color(item.accentHex)

            Surface(
                color = CardSurfaceDark,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    width = if (active) 1.5.dp else 1.dp,
                    color = if (active) accent else accent.copy(alpha = 0.42f)
                ),
                modifier = Modifier.fillMaxWidth().testTag("custom_item_${item.id}")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(item.secondaryHex), CardSurfaceDark)
                            )
                        )
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(color = accent.copy(alpha = 0.16f), shape = RoundedCornerShape(999.dp)) {
                                    Text(
                                        text = s.itemTypeLabel(item.type),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                                if (owned) {
                                    Surface(color = LaneTealBright.copy(alpha = 0.18f), shape = RoundedCornerShape(999.dp)) {
                                        Text(
                                            text = s.ownedPill,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LaneTealBright,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = item.titleFor(language),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.descFor(language),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFB3BCCB),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Hide price automatically when owned; show unified Apex TKN badge when NOT owned
                        if (!owned) {
                            Spacer(Modifier.width(8.dp))
                            ApexTknBadge(
                                amount = item.costApexTkn,
                                label = s.apexTknBrand,
                                compact = true,
                                accentColor = StadiumGoldBright
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { previewItem = item },
                            border = BorderStroke(1.dp, CardBorderDark),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("preview_item_${item.id}")
                        ) {
                            Icon(Icons.Filled.Visibility, contentDescription = null, tint = Color(0xFFCBD5E1), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(s.previewBtn, color = Color(0xFFE2E8F0), maxLines = 1)
                        }

                        Button(
                            onClick = {
                                if (owned) {
                                    onActivateItem(item)
                                } else {
                                    confirmBuyItem = item
                                }
                            },
                            enabled = owned || (isOnline && !economyFrozen),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = when {
                                    active -> CardBorderDark
                                    owned -> LaneTealBright.copy(alpha = 0.24f)
                                    else -> CardOrange
                                },
                                contentColor = if (owned && !active) LaneTealBright else Color.White
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("action_item_${item.id}")
                        ) {
                            if (active) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = LaneTealBright, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                            }
                            Text(
                                text = when {
                                    active -> s.activeBtn
                                    owned -> s.activateBtn
                                    else -> s.acquireBtn
                                },
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Stopwatch quick settings (ATHLETE_COACH section ONLY)
        if (selectedSection == CustomizationSection.ATHLETE_COACH) {
            Surface(
                color = CardSurfaceDark,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0xFF34D399).copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Timer, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(18.dp))
                        Text(s.stopwatchSettingsTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    Text(s.stopwatchSplitColorLabel, style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StopwatchSplitColors.forEach { (id, hex) ->
                            val selected = snapshot.activeStopwatchColorId == id
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) Color.White.copy(alpha = 0.22f) else Color.Transparent)
                                    .clickable {
                                        onUpdateStopwatchSettings(id, snapshot.stopwatchHighContrast, snapshot.stopwatchAltBeep)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier.size(26.dp).clip(CircleShape).background(Color(hex))
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(s.stopwatchHighContrastLabel, color = Color(0xFFE2E8F0), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Switch(
                            checked = snapshot.stopwatchHighContrast,
                            onCheckedChange = {
                                onUpdateStopwatchSettings(snapshot.activeStopwatchColorId, it, snapshot.stopwatchAltBeep)
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(s.stopwatchAltBeepLabel, color = Color(0xFFE2E8F0), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Switch(
                            checked = snapshot.stopwatchAltBeep,
                            onCheckedChange = {
                                onUpdateStopwatchSettings(snapshot.activeStopwatchColorId, snapshot.stopwatchHighContrast, it)
                            }
                        )
                    }
                }
            }
        }

        // Role-Segregated Secondary Cosmetic Titles (Zero RBAC — decoration only)
        Surface(
            color = CardSurfaceDark,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, StadiumGoldBright.copy(alpha = 0.42f))
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(18.dp))
                    Text(s.cosmeticTitlesTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = StadiumGoldBright)
                }
                Text(s.cosmeticTitlesZeroRbacNote, style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = snapshot.activeSecondaryTitleKey.isBlank(),
                        onClick = { onSelectSecondaryTitle("") },
                        label = { Text(s.clearTitleBtn, maxLines = 1) },
                        modifier = Modifier.height(48.dp)
                    )
                    sectionTitles.forEach { title ->
                        val selected = snapshot.activeSecondaryTitleKey == title.key
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectSecondaryTitle(title.key) },
                            label = { Text("✦ ${title.labelFor(language)}", maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = StadiumGoldBright.copy(alpha = 0.22f),
                                selectedLabelColor = StadiumGoldBright
                            ),
                            modifier = Modifier.height(48.dp).testTag("secondary_title_${title.key}")
                        )
                    }
                }
            }
        }
    }

    // Instant Preview Dialog
    previewItem?.let { item ->
        val owned = ownedItemIds.contains(item.id)
        val active = owned && isItemActive(item)
        CustomizationPreviewDialog(
            item = item,
            strings = s,
            owned = owned,
            active = active,
            teamGuid = teamGuid,
            onAction = {
                if (owned) onActivateItem(item) else confirmBuyItem = item
            },
            onDismiss = { previewItem = null }
        )
    }

    // Confirm Purchase Dialog
    confirmBuyItem?.let { item ->
        AlertDialog(
            onDismissRequest = { confirmBuyItem = null },
            containerColor = CardSurfaceDark,
            title = { Text(s.confirmBuyTitle, color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = s.confirmBuyBodyFormat.format(item.costApexTkn, item.titleFor(language)),
                    color = Color(0xFFCBD5E1)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onBuyItem(item)
                        confirmBuyItem = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CardOrange, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_buy_custom_item_btn")
                ) {
                    Text(s.confirmBuyBtn, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmBuyItem = null }) {
                    Text(s.cancelBtn, color = Color(0xFF94A3B8))
                }
            }
        )
    }
}
