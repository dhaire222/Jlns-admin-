package com.example.data

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.Calendar

const val USERNAME_ERROR_TAKEN = "USERNAME_ALREADY_TAKEN"
const val USERNAME_ERROR_INVALID = "USERNAME_INVALID"

private val NormalizedUsernameRegex = Regex("^[a-z0-9_]{3,24}$")

enum class UsernameCheckResult {
    IDLE,
    INVALID,
    CHECKING,
    AVAILABLE,
    TAKEN,
    ERROR
}

/**
 * Pending profile metadata captured during Email/Password or Google sign-up on AuthScreen
 * and applied atomically right after authentication completes.
 */
data class PendingSignupMeta(
    val rawUsername: String = "",
    val gender: AthleteGender? = null,
    val birthDate: String? = null,
    val birthYear: Int? = null,
    val requestJoinAsAthlete: Boolean = false,
    val isGoogleFlow: Boolean = false
)

/**
 * Normalizes a username handle strictly: trims edges, removes leading '@',
 * strips all whitespace, and lowercases.
 */
fun normalizeUsername(raw: String): String =
    raw.trim()
        .removePrefix("@")
        .replace(Regex("\\s+"), "")
        .lowercase()

fun isValidNormalizedUsername(normalized: String): Boolean =
    NormalizedUsernameRegex.matches(normalized)

/**
 * Returns the exact number of calendar days in [month] (1..12) of [year].
 */
fun daysInMonth(year: Int, month: Int): Int {
    val safeMonth = month.coerceIn(1, 12)
    val cal = Calendar.getInstance().apply {
        clear()
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, safeMonth - 1)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
}

fun formatBirthDateIso(year: Int, month: Int, day: Int): String =
    String.format(java.util.Locale.US, "%04d-%02d-%02d", year, month, day)

fun parseBirthDateIso(iso: String?): Triple<Int, Int, Int>? {
    val trimmed = iso?.trim().orEmpty()
    val match = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$").matchEntire(trimmed) ?: return null
    val y = match.groupValues[1].toIntOrNull() ?: return null
    val m = match.groupValues[2].toIntOrNull() ?: return null
    val d = match.groupValues[3].toIntOrNull() ?: return null
    return if (isValidBirthDate(y, m, d)) Triple(y, m, d) else null
}

fun isValidBirthDate(
    year: Int,
    month: Int,
    day: Int,
    now: Calendar = Calendar.getInstance()
): Boolean {
    val currentYear = now.get(Calendar.YEAR)
    if (year !in 1940..(currentYear - 5)) return false
    if (month !in 1..12) return false
    if (day !in 1..daysInMonth(year, month)) return false
    return true
}

/**
 * Computes sports age-group classification from exact birth year/month/day (or year fallback).
 */
fun computeSportsAgeGroupFromDate(
    birthDateIso: String?,
    fallbackBirthYear: Int? = null,
    now: Calendar = Calendar.getInstance()
): String? {
    val currentYear = now.get(Calendar.YEAR)
    val currentMonth = now.get(Calendar.MONTH) + 1
    val currentDay = now.get(Calendar.DAY_OF_MONTH)

    val parsed = parseBirthDateIso(birthDateIso)
    val age: Int = if (parsed != null) {
        val (y, m, d) = parsed
        val hadBirthdayThisYear = currentMonth > m || (currentMonth == m && currentDay >= d)
        (currentYear - y) - if (hadBirthdayThisYear) 0 else 1
    } else if (fallbackBirthYear != null && isValidBirthYear(fallbackBirthYear, currentYear)) {
        currentYear - fallbackBirthYear
    } else {
        return null
    }
    if (age < 5) return null
    return when {
        age < 14 -> "U14"
        age < 16 -> "U16"
        age < 18 -> "U18"
        age < 20 -> "U20"
        age < 23 -> "U23"
        else -> "SENIOR"
    }
}

/**
 * Computes sports age-group classification from birth year.
 */
fun computeSportsAgeGroup(
    birthYear: Int?,
    currentYear: Int = Calendar.getInstance().get(Calendar.YEAR)
): String? {
    if (birthYear == null || birthYear < 1940 || birthYear > currentYear - 5) return null
    val age = currentYear - birthYear
    return when {
        age < 14 -> "U14"
        age < 16 -> "U16"
        age < 18 -> "U18"
        age < 20 -> "U20"
        age < 23 -> "U23"
        else -> "SENIOR"
    }
}

fun isValidBirthYear(birthYear: Int?, currentYear: Int = Calendar.getInstance().get(Calendar.YEAR)): Boolean {
    return birthYear != null && birthYear in 1940..(currentYear - 5)
}

/**
 * Server/Firestore Security Contract (reference ONLY — do NOT modify firestore.rules from this task):
 *
 * match /usernames/{normalizedUsername} {
 *   // Single-document availability lookup only (doc holds no PII: uid, normalizedUsername, updatedAt).
 *   // Listing the full collection is explicitly denied to prevent handle scraping/enumeration.
 *   allow get: if true;
 *   allow list: if false;
 *
 *   // Atomic claim strictly bound to the caller's authenticated UID and exact document schema.
 *   // Fails if the username already exists, blocking duplicate claims at the database layer.
 *   allow create: if request.auth != null
 *     && normalizedUsername.matches('^[a-z0-9_]{3,24}$')
 *     && !exists(/databases/$(database)/documents/usernames/$(normalizedUsername))
 *     && request.resource.data.keys().hasOnly(['uid', 'normalizedUsername', 'updatedAt'])
 *     && request.resource.data.uid == request.auth.uid
 *     && request.resource.data.normalizedUsername == normalizedUsername
 *     && request.resource.data.updatedAt is timestamp;
 *
 *   // Only the current owner UID may update, and ownership (uid) + key (normalizedUsername) are immutable.
 *   allow update: if request.auth != null
 *     && resource.data.uid == request.auth.uid
 *     && request.resource.data.keys().hasOnly(['uid', 'normalizedUsername', 'updatedAt'])
 *     && request.resource.data.uid == resource.data.uid
 *     && request.resource.data.uid == request.auth.uid
 *     && request.resource.data.normalizedUsername == normalizedUsername
 *     && request.resource.data.updatedAt is timestamp;
 *
 *   // Strictly only the owning UID may delete/release their own username reservation.
 *   allow delete: if request.auth != null
 *     && resource.data.uid == request.auth.uid;
 * }
 *
 * Production hardening note: mirror this inside a Callable Cloud Function if username
 * reservations must also enforce per-UID cooldowns or rate limits.
 */
object UsernameRegistry {

    private const val COLLECTION_USERNAMES = "usernames"
    private const val COLLECTION_USERS = "users"

    /**
     * Checks live whether [rawUsername] is currently available.
     * Note: client checks are purely UX hints; uniqueness is enforced atomically
     * inside [reserveUsernameAtomic] via a Firestore Transaction.
     */
    suspend fun checkAvailability(
        db: FirebaseFirestore,
        rawUsername: String,
        excludeUid: String? = null
    ): UsernameCheckResult {
        val normalized = normalizeUsername(rawUsername)
        if (normalized.isEmpty()) return UsernameCheckResult.IDLE
        if (!isValidNormalizedUsername(normalized)) return UsernameCheckResult.INVALID
        return try {
            val snap = db.collection(COLLECTION_USERNAMES)
                .document(normalized)
                .get()
                .await()
            if (!snap.exists()) {
                UsernameCheckResult.AVAILABLE
            } else {
                val ownerUid = snap.getString("uid").orEmpty()
                if (!excludeUid.isNullOrBlank() && ownerUid == excludeUid) {
                    UsernameCheckResult.AVAILABLE
                } else {
                    UsernameCheckResult.TAKEN
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            UsernameCheckResult.ERROR
        }
    }

    /**
     * Checks whether [uid] already owns a valid normalized username document in `usernames/{norm}`.
     */
    suspend fun hasReservedUsername(
        db: FirebaseFirestore,
        uid: String,
        currentHandle: String
    ): Boolean {
        val normalized = normalizeUsername(currentHandle)
        if (!isValidNormalizedUsername(normalized)) return false
        return try {
            val snap = db.collection(COLLECTION_USERNAMES).document(normalized).get().await()
            snap.exists() && snap.getString("uid") == uid
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Atomically reserves `usernames/{newNormalized}` inside a Firestore Transaction,
     * releases `usernames/{oldNormalized}` if changed and owned by [uid], and merges
     * [profilePatch] (plus `handle` and `handleNormalized`) into `users/{uid}`.
     *
     * Fails with `IllegalStateException(USERNAME_ERROR_TAKEN)` if another UID already holds it.
     */
    suspend fun reserveUsernameAtomic(
        db: FirebaseFirestore,
        uid: String,
        newRawUsername: String,
        oldNormalizedUsername: String? = null,
        profilePatch: Map<String, Any> = emptyMap(),
        useSetMergeForUser: Boolean = true
    ): Result<String> {
        val newNorm = normalizeUsername(newRawUsername)
        if (!isValidNormalizedUsername(newNorm)) {
            return Result.failure(IllegalArgumentException(USERNAME_ERROR_INVALID))
        }
        val oldNorm = oldNormalizedUsername?.let { normalizeUsername(it) }.orEmpty()
        return try {
            db.runTransaction { tx ->
                val newRef = db.collection(COLLECTION_USERNAMES).document(newNorm)
                val newSnap = tx.get(newRef)
                if (newSnap.exists()) {
                    val existingOwner = newSnap.getString("uid").orEmpty()
                    if (existingOwner != uid) {
                        throw IllegalStateException(USERNAME_ERROR_TAKEN)
                    }
                }

                // Read old username reservation before any writes (Firestore transaction rule).
                val shouldReleaseOld = oldNorm.isNotEmpty() && oldNorm != newNorm && isValidNormalizedUsername(oldNorm)
                val oldRef = if (shouldReleaseOld) db.collection(COLLECTION_USERNAMES).document(oldNorm) else null
                val oldSnap = oldRef?.let { tx.get(it) }

                val userRef = db.collection(COLLECTION_USERS).document(uid)
                val userSnap = tx.get(userRef)
                // Also inspect the user's current stored handleNormalized in case oldNormalizedUsername wasn't passed.
                val storedOldNorm = userSnap.getString("handleNormalized")
                    ?.let { normalizeUsername(it) }
                    ?.takeIf { it.isNotEmpty() && it != newNorm && it != oldNorm && isValidNormalizedUsername(it) }
                val storedOldRef = storedOldNorm?.let { db.collection(COLLECTION_USERNAMES).document(it) }
                val storedOldSnap = storedOldRef?.let { tx.get(it) }

                // Atomic reservation write
                tx.set(
                    newRef,
                    mapOf(
                        "uid" to uid,
                        "normalizedUsername" to newNorm,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                // Release previous reservations strictly if owned by this UID
                if (oldRef != null && oldSnap != null && oldSnap.exists() && oldSnap.getString("uid") == uid) {
                    tx.delete(oldRef)
                }
                if (storedOldRef != null && storedOldSnap != null && storedOldSnap.exists() && storedOldSnap.getString("uid") == uid) {
                    tx.delete(storedOldRef)
                }

                val mergedUserPatch = profilePatch.toMutableMap().apply {
                    put("handle", newNorm)
                    put("handleNormalized", newNorm)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                if (useSetMergeForUser || !userSnap.exists()) {
                    tx.set(userRef, mergedUserPatch, SetOptions.merge())
                } else {
                    tx.update(userRef, mergedUserPatch)
                }
                newNorm
            }.await()
            Result.success(newNorm)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
