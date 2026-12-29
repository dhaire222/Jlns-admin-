package com.example.ui.components

import android.content.Context
import android.os.PowerManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.localization.AppLanguage
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import com.example.ui.theme.StadiumGoldBright
import com.example.ui.theme.StoryGradientEnd

val OledDeepBlack = Color(0xFF050608)
val OledSlateEdge = Color(0xFF11151E)
val SovereignOrange = Color(0xFFE66A1F)

/**
 * Checks Android system Power Saver state once on composition so one-time shimmer sweeps
 * automatically stay off when the device is in low-battery / lightweight performance mode.
 */
@Composable
fun rememberIsSystemPowerSaveMode(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.isPowerSaveMode == true
    }
}

/**
 * Razor-sharp Vector crest + label badge strictly reserved for `jlns-admin`
 * (verified `daiaareziouk86@gmail.com`). Zero bitmap overhead, zero blur/shadows.
 */
@Composable
fun SuperAdminVectorBadge(
    modifier: Modifier = Modifier
) {
    Surface(
        color = OledDeepBlack,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(listOf(StadiumGoldBright, SovereignOrange)),
                shape = RoundedCornerShape(999.dp)
            )
            .testTag("super_admin_vector_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Canvas(modifier = Modifier.size(12.dp)) {
                val w = size.width
                val h = size.height
                val shield = Path().apply {
                    moveTo(w * 0.5f, h * 0.05f)
                    lineTo(w * 0.92f, h * 0.28f)
                    lineTo(w * 0.78f, h * 0.80f)
                    lineTo(w * 0.5f, h * 0.96f)
                    lineTo(w * 0.22f, h * 0.80f)
                    lineTo(w * 0.08f, h * 0.28f)
                    close()
                }
                drawPath(
                    path = shield,
                    brush = Brush.linearGradient(listOf(StadiumGoldBright, SovereignOrange))
                )
                drawPath(
                    path = Path().apply {
                        moveTo(w * 0.30f, h * 0.52f)
                        lineTo(w * 0.45f, h * 0.67f)
                        lineTo(w * 0.72f, h * 0.36f)
                    },
                    color = OledDeepBlack,
                    style = Stroke(width = w * 0.14f)
                )
            }
            Text(
                text = "SUPER ADMIN",
                fontSize = 9.sp,
                lineHeight = 10.sp,
                letterSpacing = 0.6.sp,
                fontWeight = FontWeight.ExtraBold,
                color = StadiumGoldBright
            )
        }
    }
}

/**
 * Sovereign 1.5dp gold/orange gradient frame around the `jlns-admin` profile avatar
 * with a single one-time Shimmer Sweep on open (NEVER loops infinitely).
 * Automatically suppressed when `displayModePaused` or system Power Save mode is active.
 */
@Composable
fun SovereignAvatarFrame(
    displayModePaused: Boolean,
    size: Dp = 92.dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val powerSave = rememberIsSystemPowerSaveMode()
    val animateShimmer = !displayModePaused && !powerSave
    val sweepProgress = remember { Animatable(if (animateShimmer) -0.5f else 1.5f) }

    LaunchedEffect(animateShimmer) {
        if (animateShimmer) {
            sweepProgress.snapTo(-0.5f)
            sweepProgress.animateTo(
                targetValue = 1.5f,
                animationSpec = tween(durationMillis = 1050, easing = LinearEasing)
            )
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(
                width = 1.5.dp,
                brush = Brush.linearGradient(
                    listOf(StadiumGoldBright, SovereignOrange, StadiumGold)
                ),
                shape = CircleShape
            )
            .background(OledDeepBlack)
    ) {
        content()
        if (animateShimmer && sweepProgress.value in -0.4f..1.4f) {
            Canvas(modifier = Modifier.matchParentSize().clip(CircleShape)) {
                val x = this.size.width * sweepProgress.value
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            StadiumGoldBright.copy(alpha = 0.42f),
                            Color.Transparent
                        ),
                        start = Offset(x - 24f, 0f),
                        end = Offset(x + 24f, this.size.height)
                    ),
                    start = Offset(x - 12f, 0f),
                    end = Offset(x + 12f, this.size.height),
                    strokeWidth = 22f
                )
            }
        }
    }
}

/**
 * Deep OLED black header backdrop with subtle hairline geometric track lines.
 * Strictly zero blur and zero shadow elevation for weak/mid-range phones.
 */
@Composable
fun OledGeometricHeaderSurface(
    displayModePaused: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val powerSave = rememberIsSystemPowerSaveMode()
    val animateSweep = !displayModePaused && !powerSave
    val sweep = remember { Animatable(if (animateSweep) -0.4f else 1.4f) }

    LaunchedEffect(animateSweep) {
        if (animateSweep) {
            sweep.snapTo(-0.4f)
            sweep.animateTo(1.4f, animationSpec = tween(durationMillis = 1100, easing = LinearEasing))
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(OledDeepBlack, OledSlateEdge)))
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    listOf(
                        StadiumGold.copy(alpha = 0.18f),
                        SovereignOrange.copy(alpha = 0.50f),
                        StadiumGold.copy(alpha = 0.18f)
                    )
                ),
                shape = RoundedCornerShape(0.dp)
            )
    ) {
        // Subtle hairline geometric lines (pure lightweight Canvas strokes)
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val strokeColor = StadiumGold.copy(alpha = 0.08f)
            drawLine(strokeColor, Offset(w * 0.08f, 0f), Offset(w * 0.34f, h), strokeWidth = 1.dp.toPx())
            drawLine(strokeColor, Offset(w * 0.66f, 0f), Offset(w * 0.92f, h), strokeWidth = 1.dp.toPx())
            drawLine(SovereignOrange.copy(alpha = 0.09f), Offset(0f, h * 0.72f), Offset(w, h * 0.72f), strokeWidth = 1.dp.toPx())
            drawCircle(
                color = StadiumGold.copy(alpha = 0.07f),
                radius = h * 0.48f,
                center = Offset(w * 0.88f, h * 0.25f),
                style = Stroke(width = 1.dp.toPx())
            )
            if (animateSweep && sweep.value in -0.35f..1.35f) {
                val sx = w * sweep.value
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, StadiumGoldBright.copy(alpha = 0.09f), Color.Transparent),
                        startX = sx - w * 0.18f,
                        endX = sx + w * 0.18f
                    )
                )
            }
        }
        content()
    }
}

/**
 * Exclusive top control card shown ONLY to `jlns-admin` (`daiaareziouk86@gmail.com`).
 * Completely omitted from the UI tree for all other accounts.
 */
@Composable
fun ExclusiveAdminTopCard(
    language: AppLanguage,
    economyFrozen: Boolean,
    displayModePaused: Boolean,
    onToggleDisplayModePaused: (Boolean) -> Unit,
    onOpenGrantsTab: () -> Unit,
    onOpenDhaivTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val powerSave = rememberIsSystemPowerSaveMode()
    val animateSweep = !displayModePaused && !powerSave
    val sweep = remember { Animatable(if (animateSweep) -0.4f else 1.4f) }

    LaunchedEffect(animateSweep) {
        if (animateSweep) {
            sweep.snapTo(-0.4f)
            sweep.animateTo(1.4f, animationSpec = tween(durationMillis = 950, easing = LinearEasing))
        }
    }

    val title = when (language) {
        AppLanguage.AR -> "لوحة السيادة — jlns-admin"
        AppLanguage.FR -> "Accès Souverain — jlns-admin"
        AppLanguage.EN -> "Sovereign Panel — jlns-admin"
    }
    val ecoStatusLabel = when (language) {
        AppLanguage.AR -> if (economyFrozen) "اقتصاد JL: مجمّد" else "اقتصاد JL: نشط"
        AppLanguage.FR -> if (economyFrozen) "Économie JL : Gelée" else "Économie JL : Active"
        AppLanguage.EN -> if (economyFrozen) "JL Economy: Frozen" else "JL Economy: Active"
    }
    val grantsBtn = when (language) {
        AppLanguage.AR -> "منح JL والباقات"
        AppLanguage.FR -> "Dons JL & Forfaits"
        AppLanguage.EN -> "JL & Plans"
    }
    val dhaivBtn = when (language) {
        AppLanguage.AR -> "لوحة dhaiv"
        AppLanguage.FR -> "Console dhaiv"
        AppLanguage.EN -> "dhaiv Desk"
    }
    val pauseLabel = when (language) {
        AppLanguage.AR -> "إيقاف وضع العرض (توفير البطارية)"
        AppLanguage.FR -> "Pause mode affichage (batterie)"
        AppLanguage.EN -> "Pause display mode (battery saver)"
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(OledDeepBlack, OledSlateEdge)))
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(listOf(StadiumGoldBright, SovereignOrange)),
                shape = RoundedCornerShape(16.dp)
            )
            .testTag("exclusive_admin_top_card")
    ) {
        if (animateSweep && sweep.value in -0.35f..1.35f) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val sx = size.width * sweep.value
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, StadiumGoldBright.copy(alpha = 0.12f), Color.Transparent),
                        startX = sx - size.width * 0.2f,
                        endX = sx + size.width * 0.2f
                    )
                )
            }
        }
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(18.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = StadiumGoldBright,
                        maxLines = 1
                    )
                }
                Surface(
                    color = (if (economyFrozen) HeartRed else LaneTeal).copy(alpha = 0.16f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.border(1.dp, (if (economyFrozen) HeartRed else LaneTeal).copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                ) {
                    Text(
                        text = ecoStatusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (economyFrozen) HeartRed else LaneTeal,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = "Sync: daiaareziouk86@gmail.com",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.78f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenGrantsTab,
                    colors = ButtonDefaults.buttonColors(containerColor = StadiumGold, contentColor = OledDeepBlack),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("admin_quick_grants_btn")
                ) {
                    Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(grantsBtn, maxLines = 1, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onOpenDhaivTab,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("admin_quick_dhaiv_btn")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(dhaivBtn, maxLines = 1, color = StadiumGoldBright, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.BatterySaver,
                        contentDescription = null,
                        tint = if (displayModePaused || powerSave) LaneTeal else Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = pauseLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
                Switch(
                    checked = displayModePaused,
                    onCheckedChange = onToggleDisplayModePaused,
                    modifier = Modifier.testTag("admin_display_pause_switch")
                )
            }
        }
    }
}

/**
 * Calm 3dp orange/gold official accent bar placed at the logical start (automatically RTL/LTR aware)
 * of `jlns-admin` comments and team chat messages.
 */
@Composable
fun OfficialAdminAccentBar(
    heightDp: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .width(3.dp)
            .height(heightDp)
            .clip(RoundedCornerShape(999.dp))
            .background(Brush.verticalGradient(listOf(StadiumGoldBright, StoryGradientEnd)))
    )
}
