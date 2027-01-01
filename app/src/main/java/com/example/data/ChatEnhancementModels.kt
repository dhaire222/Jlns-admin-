package com.example.data

import android.os.Build
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight, Firestore-safe quote/reply reference embedded inside messages.
 *
 * Security / Rules note:
 * `conversations/{conversationId}/messages` and `team_chat` enforce strict `hasOnly(...)`
 * field lists in `firestore.rules`. Encoding `replyTo` as a validated header inside `text`
 * keeps full cross-device real-time reply syncing without weakening or altering server rules.
 */
data class MessageReplyRef(
    val messageId: String,
    val senderId: String,
    val senderName: String,
    val type: String = "text", // text | voice | photo | reel | song
    val previewText: String = ""
)

data class DecodedMessageWithReply(
    val replyTo: MessageReplyRef?,
    val bodyText: String
)

object ReplyMessageCodec {
    private const val PREFIX = "[[JLSN_REPLY:"
    private const val SUFFIX = "]]"
    private const val MAX_PREVIEW_LEN = 80
    private const val MAX_TOTAL_TEXT_DM = 600
    private const val MAX_TOTAL_TEXT_TEAM = 300

    fun encode(replyTo: MessageReplyRef?, bodyText: String, maxTotalLength: Int = MAX_TOTAL_TEXT_DM): String {
        val cleanBody = bodyText.trim()
        if (replyTo == null || replyTo.messageId.isBlank()) {
            return cleanBody.take(maxTotalLength)
        }
        val json = JSONObject().apply {
            put("m", replyTo.messageId.take(64))
            put("s", replyTo.senderId.take(64))
            put("n", replyTo.senderName.trim().ifBlank { "JLSN" }.take(32))
            put("t", replyTo.type.trim().lowercase().ifBlank { "text" }.take(12))
            put("p", replyTo.previewText.replace("\n", " ").trim().take(MAX_PREVIEW_LEN))
        }
        val encoded = Base64.encodeToString(
            json.toString().toByteArray(Charsets.UTF_8),
            Base64.NO_WRAP or Base64.URL_SAFE
        )
        val header = "$PREFIX$encoded$SUFFIX\n"
        val remaining = (maxTotalLength - header.length).coerceAtLeast(1)
        val boundedBody = if (cleanBody.length <= remaining) cleanBody else cleanBody.take(remaining)
        return if (header.length + cleanBody.length > maxTotalLength && cleanBody.length > remaining && header.length >= maxTotalLength) {
            // Extreme fallback for very small limits: trim preview first
            val compactJson = JSONObject().apply {
                put("m", replyTo.messageId.take(40))
                put("s", replyTo.senderId.take(40))
                put("n", replyTo.senderName.trim().take(18))
                put("t", replyTo.type.take(8))
                put("p", replyTo.previewText.replace("\n", " ").trim().take(24))
            }
            val compactB64 = Base64.encodeToString(
                compactJson.toString().toByteArray(Charsets.UTF_8),
                Base64.NO_WRAP or Base64.URL_SAFE
            )
            val compactHeader = "$PREFIX$compactB64$SUFFIX\n"
            val r = (maxTotalLength - compactHeader.length).coerceAtLeast(1)
            compactHeader + cleanBody.take(r)
        } else {
            header + boundedBody
        }
    }

    fun decode(rawText: String): DecodedMessageWithReply {
        if (!rawText.startsWith(PREFIX)) {
            return DecodedMessageWithReply(replyTo = null, bodyText = rawText)
        }
        val endIdx = rawText.indexOf(SUFFIX)
        if (endIdx <= PREFIX.length) {
            return DecodedMessageWithReply(replyTo = null, bodyText = rawText)
        }
        val payload = rawText.substring(PREFIX.length, endIdx)
        val after = rawText.substring(endIdx + SUFFIX.length).removePrefix("\n")
        return try {
            val decodedBytes = Base64.decode(payload, Base64.NO_WRAP or Base64.URL_SAFE)
            val json = JSONObject(String(decodedBytes, Charsets.UTF_8))
            val messageId = json.optString("m").trim()
            if (messageId.isBlank()) {
                DecodedMessageWithReply(replyTo = null, bodyText = rawText)
            } else {
                DecodedMessageWithReply(
                    replyTo = MessageReplyRef(
                        messageId = messageId,
                        senderId = json.optString("s"),
                        senderName = json.optString("n").ifBlank { "JLSN" },
                        type = json.optString("t").ifBlank { "text" },
                        previewText = json.optString("p")
                    ),
                    bodyText = after
                )
            }
        } catch (_: Exception) {
            DecodedMessageWithReply(replyTo = null, bodyText = rawText)
        }
    }

    fun previewBodyForMessage(rawText: String, messageType: String, reelCaption: String? = null): Pair<String, String> {
        val body = decode(rawText).bodyText.trim()
        return when {
            messageType.equals("reel", ignoreCase = true) -> {
                "reel" to (reelCaption?.takeIf { it.isNotBlank() } ?: body).take(MAX_PREVIEW_LEN)
            }
            messageType.equals("audio", ignoreCase = true) -> {
                "voice" to body.ifBlank { "🎤 Voice" }.take(MAX_PREVIEW_LEN)
            }
            messageType.equals("image", ignoreCase = true) -> {
                "photo" to body.ifBlank { "📷 Photo" }.take(MAX_PREVIEW_LEN)
            }
            messageType.equals("camera_image", ignoreCase = true) -> {
                "photo" to body.ifBlank { "📸 Camera photo" }.take(MAX_PREVIEW_LEN)
            }
            VoiceNotePolicy.parseVoiceDurationSec(body) != null -> {
                val sec = VoiceNotePolicy.parseVoiceDurationSec(body) ?: 0
                "voice" to "🎤 ${sec}s"
            }
            VoiceNotePolicy.parseSongMessage(body) != null -> {
                val song = VoiceNotePolicy.parseSongMessage(body)
                "song" to "♪ ${song?.trackTitle.orEmpty()}".trim().take(MAX_PREVIEW_LEN)
            }
            body.startsWith("[JLNS_MEDIA:") -> {
                "photo" to body.substringAfter("]").trim().ifBlank { "Photo" }.take(MAX_PREVIEW_LEN)
            }
            else -> "text" to body.replace("\n", " ").take(MAX_PREVIEW_LEN)
        }
    }

    fun maxTeamLimit(): Int = MAX_TOTAL_TEXT_TEAM
}

data class PinnedMessageRef(
    val chatKey: String,
    val messageId: String,
    val senderName: String,
    val previewText: String,
    val pinnedByUid: String = "",
    val pinnedAtMs: Long = System.currentTimeMillis()
)

enum class MuteDurationOption(val key: String, val durationMs: Long) {
    HOUR_1("1H", 3_600_000L),
    HOUR_8("8H", 28_800_000L),
    HOUR_24("24H", 86_400_000L),
    DAYS_7("7D", 604_800_000L),
    FOREVER("FOREVER", -1L)
}

data class RegisteredDeviceSession(
    val sessionId: String,
    val deviceName: String,
    val lastActiveMs: Long,
    val isCurrent: Boolean
)

object ChatStickyCodec {
    const val TEAM_CHAT_PIN_KEY = "__team_chat__"
    const val TEAM_CHAT_MUTE_KEY = "__team_chat__"

    fun currentDeviceLabel(): String {
        val mfg = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() }
        val model = Build.MODEL.orEmpty()
        return "$mfg $model".trim().ifBlank { "Android Device" }
    }

    fun isMutedNow(mutedUntilMap: Map<String, Long>, chatKey: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val until = mutedUntilMap[chatKey] ?: return false
        return until == -1L || until > nowMs
    }

    fun encodeMuteMap(map: Map<String, Long>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> if (k.isNotBlank() && v != 0L) obj.put(k, v) }
        return obj.toString()
    }

    fun decodeMuteMap(raw: String): Map<String, Long> {
        if (raw.isBlank()) return emptyMap()
        return try {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { key ->
                    val v = obj.optLong(key, 0L)
                    if (v != 0L) put(key, v)
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun encodePinnedMap(map: Map<String, PinnedMessageRef>): String {
        val obj = JSONObject()
        map.forEach { (chatKey, ref) ->
            if (chatKey.isNotBlank() && ref.messageId.isNotBlank()) {
                obj.put(
                    chatKey,
                    JSONObject().apply {
                        put("mid", ref.messageId)
                        put("sn", ref.senderName.take(40))
                        put("pv", ref.previewText.take(100))
                        put("by", ref.pinnedByUid.take(64))
                        put("at", ref.pinnedAtMs)
                    }
                )
            }
        }
        return obj.toString()
    }

    fun decodePinnedMap(raw: String): Map<String, PinnedMessageRef> {
        if (raw.isBlank()) return emptyMap()
        return try {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { chatKey ->
                    val inner = obj.optJSONObject(chatKey) ?: return@forEach
                    val mid = inner.optString("mid")
                    if (mid.isNotBlank()) {
                        put(
                            chatKey,
                            PinnedMessageRef(
                                chatKey = chatKey,
                                messageId = mid,
                                senderName = inner.optString("sn"),
                                previewText = inner.optString("pv"),
                                pinnedByUid = inner.optString("by"),
                                pinnedAtMs = inner.optLong("at", 0L)
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun encodeSessions(list: List<RegisteredDeviceSession>): String {
        val arr = JSONArray()
        list.take(12).forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.sessionId.take(48))
                    put("name", s.deviceName.take(64))
                    put("at", s.lastActiveMs)
                }
            )
        }
        return arr.toString()
    }

    fun decodeSessions(raw: String, currentSessionId: String): List<RegisteredDeviceSession> {
        val current = RegisteredDeviceSession(
            sessionId = currentSessionId,
            deviceName = currentDeviceLabel(),
            lastActiveMs = System.currentTimeMillis(),
            isCurrent = true
        )
        if (raw.isBlank()) return listOf(current)
        return try {
            val arr = JSONArray(raw)
            val parsed = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").trim()
                    if (id.isBlank()) continue
                    add(
                        RegisteredDeviceSession(
                            sessionId = id,
                            deviceName = o.optString("name").ifBlank { "Android Device" },
                            lastActiveMs = o.optLong("at", System.currentTimeMillis()),
                            isCurrent = id == currentSessionId
                        )
                    )
                }
            }
            if (parsed.any { it.sessionId == currentSessionId }) {
                parsed.sortedByDescending { if (it.isCurrent) Long.MAX_VALUE else it.lastActiveMs }
            } else {
                listOf(current) + parsed.sortedByDescending { it.lastActiveMs }
            }
        } catch (_: Exception) {
            listOf(current)
        }
    }
}

private val HASHTAG_REGEX = Regex("#([\\p{L}\\p{N}_]{2,30})")

fun extractHashtagsFromReels(reels: List<ReelItem>, maxCount: Int = 12): List<String> {
    val counts = linkedMapOf<String, Int>()
    reels.forEach { reel ->
        HASHTAG_REGEX.findAll(reel.caption).forEach { m ->
            val tag = "#${m.groupValues[1].lowercase()}"
            counts[tag] = (counts[tag] ?: 0) + 1
        }
        val discTag = reel.discipline.trim().lowercase().replace(" ", "_")
        if (discTag.isNotBlank()) {
            val h = "#$discTag"
            counts[h] = (counts[h] ?: 0) + 1
        }
    }
    return counts.entries.sortedByDescending { it.value }.take(maxCount).map { it.key }
}

fun filterReelsByQuery(
    reels: List<ReelItem>,
    query: String,
    blockedUids: Set<String> = emptySet()
): List<ReelItem> {
    val unblocked = if (blockedUids.isEmpty()) reels else reels.filter { !blockedUids.contains(it.resolvedAuthorUid) }
    val q = query.trim().lowercase()
    if (q.isBlank()) return unblocked
    val normalizedTag = q.removePrefix("#")
    return unblocked.filter { reel ->
        val captionLow = reel.caption.lowercase()
        val authorLow = reel.authorName.lowercase()
        val discLow = reel.discipline.lowercase()
        if (q.startsWith("#")) {
            captionLow.contains("#$normalizedTag") || discLow.replace(" ", "_").contains(normalizedTag)
        } else {
            captionLow.contains(q) || authorLow.contains(q) || discLow.contains(q)
        }
    }
}

/**
 * Strictly determines whether the current user is an Athlete account eligible to see
 * the shareable Personal Records card. Non-athletes (plain Members) must NOT see it.
 */
fun isEligibleAthleteForPrCard(role: JlsnRole, profile: AthleteProfile): Boolean {
    if (role == JlsnRole.ATHLETE) return true
    val storedRole = profile.role.trim().uppercase()
    return storedRole == "ATHLETE"
}
