package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

enum class TrackDiscipline(val key: String) {
    SPRINT("SPRINT"),
    HURDLES("HURDLES"),
    RELAY("RELAY"),
    DISTANCE("DISTANCE"),
    JUMPS("JUMPS"),
    THROWS("THROWS"),
    TRAINING("TRAINING");

    companion object {
        fun fromKey(raw: String?): TrackDiscipline =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: TRAINING
    }
}

enum class AthleteGender(val key: String) {
    MALE("MALE"),
    FEMALE("FEMALE");

    companion object {
        fun fromKey(raw: String?): AthleteGender? =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) }
    }
}

enum class JlsnRole(val key: String) {
    ADMIN("jlns-admin"),
    MODERATOR("moderator"),
    TEAM_MANAGER("team_manager"),
    COACH("coach"),
    ATHLETE("athlete"),
    MEMBER("member");

    companion object {
        fun fromKey(raw: String?): JlsnRole = when (raw?.trim()?.lowercase()) {
            "jlns-admin", "admin" -> ADMIN
            "moderator" -> MODERATOR
            "team_manager", "team-manager" -> TEAM_MANAGER
            "coach" -> COACH
            "athlete" -> ATHLETE
            "member" -> MEMBER
            else -> MEMBER
        }
    }
}

enum class AccountStatus(val key: String) {
    ACTIVE("ACTIVE"),
    SUSPENDED("SUSPENDED"),
    REMOVED("REMOVED");

    companion object {
        fun fromKey(raw: String?): AccountStatus =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: ACTIVE
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class AthleteProfile(
    @DocumentId val id: String = "",
    val team: String = "JLSN",
    val userId: String = "",
    val displayName: String = "",
    val handle: String = "",
    val handleNormalized: String? = null,
    val bio: String = "",
    val specialty: String = "SPRINT",
    val avatarPreset: String = "flame",
    val avatarBase64: String? = null,
    val best100m: String? = null,
    val best200m: String? = null,
    val best400m: String? = null,
    val bestLongJump: String? = null,
    val postsCount: Long = 0L,
    val gender: String? = null,
    val birthDate: String? = null,
    val birthYear: Int? = null,
    val ageGroup: String? = null,
    val identityConfirmed: Boolean = false,
    @ServerTimestamp val identityConfirmedAt: Timestamp? = null,
    val accountStatus: String = "ACTIVE",
    val suspendedUntil: Timestamp? = null,
    val suspensionReason: String? = null,
    val verifiedBadge: Boolean = false,
    val warningsCount: Long = 0L,
    // RBAC, Verification, Overrides & Admin-Only VIP
    val email: String = "",
    val role: String = "member",
    val blueBadge: Boolean = false,
    @get:PropertyName("isVerified") @field:PropertyName("isVerified") val isVerified: Boolean = false,
    val profileVerificationStatus: String = "unverified",
    val featureOverrides: Map<String, Boolean> = emptyMap(),
    val vipStatus: String = "none",
    val vipGrantType: String? = null,
    val vipExpiresAt: Timestamp? = null,
    val vipReason: String? = null,
    // Social privacy & cosmetic title (ZERO admin/mod privileges)
    @get:PropertyName("isPrivateAccount") @field:PropertyName("isPrivateAccount") val isPrivateAccount: Boolean = false,
    val visitorLogEnabled: Boolean = true,
    val cosmeticTitle: String = "NONE",
    // Independent PRO-JL verification badge (strictly separate from the 5 account roles & ZERO admin/jlns-admin privileges)
    @get:PropertyName("isProJlVerified") @field:PropertyName("isProJlVerified") val isProJlVerified: Boolean = false,
    val proJlBadgeEnabled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Post(
    @DocumentId val id: String = "",
    val team: String = "JLSN",
    val authorUid: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorAvatarPreset: String = "flame",
    val authorSpecialty: String = "SPRINT",
    val caption: String = "",
    val discipline: String = "SPRINT",
    val location: String = "",
    val statLabel: String? = null,
    val mediaPreset: String = "sprint",
    val photoBase64: String? = null,
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val hidden: Boolean = false,
    val profileOnly: Boolean = false,
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Comment(
    @DocumentId val id: String = "",
    val team: String = "JLSN",
    val postId: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Story(
    @DocumentId val id: String = "",
    val team: String = "JLSN",
    val authorUid: String = "",
    val authorName: String = "",
    val authorAvatarPreset: String = "flame",
    val caption: String = "",
    val discipline: String = "SPRINT",
    val mediaPreset: String = "sprint",
    val photoBase64: String? = null,
    val likesCount: Long = 0L,
    val durationHours: Int = 24,
    val priorityBoost: Boolean = false,
    val highlightsOnly: Boolean = false,
    val audienceUids: List<String> = emptyList(),
    val fontStyle: String = "DEFAULT",
    val superLikesCount: Long = 0L,
    val watchAlertUid: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ClubEvent(
    @DocumentId val id: String = "",
    val team: String = "JLSN",
    val creatorUid: String = "",
    val creatorName: String = "",
    val title: String = "",
    val discipline: String = "TRAINING",
    val location: String = "",
    val dateLabel: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PostInteractionRef(
    @DocumentId val id: String = "",
    val userId: String = "",
    val postId: String = "",
    val folderId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedFolder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowRef(
    @DocumentId val id: String = "",
    val followerUid: String = "",
    val targetUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CoachVerification(
    @DocumentId val id: String = "",
    val team: String = "JLSN",
    val userId: String = "",
    val coachTitle: String = "",
    val licenseId: String = "",
    @ServerTimestamp val certifiedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CoachAnnouncement(
    @DocumentId val id: String = "",
    val team: String = "JLSN",
    val authorUid: String = "",
    val authorName: String = "",
    val title: String = "",
    val body: String = "",
    val priority: String = "NORMAL",
    val pinned: Boolean = false,
    @get:PropertyName("isOfficial") @field:PropertyName("isOfficial") val isOfficial: Boolean = false,
    val readCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TrainingPlan(
    @DocumentId val id: String = "",
    val team: String = "JLSN",
    val coachUid: String = "",
    val coachName: String = "",
    val title: String = "",
    val discipline: String = "SPRINT",
    val targetLabel: String = "",
    val workoutDetails: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val team: String = "JLSN",
    val participantUids: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val lastMessage: String = "",
    val lastSenderUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val participantUids: List<String> = emptyList(),
    val senderUid: String = "",
    val senderName: String = "",
    val text: String = "",
    val fontStyle: String? = null,
    val type: String = "text", // "text" | "reel"
    val reelId: String? = null,
    val videoUrl: String? = null,
    val thumbnailUrl: String? = null,
    val reelCaption: String? = null,
    val reelAuthorName: String? = null,
    val seenByUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CoachPrivateVerification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val coachPhotoBase64: String = "",
    val nationalIdPhotoBase64: String = "",
    @ServerTimestamp val submittedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TeamChatMessage(
    @DocumentId val id: String = "",
    val team: String = "JLSN",
    val senderUid: String = "",
    val senderName: String = "",
    val senderAvatarPreset: String = "flame",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class JoinRequest(
    @DocumentId val id: String = "",
    val team: String = "JLSN",
    val userId: String = "",
    val displayName: String = "",
    val specialty: String = "SPRINT",
    val note: String = "",
    val status: String = "PENDING",
    val reviewReason: String? = null,
    val reviewedByUid: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoleAssignment(
    @DocumentId val id: String = "",
    val team: String = "JLSN",
    val userId: String = "",
    val role: String = "MEMBER",
    val assignedByUid: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VerificationRequest(
    @DocumentId val id: String = "",
    val team: String = "JLSN",
    val userId: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val requestedRole: String = "COACH",
    val licenseId: String? = null,
    val note: String = "",
    val status: String = "pending",
    val reviewReason: String? = null,
    val reviewedByUid: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ModerationReport(
    @DocumentId val id: String = "",
    val team: String = "JLSN",
    val targetType: String = "POST",
    val targetId: String = "",
    val parentPostId: String? = null,
    val targetAuthorUid: String = "",
    val targetAuthorName: String = "",
    val targetPreview: String = "",
    val reporterUid: String = "",
    val reporterName: String = "",
    val reason: String = "",
    val status: String = "OPEN",
    val moderatorNote: String? = null,
    val handledByUid: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLogEntry(
    @DocumentId val id: String = "",
    val team: String = "JLSN",
    val actorUid: String = "",
    val actorName: String = "",
    val actorRole: String = "ADMIN",
    val actionType: String = "",
    val targetLabel: String = "",
    val details: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)




