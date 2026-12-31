package com.example.data

import androidx.annotation.Keep
import java.util.Calendar
import java.util.UUID

/**
 * Strict check identifying the exclusive Super Admin (`jlns-admin`) account as a target.
 * Direct social requests, follow requests, challenges, calls, and unlimited DMs to `jlns-admin`
 * are strictly blocked across UI and repositories.
 */
fun isJlnsAdminTarget(
    profile: AthleteProfile?,
    targetUid: String = profile?.userId?.ifBlank { profile.id }.orEmpty(),
    adminUids: Set<String> = emptySet()
): Boolean {
    if (targetUid == SuperAdminPolicy.SUPER_ADMIN_UID) return true
    if (adminUids.contains(targetUid)) return true
    if (profile != null) {
        if (SuperAdminPolicy.isSuperAdminEmail(profile.email)) return true
        if (profile.handle.equals("jlns-admin", ignoreCase = true)) return true
        if (JlsnRole.fromKey(profile.role) == JlsnRole.ADMIN) return true
    }
    return false
}

/**
 * Evaluates temporary perks strictly against expiry time WITHOUT clearing saved DataStore prefs.
 * When a subscription or VIP expires (`expiresAt <= nowMs`), temporary toggles immediately
 * evaluate to false in the UI/runtime while remaining persisted for automatic restore on renewal.
 */
data class EffectiveTemporaryPerks(
    val jlnsPlusActive: Boolean,
    val vipActive: Boolean,
    val ghostStoryEffective: Boolean,
    val ghostChatEffective: Boolean,
    val flexibleNoteDurationHours: Int,
    val vipFrameEffective: Boolean,
    val customChatFontEffective: String,
    val customStoryFontEffective: String = "DEFAULT",
    val customBioFontEffective: String = "DEFAULT",
    val priorityBoostEffective: Boolean = false,
    val expiredNoticeNeeded: Boolean
)

fun resolveEffectiveTemporaryPerks(
    jlnsPlusExpiresAtMs: Long,
    jlnsPlusFrozen: Boolean,
    profile: AthleteProfile,
    savedGhostStory: Boolean,
    savedGhostChat: Boolean,
    savedChatFont: String,
    savedStoryFont: String = "DEFAULT",
    savedBioFont: String = "DEFAULT",
    nowMs: Long = System.currentTimeMillis()
): EffectiveTemporaryPerks {
    val jpActive = isJlnsPlusActive(jlnsPlusExpiresAtMs, jlnsPlusFrozen, nowMs)
    val vipActive = profile.isVipCurrentlyActive(nowMs)
    val anyActive = jpActive || vipActive
    val jpExpired = jlnsPlusExpiresAtMs > 0L && jlnsPlusExpiresAtMs <= nowMs
    val vipExpMs = profile.vipExpiresAt?.toDate()?.time ?: 0L
    val vipExpired = VipGrantType.fromKey(profile.vipGrantType) == VipGrantType.TEMPORARY &&
        vipExpMs > 0L && vipExpMs <= nowMs
    return EffectiveTemporaryPerks(
        jlnsPlusActive = jpActive,
        vipActive = vipActive,
        ghostStoryEffective = jpActive && savedGhostStory,
        ghostChatEffective = jpActive && savedGhostChat,
        flexibleNoteDurationHours = if (vipActive) 48 else 24,
        vipFrameEffective = vipActive,
        customChatFontEffective = if (jpActive) savedChatFont else "DEFAULT",
        customStoryFontEffective = if (jpActive) savedStoryFont else "DEFAULT",
        customBioFontEffective = if (jpActive) savedBioFont else "DEFAULT",
        priorityBoostEffective = jpActive,
        expiredNoticeNeeded = (jpExpired || vipExpired) && !anyActive
    )
}

/**
 * Deterministic Team GUID (`01`..`99` + short account ID) strictly visible ONLY to
 * athlete, coach, team manager, and `jlns-admin` — never exposed to `member`.
 */
fun canSeeTeamGuid(role: JlsnRole): Boolean = role != JlsnRole.MEMBER

fun formatTeamGuid(profile: AthleteProfile): String {
    val uid = profile.userId.ifBlank { profile.id }.ifBlank { "0000" }
    val num = (kotlin.math.abs(uid.hashCode()) % 99) + 1
    val twoDigit = num.toString().padStart(2, '0')
    val shortId = uid.filter { it.isLetterOrDigit() }.take(6).uppercase().ifBlank { "JLSN" }
    return "GUID-$twoDigit-$shortId"
}

/**
 * Dual streak display helper respecting Fri/Sat rest days for athletes without altering
 * server streak logic or `firestore.rules`.
 */
fun isAthleteRestDay(nowMs: Long = System.currentTimeMillis()): Boolean {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
    val dow = cal.get(Calendar.DAY_OF_WEEK)
    return dow == Calendar.FRIDAY || dow == Calendar.SATURDAY
}

/**
 * Supported external artist song providers (lightweight metadata reference only;
 * no copyrighted audio files are downloaded or stored).
 */
enum class ExternalSongProvider(val key: String, val label: String) {
    SPOTIFY("SPOTIFY", "Spotify"),
    YOUTUBE_MUSIC("YOUTUBE_MUSIC", "YouTube Music");

    companion object {
        fun fromKey(raw: String?): ExternalSongProvider =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: SPOTIFY
    }
}

@Keep
data class ExternalSongRef(
    val provider: String = ExternalSongProvider.SPOTIFY.key,
    val trackTitle: String = "",
    val artistName: String = "",
    val externalUrl: String = "",
    val thumbnailUrl: String = "",
    val startSec: Int = 0
) {
    fun isValid(): Boolean =
        trackTitle.isNotBlank() &&
            artistName.isNotBlank() &&
            isSafeExternalSongUrl(externalUrl) &&
            startSec in 0..600
}

fun isSafeExternalSongUrl(raw: String): Boolean {
    val url = raw.trim()
    if (!url.startsWith("https://", ignoreCase = true)) return false
    val host = url.removePrefix("https://").removePrefix("HTTPS://").substringBefore('/').lowercase()
    return host == "open.spotify.com" ||
        host == "spotify.link" ||
        host == "music.youtube.com" ||
        host == "www.youtube.com" ||
        host == "youtube.com" ||
        host == "youtu.be"
}

/**
 * Lightweight Story-Style Note shown in the Feed stories bar & top of Full Profile.
 * Persisted stickily locally so notes survive restarts/tab switches with zero Firestore rule drift.
 */
@Keep
data class StoryNote(
    val id: String = UUID.randomUUID().toString().take(10),
    val authorUid: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorRole: String = JlsnRole.MEMBER.key,
    val text: String = "",
    val moodEmoji: String = "",
    val song: ExternalSongRef? = null,
    val closeFriendsOnly: Boolean = false,
    val durationHours: Int = 24,
    val createdAtMs: Long = System.currentTimeMillis(),
    val expiresAtMs: Long = System.currentTimeMillis() + 24L * 3_600_000L
) {
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean = expiresAtMs <= nowMs
}

/**
 * Hard 60-second voice message policy enforced at recorder, UI, validation, and serialization layers.
 */
object VoiceNotePolicy {
    const val MAX_VOICE_DURATION_SEC = 60
    private const val VOICE_PREFIX = "[JLNS_VOICE:"
    private const val VOICE_SUFFIX = "]"
    private const val SONG_PREFIX = "[JLNS_SONG:"
    private const val SONG_SUFFIX = "]"

    fun validateDurationSec(durationSec: Int): Int =
        durationSec.coerceIn(1, MAX_VOICE_DURATION_SEC)

    fun isDurationAllowed(durationSec: Int): Boolean =
        durationSec in 1..MAX_VOICE_DURATION_SEC

    fun formatTimer(seconds: Int): String {
        val safe = seconds.coerceIn(0, MAX_VOICE_DURATION_SEC)
        val m = safe / 60
        val s = safe % 60
        return "${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
    }

    /** Encodes validated voice note reference safely within Firestore's 600-char `text` field. */
    fun encodeVoiceMessage(durationSec: Int, caption: String = ""): String {
        require(isDurationAllowed(durationSec)) { "VOICE_DURATION_EXCEEDS_60S" }
        val cleanCap = caption.trim().take(120)
        return if (cleanCap.isBlank()) {
            "$VOICE_PREFIX${durationSec}s$VOICE_SUFFIX"
        } else {
            "$VOICE_PREFIX${durationSec}s$VOICE_SUFFIX $cleanCap"
        }
    }

    fun parseVoiceDurationSec(text: String): Int? {
        if (!text.startsWith(VOICE_PREFIX)) return null
        val end = text.indexOf(VOICE_SUFFIX)
        if (end <= VOICE_PREFIX.length) return null
        val raw = text.substring(VOICE_PREFIX.length, end).removeSuffix("s").trim()
        val parsed = raw.toIntOrNull() ?: return null
        return parsed.takeIf { isDurationAllowed(it) }
    }

    fun stripVoiceTag(text: String): String {
        if (!text.startsWith(VOICE_PREFIX)) return text
        val end = text.indexOf(VOICE_SUFFIX)
        if (end < 0) return text
        return text.substring(end + 1).trim()
    }

    /** Encodes validated external song reference within Firestore's 600-char `text` field. */
    fun encodeSongMessage(song: ExternalSongRef): String {
        val safeTitle = song.trackTitle.replace("|", " ").trim().take(60)
        val safeArtist = song.artistName.replace("|", " ").trim().take(50)
        val safeUrl = song.externalUrl.replace("|", "").trim().take(240)
        val safeStart = song.startSec.coerceIn(0, 600)
        return "$SONG_PREFIX${song.provider}|$safeTitle|$safeArtist|$safeUrl|$safeStart$SONG_SUFFIX"
    }

    fun parseSongMessage(text: String): ExternalSongRef? {
        if (!text.startsWith(SONG_PREFIX)) return null
        val end = text.indexOf(SONG_SUFFIX)
        if (end <= SONG_PREFIX.length) return null
        val parts = text.substring(SONG_PREFIX.length, end).split("|")
        if (parts.size < 4) return null
        val song = ExternalSongRef(
            provider = ExternalSongProvider.fromKey(parts[0]).key,
            trackTitle = parts[1],
            artistName = parts[2],
            externalUrl = parts[3],
            startSec = parts.getOrNull(4)?.toIntOrNull()?.coerceIn(0, 600) ?: 0
        )
        return song.takeIf { it.isValid() }
    }
}

/**
 * Lightweight dark/orange/teal internal chat wallpaper presets (zero heavy blur).
 */
enum class ChatWallpaperPreset(
    val key: String,
    val topHex: Long,
    val bottomHex: Long,
    val requiresOwnedOrVip: Boolean = false
) {
    DEFAULT("DEFAULT", 0xFF0E1117L, 0xFF0E1117L, false),
    OBSIDIAN_GOLD("OBSIDIAN_GOLD", 0xFF1A1508L, 0xFF0C0E13L, false),
    TRACK_EMBER("TRACK_EMBER", 0xFF231109L, 0xFF0D0F14L, false),
    NIGHT_TEAL("NIGHT_TEAL", 0xFF0A1D1BL, 0xFF0B0E14L, true),
    ROYAL_SLATE("ROYAL_SLATE", 0xFF161926L, 0xFF090B10L, true);

    companion object {
        fun fromKey(raw: String?): ChatWallpaperPreset =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: DEFAULT
    }
}

enum class MediaQualityPreset(val key: String, val maxDimPx: Int, val jpegQuality: Int) {
    DATA_SAVER("DATA_SAVER", 720, 62),
    STANDARD("STANDARD", 1080, 76),
    HD("HD", 1440, 86);

    companion object {
        fun fromKey(raw: String?): MediaQualityPreset =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: STANDARD
    }
}

/**
 * Cumulative draw ticket section labels for the 4 platform draws.
 * Gifting tickets remains strictly exclusive to `jlns-admin`.
 */
enum class DrawSectionType(val key: String) {
    JOUR("jour"),
    FRIDAY("friday"),
    WIN_LOSS("win_loss"),
    RARE_TOKEN("rare_token")
}

/**
 * Minimal serialization helpers for persisting sticky Story Notes & per-chat wallpapers
 * in DataStore without pulling in extra dependencies.
 */
object StickyStoreCodec {
    private const val ENTRY_SEP = "\n~\n"
    private const val FIELD_SEP = "\t|\t"

    fun encodeNotes(notes: List<StoryNote>): String =
        notes.take(40).joinToString(ENTRY_SEP) { n ->
            listOf(
                n.id,
                n.authorUid,
                n.authorName.replace(FIELD_SEP, " ").replace(ENTRY_SEP, " "),
                n.authorHandle.replace(FIELD_SEP, " ").replace(ENTRY_SEP, " "),
                n.authorRole,
                n.text.replace(FIELD_SEP, " ").replace(ENTRY_SEP, " "),
                n.moodEmoji.replace(FIELD_SEP, " "),
                if (n.closeFriendsOnly) "1" else "0",
                n.durationHours.toString(),
                n.createdAtMs.toString(),
                n.expiresAtMs.toString(),
                n.song?.provider.orEmpty(),
                n.song?.trackTitle?.replace(FIELD_SEP, " ").orEmpty(),
                n.song?.artistName?.replace(FIELD_SEP, " ").orEmpty(),
                n.song?.externalUrl?.replace(FIELD_SEP, " ").orEmpty(),
                n.song?.startSec?.toString() ?: "0"
            ).joinToString(FIELD_SEP)
        }

    fun decodeNotes(raw: String): List<StoryNote> {
        if (raw.isBlank()) return emptyList()
        return raw.split(ENTRY_SEP).mapNotNull { line ->
            val p = line.split(FIELD_SEP)
            if (p.size < 11) return@mapNotNull null
            val songTitle = p.getOrNull(12).orEmpty()
            val songUrl = p.getOrNull(14).orEmpty()
            val song = if (songTitle.isNotBlank() && isSafeExternalSongUrl(songUrl)) {
                ExternalSongRef(
                    provider = ExternalSongProvider.fromKey(p.getOrNull(11)).key,
                    trackTitle = songTitle,
                    artistName = p.getOrNull(13).orEmpty().ifBlank { "Artist" },
                    externalUrl = songUrl,
                    startSec = p.getOrNull(15)?.toIntOrNull()?.coerceIn(0, 600) ?: 0
                )
            } else null
            StoryNote(
                id = p[0],
                authorUid = p[1],
                authorName = p[2],
                authorHandle = p[3],
                authorRole = p[4],
                text = p[5],
                moodEmoji = p[6],
                closeFriendsOnly = p[7] == "1",
                durationHours = p[8].toIntOrNull() ?: 24,
                createdAtMs = p[9].toLongOrNull() ?: 0L,
                expiresAtMs = p[10].toLongOrNull() ?: 0L,
                song = song
            )
        }
    }

    fun encodeStringMap(map: Map<String, String>): String =
        map.entries.joinToString("\n") { "${it.key}=${it.value}" }

    fun decodeStringMap(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        return raw.lines().mapNotNull { line ->
            val idx = line.indexOf('=')
            if (idx <= 0) null else line.substring(0, idx) to line.substring(idx + 1)
        }.toMap()
    }
}
