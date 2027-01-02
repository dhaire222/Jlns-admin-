package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sports
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BadgeGlobalConfig
import com.example.data.JlsnRole
import com.example.data.RoleBadgeKey
import com.example.data.TeamVerifiedBadgeStyle
import com.example.localization.AppLanguage
import com.example.localization.teamBadgeStringsFor

/**
 * Lightweight CompositionLocal carrying the live `badge_config/global` snapshot so
 * granting a new global `defaultBadge` propagates immediately across every screen
 * without threading extra parameters through `JlsnAuthenticatedShell`.
 */
val LocalBadgeGlobalConfig = compositionLocalOf { BadgeGlobalConfig() }

private val TeamBgDark = Color(0xFF0F1115)
private val TeamCardDark = Color(0xFF181B22)
private val TeamBorderDark = Color(0xFF262A34)
private val TeamOrange = Color(0xFFFF6B2C)
private val TeamGold = Color(0xFFFFB74D)
private val PlatinumTint = Color(0xFFE2E8F0)
private val CobaltBlue = Color(0xFF3B82F6)
private val VerifiedBlueStd = Color(0xFF1D9BF0)
private val EmeraldTint = Color(0xFF10B981)
private val SlateTint = Color(0xFF94A3B8)

/**
 * Dynamic Team Verification Badge (5 distinct styles, zero heavy blur, 60fps).
 * Completely separate from personal account `isVerified`.
 */
@Composable
fun TeamVerifiedBadge(
    teamName: String,
    teamGuid: String,
    style: TeamVerifiedBadgeStyle,
    reason: String = "",
    language: AppLanguage = AppLanguage.AR,
    interactive: Boolean = true,
    modifier: Modifier = Modifier
) {
    var showInfoDialog by remember { mutableStateOf(false) }
    val tbs = remember(language) { teamBadgeStringsFor(language) }

    val clickMod = if (interactive) {
        modifier
            .minimumInteractiveComponentSize()
            .clickable { showInfoDialog = true }
            .testTag("team_verified_badge_${style.key}")
    } else {
        modifier
    }

    Box(modifier = clickMod, contentAlignment = Alignment.Center) {
        TeamVerifiedBadgeGraphic(teamGuid = teamGuid, style = style)
    }

    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            containerColor = TeamCardDark,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TeamVerifiedBadgeGraphic(teamGuid = teamGuid, style = style)
                    Text(
                        text = tbs.verifiedDialogTitle,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(teamName, color = TeamOrange, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    Text(
                        text = "${tbs.verifiedGuidLabel}: ${teamGuid.ifBlank { "—" }}",
                        color = TeamGold,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = TeamBgDark,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, TeamBorderDark),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(tbs.verifiedReasonLabel, color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = reason.ifBlank { tbs.verifiedDefaultReason },
                                color = Color.White,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    Text(
                        text = tbs.teamBadgeStyleLabel(style),
                        color = SlateTint,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showInfoDialog = false },
                    modifier = Modifier.testTag("team_verified_dialog_close")
                ) {
                    Text(tbs.verifiedCloseBtn, color = TeamOrange, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
fun TeamVerifiedBadgeGraphic(
    teamGuid: String,
    style: TeamVerifiedBadgeStyle,
    size: Dp = 20.dp
) {
    when (style) {
        TeamVerifiedBadgeStyle.SHIELD_ORANGE_GOLD -> {
            Box(
                modifier = Modifier
                    .size(size)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Brush.linearGradient(listOf(TeamOrange, TeamGold))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Shield, contentDescription = null, tint = Color(0xFF1A1008), modifier = Modifier.size(size * 0.68f))
            }
        }
        TeamVerifiedBadgeStyle.HEXAGON_MEDAL -> {
            Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = this.size.width
                    val h = this.size.height
                    val p = Path().apply {
                        moveTo(w * 0.5f, 0f)
                        lineTo(w * 0.94f, h * 0.25f)
                        lineTo(w * 0.94f, h * 0.75f)
                        lineTo(w * 0.5f, h)
                        lineTo(w * 0.06f, h * 0.75f)
                        lineTo(w * 0.06f, h * 0.25f)
                        close()
                    }
                    drawPath(p, brush = Brush.linearGradient(listOf(TeamGold, TeamOrange)))
                }
                Icon(Icons.Filled.MilitaryTech, contentDescription = null, tint = Color(0xFF18120B), modifier = Modifier.size(size * 0.60f))
            }
        }
        TeamVerifiedBadgeStyle.GUID_CAPSULE -> {
            Surface(
                color = TeamOrange.copy(alpha = 0.22f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, TeamOrange)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(Icons.Filled.Verified, contentDescription = null, tint = TeamGold, modifier = Modifier.size(11.dp))
                    Text(
                        text = teamGuid.ifBlank { "00" }.padStart(2, '0'),
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
        TeamVerifiedBadgeStyle.DOUBLE_CHECK_PLATINUM -> {
            Box(
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(PlatinumTint, Color(0xFF94A3B8)))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.DoneAll, contentDescription = null, tint = Color(0xFF0F172A), modifier = Modifier.size(size * 0.65f))
            }
        }
        TeamVerifiedBadgeStyle.MINIMAL_WHITE_SHIELD -> {
            Box(
                modifier = Modifier
                    .size(size)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color.White.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.72f))
            }
        }
    }
}

/**
 * Renders the effective role badge resolved from [LocalBadgeGlobalConfig] (Inherit-then-Override).
 */
@Composable
fun ResolvedRoleBadge(
    role: JlsnRole,
    size: Dp = 16.dp,
    configOverride: BadgeGlobalConfig? = null,
    modifier: Modifier = Modifier
) {
    val config = configOverride ?: LocalBadgeGlobalConfig.current
    val resolvedKey = remember(role, config) { config.resolveEffectiveBadge(role) }
    RoleBadgeIcon(badgeKey = resolvedKey, size = size, modifier = modifier)
}

/**
 * Renders any of the 26 distinct role badge icons (`blue_verified_standard` + 5 per role).
 * Pure Compose Vector/Canvas — zero heavy blur, 60fps.
 */
@Composable
fun RoleBadgeIcon(
    badgeKey: RoleBadgeKey,
    size: Dp = 16.dp,
    modifier: Modifier = Modifier
) {
    val (bg, tint, icon) = roleBadgeStyle(badgeKey)
    if (badgeKey == RoleBadgeKey.BLUE_VERIFIED_STANDARD) {
        Icon(
            imageVector = Icons.Filled.Verified,
            contentDescription = badgeKey.key,
            tint = VerifiedBlueStd,
            modifier = modifier.size(size)
        )
    } else if (badgeKey == RoleBadgeKey.MEM_QUIET_PILL || badgeKey == RoleBadgeKey.MGR_GUID_TAG || badgeKey == RoleBadgeKey.MEM_FROST_TAG) {
        Surface(
            color = bg.copy(alpha = 0.24f),
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, bg),
            modifier = modifier.height(size)
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = badgeKey.key, tint = tint, modifier = Modifier.size(size * 0.72f))
            }
        }
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(bg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = badgeKey.key,
                tint = tint,
                modifier = Modifier.size(size * 0.68f)
            )
        }
    }
}

private fun roleBadgeStyle(key: RoleBadgeKey): Triple<Color, Color, ImageVector> = when (key) {
    RoleBadgeKey.BLUE_VERIFIED_STANDARD -> Triple(Color.Transparent, VerifiedBlueStd, Icons.Filled.Verified)
    // moderator
    RoleBadgeKey.MOD_SCALE_FLAME -> Triple(TeamOrange, Color.White, Icons.Filled.Scale)
    RoleBadgeKey.MOD_SHIELD_COBALT -> Triple(CobaltBlue, Color.White, Icons.Filled.Shield)
    RoleBadgeKey.MOD_WATCH_HEX -> Triple(Color(0xFF0EA5E9), Color(0xFF082F49), Icons.Filled.Visibility)
    RoleBadgeKey.MOD_SENTINEL_RING -> Triple(Color(0xFF6366F1), Color.White, Icons.Filled.Security)
    RoleBadgeKey.MOD_CREST_MONO -> Triple(Color(0xFF334155), Color.White, Icons.Filled.VerifiedUser)
    // team_manager
    RoleBadgeKey.MGR_CROWN_ORANGE -> Triple(TeamOrange, Color(0xFF1E1109), Icons.Filled.WorkspacePremium)
    RoleBadgeKey.MGR_VAULT_SHIELD -> Triple(TeamGold, Color(0xFF1E1508), Icons.Filled.Security)
    RoleBadgeKey.MGR_GUID_TAG -> Triple(TeamOrange, TeamGold, Icons.Filled.Verified)
    RoleBadgeKey.MGR_HEX_COMMAND -> Triple(Color(0xFFEA580C), Color.White, Icons.Filled.MilitaryTech)
    RoleBadgeKey.MGR_DUAL_CHECK -> Triple(PlatinumTint, Color(0xFF0F172A), Icons.Filled.DoneAll)
    // coach
    RoleBadgeKey.COACH_WHISTLE_CHECK -> Triple(EmeraldTint, Color(0xFF042F2E), Icons.Filled.Sports)
    RoleBadgeKey.COACH_TRACK_SHIELD -> Triple(Color(0xFF0D9488), Color.White, Icons.Filled.Shield)
    RoleBadgeKey.COACH_HEX_PRO -> Triple(TeamGold, Color(0xFF1A1205), Icons.Filled.MilitaryTech)
    RoleBadgeKey.COACH_BAR_STRIPE -> Triple(Color(0xFF2563EB), Color.White, Icons.Filled.VerifiedUser)
    RoleBadgeKey.COACH_SILVER_SEAL -> Triple(Color(0xFFCBD5E1), Color(0xFF0F172A), Icons.Filled.Check)
    // athlete
    RoleBadgeKey.ATH_BOLT_CHECK -> Triple(TeamOrange, Color.White, Icons.Filled.Bolt)
    RoleBadgeKey.ATH_LANE_BADGE -> Triple(Color(0xFFF59E0B), Color(0xFF1F1606), Icons.Filled.CheckCircle)
    RoleBadgeKey.ATH_CREST_GOLD -> Triple(TeamGold, Color(0xFF1A1205), Icons.Filled.WorkspacePremium)
    RoleBadgeKey.ATH_PULSE_RING -> Triple(Color(0xFFEC4899), Color.White, Icons.Filled.GraphicEq)
    RoleBadgeKey.ATH_CARBON_CHECK -> Triple(Color(0xFF27272A), TeamOrange, Icons.Filled.Check)
    // member
    RoleBadgeKey.MEM_CIRCLE_CHECK -> Triple(Color(0xFF475569), Color.White, Icons.Filled.CheckCircle)
    RoleBadgeKey.MEM_FROST_TAG -> Triple(Color(0xFF94A3B8), Color.White, Icons.Filled.Verified)
    RoleBadgeKey.MEM_OUTLINE_TICK -> Triple(Color(0xFF1E293B), PlatinumTint, Icons.Filled.Check)
    RoleBadgeKey.MEM_QUIET_PILL -> Triple(Color(0xFF334155), PlatinumTint, Icons.Filled.CheckCircle)
    RoleBadgeKey.MEM_SLATE_SEAL -> Triple(SlateTint, Color(0xFF0F172A), Icons.Filled.Shield)
}
