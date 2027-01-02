package com.example.localization

import com.example.data.JlsnRole
import com.example.data.RoleBadgeKey
import com.example.data.TeamVerifiedBadgeStyle

data class TeamBadgeStrings(
    val language: AppLanguage,
    // Publishing
    val publishAsTeamBtn: String,
    val publishComposerTitle: String,
    val publishModePost: String,
    val publishModeStory: String,
    val scopeLabel: String,
    val scopeTeamOnly: String,
    val scopePublic: String,
    val scopeTeamOnlyHint: String,
    val scopePublicHint: String,
    val captionHint: String,
    val publishSubmitBtn: String,
    val publishStory24hNote: String,
    val publicPostsDisabledMsg: String,
    val publicStoriesDisabledMsg: String,
    val publishedSuccessMsg: String,
    val teamStoriesStripTitle: String,
    val teamPublicFeedTitle: String,
    val teamFeedEmpty: String,
    // Story viewer & archive
    val storyExpiresInPrefix: String,
    val storyExpiredLabel: String,
    val storyViewersBtn: String,
    val storyViewersTitle: String,
    val storyNoViewers: String,
    val archiveTitle: String,
    val archiveEmpty: String,
    val archiveBtn: String,
    val archivedTag: String,
    // Team Verification dialog
    val verifiedDialogTitle: String,
    val verifiedGuidLabel: String,
    val verifiedReasonLabel: String,
    val verifiedDefaultReason: String,
    val verifiedCloseBtn: String,
    // Admin control sheet
    val adminSheetTitle: String,
    val adminSheetSubtitle: String,
    val adminTabTeams: String,
    val adminTabRoleBadges: String,
    val adminTabModeration: String,
    val adminSelectTeam: String,
    val adminTeamVerifiedToggle: String,
    val adminAllowPublicPosts: String,
    val adminAllowPublicStories: String,
    val adminChooseBadgeStyle: String,
    val adminRemoveTeamBadge: String,
    val adminReasonHint: String,
    val adminReasonRequired: String,
    val adminSaveTeamBtn: String,
    val adminGlobalDefaultTitle: String,
    val adminGrantAllBtn: String,
    val adminSaveRoleBtn: String,
    val adminResetInheritBtn: String,
    val adminStateInherited: String,
    val adminStateCustom: String,
    val adminHideAction: String,
    val adminArchiveAction: String,
    val adminDeleteAction: String,
    val adminReviewedBadge: String,
    val adminModerationEmpty: String,
    val adminOpenSheetBtn: String,
    val adminSavedMsg: String
) {
    fun teamBadgeStyleLabel(style: TeamVerifiedBadgeStyle): String = when (language) {
        AppLanguage.AR -> when (style) {
            TeamVerifiedBadgeStyle.SHIELD_ORANGE_GOLD -> "درع برتقالي/ذهبي"
            TeamVerifiedBadgeStyle.HEXAGON_MEDAL -> "وسام سداسي"
            TeamVerifiedBadgeStyle.GUID_CAPSULE -> "كبسولة GUID"
            TeamVerifiedBadgeStyle.DOUBLE_CHECK_PLATINUM -> "تحقق مزدوج بلاتيني"
            TeamVerifiedBadgeStyle.MINIMAL_WHITE_SHIELD -> "درع أبيض بسيط"
        }
        AppLanguage.FR -> when (style) {
            TeamVerifiedBadgeStyle.SHIELD_ORANGE_GOLD -> "Bouclier Orange/Or"
            TeamVerifiedBadgeStyle.HEXAGON_MEDAL -> "Médaille Hexagone"
            TeamVerifiedBadgeStyle.GUID_CAPSULE -> "Capsule GUID"
            TeamVerifiedBadgeStyle.DOUBLE_CHECK_PLATINUM -> "Double coche Platine"
            TeamVerifiedBadgeStyle.MINIMAL_WHITE_SHIELD -> "Bouclier blanc minimal"
        }
        AppLanguage.EN -> when (style) {
            TeamVerifiedBadgeStyle.SHIELD_ORANGE_GOLD -> "Orange/Gold Shield"
            TeamVerifiedBadgeStyle.HEXAGON_MEDAL -> "Hexagon Medal"
            TeamVerifiedBadgeStyle.GUID_CAPSULE -> "GUID Capsule"
            TeamVerifiedBadgeStyle.DOUBLE_CHECK_PLATINUM -> "Platinum Double Check"
            TeamVerifiedBadgeStyle.MINIMAL_WHITE_SHIELD -> "Minimal White Shield"
        }
    }

    fun roleLabel(role: JlsnRole): String = when (language) {
        AppLanguage.AR -> when (role) {
            JlsnRole.MODERATOR -> "مشرف (moderator)"
            JlsnRole.TEAM_MANAGER -> "إدارة الفريق (team_manager)"
            JlsnRole.COACH -> "مدرب (coach)"
            JlsnRole.ATHLETE -> "رياضي (athlete)"
            else -> "عضو (member)"
        }
        AppLanguage.FR -> when (role) {
            JlsnRole.MODERATOR -> "Modérateur"
            JlsnRole.TEAM_MANAGER -> "Gestion équipe"
            JlsnRole.COACH -> "Coach"
            JlsnRole.ATHLETE -> "Athlète"
            else -> "Membre"
        }
        AppLanguage.EN -> when (role) {
            JlsnRole.MODERATOR -> "Moderator"
            JlsnRole.TEAM_MANAGER -> "Team Manager"
            JlsnRole.COACH -> "Coach"
            JlsnRole.ATHLETE -> "Athlete"
            else -> "Member"
        }
    }

    fun roleBadgeLabel(key: RoleBadgeKey): String = when (key) {
        RoleBadgeKey.BLUE_VERIFIED_STANDARD -> when (language) {
            AppLanguage.AR -> "موثّق أزرق"
            AppLanguage.FR -> "Vérifié bleu"
            AppLanguage.EN -> "Blue Verified"
        }
        else -> key.key.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
}

fun teamBadgeStringsFor(language: AppLanguage): TeamBadgeStrings = when (language) {
    AppLanguage.AR -> TeamBadgeStrings(
        language = language,
        publishAsTeamBtn = "نشر باسم الفريق",
        publishComposerTitle = "نشر باسم الفريق",
        publishModePost = "منشور",
        publishModeStory = "قصة 24س",
        scopeLabel = "نطاق الظهور",
        scopeTeamOnly = "للفريق فقط",
        scopePublic = "للعامة",
        scopeTeamOnlyHint = "معزول بالكامل عن الفرق الأخرى وعن فئة العضو.",
        scopePublicHint = "يظهر الاسم الرسمي وGUID للعرض فقط. تبقى القوائم والحضور والخطط الداخلية مخفية.",
        captionHint = "اكتب وصفاً أو تحديثاً رسمياً للفريق...",
        publishSubmitBtn = "نشر الآن",
        publishStory24hNote = "تنتهي القصة تلقائياً بعد 24 ساعة بتوقيت الخادم وتُنقل إلى الأرشيف الخاص.",
        publicPostsDisabledMsg = "النشر العام للمنشورات معطّل لهذا الفريق من قِبل الإدارة.",
        publicStoriesDisabledMsg = "القصص العامة معطّلة لهذا الفريق من قِبل الإدارة.",
        publishedSuccessMsg = "تم النشر بنجاح باسم الفريق.",
        teamStoriesStripTitle = "قصص الفرق العامة (24س)",
        teamPublicFeedTitle = "منشورات الفرق العامة",
        teamFeedEmpty = "لا توجد منشورات أو قصص فريق نشطة حالياً.",
        storyExpiresInPrefix = "تنتهي خلال",
        storyExpiredLabel = "منتهية (مؤرشفة)",
        storyViewersBtn = "المشاهدون",
        storyViewersTitle = "سجل مشاهدات القصة",
        storyNoViewers = "لا توجد مشاهدات مسجلة بعد.",
        archiveTitle = "أرشيف قصص 24 ساعة",
        archiveEmpty = "لا توجد قصص مؤرشفة حالياً.",
        archiveBtn = "الأرشيف",
        archivedTag = "مؤرشف",
        verifiedDialogTitle = "فريق موثّق رسمياً",
        verifiedGuidLabel = "معرّف الفريق (GUID)",
        verifiedReasonLabel = "سبب التوثيق",
        verifiedDefaultReason = "اعتماد رسمي من إدارة JLNS Track بعد مراجعة بيانات الفريق.",
        verifiedCloseBtn = "إغلاق",
        adminSheetTitle = "لوحة شارات التوثيق ونشر الفرق",
        adminSheetSubtitle = "حصرية لـ jlns-admin • كل تعديل يمر بتدقيق ومفتاح idempotency",
        adminTabTeams = "توثيق الفرق",
        adminTabRoleBadges = "شارات الفئات",
        adminTabModeration = "الإشراف والأرشيف",
        adminSelectTeam = "اختر الفريق",
        adminTeamVerifiedToggle = "توثيق الفريق ديناميكياً",
        adminAllowPublicPosts = "السماح بالمنشورات العامة",
        adminAllowPublicStories = "السماح بالقصص العامة (24س)",
        adminChooseBadgeStyle = "اختر نمط شارة الفريق",
        adminRemoveTeamBadge = "إزالة التوثيق",
        adminReasonHint = "سبب الإدارة الإلزامي (3 أحرف على الأقل)",
        adminReasonRequired = "أدخل سبب الإدارة الإلزامي أولاً (3 أحرف على الأقل).",
        adminSaveTeamBtn = "حفظ إعدادات الفريق",
        adminGlobalDefaultTitle = "الشارة الافتراضية العامة",
        adminGrantAllBtn = "منح للجميع",
        adminSaveRoleBtn = "حفظ الفئة",
        adminResetInheritBtn = "إرجاع إلى الافتراضي",
        adminStateInherited = "موروث",
        adminStateCustom = "مخصّص",
        adminHideAction = "إخفاء",
        adminArchiveAction = "أرشفة",
        adminDeleteAction = "حذف",
        adminReviewedBadge = "تمت المراجعة",
        adminModerationEmpty = "لا توجد منشورات أو قصص عامة قيد الإشراف.",
        adminOpenSheetBtn = "شارات الفرق والفئات",
        adminSavedMsg = "تم حفظ التغيير وتسجيله في سجل التدقيق."
    )
    AppLanguage.FR -> TeamBadgeStrings(
        language = language,
        publishAsTeamBtn = "Publier pour l'équipe",
        publishComposerTitle = "Publier en tant qu'équipe",
        publishModePost = "Post",
        publishModeStory = "Story 24h",
        scopeLabel = "Visibilité",
        scopeTeamOnly = "Équipe uniquement",
        scopePublic = "Public",
        scopeTeamOnlyHint = "Strictement isolé des autres équipes et des membres.",
        scopePublicHint = "Affiche le nom officiel et le GUID. Présences et plans restent masqués.",
        captionHint = "Écrivez une mise à jour officielle de l'équipe...",
        publishSubmitBtn = "Publier",
        publishStory24hNote = "La story expire après 24h (heure serveur) et est archivée automatiquement.",
        publicPostsDisabledMsg = "Les posts publics sont désactivés pour cette équipe.",
        publicStoriesDisabledMsg = "Les stories publiques sont désactivées pour cette équipe.",
        publishedSuccessMsg = "Publication enregistrée pour l'équipe.",
        teamStoriesStripTitle = "Stories publiques d'équipes (24h)",
        teamPublicFeedTitle = "Publications publiques d'équipes",
        teamFeedEmpty = "Aucun post ou story d'équipe actif.",
        storyExpiresInPrefix = "Expire dans",
        storyExpiredLabel = "Expirée (archivée)",
        storyViewersBtn = "Vues",
        storyViewersTitle = "Journal des vues",
        storyNoViewers = "Aucune vue enregistrée.",
        archiveTitle = "Archive Stories 24h",
        archiveEmpty = "Aucune story archivée.",
        archiveBtn = "Archive",
        archivedTag = "Archivé",
        verifiedDialogTitle = "Équipe officiellement vérifiée",
        verifiedGuidLabel = "Identifiant équipe (GUID)",
        verifiedReasonLabel = "Motif de vérification",
        verifiedDefaultReason = "Équipe approuvée par l'administration JLNS Track.",
        verifiedCloseBtn = "Fermer",
        adminSheetTitle = "Badges & Publication des équipes",
        adminSheetSubtitle = "Exclusif jlns-admin • Journalisé avec idempotency",
        adminTabTeams = "Vérification équipes",
        adminTabRoleBadges = "Badges rôles",
        adminTabModeration = "Modération & Archive",
        adminSelectTeam = "Sélectionner l'équipe",
        adminTeamVerifiedToggle = "Équipe vérifiée",
        adminAllowPublicPosts = "Autoriser les posts publics",
        adminAllowPublicStories = "Autoriser les stories publiques",
        adminChooseBadgeStyle = "Style du badge équipe",
        adminRemoveTeamBadge = "Retirer le badge",
        adminReasonHint = "Motif admin obligatoire (min. 3 car.)",
        adminReasonRequired = "Veuillez saisir un motif admin (min. 3 caractères).",
        adminSaveTeamBtn = "Enregistrer l'équipe",
        adminGlobalDefaultTitle = "Badge par défaut global",
        adminGrantAllBtn = "Appliquer à tous",
        adminSaveRoleBtn = "Enregistrer le rôle",
        adminResetInheritBtn = "Revenir au défaut",
        adminStateInherited = "Hérité",
        adminStateCustom = "Personnalisé",
        adminHideAction = "Masquer",
        adminArchiveAction = "Archiver",
        adminDeleteAction = "Supprimer",
        adminReviewedBadge = "Examiné",
        adminModerationEmpty = "Aucun contenu public d'équipe à modérer.",
        adminOpenSheetBtn = "Badges équipes & rôles",
        adminSavedMsg = "Modification enregistrée dans le journal d'audit."
    )
    AppLanguage.EN -> TeamBadgeStrings(
        language = language,
        publishAsTeamBtn = "Publish as Team",
        publishComposerTitle = "Publish as Team",
        publishModePost = "Post",
        publishModeStory = "24h Story",
        scopeLabel = "Audience scope",
        scopeTeamOnly = "Team only",
        scopePublic = "Public",
        scopeTeamOnlyHint = "Strictly isolated from other teams and from member accounts.",
        scopePublicHint = "Shows official team name and GUID for display only. Rosters & attendance stay hidden.",
        captionHint = "Write an official team update...",
        publishSubmitBtn = "Publish now",
        publishStory24hNote = "Stories expire after 24h (server time) and move to private archive automatically.",
        publicPostsDisabledMsg = "Public posts are disabled for this team by admin.",
        publicStoriesDisabledMsg = "Public stories are disabled for this team by admin.",
        publishedSuccessMsg = "Published successfully as team.",
        teamStoriesStripTitle = "Public Team Stories (24h)",
        teamPublicFeedTitle = "Public Team Posts",
        teamFeedEmpty = "No active team posts or stories yet.",
        storyExpiresInPrefix = "Expires in",
        storyExpiredLabel = "Expired (archived)",
        storyViewersBtn = "Viewers",
        storyViewersTitle = "Story Viewer Log",
        storyNoViewers = "No views recorded yet.",
        archiveTitle = "24h Stories Archive",
        archiveEmpty = "No archived stories yet.",
        archiveBtn = "Archive",
        archivedTag = "Archived",
        verifiedDialogTitle = "Officially Verified Team",
        verifiedGuidLabel = "Team GUID",
        verifiedReasonLabel = "Verification Reason",
        verifiedDefaultReason = "Verified by JLNS Track administration after team review.",
        verifiedCloseBtn = "Close",
        adminSheetTitle = "Team Badges & Publishing Control",
        adminSheetSubtitle = "jlns-admin exclusive • Audited with idempotencyKey",
        adminTabTeams = "Team Verification",
        adminTabRoleBadges = "Role Badges",
        adminTabModeration = "Moderation & Archive",
        adminSelectTeam = "Select team",
        adminTeamVerifiedToggle = "Dynamically verify team",
        adminAllowPublicPosts = "Allow public posts",
        adminAllowPublicStories = "Allow public 24h stories",
        adminChooseBadgeStyle = "Choose team badge style",
        adminRemoveTeamBadge = "Remove verification",
        adminReasonHint = "Mandatory admin reason (min 3 chars)",
        adminReasonRequired = "Please enter an admin reason (min 3 chars).",
        adminSaveTeamBtn = "Save team settings",
        adminGlobalDefaultTitle = "Global default badge",
        adminGrantAllBtn = "Grant to all",
        adminSaveRoleBtn = "Save role",
        adminResetInheritBtn = "Reset to default",
        adminStateInherited = "Inherited",
        adminStateCustom = "Custom",
        adminHideAction = "Hide",
        adminArchiveAction = "Archive",
        adminDeleteAction = "Delete",
        adminReviewedBadge = "Reviewed",
        adminModerationEmpty = "No public team posts or stories to moderate.",
        adminOpenSheetBtn = "Team & Role Badges",
        adminSavedMsg = "Saved and logged in audit trail."
    )
}
