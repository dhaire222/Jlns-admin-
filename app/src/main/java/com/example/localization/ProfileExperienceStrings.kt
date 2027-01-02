package com.example.localization

import com.example.data.ChatWallpaperPreset
import com.example.data.DrawSectionType
import com.example.data.MediaQualityPreset

data class ProfileExperienceStrings(
    val fullProfileTitle: String,
    val privateAccountHeaderHint: String,
    val adminProtectedNotice: String,
    val adminProtectedNoDm: String,
    val adminControlsSectionTitle: String,
    val editProfileBtn: String,
    val avatar3dToggle: String,
    val avatarLiteToggle: String,
    val avatar3dFallbackHint: String,
    val avatar3dTapHint: String,
    val streakAthleteLabel: String,
    val streakMemberLabel: String,
    val restDayBadge: String,
    val teamGuidLabel: String,
    val achievementsStripTitle: String,
    val cardGalleryTitle: String,
    val activeNoteTitle: String,
    val muteAction: String,
    val unmuteAction: String,
    val blockAction: String,
    val unblockAction: String,
    val mutedBanner: String,
    val blockedBanner: String,
    val followersLazyLabel: String,
    val followingLabel: String,
    val postsLabel: String,
    val loadMoreLabel: String,
    // Story-Style Notes
    val notesBarTitle: String,
    val addNoteBtn: String,
    val notePlaceholder: String,
    val noteMoodLabel: String,
    val noteCloseFriendsLabel: String,
    val noteDurationLabel: String,
    val noteReplyPlaceholder: String,
    val noteReplySentMsg: String,
    val noteSavedMsg: String,
    // 60s Voice Note
    val voiceRecordBtn: String,
    val voiceStopBtn: String,
    val voiceSendBtn: String,
    val voiceRedoBtn: String,
    val voiceLimitReachedMsg: String,
    val voicePermissionNeededMsg: String,
    val voicePlayingLabel: String,
    val voiceNoteBadge: String,
    // Chat Wallpapers & Media Quality
    val chatWallpaperTitle: String,
    val mediaQualityTitle: String,
    val saveMediaBtn: String,
    val mediaSavedMsg: String,
    val attachPhotoBtn: String,
    val attachSongBtn: String,
    // External Songs
    val externalSongTitle: String,
    val songProviderLabel: String,
    val songTrackLabel: String,
    val songArtistLabel: String,
    val songUrlLabel: String,
    val songStartSecLabel: String,
    val songUrlInvalidHint: String,
    val songOpenExternalBtn: String,
    val reelAudioMuteLabel: String,
    val reelAudioLocalLabel: String,
    // Cumulative Plans, VIP & 4 Draws
    val cumulativePerksTitle: String,
    val perkWeeklySummary: String,
    val perkMonthlySummary: String,
    val perkYearlySummary: String,
    val perkJlnsPlusUnchanged: String,
    val perkVipAdminOnlySummary: String,
    val perkExpiredStickyNotice: String,
    val fourDrawsTitle: String,
    val drawsAdminGiftOnlyNote: String,
    val memberIsolationBadge: String,
    val startTabPrefLabel: String,
    val vipFrameLabel: String,
    val vipBadgeShimmerHint: String,
    val stickySavedHint: String,
    val closeFriendsTag: String
) {
    fun wallpaperLabel(preset: ChatWallpaperPreset): String = when (preset) {
        ChatWallpaperPreset.DEFAULT -> when {
            fullProfileTitle.startsWith("الملف") -> "الافتراضي"
            fullProfileTitle.startsWith("Profil") -> "Par défaut"
            else -> "Default"
        }
        ChatWallpaperPreset.OBSIDIAN_GOLD -> when {
            fullProfileTitle.startsWith("الملف") -> "داكن ذهبي"
            fullProfileTitle.startsWith("Profil") -> "Or obsidienne"
            else -> "Obsidian Gold"
        }
        ChatWallpaperPreset.TRACK_EMBER -> when {
            fullProfileTitle.startsWith("الملف") -> "جمر المضمار"
            fullProfileTitle.startsWith("Profil") -> "Braise de piste"
            else -> "Track Ember"
        }
        ChatWallpaperPreset.NIGHT_TEAL -> when {
            fullProfileTitle.startsWith("الملف") -> "ليل فيروزي"
            fullProfileTitle.startsWith("Profil") -> "Turquoise nuit"
            else -> "Night Teal"
        }
        ChatWallpaperPreset.ROYAL_SLATE -> when {
            fullProfileTitle.startsWith("الملف") -> "أردوازي ملكي"
            fullProfileTitle.startsWith("Profil") -> "Ardoise royale"
            else -> "Royal Slate"
        }
    }

    fun mediaQualityLabel(preset: MediaQualityPreset): String = when (preset) {
        MediaQualityPreset.DATA_SAVER -> when {
            fullProfileTitle.startsWith("الملف") -> "توفير البيانات (720p)"
            fullProfileTitle.startsWith("Profil") -> "Économie (720p)"
            else -> "Data Saver (720p)"
        }
        MediaQualityPreset.STANDARD -> when {
            fullProfileTitle.startsWith("الملف") -> "قياسي (1080p)"
            fullProfileTitle.startsWith("Profil") -> "Standard (1080p)"
            else -> "Standard (1080p)"
        }
        MediaQualityPreset.HD -> when {
            fullProfileTitle.startsWith("الملف") -> "عالي الدقة HD"
            fullProfileTitle.startsWith("Profil") -> "HD"
            else -> "HD"
        }
    }

    fun drawLabel(section: DrawSectionType): String = when (section) {
        DrawSectionType.JOUR -> when {
            fullProfileTitle.startsWith("الملف") -> "سحب اليوم (jour)"
            fullProfileTitle.startsWith("Profil") -> "Tirage Jour"
            else -> "Jour Draw"
        }
        DrawSectionType.FRIDAY -> when {
            fullProfileTitle.startsWith("الملف") -> "سحب الجمعة"
            fullProfileTitle.startsWith("Profil") -> "Tirage Vendredi"
            else -> "Friday Draw"
        }
        DrawSectionType.WIN_LOSS -> when {
            fullProfileTitle.startsWith("الملف") -> "ربح / خسارة"
            fullProfileTitle.startsWith("Profil") -> "Gain / Perte"
            else -> "Win / Loss"
        }
        DrawSectionType.RARE_TOKEN -> when {
            fullProfileTitle.startsWith("الملف") -> "التوكن النادر"
            fullProfileTitle.startsWith("Profil") -> "Jeton Rare"
            else -> "Rare Token"
        }
    }
}

fun profileExperienceStringsFor(language: AppLanguage): ProfileExperienceStrings = when (language) {
    AppLanguage.AR -> ProfileExperienceStrings(
        fullProfileTitle = "الملف الشخصي",
        privateAccountHeaderHint = "هذا الحساب خاص — أرسل طلب متابعة للعرض",
        adminProtectedNotice = "حساب الإدارة محمي: لا تُقبل طلبات المتابعة أو التحديات أو الرسائل المباشرة.",
        adminProtectedNoDm = "لا يمكن فتح دردشة مباشرة أو طلب متابعة مع حساب الإدارة (jlns-admin).",
        adminControlsSectionTitle = "أدوات jlns-admin الحصرية (Transaction + سجل التدقيق)",
        editProfileBtn = "تعديل الملف",
        avatar3dToggle = "3D",
        avatarLiteToggle = "خفيف",
        avatar3dFallbackHint = "تم تفعيل العرض الثابت الخفيف (بدون WebGL / دون اتصال).",
        avatar3dTapHint = "اسحب للتدوير أو انقر للحركة",
        streakAthleteLabel = "ستريك الرياضي",
        streakMemberLabel = "ستريك العضو",
        restDayBadge = "راحة",
        teamGuidLabel = "معرّف الفريق",
        achievementsStripTitle = "الأرقام والإنجازات المثبتة",
        cardGalleryTitle = "معرض البطاقات المختار",
        activeNoteTitle = "Note نشطة",
        muteAction = "كتم",
        unmuteAction = "إلغاء الكتم",
        blockAction = "حظر",
        unblockAction = "إلغاء الحظر",
        mutedBanner = "هذا الحساب مكتوم محلياً.",
        blockedBanner = "هذا الحساب محظور محلياً.",
        followersLazyLabel = "متابعون",
        followingLabel = "يتابع",
        postsLabel = "منشورات",
        loadMoreLabel = "تحميل المزيد",
        notesBarTitle = "ملاحظات (Notes)",
        addNoteBtn = "أضف Note",
        notePlaceholder = "شارك حالة قصيرة...",
        noteMoodLabel = "المزاج",
        noteCloseFriendsLabel = "الأصدقاء المقربون فقط",
        noteDurationLabel = "المدة",
        noteReplyPlaceholder = "رد سريع مباشر...",
        noteReplySentMsg = "تم إرسال الرد على الملاحظة.",
        noteSavedMsg = "تم نشر الملاحظة.",
        voiceRecordBtn = "تسجيل صوتي",
        voiceStopBtn = "إيقاف",
        voiceSendBtn = "إرسال",
        voiceRedoBtn = "إعادة",
        voiceLimitReachedMsg = "تم بلوغ الحد الأقصى (01:00 — دقيقة واحدة).",
        voicePermissionNeededMsg = "اسمح بصلاحية الميكروفون لتسجيل رسالة صوتية.",
        voicePlayingLabel = "رسالة صوتية",
        voiceNoteBadge = "صوت",
        chatWallpaperTitle = "خلفية الدردشة",
        mediaQualityTitle = "جودة الوسائط",
        saveMediaBtn = "حفظ",
        mediaSavedMsg = "تم حفظ الملف عبر التخزين الآمن (Scoped Storage).",
        attachPhotoBtn = "صورة",
        attachSongBtn = "أغنية",
        externalSongTitle = "إرفاق أغنية خارجية",
        songProviderLabel = "المنصة",
        songTrackLabel = "اسم الأغنية",
        songArtistLabel = "الفنان",
        songUrlLabel = "رابط https:// (Spotify / YouTube Music)",
        songStartSecLabel = "ثانية البداية",
        songUrlInvalidHint = "أدخل رابط https:// صالحاً من Spotify أو YouTube Music فقط.",
        songOpenExternalBtn = "فتح",
        reelAudioMuteLabel = "كتم الصوت",
        reelAudioLocalLabel = "صوت محلي/مرخّص",
        cumulativePerksTitle = "التدرّج التراكمي للباقات (بدون تسرّب بين الأدوار)",
        perkWeeklySummary = "أسبوعية (7 أيام): جودة وسائط/ريلز أعلى، إحصاءات سريعة، قوالب بداية.",
        perkMonthlySummary = "شهرية (30 يوماً): كل مزايا الأسبوعية + أرشيف أوسع وقوالب أرقى وتخصيص أوسع.",
        perkYearlySummary = "سنوية (365 يوماً): كل مزايا الشهرية + تصدير أوسع وشارة داعم وتخصيص أعمق.",
        perkJlnsPlusUnchanged = "Kairo++: تبقى مزاياها مستقلة كما هي (وضع الشبح، خطوط، أيقونة، تثبيت).",
        perkVipAdminOnlySummary = "VIP (منح إداري حصري من jlns-admin): شارة لامعة عند اللمس، إطار تكريمي، مدة Note مرنة، أولوية دعم.",
        perkExpiredStickyNotice = "انتهت الباقة المؤقتة: تم إيقاف المزايا المؤقتة فوراً مع الاحتفاظ بتفضيلاتك المحفوظة عند التجديد.",
        fourDrawsTitle = "السحبات الأربع وتذاكرك",
        drawsAdminGiftOnlyNote = "إهداء التذاكر حصري لـ jlns-admin. لا يوجد تحويل بين المستخدمين أو مضاعفة نقاط.",
        memberIsolationBadge = "مساحة العضو المعزولة",
        startTabPrefLabel = "تبويب البداية المحفوظ",
        vipFrameLabel = "إطار VIP التكريمي",
        vipBadgeShimmerHint = "انقر على شارة VIP للمعة خفيفة",
        stickySavedHint = "تُحفظ إعداداتك محلياً ولا تُصفَّر عند تغيير التبويب أو إعادة الفتح.",
        closeFriendsTag = "مقربون"
    )
    AppLanguage.FR -> ProfileExperienceStrings(
        fullProfileTitle = "Profil complet",
        privateAccountHeaderHint = "Ce compte est privé — envoyez une demande pour voir le contenu",
        adminProtectedNotice = "Compte admin protégé : suivis, défis et messages directs bloqués.",
        adminProtectedNoDm = "Impossible d'ouvrir une discussion ou de suivre jlns-admin.",
        adminControlsSectionTitle = "Outils jlns-admin exclusifs (Transaction + Audit)",
        editProfileBtn = "Modifier le profil",
        avatar3dToggle = "3D",
        avatarLiteToggle = "Léger",
        avatar3dFallbackHint = "Aperçu léger statique activé (hors ligne / sans WebGL).",
        avatar3dTapHint = "Glisser pour pivoter ou toucher",
        streakAthleteLabel = "Série athlète",
        streakMemberLabel = "Série membre",
        restDayBadge = "Repos",
        teamGuidLabel = "GUID d'équipe",
        achievementsStripTitle = "Records & réussites épinglés",
        cardGalleryTitle = "Galerie de cartes",
        activeNoteTitle = "Note active",
        muteAction = "Muet",
        unmuteAction = "Rétablir",
        blockAction = "Bloquer",
        unblockAction = "Débloquer",
        mutedBanner = "Ce compte est mis en sourdine localement.",
        blockedBanner = "Ce compte est bloqué localement.",
        followersLazyLabel = "Abonnés",
        followingLabel = "Abonnements",
        postsLabel = "Publications",
        loadMoreLabel = "Charger plus",
        notesBarTitle = "Notes",
        addNoteBtn = "Ajouter Note",
        notePlaceholder = "Partagez une courte note...",
        noteMoodLabel = "Humeur",
        noteCloseFriendsLabel = "Amis proches uniquement",
        noteDurationLabel = "Durée",
        noteReplyPlaceholder = "Réponse rapide directe...",
        noteReplySentMsg = "Réponse à la note envoyée.",
        noteSavedMsg = "Note publiée.",
        voiceRecordBtn = "Vocal",
        voiceStopBtn = "Arrêter",
        voiceSendBtn = "Envoyer",
        voiceRedoBtn = "Refaire",
        voiceLimitReachedMsg = "Limite maximale atteinte (01:00 — 1 minute).",
        voicePermissionNeededMsg = "Autorisez le microphone pour enregistrer un message vocal.",
        voicePlayingLabel = "Message vocal",
        voiceNoteBadge = "Audio",
        chatWallpaperTitle = "Fond de discussion",
        mediaQualityTitle = "Qualité média",
        saveMediaBtn = "Enregistrer",
        mediaSavedMsg = "Fichier enregistré via Scoped Storage.",
        attachPhotoBtn = "Photo",
        attachSongBtn = "Musique",
        externalSongTitle = "Joindre un titre externe",
        songProviderLabel = "Source",
        songTrackLabel = "Titre",
        songArtistLabel = "Artiste",
        songUrlLabel = "Lien https:// (Spotify / YouTube Music)",
        songStartSecLabel = "Début (sec)",
        songUrlInvalidHint = "Utilisez un lien https:// valide Spotify ou YouTube Music.",
        songOpenExternalBtn = "Ouvrir",
        reelAudioMuteLabel = "Muet",
        reelAudioLocalLabel = "Audio local/licencié",
        cumulativePerksTitle = "Avantages cumulatifs (isolation stricte par rôle)",
        perkWeeklySummary = "Hebdo (7j) : qualité média/reels supérieure, stats rapides, modèles débutant.",
        perkMonthlySummary = "Mensuel (30j) : + archive étendue, modèles avancés, personnalisation élargie.",
        perkYearlySummary = "Annuel (365j) : + export élargi, badge supporter, personnalisation complète.",
        perkJlnsPlusUnchanged = "Kairo++ : avantages inchangés (mode fantôme, polices, icône, épingles).",
        perkVipAdminOnlySummary = "VIP (octroi jlns-admin uniquement) : badge tactile, cadre sobre, Note flexible, support prioritaire.",
        perkExpiredStickyNotice = "Forfait expiré : avantages temporaires coupés, vos préférences restent sauvegardées.",
        fourDrawsTitle = "Les 4 tirages et vos tickets",
        drawsAdminGiftOnlyNote = "Don de tickets réservé à jlns-admin. Aucun transfert entre membres ni multiplicateur.",
        memberIsolationBadge = "Espace membre isolé",
        startTabPrefLabel = "Onglet de démarrage sauvegardé",
        vipFrameLabel = "Cadre VIP",
        vipBadgeShimmerHint = "Touchez le badge VIP pour un léger reflet",
        stickySavedHint = "Vos préférences restent sauvegardées localement sans réinitialisation.",
        closeFriendsTag = "Proches"
    )
    AppLanguage.EN -> ProfileExperienceStrings(
        fullProfileTitle = "Full Profile",
        privateAccountHeaderHint = "This account is private — send a follow request to view",
        adminProtectedNotice = "Admin account protected: follow requests, challenges, and direct messages are disabled.",
        adminProtectedNoDm = "Direct chat or follow requests to jlns-admin are blocked.",
        adminControlsSectionTitle = "Exclusive jlns-admin Controls (Transaction + Audit Log)",
        editProfileBtn = "Edit Profile",
        avatar3dToggle = "3D",
        avatarLiteToggle = "Lite",
        avatar3dFallbackHint = "Lightweight static avatar active (offline / no WebGL).",
        avatar3dTapHint = "Drag to rotate or tap to pose",
        streakAthleteLabel = "Athlete Streak",
        streakMemberLabel = "Member Streak",
        restDayBadge = "Rest",
        teamGuidLabel = "Team GUID",
        achievementsStripTitle = "Pinned Achievements & Records",
        cardGalleryTitle = "Curated Card Gallery",
        activeNoteTitle = "Active Note",
        muteAction = "Mute",
        unmuteAction = "Unmute",
        blockAction = "Block",
        unblockAction = "Unblock",
        mutedBanner = "This account is muted locally.",
        blockedBanner = "This account is blocked locally.",
        followersLazyLabel = "Followers",
        followingLabel = "Following",
        postsLabel = "Posts",
        loadMoreLabel = "Load more",
        notesBarTitle = "Notes",
        addNoteBtn = "Add Note",
        notePlaceholder = "Share a short note...",
        noteMoodLabel = "Mood",
        noteCloseFriendsLabel = "Close Friends only",
        noteDurationLabel = "Duration",
        noteReplyPlaceholder = "Quick direct reply...",
        noteReplySentMsg = "Reply to note sent.",
        noteSavedMsg = "Note posted.",
        voiceRecordBtn = "Voice",
        voiceStopBtn = "Stop",
        voiceSendBtn = "Send",
        voiceRedoBtn = "Redo",
        voiceLimitReachedMsg = "Maximum duration reached (01:00 — 1 minute).",
        voicePermissionNeededMsg = "Allow microphone permission to record a voice note.",
        voicePlayingLabel = "Voice note",
        voiceNoteBadge = "Voice",
        chatWallpaperTitle = "Chat Wallpaper",
        mediaQualityTitle = "Media Quality",
        saveMediaBtn = "Save",
        mediaSavedMsg = "Saved via Scoped Storage.",
        attachPhotoBtn = "Photo",
        attachSongBtn = "Song",
        externalSongTitle = "Attach External Song",
        songProviderLabel = "Provider",
        songTrackLabel = "Track title",
        songArtistLabel = "Artist",
        songUrlLabel = "https:// URL (Spotify / YouTube Music)",
        songStartSecLabel = "Start sec",
        songUrlInvalidHint = "Enter a valid https:// Spotify or YouTube Music link.",
        songOpenExternalBtn = "Open",
        reelAudioMuteLabel = "Mute Audio",
        reelAudioLocalLabel = "Local/Licensed Audio",
        cumulativePerksTitle = "Cumulative Plan Perks (Zero Cross-Leakage)",
        perkWeeklySummary = "Weekly (7d): Higher media/reels quality, quick stats, starter templates.",
        perkMonthlySummary = "Monthly (30d): + Wider archive, richer templates, broader customization.",
        perkYearlySummary = "Yearly (365d): + Expanded export, supporter badge, deep customization.",
        perkJlnsPlusUnchanged = "Kairo++: Existing perks remain unchanged (Ghost Mode, fonts, icon, pins).",
        perkVipAdminOnlySummary = "VIP (jlns-admin grant only): Touch shimmer badge, light frame, flexible Note, priority support.",
        perkExpiredStickyNotice = "Plan expired: temporary perks paused immediately; your saved preferences remain intact.",
        fourDrawsTitle = "The 4 Draws & Your Tickets",
        drawsAdminGiftOnlyNote = "Ticket gifting is exclusive to jlns-admin. No user transfers or point multipliers.",
        memberIsolationBadge = "Isolated Member Space",
        startTabPrefLabel = "Saved Start Tab",
        vipFrameLabel = "VIP Honor Frame",
        vipBadgeShimmerHint = "Tap VIP badge for subtle shine",
        stickySavedHint = "Preferences persist locally and never reset on tab switch or restart.",
        closeFriendsTag = "Close"
    )
}
