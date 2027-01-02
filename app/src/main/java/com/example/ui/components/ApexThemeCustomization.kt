package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.example.data.RemainingCountdown
import com.example.localization.UpdatePackageStrings
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import com.example.ui.theme.StadiumGoldBright

enum class ApexBubbleStyle(val key: String) {
    CLASSIC("CLASSIC"),
    TRACK_GOLD("TRACK_GOLD"),
    EMBER_OUTLINE("EMBER_OUTLINE"),
    TEAL_APEX("TEAL_APEX");

    companion object {
        fun fromKey(key: String?): ApexBubbleStyle =
            entries.firstOrNull { it.key == key } ?: TRACK_GOLD
    }
}

val ApexAccentPalette = listOf(
    "FFB300" to StadiumGoldBright,
    "FF6A1A" to Color(0xFFFF6A1A),
    "19B59E" to LaneTeal,
    "E0A82E" to StadiumGold
)

fun parseApexColor(hex: String): Color =
    ApexAccentPalette.firstOrNull { it.first.equals(hex, ignoreCase = true) }?.second ?: StadiumGoldBright

/**
 * Runtime state for the temporary "تغيير ألوان التطبيق وخلفية الدردشة — 10 توكن نادر" pack.
 *
 * SECURITY NOTE:
 *  - Duration is strictly temporary and set by verified jlns-admin (7/15/30/90/120/365 days).
 *  - Extra visual accents auto-pause in system Battery Saver mode or when frozen by admin.
 */
data class ApexCustomizationState(
    val expiresAtMs: Long = 0L,
    val frozen: Boolean = false,
    val activeSlot: String = "A",
    val presetABubbleStyle: String = "TRACK_GOLD",
    val presetBBubbleStyle: String = "EMBER_OUTLINE",
    val presetAAccentHex: String = "FFB300",
    val presetBAccentHex: String = "FF6A1A",
    val displayModePaused: Boolean = false,
    val powerSaveActive: Boolean = false,
    val nowMs: Long = System.currentTimeMillis()
) {
    val activeBubbleStyle: ApexBubbleStyle
        get() = ApexBubbleStyle.fromKey(if (activeSlot == "B") presetBBubbleStyle else presetABubbleStyle)

    val activeAccentHex: String
        get() = if (activeSlot == "B") presetBAccentHex else presetAAccentHex

    val activeAccentColor: Color
        get() = parseApexColor(activeAccentHex)

    val isExpired: Boolean
        get() = expiresAtMs <= 0L || expiresAtMs <= nowMs

    val isEffectivelyActive: Boolean
        get() = !frozen && !isExpired && !displayModePaused && !powerSaveActive

    fun countdown(): RemainingCountdown? =
        if (expiresAtMs > 0L) RemainingCountdown.fromExpiryMs(expiresAtMs, nowMs) else null
}

/**
 * Coordinated 1dp hairline chat top bar for switching between Preset A and Preset B during validity.
 */
@Composable
fun ApexChatHeaderBar(
    state: ApexCustomizationState,
    strings: UpdatePackageStrings,
    onSwitchSlot: (String) -> Unit
) {
    val accent = if (state.isEffectivelyActive) state.activeAccentColor else MaterialTheme.colorScheme.outlineVariant
    val countdown = state.countdown()

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (state.isEffectivelyActive) {
                    Modifier.background(
                        Brush.horizontalGradient(
                            listOf(accent.copy(alpha = 0.14f), Color.Transparent)
                        )
                    )
                } else Modifier
            )
            .border(1.dp, accent.copy(alpha = if (state.isEffectivelyActive) 0.55f else 0.25f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = when {
                        state.frozen -> Icons.Filled.Lock
                        state.powerSaveActive || state.displayModePaused -> Icons.Filled.BatterySaver
                        else -> Icons.Filled.Timer
                    },
                    contentDescription = null,
                    tint = when {
                        state.frozen || state.isExpired -> HeartRed
                        state.powerSaveActive || state.displayModePaused -> StadiumGold
                        else -> accent
                    },
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = when {
                        state.frozen -> strings.apexFrozenBadge
                        state.powerSaveActive || state.displayModePaused -> strings.apexBatteryPausedBadge
                        countdown == null || countdown.expired -> strings.apexExpiredBadge
                        else -> "${strings.apexExpiresLabel}: ${countdown.days}d ${countdown.hours}h"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.isEffectivelyActive) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("A" to strings.apexPresetA, "B" to strings.apexPresetB).forEach { (slot, label) ->
                    val selected = state.activeSlot == slot
                    Surface(
                        onClick = { onSwitchSlot(slot) },
                        enabled = !state.frozen && !state.isExpired,
                        color = if (selected) accent.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .height(34.dp)
                            .border(
                                1.dp,
                                if (selected) accent else MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(8.dp)
                            )
                            .testTag("apex_chat_slot_$slot")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Interactive card embedded in Rare Shop tab for editing Preset A / Preset B bubble styles and colors.
 * Crisp 1dp hairline border only (ZERO blur).
 */
@Composable
fun ApexPresetCustomizationCard(
    state: ApexCustomizationState,
    strings: UpdatePackageStrings,
    hasActiveOwnership: Boolean = false,
    onSwitchSlot: (String) -> Unit,
    onSavePreset: (slot: String, bubbleStyle: String, accentHex: String) -> Unit
) {
    var editingSlot by remember(state.activeSlot) { mutableStateOf(state.activeSlot) }
    var selectedStyle by remember(editingSlot, state.presetABubbleStyle, state.presetBBubbleStyle) {
        mutableStateOf(
            ApexBubbleStyle.fromKey(
                if (editingSlot == "B") state.presetBBubbleStyle else state.presetABubbleStyle
            )
        )
    }
    var selectedHex by remember(editingSlot, state.presetAAccentHex, state.presetBAccentHex) {
        mutableStateOf(if (editingSlot == "B") state.presetBAccentHex else state.presetAAccentHex)
    }

    val accent = parseApexColor(selectedHex)
    val countdown = state.countdown()

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
            .testTag("apex_customization_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Palette, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                    Text(strings.apexPackTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                ApexTknBadge(amount = 10L, label = "Apex TKN", compact = true, accentColor = accent)
            }

            // Real ownership/subscription status (Sticky State: never wipes saved choices)
            val isUnlocked = !state.frozen && (!state.isExpired || hasActiveOwnership)
            val hasRealPastExpiry = state.expiresAtMs > 0L && state.expiresAtMs <= state.nowMs && !hasActiveOwnership
            Text(
                text = when {
                    state.frozen -> strings.apexFrozenBadge
                    state.powerSaveActive || state.displayModePaused -> strings.apexBatteryPausedBadge
                    countdown != null && !countdown.expired -> "${strings.apexExpiresLabel}: ${countdown.days}d ${countdown.hours}h ${countdown.minutes}m"
                    hasActiveOwnership -> "✓ ${strings.apexSavePreset}"
                    hasRealPastExpiry -> "${strings.apexExpiredBadge} • Sticky"
                    else -> strings.apexPackCostBadge
                },
                style = MaterialTheme.typography.labelSmall,
                color = when {
                    state.frozen -> HeartRed
                    state.powerSaveActive || state.displayModePaused -> StadiumGold
                    isUnlocked -> LaneTeal
                    hasRealPastExpiry -> StadiumGold
                    else -> StadiumGoldBright
                },
                fontWeight = FontWeight.SemiBold
            )

            // Preset A / B selector
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("A" to strings.apexPresetA, "B" to strings.apexPresetB).forEach { (slot, label) ->
                    FilterChip(
                        selected = editingSlot == slot,
                        onClick = {
                            editingSlot = slot
                            onSwitchSlot(slot)
                        },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.22f),
                            selectedLabelColor = accent
                        ),
                        modifier = Modifier.testTag("apex_preset_chip_$slot")
                    )
                }
            }

            // Bubble Style picker
            Text(strings.apexBubbleStyleLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ApexBubbleStyle.entries, key = { it.key }) { style ->
                    val label = when (style) {
                        ApexBubbleStyle.CLASSIC -> strings.apexStyleClassic
                        ApexBubbleStyle.TRACK_GOLD -> strings.apexStyleGold
                        ApexBubbleStyle.EMBER_OUTLINE -> strings.apexStyleEmber
                        ApexBubbleStyle.TEAL_APEX -> strings.apexStyleTeal
                    }
                    FilterChip(
                        selected = selectedStyle == style,
                        onClick = { selectedStyle = style },
                        label = { Text(label, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.22f),
                            selectedLabelColor = accent
                        ),
                        modifier = Modifier.testTag("apex_style_chip_${style.key.lowercase()}")
                    )
                }
            }

            // Accent color picker dots
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                ApexAccentPalette.forEach { (hex, color) ->
                    val chosen = selectedHex.equals(hex, ignoreCase = true)
                    Surface(
                        onClick = { selectedHex = hex },
                        color = color,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(48.dp)
                            .padding(6.dp)
                            .then(
                                if (chosen) Modifier.border(2.dp, Color.White, CircleShape)
                                else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                            )
                            .testTag("apex_color_$hex")
                    ) {
                        if (chosen) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = Color(0xFF141821), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // Live 1dp hairline preview bubble
            Surface(
                color = when (selectedStyle) {
                    ApexBubbleStyle.CLASSIC -> MaterialTheme.colorScheme.primary
                    ApexBubbleStyle.TRACK_GOLD -> Color(0xFF1C1709)
                    ApexBubbleStyle.EMBER_OUTLINE -> Color(0xFF1F120A)
                    ApexBubbleStyle.TEAL_APEX -> Color(0xFF0A1D1A)
                },
                shape = RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        when (selectedStyle) {
                            ApexBubbleStyle.CLASSIC -> accent.copy(alpha = 0.3f)
                            ApexBubbleStyle.TRACK_GOLD -> StadiumGoldBright
                            ApexBubbleStyle.EMBER_OUTLINE -> Color(0xFFFF6A1A)
                            ApexBubbleStyle.TEAL_APEX -> LaneTeal
                        },
                        RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp)
                    )
            ) {
                Text(
                    text = "JLSN Track • ${strings.apexPackTitle}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            if (state.frozen) {
                Text(
                    text = strings.apexFrozenBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = HeartRed,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("apex_lock_reason_hint")
                )
            }

            Button(
                onClick = { onSavePreset(editingSlot, selectedStyle.key, selectedHex) },
                enabled = !state.frozen && (!state.isExpired || hasActiveOwnership),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("apex_save_preset_btn")
            ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("${strings.apexSavePreset} ($editingSlot)", fontWeight = FontWeight.Bold)
            }
        }
    }
}
