package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Female
import androidx.compose.material.icons.filled.Male
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.AthleteGender
import com.example.data.ImageUtils
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import com.example.ui.theme.StoryGradientEnd
import com.example.ui.theme.StoryGradientMid
import com.example.ui.theme.StoryGradientStart
import com.example.ui.theme.TrackFlame
import com.example.ui.theme.VerifiedBlue
import com.google.firebase.Timestamp

/**
 * Single source of truth for the official JLSN Track brand mark and monochrome notification icon.
 */
@DrawableRes
val JLSN_APP_LOGO_RES: Int = R.drawable.ic_jlsn_icon_fg_1798292690196

@DrawableRes
val JLSN_STAT_ICON_RES: Int = R.drawable.ic_stat_jlsn

@Composable
fun JlsnAppLogo(
    size: Dp = 28.dp,
    cornerRadius: Dp = (size.value * 0.28f).dp,
    borderColor: Color = Color.White.copy(alpha = 0.14f),
    borderWidth: Dp = 1.dp,
    containerColor: Color = Color(0xFF121A26),
    elevation: Dp = 0.dp,
    contentDescription: String? = "JLSN Track",
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(cornerRadius)
    val baseModifier = if (elevation > 0.dp) {
        modifier
            .size(size)
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = TrackFlame.copy(alpha = 0.22f),
                spotColor = Color.Black.copy(alpha = 0.55f)
            )
    } else {
        modifier.size(size)
    }
    Box(
        modifier = baseModifier
            .clip(shape)
            .background(containerColor)
            .then(
                if (borderWidth > 0.dp && borderColor.alpha > 0f) {
                    Modifier.border(borderWidth, borderColor, shape)
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = JLSN_APP_LOGO_RES),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun JlsnWordmark(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        JlsnAppLogo(
            size = 30.dp,
            cornerRadius = 8.dp,
            borderColor = Color.White.copy(alpha = 0.14f),
            borderWidth = 1.dp,
            contentDescription = null
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "JLSN",
            fontFamily = BarlowCondensedFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 26.sp,
            letterSpacing = 1.2.sp,
            color = color
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = "TRACK",
            fontFamily = BarlowCondensedFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            letterSpacing = 1.5.sp,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
fun TrackMediaImage(
    mediaPreset: String,
    photoBase64: String?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val context = LocalContext.current
    val decodedBytes = remember(photoBase64) { ImageUtils.decodeBase64Bytes(photoBase64) }
    if (decodedBytes != null) {
        val request = remember(context, decodedBytes) {
            ImageRequest.Builder(context)
                .data(decodedBytes)
                .crossfade(true)
                .allowRgb565(true)
                .build()
        }
        AsyncImage(
            model = request,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        // Never substitute built-in track preset shots when no user media is attached.
        Box(
            modifier = modifier.background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFF141820),
                        Color(0xFF1B212C)
                    )
                )
            )
        )
    }
}

@Composable
fun AthleteAvatar(
    name: String,
    avatarPreset: String,
    size: Dp = 40.dp,
    hasStoryRing: Boolean = false,
    avatarBase64: String? = null,
    modifier: Modifier = Modifier
) {
    val brush = remember(avatarPreset) {
        when (avatarPreset) {
            "gold" -> Brush.linearGradient(listOf(StadiumGold, Color(0xFFB45309)))
            "teal" -> Brush.linearGradient(listOf(LaneTeal, Color(0xFF047857)))
            "navy" -> Brush.linearGradient(listOf(Color(0xFF1E3A8A), Color(0xFF3B82F6)))
            else -> Brush.linearGradient(listOf(TrackFlame, StoryGradientMid))
        }
    }
    val initial = name.trim().firstOrNull()?.uppercase() ?: "J"
    val decodedAvatar = remember(avatarBase64) { ImageUtils.decodeBase64Bytes(avatarBase64) }

    val outerModifier = if (hasStoryRing) {
        modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.sweepGradient(
                    listOf(StoryGradientStart, StoryGradientMid, StoryGradientEnd, StoryGradientStart)
                )
            )
            .padding(2.5.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface)
            .padding(2.dp)
    } else {
        modifier.size(size)
    }

    Box(
        modifier = outerModifier
            .clip(CircleShape)
            .background(brush),
        contentAlignment = Alignment.Center
    ) {
        if (decodedAvatar != null) {
            val context = LocalContext.current
            val targetPx = with(LocalDensity.current) {
                (size * 2.5f).roundToPx().coerceIn(96, 512)
            }
            val avatarRequest = remember(context, decodedAvatar, targetPx) {
                ImageRequest.Builder(context)
                    .data(decodedAvatar)
                    .size(targetPx)
                    .crossfade(true)
                    .allowRgb565(false)
                    .build()
            }
            AsyncImage(
                model = avatarRequest,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        } else {
            val icon = when (avatarPreset) {
                "gold" -> Icons.Filled.EmojiEvents
                "teal" -> Icons.Filled.Bolt
                else -> null
            }
            if (icon != null && size >= 44.dp) {
                Text(
                    text = initial,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.36f).sp
                )
            } else {
                Text(
                    text = initial,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.38f).sp
                )
            }
        }
    }
}

@Composable
fun VerifiedJlsnBadge(modifier: Modifier = Modifier) {
    Icon(
        imageVector = Icons.Filled.Verified,
        contentDescription = "Verified JLSN Athlete",
        tint = VerifiedBlue,
        modifier = modifier.size(15.dp)
    )
}

/**
 * Refined gold/amber visual palette for accounts holding the independent PRO-JL badge.
 * Used strictly for visual styling in profile surfaces; grants ZERO admin or role privileges.
 */
val ProJlNameBrush: Brush = Brush.linearGradient(
    colors = listOf(
        Color(0xFFFFE6A3),
        Color(0xFFF5C451),
        Color(0xFFE09F3E)
    )
)

val ProJlUsernameColor: Color = Color(0xFFE8BC74)

fun proJlVerifiedHint(language: AppLanguage): String = when (language) {
    AppLanguage.AR -> "حساب موثّق PRO-JL"
    AppLanguage.FR -> "Compte vérifié PRO-JL"
    AppLanguage.EN -> "Verified PRO-JL account"
}

fun proJlNoAdminNote(language: AppLanguage): String = when (language) {
    AppLanguage.AR -> "شارة مستقلة عن الفئات الخمس ولا تمنح أي صلاحيات إدارية."
    AppLanguage.FR -> "Badge indépendant des 5 rôles, sans droits d'administration."
    AppLanguage.EN -> "Independent of the 5 account roles; grants no admin privileges."
}

@Composable
fun ProJlBadge(
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val hintText = remember(language) { proJlVerifiedHint(language) }
    val subNote = remember(language) { proJlNoAdminNote(language) }
    var showHint by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Surface(
            color = Color(0xFF2B2212),
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(999.dp))
                .border(1.dp, Color(0xFFF5C451).copy(alpha = 0.78f), RoundedCornerShape(999.dp))
                .clickable { showHint = true }
                .testTag("pro_jl_badge")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Verified,
                    contentDescription = hintText,
                    tint = Color(0xFFF5C451),
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = "PRO-JL",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFFFFE6A3),
                    maxLines = 1
                )
            }
        }
        DropdownMenu(
            expanded = showHint,
            onDismissRequest = { showHint = false },
            modifier = Modifier.background(Color(0xFF181B22))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = hintText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFFE6A3)
                )
                Text(
                    text = subNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF9EA5B4)
                )
            }
        }
    }
}

@Composable
fun CoachVerifiedBadge(
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = StadiumGold.copy(alpha = 0.22f),
        shape = RoundedCornerShape(999.dp),
        modifier = modifier.border(1.dp, StadiumGold.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.EmojiEvents,
                contentDescription = label,
                tint = StadiumGold,
                modifier = Modifier.size(11.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun IdentityConfirmedBadge(
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = LaneTeal.copy(alpha = 0.16f),
        shape = RoundedCornerShape(999.dp),
        modifier = modifier.border(1.dp, LaneTeal.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = label,
                tint = LaneTeal,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun GenderBadge(
    gender: AthleteGender,
    label: String,
    modifier: Modifier = Modifier
) {
    val accent = if (gender == AthleteGender.MALE) VerifiedBlue else StoryGradientMid
    val icon = if (gender == AthleteGender.MALE) Icons.Filled.Male else Icons.Filled.Female
    Surface(
        color = accent.copy(alpha = 0.14f),
        shape = RoundedCornerShape(999.dp),
        modifier = modifier.border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun GenderSelectorRow(
    selected: AthleteGender?,
    maleLabel: String,
    femaleLabel: String,
    onSelect: (AthleteGender) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(
            Triple(AthleteGender.MALE, maleLabel, VerifiedBlue),
            Triple(AthleteGender.FEMALE, femaleLabel, StoryGradientMid)
        ).forEach { (option, label, accent) ->
            val isSelected = selected == option
            val icon = if (option == AthleteGender.MALE) Icons.Filled.Male else Icons.Filled.Female
            Surface(
                onClick = { onSelect(option) },
                color = if (isSelected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) accent else MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(14.dp)
                    )
                    .testTag("gender_option_${option.key.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun LanguageSelectorPills(
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
    darkBackdrop: Boolean = false
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppLanguage.entries.forEach { lang ->
            val isSelected = lang == selected
            val bg = when {
                isSelected -> MaterialTheme.colorScheme.primary
                darkBackdrop -> Color.White.copy(alpha = 0.16f)
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
            val fg = when {
                isSelected -> MaterialTheme.colorScheme.onPrimary
                darkBackdrop -> Color.White
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Surface(
                color = bg,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(999.dp))
                    .border(
                        width = 1.dp,
                        color = if (isSelected) Color.Transparent else fg.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(999.dp)
                    )
                    .clickable { onSelect(lang) }
                    .testTag("lang_pill_${lang.code.lowercase()}")
            ) {
                Text(
                    text = lang.nativeLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = fg,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

fun formatRelativeTime(timestamp: Timestamp?, strings: AppStrings): String {
    if (timestamp == null) return strings.justNow
    val nowMs = System.currentTimeMillis()
    val diffSec = ((nowMs - timestamp.toDate().time) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> strings.justNow
        diffSec < 3600L -> strings.minutesAgo(diffSec / 60L)
        diffSec < 86400L -> strings.hoursAgo(diffSec / 3600L)
        else -> strings.daysAgo(diffSec / 86400L)
    }
}
