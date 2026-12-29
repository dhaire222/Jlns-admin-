package com.example.data

import androidx.annotation.Keep
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties

/**
 * JLNS ++ subscription plans purchasable manually with internal JL coins only
 * (zero real money). Prices are stored in `system_config/jlsn` and editable
 * strictly by `jlns-admin` (`daiaareziouk86@gmail.com`).
 */
enum class JlnsPlusPlan(
    val id: String,
    val days: Long,
    val defaultPriceJl: Long
) {
    DAYS_7("jlns_plus_7d", 7L, 250L),
    DAYS_30("jlns_plus_30d", 30L, 800L),
    DAYS_90("jlns_plus_90d", 90L, 2000L);

    companion object {
        fun fromId(id: String?): JlnsPlusPlan? = entries.firstOrNull { it.id == id }
    }
}

/**
 * Lightweight font style choices for JLNS ++ Stories, Profile Bio, and Chat bubbles.
 * Uses built-in system FontFamily presets to stay fast and zero-download on mid/low-end phones.
 */
enum class JlnsPlusFontStyle(
    val key: String,
    val fontFamily: FontFamily,
    val fontWeight: FontWeight = FontWeight.Normal,
    val fontStyle: FontStyle = FontStyle.Normal
) {
    DEFAULT("DEFAULT", FontFamily.Default, FontWeight.Normal, FontStyle.Normal),
    SERIF("SERIF", FontFamily.Serif, FontWeight.Medium, FontStyle.Normal),
    MONO("MONO", FontFamily.Monospace, FontWeight.Medium, FontStyle.Normal),
    CURSIVE("CURSIVE", FontFamily.Cursive, FontWeight.SemiBold, FontStyle.Normal),
    ITALIC("ITALIC", FontFamily.Serif, FontWeight.Normal, FontStyle.Italic),
    BOLD("BOLD", FontFamily.SansSerif, FontWeight.ExtraBold, FontStyle.Normal);

    companion object {
        fun fromKey(key: String?): JlnsPlusFontStyle =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: DEFAULT
    }
}

/**
 * Alternate launcher icon aliases registered in AndroidManifest.xml.
 */
enum class JlnsPlusAppIcon(
    val key: String,
    val aliasClassName: String
) {
    DEFAULT("DEFAULT", "com.example.LauncherDefault"),
    GOLD("GOLD", "com.example.LauncherGold"),
    EMBER("EMBER", "com.example.LauncherEmber");

    companion object {
        fun fromKey(key: String?): JlnsPlusAppIcon =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: DEFAULT
    }
}

/**
 * Firestore document under `stories/{storyId}/viewers/{viewerUid}`.
 * Never written when the viewer has Ghost Story View enabled.
 */
@Keep
@IgnoreExtraProperties
data class StoryViewerEntry(
    val viewerUid: String = "",
    val username: String = "",
    val fullName: String = "",
    val avatarUrl: String? = null,
    val watchedAt: Timestamp? = null,
    val rewatchCount: Long = 1L,
    val superLiked: Boolean = false
)

/**
 * Lightweight in-app alert emitted when a selected user watches the owner's story.
 */
data class JlnsPlusWatchAlert(
    val storyId: String,
    val watcherName: String,
    val watcherUid: String,
    val timestampMs: Long
)

/**
 * Server-aligned check: JLNS ++ is active strictly when not frozen and
 * `jlnsPlusExpiresAt` is in the future. Grants ZERO admin or moderator privileges.
 */
fun isJlnsPlusActive(
    expiresAtMs: Long,
    frozen: Boolean,
    nowMs: Long = System.currentTimeMillis()
): Boolean = !frozen && expiresAtMs > nowMs

fun remainingJlnsPlusDays(
    expiresAtMs: Long,
    nowMs: Long = System.currentTimeMillis()
): Long {
    val diff = expiresAtMs - nowMs
    if (diff <= 0L) return 0L
    return ((diff + 86_399_999L) / 86_400_000L).coerceAtLeast(1L)
}

const val MAX_PINNED_POSTS = 6
