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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AthleteProfile
import com.example.data.CardCategory
import com.example.data.CardOwnershipStatus
import com.example.data.CardRarity
import com.example.data.CosmeticTitle
import com.example.data.ProfileCardCatalogItem
import com.example.data.ProfileCardsPolicy
import com.example.data.UserOwnedCard
import com.example.data.safePublicDisplayName
import com.example.data.safePublicHandle
import com.example.localization.ProfileCardsStrings
import com.example.localization.socialVaultStringsFor
import com.example.ui.theme.HeartRed
import com.example.ui.theme.StadiumGoldBright
import kotlinx.coroutines.launch

/**
 * Shared JLSN Card visual helpers aligned to the luxury dark + orange theme
 * (reusing CardBgDark, CardSurfaceDark, CardBorderDark, CardOrange from AthletePrShareCard.kt).
 * Zero heavy Blur effects and zero continuous background animations (60fps safe).
 */

fun parseCardHexColor(hex: String, fallback: Color): Color {
    val clean = hex.trim().removePrefix("#")
    val parsed = runCatching {
        when (clean.length) {
            6 -> android.graphics.Color.parseColor("#FF$clean")
            8 -> android.graphics.Color.parseColor("#$clean")
            else -> null
        }
    }.getOrNull()
    return if (parsed != null) Color(parsed) else fallback
}

fun cardEmblemIcon(emblemKey: String): ImageVector = when (emblemKey.lowercase()) {
    "bolt" -> Icons.Filled.Bolt
    "crown", "premium" -> Icons.Filled.WorkspacePremium
    "shield" -> Icons.Filled.Shield
    "star" -> Icons.Filled.Star
    "trophy" -> Icons.Filled.EmojiEvents
    "spark" -> Icons.Filled.AutoAwesome
    else -> Icons.Filled.LocalFireDepartment
}

data class CardRarityStyle(
    val borderColor: Color,
    val badgeBg: Color,
    val badgeText: Color,
    val sheenColor: Color
)

fun cardRarityStyle(rarity: CardRarity, accent: Color): CardRarityStyle = when (rarity) {
    CardRarity.BASIC -> CardRarityStyle(
        borderColor = CardBorderDark,
        badgeBg = Color(0xFF232833),
        badgeText = Color(0xFFCBD5E1),
        sheenColor = Color.White.copy(alpha = 0.14f)
    )
    CardRarity.RARE -> CardRarityStyle(
        borderColor = Color(0xFF38BDF8).copy(alpha = 0.72f),
        badgeBg = Color(0xFF0C4A6E).copy(alpha = 0.65f),
        badgeText = Color(0xFF7DD3FC),
        sheenColor = Color(0xFF7DD3FC).copy(alpha = 0.22f)
    )
    CardRarity.EPIC -> CardRarityStyle(
        borderColor = accent.copy(alpha = 0.90f),
        badgeBg = accent.copy(alpha = 0.20f),
        badgeText = accent,
        sheenColor = accent.copy(alpha = 0.28f)
    )
    CardRarity.SEASONAL_LIMITED -> CardRarityStyle(
        borderColor = StadiumGoldBright.copy(alpha = 0.95f),
        badgeBg = StadiumGoldBright.copy(alpha = 0.20f),
        badgeText = StadiumGoldBright,
        sheenColor = StadiumGoldBright.copy(alpha = 0.30f)
    )
}

/**
 * Full luxury sports identity card synced live to [AthleteProfile].
 * Light reflection sheen plays ONCE on touch/tap ONLY (no infinite background jobs, no Blur).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LuxuryProfileCardView(
    title: String,
    subtitle: String,
    category: CardCategory,
    rarity: CardRarity,
    seasonTag: String,
    editionStamp: String,
    accentHex: String,
    secondaryHex: String,
    emblemKey: String,
    profile: AthleteProfile,
    ownerUid: String,
    strings: ProfileCardsStrings,
    serialText: String? = null,
    verificationId: String? = null,
    ownershipStatus: CardOwnershipStatus = CardOwnershipStatus.ACTIVE,
    isPinned: Boolean = false,
    testTag: String = "luxury_profile_card",
    modifier: Modifier = Modifier
) {
    val accent = remember(accentHex) { parseCardHexColor(accentHex, CardOrange) }
    val secondary = remember(secondaryHex) { parseCardHexColor(secondaryHex, StadiumGoldBright) }
    val rStyle = remember(rarity, accent) { cardRarityStyle(rarity, accent) }
    val svStrings = remember(strings.language) { socialVaultStringsFor(strings.language) }
    val cosmeticTitleEnum = remember(profile.cosmeticTitle) { CosmeticTitle.fromKey(profile.cosmeticTitle) }

    // Touch-only single-shot metallic sheen (zero continuous background animation)
    val sheenProgress = remember { Animatable(-0.5f) }
    val scope = rememberCoroutineScope()
    val triggerSheen: () -> Unit = {
        scope.launch {
            sheenProgress.snapTo(-0.4f)
            sheenProgress.animateTo(
                targetValue = 1.45f,
                animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing)
            )
            sheenProgress.snapTo(-0.5f)
        }
    }

    val liveStats = remember(profile.best100m, profile.best200m, profile.best400m, profile.bestLongJump, profile.specialty) {
        buildList {
            profile.best100m?.takeIf { it.isNotBlank() }?.let { add("100m" to it) }
            profile.best200m?.takeIf { it.isNotBlank() }?.let { add("200m" to it) }
            profile.best400m?.takeIf { it.isNotBlank() }?.let { add("400m" to it) }
            profile.bestLongJump?.takeIf { it.isNotBlank() }?.let { add("LJ" to it) }
            if (isEmpty() && profile.specialty.isNotBlank()) add("Track" to profile.specialty)
        }.take(3)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CardSurfaceDark,
        border = BorderStroke(
            width = if (rarity == CardRarity.SEASONAL_LIMITED || isPinned) 1.6.dp else 1.1.dp,
            color = if (ownershipStatus == CardOwnershipStatus.ACTIVE) rStyle.borderColor else HeartRed.copy(alpha = 0.55f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = triggerSheen)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF141821),
                            CardSurfaceDark,
                            accent.copy(alpha = 0.14f)
                        )
                    )
                )
        ) {
            // Subtle geometric diagonal track stripe + touch-only light sheen
            Canvas(modifier = Modifier.matchParentSize()) {
                // Static crisp accent hairline corner
                drawLine(
                    color = secondary.copy(alpha = 0.18f),
                    start = Offset(size.width * 0.65f, 0f),
                    end = Offset(size.width, size.height * 0.58f),
                    strokeWidth = 2.dp.toPx()
                )
                val p = sheenProgress.value
                if (p > -0.45f && p < 1.44f) {
                    val bandWidth = size.width * 0.34f
                    val startX = size.width * p - bandWidth
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                rStyle.sheenColor,
                                Color.White.copy(alpha = 0.22f),
                                Color.Transparent
                            ),
                            start = Offset(startX, 0f),
                            end = Offset(startX + bandWidth, size.height)
                        )
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Top row: Rarity badge + Category + Pinned/Status pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = rStyle.badgeBg,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = strings.rarityLabel(rarity),
                                style = MaterialTheme.typography.labelSmall,
                                color = rStyle.badgeText,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Surface(
                            color = Color.White.copy(alpha = 0.06f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = strings.categoryLabel(category),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFCBD5E1),
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (isPinned && ownershipStatus == CardOwnershipStatus.ACTIVE) {
                            Surface(
                                color = CardOrange.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.PushPin,
                                        contentDescription = null,
                                        tint = CardOrange,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = strings.pinnedBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CardOrange,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // Emblem medallion
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(accent.copy(alpha = 0.34f), accent.copy(alpha = 0.08f))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = cardEmblemIcon(emblemKey),
                            contentDescription = null,
                            tint = secondary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                // Card Title & Subtitle
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFB3BCCB),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Live Profile Identity Binding Strip
                Surface(
                    color = Color.Black.copy(alpha = 0.28f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.07f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile.safePublicDisplayName("JLSN Athlete"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "@${profile.safePublicHandle("jlsn")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF94A3B8),
                                    maxLines = 1
                                )
                            }
                            if (cosmeticTitleEnum != CosmeticTitle.NONE) {
                                Surface(
                                    color = StadiumGoldBright.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "✦ ${svStrings.cosmeticTitleLabel(cosmeticTitleEnum)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StadiumGoldBright,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        if (liveStats.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                liveStats.forEach { (label, value) ->
                                    Surface(
                                        color = accent.copy(alpha = 0.12f),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF94A3B8)
                                            )
                                            Text(
                                                text = value,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom metadata strip: Profile ID, Edition Stamp, Serial, Verification ID
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${strings.profileIdLabel}: ${ProfileCardsPolicy.shortProfileId(ownerUid)} • $seasonTag • $editionStamp",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = Color(0xFF94A3B8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (!serialText.isNullOrBlank()) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = serialText,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            fontWeight = FontWeight.ExtraBold,
                            color = secondary
                        )
                    }
                }

                if (!verificationId.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Filled.Verified,
                            contentDescription = null,
                            tint = secondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = verificationId,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = Color(0xFFCBD5E1)
                        )
                    }
                }
            }

            // Frozen / Revoked status veil
            if (ownershipStatus != CardOwnershipStatus.ACTIVE) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Color.Black.copy(alpha = 0.56f)),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = HeartRed.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, HeartRed.copy(alpha = 0.8f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                            Text(
                                text = strings.statusLabel(ownershipStatus),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LuxuryCatalogCardView(
    item: ProfileCardCatalogItem,
    profile: AthleteProfile,
    ownerUid: String,
    strings: ProfileCardsStrings,
    modifier: Modifier = Modifier
) {
    LuxuryProfileCardView(
        title = item.title,
        subtitle = item.subtitle,
        category = item.categoryEnum,
        rarity = item.rarityEnum,
        seasonTag = item.seasonTag,
        editionStamp = item.editionStamp,
        accentHex = item.accentHex,
        secondaryHex = item.secondaryHex,
        emblemKey = item.emblemKey,
        profile = profile,
        ownerUid = ownerUid,
        strings = strings,
        testTag = "catalog_card_${item.id}",
        modifier = modifier
    )
}

@Composable
fun LuxuryOwnedCardView(
    owned: UserOwnedCard,
    profile: AthleteProfile,
    strings: ProfileCardsStrings,
    modifier: Modifier = Modifier
) {
    LuxuryProfileCardView(
        title = owned.cardTitle,
        subtitle = owned.cardSubtitle,
        category = owned.categoryEnum,
        rarity = owned.rarityEnum,
        seasonTag = owned.seasonTag,
        editionStamp = owned.editionStamp,
        accentHex = owned.accentHex,
        secondaryHex = owned.secondaryHex,
        emblemKey = owned.emblemKey,
        profile = profile,
        ownerUid = owned.ownerUid,
        strings = strings,
        serialText = owned.formattedSerial,
        verificationId = owned.verificationId,
        ownershipStatus = owned.statusEnum,
        isPinned = owned.isPinned,
        testTag = "owned_card_${owned.cardId}",
        modifier = modifier
    )
}

/**
 * Compact pinned card banner displayed inside ProfileScreen and MemberProfileScreen.
 * Syncs stats live to [profile], with a touch-only shimmer on tap.
 */
@Composable
fun PinnedProfileCardBanner(
    card: UserOwnedCard,
    profile: AthleteProfile,
    strings: ProfileCardsStrings,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = remember(card.accentHex) { parseCardHexColor(card.accentHex, CardOrange) }
    val secondary = remember(card.secondaryHex) { parseCardHexColor(card.secondaryHex, StadiumGoldBright) }
    val rStyle = remember(card.rarityEnum, accent) { cardRarityStyle(card.rarityEnum, accent) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CardSurfaceDark,
        border = BorderStroke(1.1.dp, rStyle.borderColor),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("pinned_profile_card_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF141821), accent.copy(alpha = 0.16f))
                    )
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = cardEmblemIcon(card.emblemKey),
                    contentDescription = null,
                    tint = secondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = card.cardTitle,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(color = rStyle.badgeBg, shape = RoundedCornerShape(999.dp)) {
                        Text(
                            text = strings.rarityLabel(card.rarityEnum),
                            style = MaterialTheme.typography.labelSmall,
                            color = rStyle.badgeText,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
                val liveStat = profile.best100m?.takeIf { it.isNotBlank() }?.let { "100m: $it" }
                    ?: profile.best200m?.takeIf { it.isNotBlank() }?.let { "200m: $it" }
                    ?: profile.specialty.takeIf { it.isNotBlank() }
                val meta = listOfNotNull(
                    card.formattedSerial,
                    card.verificationId.takeIf { it.isNotBlank() },
                    liveStat
                ).joinToString(" • ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = Color(0xFFB3BCCB),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Filled.Verified,
                contentDescription = strings.pinnedBadge,
                tint = secondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
