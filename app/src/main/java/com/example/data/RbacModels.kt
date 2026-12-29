package com.example.data

import com.google.firebase.Timestamp

/**
 * Exclusive Super Admin lock — mirrored identically in `/firestore.rules`.
 * No other email, UID, role, or VIP status grants admin privileges.
 */
object SuperAdminPolicy {
    const val SUPER_ADMIN_EMAIL = "daiaareziouk86@gmail.com"
    const val SUPER_ADMIN_UID = "O1MrBd5ctxecoX97JUuzkwgQjrX2"

    fun isVerifiedSuperAdmin(uid: String?, email: String?, emailVerified: Boolean): Boolean =
        emailVerified &&
            uid == SUPER_ADMIN_UID &&
            email.equals(SUPER_ADMIN_EMAIL, ignoreCase = true)

    fun isSuperAdminEmail(email: String?): Boolean =
        email.equals(SUPER_ADMIN_EMAIL, ignoreCase = true)

    /**
     * Checks whether an authenticated FirebaseUser satisfies the full Super Admin rule
     * (email + UID + email_verified == true).
     */
    fun isSuperAdminUser(user: com.google.firebase.auth.FirebaseUser?): Boolean =
        user != null && isVerifiedSuperAdmin(user.uid, user.email, user.isEmailVerified)
}

/**
 * Feature override keys stored inside `users/{uid}.featureOverrides`.
 * Controlled strictly by `jlns-admin`.
 */
enum class FeatureKey(val key: String) {
    TEAM("team"),
    SPORTS_STATS("sports_stats"),
    STOPWATCH_BASIC("stopwatch_basic"),
    STOPWATCH_ADVANCED("stopwatch_advanced"),
    REMOTE_CONTROL("remote_control"),
    MARKET("market");

    companion object {
        fun fromKey(raw: String?): FeatureKey? =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) }
    }
}

/**
 * Profile Verification status — completely separate from Blue Badge (`blueBadge`/`isVerified`),
 * roles, and VIP membership.
 */
enum class ProfileVerificationStatus(val key: String) {
    UNVERIFIED("unverified"),
    PENDING("pending"),
    VERIFIED("verified"),
    REJECTED("rejected");

    companion object {
        fun fromKey(raw: String?): ProfileVerificationStatus =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: UNVERIFIED
    }
}

enum class VipStatus(val key: String) {
    NONE("none"),
    ACTIVE("active"),
    FROZEN("frozen"),
    REVOKED("revoked");

    companion object {
        fun fromKey(raw: String?): VipStatus =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: NONE
    }
}

enum class VipGrantType(val key: String) {
    TEMPORARY("temporary"),
    PERMANENT("permanent");

    companion object {
        fun fromKey(raw: String?): VipGrantType? =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) }
    }
}

/**
 * Evaluates whether VIP visual perks are currently active using local timestamp comparison
 * (zero background polling or battery drain). VIP grants ZERO admin/moderator privileges.
 */
fun AthleteProfile.isVipCurrentlyActive(nowMs: Long = System.currentTimeMillis()): Boolean {
    if (!vipStatus.equals(VipStatus.ACTIVE.key, ignoreCase = true)) return false
    val grantType = VipGrantType.fromKey(vipGrantType) ?: return false
    if (grantType == VipGrantType.PERMANENT) return true
    val expMs = vipExpiresAt?.toDate()?.time ?: return false
    return expMs > nowMs
}

fun AthleteProfile.vipRemainingDays(nowMs: Long = System.currentTimeMillis()): Long {
    if (!isVipCurrentlyActive(nowMs)) return 0L
    if (VipGrantType.fromKey(vipGrantType) == VipGrantType.PERMANENT) return -1L
    val expMs = vipExpiresAt?.toDate()?.time ?: return 0L
    val diff = expMs - nowMs
    return ((diff + 86_399_999L) / 86_400_000L).coerceAtLeast(1L)
}

/**
 * Unified Blue Verification Badge check (supports both `blueBadge` and legacy `isVerified` / `verifiedBadge`).
 */
fun AthleteProfile.hasBlueBadge(): Boolean = blueBadge || isVerified || verifiedBadge

/**
 * Effective feature visibility for a user based on primary RBAC role and optional per-user overrides.
 */
fun isFeatureVisible(
    role: JlsnRole,
    overrides: Map<String, Boolean>,
    feature: FeatureKey
): Boolean {
    overrides[feature.key]?.let { return it }
    return when (feature) {
        FeatureKey.TEAM,
        FeatureKey.SPORTS_STATS,
        FeatureKey.STOPWATCH_BASIC,
        FeatureKey.STOPWATCH_ADVANCED -> role in setOf(JlsnRole.ATHLETE, JlsnRole.COACH, JlsnRole.ADMIN)
        FeatureKey.REMOTE_CONTROL -> role in setOf(JlsnRole.COACH, JlsnRole.ADMIN)
        FeatureKey.MARKET -> true
    }
}

/**
 * Resolves a user's normalized 5-role RBAC value, prioritizing `role` field on `users/{uid}`
 * with fallback to the `roles` map.
 */
fun resolveUserRole(profile: AthleteProfile, rolesMap: Map<String, JlsnRole>, fallback: JlsnRole = JlsnRole.MEMBER): JlsnRole {
    val uid = profile.userId.ifBlank { profile.id }
    val fromMap = rolesMap[uid]
    if (fromMap != null && fromMap != JlsnRole.MEMBER) return fromMap
    val fromField = JlsnRole.fromKey(profile.role)
    return if (profile.role.isNotBlank()) fromField else (fromMap ?: fallback)
}

fun formatVipExpiryDate(ts: Timestamp?): String {
    val d = ts?.toDate() ?: return "—"
    return java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(d)
}
