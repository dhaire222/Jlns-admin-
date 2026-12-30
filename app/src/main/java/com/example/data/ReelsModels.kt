package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * Lightweight Reels model designed for pagination and single-active-player rendering.
 * Media files are referenced by URL/storage path — never stored as Base64 in Firestore.
 * Upload hook compresses clips before pushing to Firebase Storage / CDN in production.
 */
@Keep
@IgnoreExtraProperties
data class ReelItem(
    @DocumentId val id: String = "",
    val team: String = "JLSN",
    val authorUid: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorRole: String = "MEMBER",
    val caption: String = "",
    val discipline: String = "SPRINT",
    val durationSec: Int = 15,
    val duration: Int = 0,
    val mediaPreset: String = "sprint",
    val videoUrl: String? = null,
    val storagePath: String? = null,
    val thumbnailUrl: String? = null,
    val thumbnailStoragePath: String? = null,
    val thumbnailPreset: String = "sprint",
    val bitrateKbps: Int? = null,
    val qualityTag: String? = null, // FEATURED, CLEAN, NEEDS_REVIEW (set by Moderator/Admin)
    val hidden: Boolean = false,
    val deleted: Boolean = false,
    val deletedByUid: String? = null,
    @ServerTimestamp val deletedAt: Timestamp? = null,
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val sharesCount: Long = 0L,
    val isPinnedOnProfile: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    /** Unified publisher UID supporting both `authorUid` and `authorId` schema fields. */
    val resolvedAuthorUid: String
        get() = authorUid.ifBlank { authorId }

    /** Unified clip duration in seconds supporting both `durationSec` and `duration`. */
    val resolvedDurationSec: Int
        get() = if (durationSec > 0) durationSec else duration.coerceAtLeast(1)

    /** True only when a playable remote HTTPS/content URL exists and the reel is not deleted. */
    val isPlayable: Boolean
        get() = !deleted && !hidden && !videoUrl.isNullOrBlank()
}

@Keep
@IgnoreExtraProperties
data class ReelComment(
    @DocumentId val id: String = "",
    val team: String = "JLSN",
    val authorUid: String = "",
    val authorName: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

object ReelUploadPolicy {
    const val PAGE_SIZE = 5
    const val MAX_FREE_DURATION_SEC = 20
    const val MAX_PAID_DURATION_SEC = 60
    const val MAX_FILE_SIZE_BYTES = 35L * 1024L * 1024L // 35 MB cap for short reels
    const val DATA_SAVER_BITRATE_KBPS = 650
    const val STANDARD_BITRATE_KBPS = 1800
    val ALLOWED_MIME_TYPES = setOf("video/mp4", "video/webm")

    fun isValidMime(mime: String?): Boolean {
        val norm = mime?.trim()?.lowercase().orEmpty()
        return norm in ALLOWED_MIME_TYPES
    }

    fun isValidSize(bytes: Long): Boolean = bytes in 1L..MAX_FILE_SIZE_BYTES

    fun isValidDuration(durationSec: Int, isExtendedAllowed: Boolean): Boolean {
        val maxSec = if (isExtendedAllowed) MAX_PAID_DURATION_SEC else MAX_FREE_DURATION_SEC
        return durationSec in 1..maxSec
    }

    /**
     * Exclusive deletion guard: ONLY the original author OR verified `jlns-admin`
     * (daiaareziouk86@gmail.com | UID: O1MrBd5ctxecoX97JUuzkwgQjrX2 | email_verified == true).
     * Must be mirrored in backend/database security rules.
     */
    fun canDeleteReel(
        reel: ReelItem,
        currentUid: String,
        isVerifiedSuperAdmin: Boolean
    ): Boolean = isVerifiedSuperAdmin || (currentUid.isNotBlank() && reel.resolvedAuthorUid == currentUid)
}
