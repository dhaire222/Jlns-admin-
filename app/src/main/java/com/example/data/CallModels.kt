package com.example.data

/**
 * Firestore signaling schema for `calls/{callId}`.
 *
 * Scopes supported:
 * - "direct": 1-to-1 call (`callerId`, `receiverId`)
 * - "group": multi-user call (`participants: [uid1, uid2, ...]`)
 * - "team": team-wide room call (`teamId`)
 *
 * Status lifecycle: ringing -> accepted -> rejected | ended | missed
 */
enum class CallScope(val wireValue: String) {
    DIRECT("direct"),
    GROUP("group"),
    TEAM("team");

    companion object {
        fun fromWire(value: String?): CallScope =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: DIRECT
    }
}

enum class CallSignalStatus(val wireValue: String) {
    RINGING("ringing"),
    ACCEPTED("accepted"),
    REJECTED("rejected"),
    ENDED("ended"),
    MISSED("missed");

    companion object {
        fun fromWire(value: String?): CallSignalStatus =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: RINGING
    }
}

data class CallSessionDoc(
    val callId: String = "",
    val scope: CallScope = CallScope.DIRECT,
    val type: CallMode = CallMode.AUDIO,
    val status: CallSignalStatus = CallSignalStatus.RINGING,
    val channelName: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val receiverId: String = "",
    val receiverName: String = "",
    val participants: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantStatus: Map<String, String> = emptyMap(),
    val teamId: String = "",
    val teamLabel: String = "",
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
    val endedAtMs: Long = 0L
) {
    fun isParticipantActive(uid: String): Boolean =
        participantStatus[uid]?.equals("joined", ignoreCase = true) == true ||
            participantStatus[uid]?.equals("accepted", ignoreCase = true) == true

    fun activeParticipantCount(): Int =
        participantStatus.values.count {
            it.equals("joined", ignoreCase = true) || it.equals("accepted", ignoreCase = true)
        }
}
