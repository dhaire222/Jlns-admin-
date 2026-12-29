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
    val authorName: String = "",
    val authorRole: String = "MEMBER",
    val caption: String = "",
    val discipline: String = "SPRINT",
    val durationSec: Int = 15,
    val mediaPreset: String = "sprint",
    val storagePath: String? = null,
    val thumbnailPreset: String = "sprint",
    val qualityTag: String? = null, // FEATURED, CLEAN, NEEDS_REVIEW (set by Moderator/Admin)
    val hidden: Boolean = false,
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val sharesCount: Long = 0L,
    val isPinnedOnProfile: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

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
    const val DATA_SAVER_BITRATE_KBPS = 650
    const val STANDARD_BITRATE_KBPS = 1800
}
