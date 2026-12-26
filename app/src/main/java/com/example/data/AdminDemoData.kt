package com.example.data

import com.google.firebase.Timestamp
import java.util.Date

data class AdminPreviewState(
    val members: List<AthleteProfile>,
    val roles: Map<String, JlsnRole>,
    val verificationRequests: List<VerificationRequest>,
    val joinRequests: List<JoinRequest>,
    val reports: List<ModerationReport>,
    val auditLogs: List<AuditLogEntry>,
    val announcements: List<CoachAnnouncement>
)

object AdminDemoData {
    private fun ts(minutesAgo: Long): Timestamp =
        Timestamp(Date(System.currentTimeMillis() - minutesAgo * 60_000L))

    fun createInitialState(currentUser: AthleteProfile): AdminPreviewState {
        val m1 = AthleteProfile(
            id = "demo_youssef",
            userId = "demo_youssef",
            displayName = "Youssef El Amrani",
            handle = "youssef_coach",
            bio = "Head Sprints & Relay Coach • JLSN",
            specialty = "SPRINT",
            avatarPreset = "gold",
            best100m = "10.55s",
            best200m = "21.30s",
            postsCount = 14,
            gender = "MALE",
            identityConfirmed = true,
            accountStatus = "ACTIVE",
            verifiedBadge = true,
            warningsCount = 0,
            createdAt = ts(4320)
        )
        val m2 = AthleteProfile(
            id = "demo_salma",
            userId = "demo_salma",
            displayName = "Salma Benjelloun",
            handle = "salma_hurdles",
            bio = "100mH & 400mH • Regional finalist",
            specialty = "HURDLES",
            avatarPreset = "teal",
            best100m = "11.92s",
            best400m = "55.40s",
            postsCount = 9,
            gender = "FEMALE",
            identityConfirmed = true,
            accountStatus = "ACTIVE",
            verifiedBadge = true,
            warningsCount = 0,
            createdAt = ts(3600)
        )
        val m3 = AthleteProfile(
            id = "demo_karim",
            userId = "demo_karim",
            displayName = "Karim Toumi",
            handle = "karim_400",
            bio = "400m specialist • Team JLSN",
            specialty = "RELAY",
            avatarPreset = "flame",
            best400m = "48.10s",
            postsCount = 6,
            gender = "MALE",
            identityConfirmed = true,
            accountStatus = "ACTIVE",
            verifiedBadge = false,
            warningsCount = 1,
            createdAt = ts(2900)
        )
        val m4 = AthleteProfile(
            id = "demo_lina",
            userId = "demo_lina",
            displayName = "Lina Haddad",
            handle = "lina_jumps",
            bio = "Long Jump & Triple Jump",
            specialty = "JUMPS",
            avatarPreset = "navy",
            bestLongJump = "6.12m",
            postsCount = 5,
            gender = "FEMALE",
            identityConfirmed = false,
            accountStatus = "SUSPENDED",
            verifiedBadge = false,
            warningsCount = 2,
            createdAt = ts(2200)
        )
        val m5 = AthleteProfile(
            id = "demo_omar",
            userId = "demo_omar",
            displayName = "Omar Mansour",
            handle = "omar_distance",
            bio = "1500m & 5000m endurance",
            specialty = "DISTANCE",
            avatarPreset = "ember",
            postsCount = 11,
            gender = "MALE",
            identityConfirmed = true,
            accountStatus = "ACTIVE",
            verifiedBadge = false,
            warningsCount = 0,
            createdAt = ts(1900)
        )

        val selfMember = currentUser.copy(
            id = currentUser.userId.ifBlank { "demo_admin" },
            userId = currentUser.userId.ifBlank { "demo_admin" },
            displayName = currentUser.displayName.ifBlank { "JLSN Admin" },
            handle = currentUser.handle.ifBlank { "jlsn_admin" },
            accountStatus = "ACTIVE",
            verifiedBadge = true
        )

        val roles = mapOf(
            selfMember.userId to JlsnRole.ADMIN,
            "demo_youssef" to JlsnRole.COACH,
            "demo_salma" to JlsnRole.MODERATOR,
            "demo_karim" to JlsnRole.MEMBER,
            "demo_lina" to JlsnRole.MEMBER,
            "demo_omar" to JlsnRole.MEMBER
        )

        val verifications = listOf(
            VerificationRequest(
                id = "vr_youssef",
                userId = "demo_youssef",
                displayName = "Youssef El Amrani",
                requestedRole = "COACH",
                licenseId = "JLSN-FR-204",
                note = "Certified World Athletics Level 1 sprints coach",
                status = "PENDING",
                createdAt = ts(140),
                updatedAt = ts(140)
            ),
            VerificationRequest(
                id = "vr_salma",
                userId = "demo_salma",
                displayName = "Salma Benjelloun",
                requestedRole = "ATHLETE",
                licenseId = "JLSN-ATH-088",
                note = "Regional hurdles champion roster verification",
                status = "REVIEW",
                reviewReason = "Awaiting clearer license scan",
                createdAt = ts(380),
                updatedAt = ts(190)
            ),
            VerificationRequest(
                id = "vr_omar",
                userId = "demo_omar",
                displayName = "Omar Mansour",
                requestedRole = "ATHLETE",
                licenseId = "JLSN-ATH-112",
                note = "1500m squad official registration",
                status = "APPROVED",
                reviewedByUid = selfMember.userId,
                createdAt = ts(920),
                updatedAt = ts(600)
            )
        )

        val joins = listOf(
            JoinRequest(
                id = "jr_nabil",
                userId = "demo_nabil",
                displayName = "Nabil Cherkaoui",
                specialty = "SPRINT",
                note = "100m PB 10.91s — looking to join relay squad",
                status = "PENDING",
                createdAt = ts(95),
                updatedAt = ts(95)
            ),
            JoinRequest(
                id = "jr_amina",
                userId = "demo_amina",
                displayName = "Amina Ziani",
                specialty = "JUMPS",
                note = "High jump & long jump U20 athlete",
                status = "PENDING",
                createdAt = ts(260),
                updatedAt = ts(260)
            ),
            JoinRequest(
                id = "jr_mehdi",
                userId = "demo_mehdi",
                displayName = "Mehdi Radi",
                specialty = "THROWS",
                note = "Shot put beginner — evening sessions",
                status = "REJECTED",
                reviewReason = "Throws group currently at full capacity",
                reviewedByUid = selfMember.userId,
                createdAt = ts(1440),
                updatedAt = ts(1200)
            )
        )

        val reports = listOf(
            ModerationReport(
                id = "rep_001",
                targetType = "POST",
                targetId = "post_demo_1",
                targetAuthorUid = "demo_karim",
                targetAuthorName = "Karim Toumi",
                targetPreview = "Unverified supplement promo link shared on track feed...",
                reporterUid = "demo_omar",
                reporterName = "Omar Mansour",
                reason = "Off-topic promotion / spam",
                status = "OPEN",
                createdAt = ts(55),
                updatedAt = ts(55)
            ),
            ModerationReport(
                id = "rep_002",
                targetType = "COMMENT",
                targetId = "cmt_demo_2",
                parentPostId = "post_demo_2",
                targetAuthorUid = "demo_lina",
                targetAuthorName = "Lina Haddad",
                targetPreview = "Disrespectful comment during relay selection discussion",
                reporterUid = "demo_salma",
                reporterName = "Salma Benjelloun",
                reason = "Unsportsmanlike behavior",
                status = "OPEN",
                createdAt = ts(185),
                updatedAt = ts(185)
            ),
            ModerationReport(
                id = "rep_003",
                targetType = "POST",
                targetId = "post_demo_3",
                targetAuthorUid = "demo_omar",
                targetAuthorName = "Omar Mansour",
                targetPreview = "Blur test video from morning warm-up",
                reporterUid = "demo_karim",
                reporterName = "Karim Toumi",
                reason = "Duplicate upload",
                status = "DISMISSED",
                moderatorNote = "Valid training recap",
                handledByUid = selfMember.userId,
                createdAt = ts(840),
                updatedAt = ts(700)
            )
        )

        val announcements = listOf(
            CoachAnnouncement(
                id = "ann_demo_1",
                authorUid = selfMember.userId,
                authorName = selfMember.displayName,
                title = "JLSN Regional Trials • Saturday 08:00",
                body = "Mandatory check-in 45 min before start. Bring spikes, team singlet, and hydration.",
                priority = "URGENT",
                pinned = true,
                isOfficial = true,
                readCount = 18,
                createdAt = ts(120)
            ),
            CoachAnnouncement(
                id = "ann_demo_2",
                authorUid = "demo_youssef",
                authorName = "Youssef El Amrani",
                title = "Relay 4×100m Baton Workshop",
                body = "Exchange zone timing session on lane 4 & 5 this Tuesday evening.",
                priority = "NORMAL",
                pinned = false,
                isOfficial = true,
                readCount = 11,
                createdAt = ts(760)
            )
        )

        val logs = listOf(
            AuditLogEntry(
                id = "log_01",
                actorUid = selfMember.userId,
                actorName = selfMember.displayName,
                actorRole = "ADMIN",
                actionType = "ROLE_CHANGED",
                targetLabel = "Salma Benjelloun",
                details = "Assigned role → MODERATOR",
                createdAt = ts(480)
            ),
            AuditLogEntry(
                id = "log_02",
                actorUid = selfMember.userId,
                actorName = selfMember.displayName,
                actorRole = "ADMIN",
                actionType = "ACCOUNT_SUSPENDED",
                targetLabel = "Lina Haddad",
                details = "Temporary 7-day suspension after 2 warnings",
                createdAt = ts(310)
            ),
            AuditLogEntry(
                id = "log_03",
                actorUid = "demo_salma",
                actorName = "Salma Benjelloun",
                actorRole = "MODERATOR",
                actionType = "REPORT_DISMISSED",
                targetLabel = "Post • Omar Mansour",
                details = "Reviewed and confirmed compliant",
                createdAt = ts(700)
            ),
            AuditLogEntry(
                id = "log_04",
                actorUid = selfMember.userId,
                actorName = selfMember.displayName,
                actorRole = "ADMIN",
                actionType = "ANNOUNCEMENT_PUBLISHED",
                targetLabel = "JLSN Regional Trials",
                details = "Pinned official urgent bulletin",
                createdAt = ts(120)
            )
        )

        return AdminPreviewState(
            members = listOf(selfMember, m1, m2, m3, m4, m5),
            roles = roles,
            verificationRequests = verifications,
            joinRequests = joins,
            reports = reports,
            auditLogs = logs,
            announcements = announcements
        )
    }
}
