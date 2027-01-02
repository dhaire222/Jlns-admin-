package com.example.localization

import androidx.compose.runtime.Immutable
import com.example.data.AccountStatus
import com.example.data.JlsnRole

@Immutable
data class AdminStrings(
    val language: AppLanguage,
    val adminConsoleTitle: String,
    val adminEntrySubtitle: String,
    val demoModeToggleTitle: String,
    val demoModeToggleHint: String,
    val demoModeBanner: String,
    val accessRestrictedTitle: String,
    val accessRestrictedBody: String,
    val enablePreviewButton: String,
    // Tabs
    val tabRoles: String,
    val tabVerification: String,
    val tabModeration: String,
    val tabMembers: String,
    val tabAudit: String,
    val tabBulletins: String,
    // Roles & Permissions
    val roleAdmin: String,
    val roleCoach: String,
    val roleModerator: String,
    val roleTeamManager: String,
    val roleAthlete: String,
    val roleMember: String,
    val permissionsMatrixTitle: String,
    val roleUpdated: String,
    val assignRoleLabel: String,
    val permAdminDesc: String,
    val permCoachDesc: String,
    val permModeratorDesc: String,
    val permTeamManagerDesc: String,
    val permMemberDesc: String,
    // Verification & Join Center
    val verificationSectionTitle: String,
    val joinSectionTitle: String,
    val requestReview: String,
    val rejectWithReason: String,
    val reasonLabel: String,
    val reasonPlaceholder: String,
    val statusReview: String,
    val verificationBadgeActive: String,
    val noVerificationRequests: String,
    val reviewActionSaved: String,
    // Moderation Queue
    val moderationEmpty: String,
    val statusOpen: String,
    val statusDismissed: String,
    val statusHidden: String,
    val statusDeleted: String,
    val statusWarned: String,
    val actionDismiss: String,
    val actionHide: String,
    val actionDelete: String,
    val actionWarn: String,
    val reportPostAction: String,
    val reportCommentAction: String,
    val reportDialogTitle: String,
    val reportReasonLabel: String,
    val reportSubmitted: String,
    val moderationNoteLabel: String,
    val reportedByLabel: String,
    val hiddenPostBanner: String,
    val warningsBadge: (Long) -> String,
    // Member Status & Export
    val statusActive: String,
    val statusSuspended: String,
    val statusRemoved: String,
    val searchMembersPlaceholder: String,
    val actionActivate: String,
    val actionSuspend: String,
    val actionRemove: String,
    val exportCsv: String,
    val csvExported: String,
    val memberStatusUpdated: String,
    val noMatchingMembers: String,
    // Audit Log
    val auditEmpty: String,
    val auditActorLabel: String,
    val auditTargetLabel: String,
    // Official Bulletins
    val officialBadge: String,
    val publishBulletin: String,
    val bulletinPublished: String,
    val markAsRead: String,
    val readConfirmed: String,
    val readersCount: (Long) -> String,
    val pinBulletinLabel: String
) {
    fun roleLabel(role: JlsnRole): String = when (role) {
        JlsnRole.ADMIN -> roleAdmin
        JlsnRole.COACH -> roleCoach
        JlsnRole.MODERATOR -> roleModerator
        JlsnRole.TEAM_MANAGER -> roleTeamManager
        JlsnRole.ATHLETE -> roleAthlete
        JlsnRole.MEMBER -> roleMember
    }

    fun accountStatusLabel(status: AccountStatus): String = when (status) {
        AccountStatus.ACTIVE -> statusActive
        AccountStatus.SUSPENDED -> statusSuspended
        AccountStatus.REMOVED -> statusRemoved
    }

    fun actionTypeLabel(actionType: String): String = when (language) {
        AppLanguage.AR -> when (actionType) {
            "ROLE_CHANGED" -> "تعديل دور"
            "VERIFICATION_APPROVED" -> "اعتماد توثيق"
            "VERIFICATION_REJECTED" -> "رفض توثيق"
            "VERIFICATION_REVIEW" -> "طلب مراجعة توثيق"
            "JOIN_APPROVED" -> "قبول انضمام"
            "JOIN_REJECTED" -> "رفض انضمام"
            "JOIN_REVIEW" -> "طلب مراجعة انضمام"
            "REPORT_DISMISSED" -> "تجاهل بلاغ"
            "CONTENT_HIDDEN" -> "إخفاء محتوى"
            "CONTENT_DELETED" -> "حذف محتوى"
            "MEMBER_WARNED" -> "تحذير عضو"
            "ACCOUNT_ACTIVATED" -> "تفعيل حساب"
            "ACCOUNT_SUSPENDED" -> "تجميد حساب"
            "ACCOUNT_REMOVED" -> "إزالة من الفريق"
            "ANNOUNCEMENT_PUBLISHED" -> "نشر تعميم رسمي"
            "CSV_EXPORTED" -> "تصدير CSV"
            "BLUE_BADGE_UPDATED" -> "تعديل الشارة الزرقاء"
            "FEATURE_OVERRIDES_UPDATED" -> "تعديل استثناءات الخانات"
            "VIP_UPDATED" -> "تحديث عضوية VIP"
            "PROFILE_VERIFICATION_VERIFIED" -> "تأكيد الملف الشخصي"
            "PROFILE_VERIFICATION_REJECTED" -> "رفض تأكيد الملف"
            else -> actionType
        }
        AppLanguage.FR -> when (actionType) {
            "ROLE_CHANGED" -> "Rôle modifié"
            "VERIFICATION_APPROVED" -> "Vérification approuvée"
            "VERIFICATION_REJECTED" -> "Vérification refusée"
            "VERIFICATION_REVIEW" -> "Vérification à revoir"
            "JOIN_APPROVED" -> "Adhésion approuvée"
            "JOIN_REJECTED" -> "Adhésion refusée"
            "JOIN_REVIEW" -> "Adhésion à revoir"
            "REPORT_DISMISSED" -> "Signalement ignoré"
            "CONTENT_HIDDEN" -> "Contenu masqué"
            "CONTENT_DELETED" -> "Contenu supprimé"
            "MEMBER_WARNED" -> "Avertissement envoyé"
            "ACCOUNT_ACTIVATED" -> "Compte activé"
            "ACCOUNT_SUSPENDED" -> "Compte suspendu"
            "ACCOUNT_REMOVED" -> "Retiré de l'équipe"
            "ANNOUNCEMENT_PUBLISHED" -> "Annonce officielle"
            "CSV_EXPORTED" -> "Export CSV"
            "BLUE_BADGE_UPDATED" -> "Badge bleu modifié"
            "FEATURE_OVERRIDES_UPDATED" -> "Exceptions de sections"
            "VIP_UPDATED" -> "Mise à jour VIP"
            "PROFILE_VERIFICATION_VERIFIED" -> "Profil vérifié"
            "PROFILE_VERIFICATION_REJECTED" -> "Vérification profil refusée"
            else -> actionType
        }
        AppLanguage.EN -> when (actionType) {
            "ROLE_CHANGED" -> "Role Changed"
            "VERIFICATION_APPROVED" -> "Verification Approved"
            "VERIFICATION_REJECTED" -> "Verification Rejected"
            "VERIFICATION_REVIEW" -> "Verification Review"
            "JOIN_APPROVED" -> "Join Approved"
            "JOIN_REJECTED" -> "Join Rejected"
            "JOIN_REVIEW" -> "Join Review"
            "REPORT_DISMISSED" -> "Report Dismissed"
            "CONTENT_HIDDEN" -> "Content Hidden"
            "CONTENT_DELETED" -> "Content Deleted"
            "MEMBER_WARNED" -> "Member Warned"
            "ACCOUNT_ACTIVATED" -> "Account Activated"
            "ACCOUNT_SUSPENDED" -> "Account Suspended"
            "ACCOUNT_REMOVED" -> "Removed from Team"
            "ANNOUNCEMENT_PUBLISHED" -> "Official Bulletin"
            "CSV_EXPORTED" -> "CSV Exported"
            "BLUE_BADGE_UPDATED" -> "Blue Badge Updated"
            "FEATURE_OVERRIDES_UPDATED" -> "Feature Overrides Updated"
            "VIP_UPDATED" -> "VIP Status Updated"
            "PROFILE_VERIFICATION_VERIFIED" -> "Profile Verified"
            "PROFILE_VERIFICATION_REJECTED" -> "Profile Verification Rejected"
            else -> actionType
        }
    }
}

fun adminStringsFor(language: AppLanguage): AdminStrings = when (language) {
    AppLanguage.AR -> AdminStrings(
        language = AppLanguage.AR,
        adminConsoleTitle = "لوحة الإدارة",
        adminEntrySubtitle = "الأدوار، التوثيق، البلاغات، الأعضاء، التدقيق والتعميمات",
        demoModeToggleTitle = "وضع العرض التجريبي للإدارة",
        demoModeToggleHint = "عرض لوحة الإدارة ببيانات تجريبية واقعية دون تعديل البيانات الفعلية",
        demoModeBanner = "وضع العرض التجريبي — بيانات تجريبية واقعية",
        accessRestrictedTitle = "الوصول مقيّد للإدارة",
        accessRestrictedBody = "هذه اللوحة مخصصة لحسابات الإدارة والمدربين الموثّقين والمشرفين فقط.",
        enablePreviewButton = "تفعيل العرض التجريبي",
        tabRoles = "الأدوار",
        tabVerification = "التوثيق",
        tabModeration = "البلاغات",
        tabMembers = "الأعضاء",
        tabAudit = "التدقيق",
        tabBulletins = "التعميمات",
        roleAdmin = "مدير",
        roleCoach = "مدرب موثّق",
        roleModerator = "مشرف",
        roleTeamManager = "مدير فريق",
        roleAthlete = "رياضي",
        roleMember = "عضو",
        permissionsMatrixTitle = "مصفوفة الصلاحيات",
        roleUpdated = "تم تحديث دور المستخدم بنجاح",
        assignRoleLabel = "تغيير الدور",
        permAdminDesc = "إدارة كاملة للأدوار، التوثيق، البلاغات، الأعضاء، التدقيق والتعميمات.",
        permCoachDesc = "اعتماد الخطط والتعميمات ومراجعة الانضمام والأرقام القياسية.",
        permModeratorDesc = "مراجعة البلاغات، إخفاء أو حذف المحتوى المخالف، وإرسال التحذيرات.",
        permTeamManagerDesc = "إدارة فريقه النشط وإعداداته وتقديم طلبات إنشاء الفرق فقط — دون RBAC أو Apex TKN أو اعتماد الطلبات.",
        permMemberDesc = "النشر، التفاعل، الدردشة مع الفريق، وتقديم طلبات الانضمام أو الإبلاغ.",
        verificationSectionTitle = "طلبات توثيق الهوية والمدربين",
        joinSectionTitle = "طلبات الانضمام إلى الفريق",
        requestReview = "طلب مراجعة",
        rejectWithReason = "رفض مع سبب",
        reasonLabel = "السبب / ملاحظة المراجعة",
        reasonPlaceholder = "اكتب السبب بوضوح للعضو...",
        statusReview = "قيد الاستكمال",
        verificationBadgeActive = "شارة التوثيق مفعّلة",
        noVerificationRequests = "لا توجد طلبات توثيق حالياً.",
        reviewActionSaved = "تم حفظ القرار وتحديث الحالة فوراً",
        moderationEmpty = "لا توجد بلاغات حالياً — المجتمع آمن!",
        statusOpen = "مفتوح",
        statusDismissed = "متجاهَل",
        statusHidden = "مخفي",
        statusDeleted = "محذوف",
        statusWarned = "تم التحذير",
        actionDismiss = "تجاهل",
        actionHide = "إخفاء",
        actionDelete = "حذف",
        actionWarn = "تحذير",
        reportPostAction = "إبلاغ عن المنشور",
        reportCommentAction = "إبلاغ",
        reportDialogTitle = "إرسال بلاغ للمشرفين",
        reportReasonLabel = "سبب البلاغ",
        reportSubmitted = "تم إرسال البلاغ إلى صندوق الإشراف!",
        moderationNoteLabel = "ملاحظة المشرف (اختياري)",
        reportedByLabel = "أُبلغ من:",
        hiddenPostBanner = "تم إخفاء هذا المنشور من قِبل الإشراف",
        warningsBadge = { n -> "$n تحذير" },
        statusActive = "نشط",
        statusSuspended = "مجمّد مؤقتاً",
        statusRemoved = "مُزال",
        searchMembersPlaceholder = "ابحث بالاسم أو المعرّف أو التخصص...",
        actionActivate = "تفعيل",
        actionSuspend = "تجميد",
        actionRemove = "إزالة",
        exportCsv = "تصدير CSV",
        csvExported = "تم تجهيز ملف CSV لمشاركة قائمة الأعضاء",
        memberStatusUpdated = "تم تحديث حالة العضو",
        noMatchingMembers = "لا يوجد أعضاء يطابقون البحث أو التصفية.",
        auditEmpty = "لا توجد عمليات إدارية مسجّلة بعد.",
        auditActorLabel = "المنفّذ",
        auditTargetLabel = "الهدف",
        officialBadge = "رسمي",
        publishBulletin = "نشر تعميم رسمي",
        bulletinPublished = "تم نشر التعميم الرسمي في تبويب الفريق!",
        markAsRead = "تأكيد القراءة",
        readConfirmed = "تمت القراءة",
        readersCount = { n -> "$n قرأ" },
        pinBulletinLabel = "تثبيت التعميم في أعلى تبويب الفريق"
    )

    AppLanguage.FR -> AdminStrings(
        language = AppLanguage.FR,
        adminConsoleTitle = "Console Admin",
        adminEntrySubtitle = "Rôles, vérifications, modération, membres, audit et annonces",
        demoModeToggleTitle = "Mode aperçu Admin",
        demoModeToggleHint = "Afficher la console avec des données de démo réalistes sans modifier la base",
        demoModeBanner = "MODE APERÇU — Données réalistes de démonstration",
        accessRestrictedTitle = "Accès réservé à l'administration",
        accessRestrictedBody = "Cet espace est réservé aux admins, coachs vérifiés et modérateurs Kairo.",
        enablePreviewButton = "Activer l'aperçu démo",
        tabRoles = "Rôles",
        tabVerification = "Vérif.",
        tabModeration = "Signalements",
        tabMembers = "Membres",
        tabAudit = "Audit",
        tabBulletins = "Annonces",
        roleAdmin = "Admin",
        roleCoach = "Coach vérifié",
        roleModerator = "Modérateur",
        roleTeamManager = "Chef d'équipe",
        roleAthlete = "Athlète",
        roleMember = "Membre",
        permissionsMatrixTitle = "Matrice des permissions",
        roleUpdated = "Rôle mis à jour avec succès",
        assignRoleLabel = "Modifier le rôle",
        permAdminDesc = "Contrôle complet des rôles, vérifications, modération, membres et audit.",
        permCoachDesc = "Annonces, plans d'entraînement, records officiels et adhésions.",
        permModeratorDesc = "Traitement des signalements, masquage/suppression et avertissements.",
        permTeamManagerDesc = "Gère uniquement son équipe active, ses paramètres et demandes — sans RBAC, Apex TKN ni approbation.",
        permMemberDesc = "Publication, chat d'équipe, signalements et demandes d'adhésion.",
        verificationSectionTitle = "Demandes de vérification",
        joinSectionTitle = "Demandes d'adhésion",
        requestReview = "À revoir",
        rejectWithReason = "Refuser avec motif",
        reasonLabel = "Motif / note de révision",
        reasonPlaceholder = "Expliquez la décision...",
        statusReview = "Révision requise",
        verificationBadgeActive = "Badge vérifié actif",
        noVerificationRequests = "Aucune demande de vérification.",
        reviewActionSaved = "Décision enregistrée instantanément",
        moderationEmpty = "Aucun signalement — tout est conforme !",
        statusOpen = "Ouvert",
        statusDismissed = "Ignoré",
        statusHidden = "Masqué",
        statusDeleted = "Supprimé",
        statusWarned = "Averti",
        actionDismiss = "Ignorer",
        actionHide = "Masquer",
        actionDelete = "Supprimer",
        actionWarn = "Avertir",
        reportPostAction = "Signaler la publication",
        reportCommentAction = "Signaler",
        reportDialogTitle = "Signaler aux modérateurs",
        reportReasonLabel = "Motif du signalement",
        reportSubmitted = "Signalement envoyé à la modération !",
        moderationNoteLabel = "Note modérateur (optionnel)",
        reportedByLabel = "Signalé par :",
        hiddenPostBanner = "Publication masquée par la modération",
        warningsBadge = { n -> "$n avert." },
        statusActive = "Actif",
        statusSuspended = "Suspendu",
        statusRemoved = "Retiré",
        searchMembersPlaceholder = "Rechercher nom, pseudo ou épreuve...",
        actionActivate = "Activer",
        actionSuspend = "Suspendre",
        actionRemove = "Retirer",
        exportCsv = "Exporter CSV",
        csvExported = "Fichier CSV prêt à être partagé",
        memberStatusUpdated = "Statut du membre mis à jour",
        noMatchingMembers = "Aucun membre ne correspond.",
        auditEmpty = "Aucune action administrative enregistrée.",
        auditActorLabel = "Par",
        auditTargetLabel = "Cible",
        officialBadge = "Officiel",
        publishBulletin = "Publier annonce officielle",
        bulletinPublished = "Annonce officielle publiée dans l'onglet Club !",
        markAsRead = "Marquer lu",
        readConfirmed = "Lu",
        readersCount = { n -> "$n lu(s)" },
        pinBulletinLabel = "Épingler en haut de l'onglet Club"
    )

    AppLanguage.EN -> AdminStrings(
        language = AppLanguage.EN,
        adminConsoleTitle = "Admin Console",
        adminEntrySubtitle = "Roles, verification, moderation, members, audit log & bulletins",
        demoModeToggleTitle = "Admin Preview Mode",
        demoModeToggleHint = "Explore the admin console with realistic sample data without altering live records",
        demoModeBanner = "PREVIEW MODE — Realistic Demo Data",
        accessRestrictedTitle = "Admin Access Restricted",
        accessRestrictedBody = "This console is reserved for authorized Kairo admins, verified coaches, and moderators.",
        enablePreviewButton = "Enable Demo Preview",
        tabRoles = "Roles",
        tabVerification = "Verify",
        tabModeration = "Reports",
        tabMembers = "Members",
        tabAudit = "Audit",
        tabBulletins = "Bulletins",
        roleAdmin = "Admin",
        roleCoach = "Verified Coach",
        roleModerator = "Moderator",
        roleTeamManager = "Team Manager",
        roleAthlete = "Athlete",
        roleMember = "Member",
        permissionsMatrixTitle = "Permissions Matrix",
        roleUpdated = "User role updated successfully",
        assignRoleLabel = "Change role",
        permAdminDesc = "Full control of roles, verification, moderation, members, audit & bulletins.",
        permCoachDesc = "Training plans, official PBs, announcements, and join reviews.",
        permModeratorDesc = "Handle reports, hide/delete content, and send member warnings.",
        permTeamManagerDesc = "Manages only their own active team, settings & requests — no RBAC, Apex TKN, or approvals.",
        permMemberDesc = "Post, react, chat with the team, report content, and request access.",
        verificationSectionTitle = "Identity & Coach Verification",
        joinSectionTitle = "Team Join Requests",
        requestReview = "Request Review",
        rejectWithReason = "Reject + Reason",
        reasonLabel = "Reason / Review note",
        reasonPlaceholder = "Explain the decision clearly...",
        statusReview = "Needs Review",
        verificationBadgeActive = "Verified badge active",
        noVerificationRequests = "No verification requests right now.",
        reviewActionSaved = "Decision saved and badge updated",
        moderationEmpty = "Queue is clear — no open reports!",
        statusOpen = "Open",
        statusDismissed = "Dismissed",
        statusHidden = "Hidden",
        statusDeleted = "Deleted",
        statusWarned = "Warned",
        actionDismiss = "Dismiss",
        actionHide = "Hide",
        actionDelete = "Delete",
        actionWarn = "Warn",
        reportPostAction = "Report post",
        reportCommentAction = "Report",
        reportDialogTitle = "Report to Moderation",
        reportReasonLabel = "Reason for report",
        reportSubmitted = "Report submitted to moderation queue!",
        moderationNoteLabel = "Moderator note (optional)",
        reportedByLabel = "Reported by:",
        hiddenPostBanner = "Hidden by moderation",
        warningsBadge = { n -> if (n == 1L) "1 warning" else "$n warnings" },
        statusActive = "Active",
        statusSuspended = "Suspended",
        statusRemoved = "Removed",
        searchMembersPlaceholder = "Search name, handle, or event...",
        actionActivate = "Activate",
        actionSuspend = "Suspend",
        actionRemove = "Remove",
        exportCsv = "Export CSV",
        csvExported = "CSV member roster ready to share",
        memberStatusUpdated = "Member status updated",
        noMatchingMembers = "No members match this filter.",
        auditEmpty = "No admin actions recorded yet.",
        auditActorLabel = "Actor",
        auditTargetLabel = "Target",
        officialBadge = "Official",
        publishBulletin = "Publish Official Bulletin",
        bulletinPublished = "Official bulletin published in Club tab!",
        markAsRead = "Mark Read",
        readConfirmed = "Read",
        readersCount = { n -> "$n read" },
        pinBulletinLabel = "Pin bulletin to top of Club tab"
    )
}
