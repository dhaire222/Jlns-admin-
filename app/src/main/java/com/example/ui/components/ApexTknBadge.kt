package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.CustomizationAccessPolicy
import com.example.data.CustomizationItemType
import com.example.data.ScopedCustomizationItem
import com.example.localization.CustomizationStrings
import com.example.ui.theme.StadiumGoldBright
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Custom lightweight Apex TKN hexagonal crest replacing plain generic diamond icons.
 * Matches the luxury dark + gold/orange brand identity across header & cards.
 */
@Composable
fun ApexTknCrest(
    size: Dp = 18.dp,
    primaryColor: Color = StadiumGoldBright,
    accentColor: Color = CardOrange,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension * 0.46f
        val hex = Path().apply {
            for (i in 0 until 6) {
                val angle = (60.0 * i - 30.0) * PI / 180.0
                val x = cx + (r * cos(angle)).toFloat()
                val y = cy + (r * sin(angle)).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(
            path = hex,
            brush = Brush.linearGradient(
                listOf(primaryColor.copy(alpha = 0.28f), accentColor.copy(alpha = 0.22f))
            )
        )
        drawPath(path = hex, color = primaryColor, style = Stroke(width = 1.6.dp.toPx()))
        // Inner apex chevron ("A" peak)
        val peak = Path().apply {
            moveTo(cx, cy - r * 0.50f)
            lineTo(cx + r * 0.42f, cy + r * 0.34f)
            lineTo(cx + r * 0.16f, cy + r * 0.34f)
            lineTo(cx, cy - r * 0.04f)
            lineTo(cx - r * 0.16f, cy + r * 0.34f)
            lineTo(cx - r * 0.42f, cy + r * 0.34f)
            close()
        }
        drawPath(path = peak, color = primaryColor)
    }
}

/**
 * Unified Apex TKN brand badge matching the top balance pill ("Apex TKN 10").
 */
@Composable
fun ApexTknBadge(
    amount: Long,
    label: String = "Apex TKN",
    compact: Boolean = false,
    accentColor: Color = StadiumGoldBright,
    modifier: Modifier = Modifier
) {
    Surface(
        color = accentColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.52f)),
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 5.dp),
            modifier = Modifier.padding(
                horizontal = if (compact) 8.dp else 10.dp,
                vertical = if (compact) 3.dp else 5.dp
            )
        ) {
            ApexTknCrest(size = if (compact) 14.dp else 16.dp, primaryColor = accentColor)
            Text(
                text = "$label $amount",
                style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                color = accentColor,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
        }
    }
}

/**
 * Lightweight Instant Preview dialog for any scoped customization item.
 * Features a touch-only single-shot light reflection sheen (zero Blur, zero background jobs).
 */
@Composable
fun CustomizationPreviewDialog(
    item: ScopedCustomizationItem,
    strings: CustomizationStrings,
    owned: Boolean,
    active: Boolean,
    teamGuid: String?,
    onAction: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = Color(item.accentHex)
    val secondary = Color(item.secondaryHex)
    val sheen = remember { Animatable(-0.4f) }
    val scope = rememberCoroutineScope()
    val guidLabel = remember(teamGuid) { CustomizationAccessPolicy.formatTeamGuidDisplay(teamGuid) ?: "01" }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurfaceDark,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ApexTknCrest(size = 20.dp, primaryColor = accent)
                Text(item.titleFor(strings.language), color = Color.White, fontWeight = FontWeight.ExtraBold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(item.descFor(strings.language), style = MaterialTheme.typography.bodySmall, color = Color(0xFFCBD5E1))

                // Interactive touch-only sheen preview surface
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = secondary,
                    border = BorderStroke(1.2.dp, accent.copy(alpha = 0.85f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            scope.launch {
                                sheen.snapTo(-0.35f)
                                sheen.animateTo(1.4f, tween(520, easing = FastOutSlowInEasing))
                                sheen.snapTo(-0.4f)
                            }
                        }
                        .testTag("customization_preview_stage")
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            val p = sheen.value
                            if (p > -0.38f && p < 1.38f) {
                                val bw = size.width * 0.35f
                                val sx = size.width * p - bw
                                drawRect(
                                    brush = Brush.linearGradient(
                                        colors = listOf(Color.Transparent, accent.copy(alpha = 0.25f), Color.White.copy(alpha = 0.18f), Color.Transparent),
                                        start = Offset(sx, 0f),
                                        end = Offset(sx + bw, size.height)
                                    )
                                )
                            }
                        }
                        Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                            when (item.type) {
                                CustomizationItemType.BUBBLE, CustomizationItemType.CHANNEL_STYLE -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Surface(
                                            color = accent.copy(alpha = 0.18f),
                                            border = BorderStroke(1.dp, accent),
                                            shape = RoundedCornerShape(14.dp, 14.dp, 4.dp, 14.dp)
                                        ) {
                                            Text(
                                                text = "JLSN Track • ${item.titleFor(strings.language)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                            )
                                        }
                                        Surface(
                                            color = Color.White.copy(alpha = 0.08f),
                                            shape = RoundedCornerShape(14.dp, 14.dp, 14.dp, 4.dp)
                                        ) {
                                            Text(
                                                text = strings.sectionLabel(item.section),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFCBD5E1),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                                CustomizationItemType.STOPWATCH -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Icon(Icons.Filled.Timer, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
                                            Column {
                                                Text(
                                                    text = "00:10.42",
                                                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Monospace),
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color.White
                                                )
                                                Text("SPLIT 1 • 00:03.18", style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = accent)
                                            }
                                        }
                                    }
                                }
                                CustomizationItemType.FRAME -> {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .size(54.dp)
                                                .clip(CircleShape)
                                                .background(accent.copy(alpha = 0.2f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Filled.Verified, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
                                        }
                                        Column {
                                            Text(item.titleFor(strings.language), color = Color.White, fontWeight = FontWeight.Bold)
                                            if (item.id == "tm_frame_guid_badge") {
                                                Text("GUID: $guidLabel", style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = accent)
                                            }
                                        }
                                    }
                                }
                                CustomizationItemType.MOD_DIVIDER -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Filled.Shield, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                                            Text(item.titleFor(strings.language), style = MaterialTheme.typography.labelMedium, color = accent, fontWeight = FontWeight.Bold)
                                        }
                                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(accent.copy(alpha = 0.65f)))
                                        Text(strings.modCosmeticOnlyNote, style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                                    }
                                }
                                else -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.titleFor(strings.language), style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.ExtraBold)
                                            Text(strings.itemTypeLabel(item.type), style = MaterialTheme.typography.labelSmall, color = accent)
                                        }
                                        ApexTknCrest(size = 28.dp, primaryColor = accent)
                                    }
                                }
                            }
                        }
                    }
                }

                Text(strings.touchSheenHint, style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))

                if (!owned) {
                    ApexTknBadge(amount = item.costApexTkn, label = strings.apexTknBrand)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onAction()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (active) CardBorderDark else CardOrange,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("preview_action_button")
            ) {
                if (active) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                }
                Text(
                    when {
                        active -> strings.activeBtn
                        owned -> strings.activateBtn
                        else -> strings.acquireBtn
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.closeBtn, color = Color(0xFF94A3B8))
            }
        }
    )
}
