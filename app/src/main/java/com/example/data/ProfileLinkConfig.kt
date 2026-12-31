package com.example.data

import android.content.Intent
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

/**
 * Single source of truth for shareable JLNS Track profile links (`https://jlsntrack.app/u/{shareId}`).
 * Change [PROFILE_LINK_HOST] here to migrate the domain across the app.
 *
 * SECURITY / FIRESTORE RULES CONTRACT (enforced strictly server-side in firestore.rules):
 * ```
 * match /profile_links/{shareId} {
 *   // Public single-document read ONLY for share preview & App Link resolution.
 *   // Documents in this collection must NEVER contain email, phone, birthDate, or other PII.
 *   allow get: if true;
 *   allow list: if false;
 *   allow create: if request.auth != null
 *     && request.resource.data.uid == request.auth.uid
 *     && request.resource.data.keys().hasOnly([
 *          'uid', 'shareId', 'handle', 'displayName', 'bio',
 *          'avatarPreset', 'avatarBase64', 'updatedAt'
 *        ]);
 *   allow update: if request.auth != null
 *     && resource.data.uid == request.auth.uid
 *     && request.resource.data.uid == request.auth.uid
 *     && request.resource.data.keys().hasOnly([
 *          'uid', 'shareId', 'handle', 'displayName', 'bio',
 *          'avatarPreset', 'avatarBase64', 'updatedAt'
 *        ]);
 *   allow delete: if request.auth != null
 *     && resource.data.uid == request.auth.uid;
 * }
 * ```
 */
object ProfileLinkConfig {
    const val PROFILE_LINK_SCHEME = "https"
    const val PROFILE_LINK_HOST = "jlsntrack.app"
    const val PROFILE_LINK_PATH_PREFIX = "/u/"
    const val COLLECTION_PROFILE_LINKS = "profile_links"

    private val SAFE_SHARE_ID_REGEX = Regex("^[A-Za-z0-9_-]{3,40}$")
    private val NORMALIZED_HANDLE_REGEX = Regex("^[a-z0-9_]{3,24}$")

    data class ResolvedProfileLink(
        val uid: String,
        val shareId: String,
        val displayName: String = "",
        val handle: String = "",
        val bio: String = "",
        val avatarPreset: String = "flame",
        val avatarBase64: String? = null
    ) {
        fun toPublicProfileFallback(): AthleteProfile = AthleteProfile(
            id = uid,
            userId = uid,
            displayName = displayName,
            handle = handle,
            bio = bio,
            avatarPreset = avatarPreset.ifBlank { "flame" },
            avatarBase64 = avatarBase64
            // Deliberately omits email, phone, birthDate, and all private fields.
        )
    }

    /** Builds the canonical HTTPS profile URL: `https://jlsntrack.app/u/{shareId}`. */
    fun buildProfileUrl(shareId: String): String {
        val clean = shareId.trim().removePrefix("@").trim('/')
        return "$PROFILE_LINK_SCHEME://$PROFILE_LINK_HOST$PROFILE_LINK_PATH_PREFIX$clean"
    }

    /** Returns a stable, URL-safe shareId for a profile without inventing fake athlete handles. */
    fun resolveShareId(profile: AthleteProfile): String {
        val normalizedHandle = profile.handle
            .trim()
            .removePrefix("@")
            .lowercase()
            .replace(Regex("\\s+"), "")
        if (NORMALIZED_HANDLE_REGEX.matches(normalizedHandle)) {
            return normalizedHandle
        }
        val uidFallback = profile.userId.ifBlank { profile.id }.trim()
        if (SAFE_SHARE_ID_REGEX.matches(uidFallback)) {
            return uidFallback
        }
        return uidFallback.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(40)
    }

    /** Extracts a validated `{shareId}` from an incoming Android App Link VIEW intent. */
    fun extractShareIdFromIntent(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_VIEW) return null
        val uri = intent.data ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (scheme != PROFILE_LINK_SCHEME || host != PROFILE_LINK_HOST) return null
        val rawPath = uri.path ?: return null
        if (!rawPath.startsWith(PROFILE_LINK_PATH_PREFIX)) return null
        val remainder = rawPath.removePrefix(PROFILE_LINK_PATH_PREFIX).trimEnd('/')
        if (remainder.isBlank() || remainder.contains('/')) return null
        return remainder.takeIf { SAFE_SHARE_ID_REGEX.matches(it) }
    }

    /**
     * Publishes ONLY public non-PII preview fields into `profile_links/{shareId}` so both
     * the web preview page and Android App Link resolution work without exposing email/PII.
     * Server-side ownership (`uid == request.auth.uid`) is enforced by Firestore Rules.
     */
    suspend fun publishProfileLink(
        db: FirebaseFirestore,
        profile: AthleteProfile,
        uid: String
    ): Result<String> {
        val cleanUid = uid.trim()
        if (cleanUid.isBlank()) {
            return Result.failure(IllegalArgumentException("Missing user UID"))
        }
        val shareId = resolveShareId(profile)
        if (!SAFE_SHARE_ID_REGEX.matches(shareId)) {
            return Result.failure(IllegalArgumentException("Invalid shareId"))
        }
        val safeAvatarBase64 = profile.avatarBase64?.takeIf { it.length <= 120_000 }
        val payload = hashMapOf<String, Any?>(
            "uid" to cleanUid,
            "shareId" to shareId,
            "handle" to profile.handle.trim().removePrefix("@").lowercase(),
            "displayName" to profile.displayName.trim(),
            "bio" to profile.bio.trim().take(240),
            "avatarPreset" to profile.avatarPreset.ifBlank { "flame" },
            "avatarBase64" to safeAvatarBase64,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            db.collection(COLLECTION_PROFILE_LINKS)
                .document(shareId)
                .set(payload, SetOptions.merge())
                .await()
            Result.success(shareId)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    /**
     * Resolves `profile_links/{shareId}` in Firestore to its target `uid` and public preview data.
     * Returns failure when the link does not exist or fails validation.
     */
    suspend fun resolveShareIdToProfileLink(
        db: FirebaseFirestore,
        shareId: String
    ): Result<ResolvedProfileLink> {
        val cleanId = shareId.trim()
        if (!SAFE_SHARE_ID_REGEX.matches(cleanId)) {
            return Result.failure(IllegalArgumentException("INVALID_SHARE_ID"))
        }
        return try {
            val snap = db.collection(COLLECTION_PROFILE_LINKS)
                .document(cleanId)
                .get()
                .await()
            if (!snap.exists()) {
                // Also try lowercase normalization in case the incoming URL had uppercase chars.
                val lowerId = cleanId.lowercase()
                val lowerSnap = if (lowerId != cleanId) {
                    db.collection(COLLECTION_PROFILE_LINKS)
                        .document(lowerId)
                        .get()
                        .await()
                } else {
                    null
                }
                if (lowerSnap == null || !lowerSnap.exists()) {
                    return Result.failure(NoSuchElementException("PROFILE_LINK_NOT_FOUND"))
                }
                return mapSnapshotToResolvedLink(lowerSnap, lowerId)
            }
            mapSnapshotToResolvedLink(snap, cleanId)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun mapSnapshotToResolvedLink(
        snap: com.google.firebase.firestore.DocumentSnapshot,
        fallbackShareId: String
    ): Result<ResolvedProfileLink> {
        val uid = snap.getString("uid").orEmpty().trim()
        if (uid.isBlank()) {
            return Result.failure(NoSuchElementException("PROFILE_LINK_MISSING_UID"))
        }
        return Result.success(
            ResolvedProfileLink(
                uid = uid,
                shareId = snap.getString("shareId").orEmpty().ifBlank { fallbackShareId },
                displayName = snap.getString("displayName").orEmpty(),
                handle = snap.getString("handle").orEmpty(),
                bio = snap.getString("bio").orEmpty(),
                avatarPreset = snap.getString("avatarPreset").orEmpty().ifBlank { "flame" },
                avatarBase64 = snap.getString("avatarBase64")
            )
        )
    }
}
