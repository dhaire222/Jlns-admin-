package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.KairoIconPreset
import com.example.data.KairoTextColorPreset
import com.example.localization.AppLanguage
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val KairoGold = Color(0xFFF5B841)
private val KairoEmber = Color(0xFFFF6B2C)

/**
 * Custom scalable, tintable Vector/Compose icon pack for **Kairo++** featuring 12 unique marks:
 * Kairo Crown, Neon Pulse, Prism Lens, Orbit Chat, Velvet Wave, Nova Star,
 * Aura Ring, Echo Mic, Vault Lock, Crest Shield, Horizon Grid, and Spark Flame.
 */
@Composable
fun KairoPlusPlusIconPack(
    preset: KairoIconPreset,
    tint: Color = preset.defaultTint,
    size: Dp = 24.dp,
    contentDescription: String? = preset.labelEn,
    modifier: Modifier = Modifier
) {
    val semanticsModifier = if (contentDescription != null) {
        modifier.semantics { this.contentDescription = contentDescription }
    } else {
        modifier
    }
    Canvas(modifier = semanticsModifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = minOf(w, h)
        val cx = w / 2f
        val cy = h / 2f
        val strokeW = (s * 0.085f).coerceAtLeast(1.6f)
        val stroke = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (preset) {
            KairoIconPreset.KAIRO_CROWN -> {
                val p = Path().apply {
                    moveTo(w * 0.14f, h * 0.72f)
                    lineTo(w * 0.18f, h * 0.34f)
                    lineTo(w * 0.38f, h * 0.52f)
                    lineTo(cx, h * 0.24f)
                    lineTo(w * 0.62f, h * 0.52f)
                    lineTo(w * 0.82f, h * 0.34f)
                    lineTo(w * 0.86f, h * 0.72f)
                    close()
                }
                drawPath(p, color = tint, style = stroke)
                drawLine(tint, Offset(w * 0.18f, h * 0.84f), Offset(w * 0.82f, h * 0.84f), strokeW, StrokeCap.Round)
            }
            KairoIconPreset.NEON_PULSE -> {
                val p = Path().apply {
                    moveTo(w * 0.08f, cy)
                    lineTo(w * 0.28f, cy)
                    lineTo(w * 0.40f, h * 0.20f)
                    lineTo(w * 0.54f, h * 0.80f)
                    lineTo(w * 0.68f, h * 0.36f)
                    lineTo(w * 0.78f, cy)
                    lineTo(w * 0.92f, cy)
                }
                drawPath(p, color = tint, style = stroke)
            }
            KairoIconPreset.PRISM_LENS -> {
                val tri = Path().apply {
                    moveTo(cx, h * 0.14f)
                    lineTo(w * 0.86f, h * 0.82f)
                    lineTo(w * 0.14f, h * 0.82f)
                    close()
                }
                drawPath(tri, color = tint, style = stroke)
                drawCircle(color = tint, radius = s * 0.14f, center = Offset(cx, h * 0.58f), style = stroke)
            }
            KairoIconPreset.ORBIT_CHAT -> {
                val bubble = Path().apply {
                    moveTo(w * 0.20f, h * 0.30f)
                    lineTo(w * 0.80f, h * 0.30f)
                    lineTo(w * 0.80f, h * 0.66f)
                    lineTo(w * 0.42f, h * 0.66f)
                    lineTo(w * 0.24f, h * 0.82f)
                    lineTo(w * 0.24f, h * 0.66f)
                    lineTo(w * 0.20f, h * 0.66f)
                    close()
                }
                drawPath(bubble, color = tint, style = stroke)
                drawCircle(tint, radius = s * 0.06f, center = Offset(w * 0.40f, h * 0.48f))
                drawCircle(tint, radius = s * 0.06f, center = Offset(w * 0.60f, h * 0.48f))
            }
            KairoIconPreset.VELVET_WAVE -> {
                val p1 = Path().apply {
                    moveTo(w * 0.10f, h * 0.42f)
                    cubicTo(w * 0.30f, h * 0.18f, w * 0.50f, h * 0.66f, w * 0.90f, h * 0.36f)
                }
                val p2 = Path().apply {
                    moveTo(w * 0.10f, h * 0.64f)
                    cubicTo(w * 0.30f, h * 0.40f, w * 0.50f, h * 0.88f, w * 0.90f, h * 0.58f)
                }
                drawPath(p1, color = tint, style = stroke)
                drawPath(p2, color = tint.copy(alpha = 0.72f), style = stroke)
            }
            KairoIconPreset.NOVA_STAR -> {
                val star = Path().apply {
                    val outer = s * 0.42f
                    val inner = s * 0.16f
                    for (i in 0 until 8) {
                        val angle = (i * 45.0 - 90.0) * PI / 180.0
                        val r = if (i % 2 == 0) outer else inner
                        val x = cx + (r * cos(angle)).toFloat()
                        val y = cy + (r * sin(angle)).toFloat()
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
                drawPath(star, color = tint, style = stroke)
                drawCircle(tint, radius = s * 0.06f, center = Offset(cx, cy))
            }
            KairoIconPreset.AURA_RING -> {
                drawCircle(tint, radius = s * 0.38f, center = Offset(cx, cy), style = stroke)
                drawCircle(tint.copy(alpha = 0.68f), radius = s * 0.21f, center = Offset(cx, cy), style = stroke)
                drawCircle(tint, radius = s * 0.07f, center = Offset(cx, cy))
            }
            KairoIconPreset.ECHO_MIC -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.34f, h * 0.14f),
                    size = Size(w * 0.32f, h * 0.44f),
                    cornerRadius = CornerRadius(s * 0.16f, s * 0.16f),
                    style = stroke
                )
                drawArc(
                    color = tint,
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(w * 0.22f, h * 0.32f),
                    size = Size(w * 0.56f, h * 0.40f),
                    style = stroke
                )
                drawLine(tint, Offset(cx, h * 0.72f), Offset(cx, h * 0.88f), strokeW, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.34f, h * 0.88f), Offset(w * 0.66f, h * 0.88f), strokeW, StrokeCap.Round)
            }
            KairoIconPreset.VAULT_LOCK -> {
                drawArc(
                    color = tint,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(w * 0.30f, h * 0.16f),
                    size = Size(w * 0.40f, h * 0.38f),
                    style = stroke
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.20f, h * 0.40f),
                    size = Size(w * 0.60f, h * 0.44f),
                    cornerRadius = CornerRadius(s * 0.10f, s * 0.10f),
                    style = stroke
                )
                drawCircle(tint, radius = s * 0.065f, center = Offset(cx, h * 0.62f))
            }
            KairoIconPreset.CREST_SHIELD -> {
                val shield = Path().apply {
                    moveTo(cx, h * 0.12f)
                    lineTo(w * 0.82f, h * 0.26f)
                    lineTo(w * 0.78f, h * 0.58f)
                    quadraticTo(w * 0.72f, h * 0.78f, cx, h * 0.90f)
                    quadraticTo(w * 0.28f, h * 0.78f, w * 0.22f, h * 0.58f)
                    lineTo(w * 0.18f, h * 0.26f)
                    close()
                }
                drawPath(shield, color = tint, style = stroke)
                drawLine(tint, Offset(w * 0.38f, h * 0.52f), Offset(w * 0.47f, h * 0.62f), strokeW, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.47f, h * 0.62f), Offset(w * 0.65f, h * 0.40f), strokeW, StrokeCap.Round)
            }
            KairoIconPreset.HORIZON_GRID -> {
                drawLine(tint, Offset(w * 0.12f, h * 0.46f), Offset(w * 0.88f, h * 0.46f), strokeW, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.20f, h * 0.64f), Offset(w * 0.80f, h * 0.64f), strokeW, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.26f, h * 0.82f), Offset(w * 0.74f, h * 0.82f), strokeW, StrokeCap.Round)
                drawArc(
                    color = tint,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(w * 0.28f, h * 0.24f),
                    size = Size(w * 0.44f, h * 0.44f),
                    style = stroke
                )
            }
            KairoIconPreset.SPARK_FLAME -> {
                val flame = Path().apply {
                    moveTo(cx, h * 0.12f)
                    cubicTo(w * 0.78f, h * 0.32f, w * 0.86f, h * 0.62f, cx, h * 0.88f)
                    cubicTo(w * 0.14f, h * 0.62f, w * 0.22f, h * 0.32f, cx, h * 0.12f)
                    close()
                }
                drawPath(flame, color = tint, style = stroke)
                val inner = Path().apply {
                    moveTo(cx, h * 0.44f)
                    cubicTo(w * 0.64f, h * 0.56f, w * 0.62f, h * 0.74f, cx, h * 0.80f)
                    cubicTo(w * 0.38f, h * 0.74f, w * 0.36f, h * 0.56f, cx, h * 0.44f)
                    close()
                }
                drawPath(inner, color = tint)
            }
        }
    }
}

/**
 * Compact Kairo++ badge pill displaying the selected [KairoIconPreset] in Profile and Header.
 */
@Composable
fun KairoBadgeIconPill(
    preset: KairoIconPreset,
    size: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(preset.defaultTint.copy(alpha = 0.16f))
            .border(1.dp, preset.defaultTint.copy(alpha = 0.65f), CircleShape)
            .padding(4.dp)
            .testTag("kairo_badge_${preset.key.lowercase()}"),
        contentAlignment = Alignment.Center
    ) {
        KairoPlusPlusIconPack(
            preset = preset,
            tint = preset.defaultTint,
            size = size,
            contentDescription = preset.labelEn
        )
    }
}

@Composable
fun KairoIconPackSelectorSection(
    language: AppLanguage,
    isKairoPlusPlus: Boolean,
    selectedKey: String,
    onSelect: (KairoIconPreset) -> Unit,
    onUpgradeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var lockedPromptTitle by remember { mutableStateOf<String?>(null) }
    val title = when (language) {
        AppLanguage.AR -> "مكتبة أيقونات Kairo++ (12 أيقونة)"
        AppLanguage.FR -> "Bibliothèque d'icônes Kairo++ (12 icônes)"
        AppLanguage.EN -> "Kairo++ Icon Pack (12 icons)"
    }
    val subtitle = when (language) {
        AppLanguage.AR -> "تُعرض كشارة في الملف الشخصي والهيدر — مقفلة لغير المشتركين."
        AppLanguage.FR -> "Affichée comme badge sur le profil et l'en-tête."
        AppLanguage.EN -> "Displayed as a badge on your profile and header."
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!isKairoPlusPlus) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = KairoGold, modifier = Modifier.size(16.dp))
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            KairoIconPreset.entries.chunked(3).forEach { rowPresets ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowPresets.forEach { preset ->
                        val isSelected = selectedKey.equals(preset.key, ignoreCase = true)
                        val tint = if (isKairoPlusPlus) preset.defaultTint else preset.defaultTint.copy(alpha = 0.55f)
                        Surface(
                            color = if (isSelected && isKairoPlusPlus) {
                                preset.defaultTint.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (isSelected && isKairoPlusPlus) 1.5.dp else 1.dp,
                                color = if (isSelected && isKairoPlusPlus) preset.defaultTint else MaterialTheme.colorScheme.outline.copy(alpha = 0.26f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 66.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    if (isKairoPlusPlus) onSelect(preset) else lockedPromptTitle = preset.label(language)
                                }
                                .testTag("kairo_icon_option_${preset.key.lowercase()}")
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)) {
                                Column(
                                    modifier = Modifier.align(Alignment.Center),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    KairoPlusPlusIconPack(
                                        preset = preset,
                                        tint = tint,
                                        size = 24.dp,
                                        contentDescription = preset.label(language)
                                    )
                                    Text(
                                        text = preset.label(language),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isKairoPlusPlus) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (!isKairoPlusPlus) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = KairoGold.copy(alpha = 0.85f),
                                        modifier = Modifier
                                            .size(12.dp)
                                            .align(Alignment.TopEnd)
                                    )
                                } else if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = preset.defaultTint,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .align(Alignment.TopEnd)
                                    )
                                }
                            }
                        }
                    }
                    repeat((3 - rowPresets.size).coerceAtLeast(0)) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

    lockedPromptTitle?.let { featureName ->
        KairoUpgradeDialog(
            language = language,
            featureName = featureName,
            onUpgrade = {
                lockedPromptTitle = null
                onUpgradeClick()
            },
            onDismiss = { lockedPromptTitle = null }
        )
    }
}

@Composable
fun KairoTextColorPresetSelectorRow(
    language: AppLanguage,
    isKairoPlusPlus: Boolean,
    selectedKey: String,
    onSelect: (KairoTextColorPreset) -> Unit,
    onUpgradeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    var lockedPromptTitle by remember { mutableStateOf<String?>(null) }
    val activePreset = KairoTextColorPreset.fromKey(selectedKey)

    val title = when (language) {
        AppLanguage.AR -> "ألوان كتابة Kairo++ (لجميع اللغات)"
        AppLanguage.FR -> "Couleurs d'écriture Kairo++ (toutes langues)"
        AppLanguage.EN -> "Kairo++ Writing Colors (all scripts)"
    }
    val sampleText = "Kairo · كايرو · 카이로"

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            if (!isKairoPlusPlus) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = KairoGold, modifier = Modifier.size(16.dp))
            }
        }

        // Multi-script live preview (Arabic + Latin + Hangul) proving locale-independent contrast
        Surface(
            color = if (isDark) Color(0xFF161A23) else Color(0xFFF3F5F9),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = (if (isKairoPlusPlus || activePreset != KairoTextColorPreset.DEFAULT) activePreset else KairoTextColorPreset.DEFAULT)
                    .buildStyledText(sampleText, isDark),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            KairoTextColorPreset.entries.forEach { preset ->
                val isSelected = activePreset == preset
                val unlocked = isKairoPlusPlus || preset == KairoTextColorPreset.DEFAULT
                val colors = preset.gradientColors(isDark)
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isSelected) KairoGold.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) KairoGold else MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable {
                            if (unlocked) onSelect(preset) else lockedPromptTitle = preset.label(language)
                        }
                        .testTag("kairo_color_option_${preset.key.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(
                                    if (colors.size >= 2) Brush.linearGradient(colors)
                                    else Brush.linearGradient(listOf(preset.swatchColor(), preset.swatchColor()))
                                )
                        )
                        Text(
                            text = preset.label(language),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        if (!unlocked) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = KairoGold, modifier = Modifier.size(12.dp))
                        } else if (isSelected) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = KairoGold, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }
    }

    lockedPromptTitle?.let { featureName ->
        KairoUpgradeDialog(
            language = language,
            featureName = featureName,
            onUpgrade = {
                lockedPromptTitle = null
                onUpgradeClick()
            },
            onDismiss = { lockedPromptTitle = null }
        )
    }
}

@Composable
fun KairoUpgradeDialog(
    language: AppLanguage,
    featureName: String,
    onUpgrade: () -> Unit,
    onDismiss: () -> Unit
) {
    val title = when (language) {
        AppLanguage.AR -> "ميزة حصرية لـ Kairo++"
        AppLanguage.FR -> "Exclusivité Kairo++"
        AppLanguage.EN -> "Kairo++ Exclusive"
    }
    val body = when (language) {
        AppLanguage.AR -> "«$featureName» متاح لمشتركي Kairo++ فقط. قم بالترقية الآن لفتح الـ 12 أيقونة وأنماط ألوان الكتابة الخمسة."
        AppLanguage.FR -> "« $featureName » est réservé aux abonnés Kairo++. Passez à Kairo++ pour débloquer les 12 icônes et les 5 couleurs."
        AppLanguage.EN -> "\"$featureName\" is unlocked with Kairo++. Upgrade to access all 12 icons and 5 writing color presets."
    }
    val upgradeLabel = when (language) {
        AppLanguage.AR -> "ترقية إلى Kairo++"
        AppLanguage.FR -> "Passer à Kairo++"
        AppLanguage.EN -> "Upgrade to Kairo++"
    }
    val dismissLabel = when (language) {
        AppLanguage.AR -> "إغلاق"
        AppLanguage.FR -> "Fermer"
        AppLanguage.EN -> "Close"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = KairoGold) },
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(body) },
        confirmButton = {
            Button(
                onClick = onUpgrade,
                colors = ButtonDefaults.buttonColors(containerColor = KairoEmber),
                modifier = Modifier.heightIn(min = 48.dp).testTag("kairo_upgrade_dialog_btn")
            ) {
                Text(upgradeLabel, fontWeight = FontWeight.Bold, color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(dismissLabel)
            }
        }
    )
}
