package com.example.localization

import com.example.data.InAppThemePreset
import com.example.data.LiveGameType

data class ExpandedHubStrings(
    // Themes
    val themesTitle: String,
    val themesSubtitle: String,
    val themesRevertDefault: String,
    val themesBuyBtn: String,
    val themesApplyBtn: String,
    val themesActiveBadge: String,
    val themesOwnedBadge: String,
    val themesNoJlEnough: String,
    val themesAdminNote: String,
    // Remote Controller
    val remoteTitle: String,
    val remoteSubtitle: String,
    val remoteStartSession: String,
    val remoteEndSession: String,
    val remoteCodeLabel: String,
    val remoteExpiredMsg: String,
    val remoteNoAccessMsg: String,
    val remoteStartTimer: String,
    val remoteStopTimer: String,
    val remoteSplitTimer: String,
    val remoteResetTimer: String,
    val remoteRotateCard: String,
    val remoteTeamVoiceLabel: String,
    val remoteModReadOnlyNote: String,
    // Voice & Video Call
    val callAudioBtn: String,
    val callVideoBtn: String,
    val callConnectedLabel: String,
    val callMuteBtn: String,
    val callUnmuteBtn: String,
    val callFlipCameraBtn: String,
    val callAudioOnlyBtn: String,
    val callEndBtn: String,
    val callAdminBlockedMsg: String,
    val callPermissionMsg: String,
    val callFollowRequiredMsg: String,
    val callModAudioOnlyMsg: String,
    // Social Activity & Challenges
    val activityIndicatorLabel: String,
    val onlineNowLabel: String,
    val sharedTeamBadge: String,
    // Badge Studio
    val badgesShowcaseTitle: String,
    val badgeStudioTitle: String,
    val badgeCreateBtn: String,
    val badgeCloneBtn: String,
    val badgeArchiveBtn: String,
    val badgeGrantBtn: String,
    val badgeFreezeBtn: String,
    val badgeNameHint: String,
    val badgeDescHint: String,
    val badgeDisplayOnlyNote: String,
    // Live Games
    val gamesTitle: String,
    val gamesVoiceToggle: String,
    val gamesDisabledBanner: String,
    val gamesLeaderboardTitle: String,
    val gamesPlayBtn: String,
    val gamesReactionTap: String,
    val gamesReactionWait: String,
    val gamesReactionStart: String,
    val gamesTriviaNext: String,
    val gamesMemoryReset: String,
    val gamesConnectReset: String,
    val gamesScoreLabel: String,
    val gamesAdminSwitchLabel: String,
    // 4 Independent Draws
    val drawsTitle: String,
    val drawsAlgiersTzNote: String,
    val drawsJourTitle: String,
    val drawsJourOpen: String,
    val drawsJourRest: String,
    val drawsFridayTitle: String,
    val drawsFridayOpen: String,
    val drawsFridayClosed: String,
    val drawsFridayOdds: String,
    val drawsWinLossTitle: String,
    val drawsWinLossDesc: String,
    val drawsRareTokenTitle: String,
    val drawsRareTokenDesc: String,
    val drawsRollBtn: String,
    val drawsAdminGiftOnly: String,
    val emailPrivacyRowLabel: String
) {
    fun themeName(preset: InAppThemePreset): String = when (preset) {
        InAppThemePreset.DEFAULT -> themesRevertDefault
        InAppThemePreset.SOCIAL_DUSK -> when {
            themesTitle.startsWith("أغلفة") -> "غسق اجتماعي"
            themesTitle.startsWith("Thèmes") -> "Crépuscule social"
            else -> "Social Dusk"
        }
        InAppThemePreset.WARM_AMBER -> when {
            themesTitle.startsWith("أغلفة") -> "كهرمان دافئ"
            themesTitle.startsWith("Thèmes") -> "Ambre doux"
            else -> "Warm Amber"
        }
        InAppThemePreset.CALM_SLATE -> when {
            themesTitle.startsWith("أغلفة") -> "أردوازي هادئ"
            themesTitle.startsWith("Thèmes") -> "Ardoise calme"
            else -> "Calm Slate"
        }
        InAppThemePreset.TRACK_EMBER -> when {
            themesTitle.startsWith("أغلفة") -> "جمر المضمار"
            themesTitle.startsWith("Thèmes") -> "Braise de piste"
            else -> "Track Ember"
        }
        InAppThemePreset.GOLD_LANE -> when {
            themesTitle.startsWith("أغلفة") -> "الممر الذهبي"
            themesTitle.startsWith("Thèmes") -> "Couloir d'or"
            else -> "Gold Lane"
        }
        InAppThemePreset.STADIUM_NIGHT -> when {
            themesTitle.startsWith("أغلفة") -> "ليل الملعب"
            themesTitle.startsWith("Thèmes") -> "Nuit du stade"
            else -> "Stadium Night"
        }
        InAppThemePreset.SQUAD_COMMAND -> when {
            themesTitle.startsWith("أغلفة") -> "قيادة التشكيلة"
            themesTitle.startsWith("Thèmes") -> "Commandement"
            else -> "Squad Command"
        }
        InAppThemePreset.ROSTER_TEAL -> when {
            themesTitle.startsWith("أغلفة") -> "قائمة الفريق الفيروزية"
            themesTitle.startsWith("Thèmes") -> "Effectif turquoise"
            else -> "Roster Teal"
        }
        InAppThemePreset.TRIAGE_OBSIDIAN -> when {
            themesTitle.startsWith("أغلفة") -> "فرز أوبسيديان"
            themesTitle.startsWith("Thèmes") -> "Obsidienne modération"
            else -> "Triage Obsidian"
        }
        InAppThemePreset.MOD_CONTRAST -> when {
            themesTitle.startsWith("أغلفة") -> "تباين الإشراف"
            themesTitle.startsWith("Thèmes") -> "Contraste modérateur"
            else -> "Mod Contrast"
        }
    }

    fun gameLabel(game: LiveGameType): String = when {
        themesTitle.startsWith("أغلفة") -> game.labelAr
        themesTitle.startsWith("Thèmes") -> game.labelFr
        else -> game.labelEn
    }
}

fun expandedHubStringsFor(language: AppLanguage): ExpandedHubStrings = when (language) {
    AppLanguage.AR -> ExpandedHubStrings(
        themesTitle = "أغلفة التطبيق الداخلية (JL)",
        themesSubtitle = "تغيير داخل الواجهات فقط بدون تعديل أيقونة اللانشر أو إضافة تمويه ثقيل.",
        themesRevertDefault = "الغلاف الافتراضي",
        themesBuyBtn = "شراء بـ",
        themesApplyBtn = "تطبيق",
        themesActiveBadge = "مُفعّل",
        themesOwnedBadge = "مملوك",
        themesNoJlEnough = "رصيد JL غير كافٍ للشراء.",
        themesAdminNote = "وضع jlns-admin: معاينة وإدارة كل الأغلفة عبر المعاملات.",
        remoteTitle = "وحدة التحكم عن بُعد",
        remoteSubtitle = "رمز جلسة مؤقت قصير العمر (10 دقائق) بدون خدمات خلفية.",
        remoteStartSession = "إنشاء جلسة مؤقتة",
        remoteEndSession = "إنهاء الجلسة",
        remoteCodeLabel = "رمز الجلسة",
        remoteExpiredMsg = "انتهت الجلسة تلقائياً.",
        remoteNoAccessMsg = "وحدة التحكم غير مفعّلة لهذا الدور.",
        remoteStartTimer = "تشغيل",
        remoteStopTimer = "إيقاف",
        remoteSplitTimer = "لفة (Split)",
        remoteResetTimer = "تصفير",
        remoteRotateCard = "تدوير البطاقة / 3D",
        remoteTeamVoiceLabel = "القناة الصوتية للفريق",
        remoteModReadOnlyNote = "وضع المشرف: قراءة حالة الجلسة للمراقبة فقط.",
        callAudioBtn = "اتصال صوتي",
        callVideoBtn = "اتصال مرئي",
        callConnectedLabel = "مكالمة نشطة (بدون بث خلفي)",
        callMuteBtn = "كتم الميكروفون",
        callUnmuteBtn = "تشغيل الميكروفون",
        callFlipCameraBtn = "تبديل الكاميرا",
        callAudioOnlyBtn = "صوت فقط",
        callEndBtn = "إنهاء المكالمة",
        callAdminBlockedMsg = "ممنوع إجراء أي اتصال صوتي أو مرئي بحساب jlns-admin.",
        callPermissionMsg = "يرجى منح صلاحية الميكروفون/الكاميرا لإجراء المكالمة.",
        callFollowRequiredMsg = "الاتصال متاح للمتابَعين أو أعضاء نفس الفريق فقط.",
        callModAudioOnlyMsg = "وضع المشرف: اتصال صوتي فقط ضمن نطاق الإشراف.",
        activityIndicatorLabel = "مؤشر النشاط الاختياري",
        onlineNowLabel = "نشط الآن",
        sharedTeamBadge = "نفس الفريق",
        badgesShowcaseTitle = "شعارات وشارات JLNS المعتمدة",
        badgeStudioTitle = "استوديو شعارات JLNS (حصري للإدارة)",
        badgeCreateBtn = "إنشاء شعار",
        badgeCloneBtn = "استنساخ",
        badgeArchiveBtn = "أرشفة",
        badgeGrantBtn = "منح",
        badgeFreezeBtn = "تجميد",
        badgeNameHint = "اسم الشعار",
        badgeDescHint = "وصف مختصر يظهر عند النقر",
        badgeDisplayOnlyNote = "للعرض والهوية فقط — لا يمنح أي صلاحيات إضافية.",
        gamesTitle = "الألعاب المباشرة الأربع",
        gamesVoiceToggle = "صوت مباشر اختياري (مغلق افتراضياً)",
        gamesDisabledBanner = "الألعاب المباشرة موقوفة مؤقتاً من jlns-admin.",
        gamesLeaderboardTitle = "لوحة الصدارة الأسبوعية (أعلى 3 جوائز)",
        gamesPlayBtn = "العب الآن",
        gamesReactionTap = "انقر الآن!",
        gamesReactionWait = "استعد... انتظر اللون الذهبي",
        gamesReactionStart = "ابدأ اختبار الاستجابة",
        gamesTriviaNext = "السؤال التالي",
        gamesMemoryReset = "إعادة البطاقات",
        gamesConnectReset = "لوحة جديدة",
        gamesScoreLabel = "النقاط",
        gamesAdminSwitchLabel = "تفعيل الألعاب المباشرة",
        drawsTitle = "السحبات الأربع المستقلة",
        drawsAlgiersTzNote = "التوقيت المرجعي: Africa/Algiers",
        drawsJourTitle = "سحب اليوم (jour)",
        drawsJourOpen = "مفتوح (الأحد–الخميس)",
        drawsJourRest = "يوم راحة (الجمعة/السبت)",
        drawsFridayTitle = "سحب الجمعة",
        drawsFridayOpen = "مفتوح اليوم (الجمعة)",
        drawsFridayClosed = "مفتوح يوم الجمعة فقط",
        drawsFridayOdds = "100 JL (50%) • 200 JL (10%) • 500 JL (1.5%) • 10000 JL (0.01%) • 0 JL (38.49%)",
        drawsWinLossTitle = "ربح / خسارة (بالتذاكر فقط)",
        drawsWinLossDesc = "خصم 100 أو 50 JL، أو إضافة 25 أو 50 JL (لا يسمح برصيد سالب).",
        drawsRareTokenTitle = "التوكن النادر (بالتذاكر فقط)",
        drawsRareTokenDesc = "يمنح 0 إلى 5 توكن نادر كحد أقصى.",
        drawsRollBtn = "تنفيذ السحب",
        drawsAdminGiftOnly = "إهداء التذاكر حصري لـ jlns-admin. لا يوجد تحويل بين المستخدمين.",
        emailPrivacyRowLabel = "البريد الإلكتروني (الخصوصية والحساب)"
    )
    AppLanguage.FR -> ExpandedHubStrings(
        themesTitle = "Thèmes internes (JL)",
        themesSubtitle = "Personnalisation interne uniquement sans changer l'icône du lanceur ni flou lourd.",
        themesRevertDefault = "Thème par défaut",
        themesBuyBtn = "Acheter",
        themesApplyBtn = "Appliquer",
        themesActiveBadge = "Actif",
        themesOwnedBadge = "Acquis",
        themesNoJlEnough = "Solde JL insuffisant.",
        themesAdminNote = "Mode jlns-admin : aperçu et gestion de tous les thèmes.",
        remoteTitle = "Télécommande interne",
        remoteSubtitle = "Code de session temporaire (10 min) sans service en arrière-plan.",
        remoteStartSession = "Créer une session",
        remoteEndSession = "Terminer",
        remoteCodeLabel = "Code session",
        remoteExpiredMsg = "Session expirée automatiquement.",
        remoteNoAccessMsg = "Télécommande non activée pour ce rôle.",
        remoteStartTimer = "Démarrer",
        remoteStopTimer = "Stop",
        remoteSplitTimer = "Tour (Split)",
        remoteResetTimer = "Réinitialiser",
        remoteRotateCard = "Pivoter carte / 3D",
        remoteTeamVoiceLabel = "Canal vocal d'équipe",
        remoteModReadOnlyNote = "Mode modérateur : lecture seule.",
        callAudioBtn = "Appel audio",
        callVideoBtn = "Appel vidéo",
        callConnectedLabel = "Appel actif (sans flux arrière-plan)",
        callMuteBtn = "Couper micro",
        callUnmuteBtn = "Activer micro",
        callFlipCameraBtn = "Changer caméra",
        callAudioOnlyBtn = "Audio seul",
        callEndBtn = "Raccrocher",
        callAdminBlockedMsg = "Tout appel vers jlns-admin est strictement bloqué.",
        callPermissionMsg = "Autorisez le micro/caméra pour lancer l'appel.",
        callFollowRequiredMsg = "Appel limité aux abonnements ou membres de l'équipe.",
        callModAudioOnlyMsg = "Mode modérateur : audio uniquement.",
        activityIndicatorLabel = "Indicateur d'activité optionnel",
        onlineNowLabel = "En ligne",
        sharedTeamBadge = "Même équipe",
        badgesShowcaseTitle = "Badges officiels JLNS",
        badgeStudioTitle = "Studio Badges JLNS (admin)",
        badgeCreateBtn = "Créer",
        badgeCloneBtn = "Cloner",
        badgeArchiveBtn = "Archiver",
        badgeGrantBtn = "Accorder",
        badgeFreezeBtn = "Geler",
        badgeNameHint = "Nom du badge",
        badgeDescHint = "Description affichée au clic",
        badgeDisplayOnlyNote = "Affichage uniquement — aucun droit supplémentaire.",
        gamesTitle = "4 Jeux en direct",
        gamesVoiceToggle = "Voix en direct (coupée par défaut)",
        gamesDisabledBanner = "Jeux temporairement désactivés par jlns-admin.",
        gamesLeaderboardTitle = "Classement hebdomadaire (Top 3)",
        gamesPlayBtn = "Jouer",
        gamesReactionTap = "TOUCHEZ !",
        gamesReactionWait = "Préparez-vous... attendez l'or",
        gamesReactionStart = "Démarrer le test",
        gamesTriviaNext = "Question suivante",
        gamesMemoryReset = "Rejouer",
        gamesConnectReset = "Nouvelle grille",
        gamesScoreLabel = "Score",
        gamesAdminSwitchLabel = "Activer les jeux en direct",
        drawsTitle = "Les 4 tirages indépendants",
        drawsAlgiersTzNote = "Fuseau de référence : Africa/Algiers",
        drawsJourTitle = "Tirage Jour",
        drawsJourOpen = "Ouvert (dim–jeu)",
        drawsJourRest = "Repos (ven/sam)",
        drawsFridayTitle = "Tirage Vendredi",
        drawsFridayOpen = "Ouvert aujourd'hui",
        drawsFridayClosed = "Ouvert le vendredi uniquement",
        drawsFridayOdds = "100 JL (50%) • 200 JL (10%) • 500 JL (1.5%) • 10000 JL (0.01%) • 0 JL (38.49%)",
        drawsWinLossTitle = "Gain / Perte (tickets)",
        drawsWinLossDesc = "-100 ou -50 JL / +25 ou +50 JL (solde jamais négatif).",
        drawsRareTokenTitle = "Jeton Rare (tickets)",
        drawsRareTokenDesc = "0 à 5 jetons rares maximum.",
        drawsRollBtn = "Tirer",
        drawsAdminGiftOnly = "Don de tickets réservé à jlns-admin. Aucun transfert entre membres.",
        emailPrivacyRowLabel = "E-mail (Compte & Confidentialité)"
    )
    AppLanguage.EN -> ExpandedHubStrings(
        themesTitle = "In-App Themes (JL)",
        themesSubtitle = "Internal UI surfaces only — never changes launcher icon or adds heavy blur.",
        themesRevertDefault = "Default Theme",
        themesBuyBtn = "Buy",
        themesApplyBtn = "Apply",
        themesActiveBadge = "Active",
        themesOwnedBadge = "Owned",
        themesNoJlEnough = "Insufficient JL balance.",
        themesAdminNote = "jlns-admin mode: preview and manage all themes.",
        remoteTitle = "In-App Remote Controller",
        remoteSubtitle = "Short-lived session code (10 min), zero background services.",
        remoteStartSession = "Start Temp Session",
        remoteEndSession = "End Session",
        remoteCodeLabel = "Session Code",
        remoteExpiredMsg = "Session expired automatically.",
        remoteNoAccessMsg = "Remote controller is disabled for this role.",
        remoteStartTimer = "Start",
        remoteStopTimer = "Stop",
        remoteSplitTimer = "Split",
        remoteResetTimer = "Reset",
        remoteRotateCard = "Rotate Card / 3D",
        remoteTeamVoiceLabel = "Team Voice Channel",
        remoteModReadOnlyNote = "Moderator mode: read-only session monitor.",
        callAudioBtn = "Voice Call",
        callVideoBtn = "Video Call",
        callConnectedLabel = "Active Call (no background stream)",
        callMuteBtn = "Mute Mic",
        callUnmuteBtn = "Unmute Mic",
        callFlipCameraBtn = "Flip Camera",
        callAudioOnlyBtn = "Audio Only",
        callEndBtn = "End Call",
        callAdminBlockedMsg = "Calls to jlns-admin are strictly blocked.",
        callPermissionMsg = "Please grant microphone/camera permission to call.",
        callFollowRequiredMsg = "Calls are allowed with followed users or same team only.",
        callModAudioOnlyMsg = "Moderator mode: audio-only within scope.",
        activityIndicatorLabel = "Optional Activity Indicator",
        onlineNowLabel = "Active now",
        sharedTeamBadge = "Same Team",
        badgesShowcaseTitle = "Official JLNS Badges",
        badgeStudioTitle = "JLNS Badge Studio (Admin Only)",
        badgeCreateBtn = "Create",
        badgeCloneBtn = "Clone",
        badgeArchiveBtn = "Archive",
        badgeGrantBtn = "Grant",
        badgeFreezeBtn = "Freeze",
        badgeNameHint = "Badge title",
        badgeDescHint = "Description shown on tap",
        badgeDisplayOnlyNote = "Display only — grants zero extra privileges.",
        gamesTitle = "4 Live Games",
        gamesVoiceToggle = "Optional Live Voice (OFF by default)",
        gamesDisabledBanner = "Live games are paused by jlns-admin.",
        gamesLeaderboardTitle = "Weekly Leaderboard (Top 3 Prizes)",
        gamesPlayBtn = "Play",
        gamesReactionTap = "TAP NOW!",
        gamesReactionWait = "Ready... wait for gold",
        gamesReactionStart = "Start Reaction Test",
        gamesTriviaNext = "Next Question",
        gamesMemoryReset = "Reset Cards",
        gamesConnectReset = "New Board",
        gamesScoreLabel = "Score",
        gamesAdminSwitchLabel = "Enable Live Games",
        drawsTitle = "4 Independent Draws",
        drawsAlgiersTzNote = "Reference timezone: Africa/Algiers",
        drawsJourTitle = "Jour Draw",
        drawsJourOpen = "Open (Sun–Thu)",
        drawsJourRest = "Rest Day (Fri/Sat)",
        drawsFridayTitle = "Friday Draw",
        drawsFridayOpen = "Open Today (Friday)",
        drawsFridayClosed = "Open Fridays only",
        drawsFridayOdds = "100 JL (50%) • 200 JL (10%) • 500 JL (1.5%) • 10000 JL (0.01%) • 0 JL (38.49%)",
        drawsWinLossTitle = "Win / Loss (tickets only)",
        drawsWinLossDesc = "-100 or -50 JL / +25 or +50 JL (never negative balance).",
        drawsRareTokenTitle = "Rare Token (tickets only)",
        drawsRareTokenDesc = "0 to 5 rare tokens max.",
        drawsRollBtn = "Roll Draw",
        drawsAdminGiftOnly = "Ticket gifting is exclusive to jlns-admin. No user-to-user transfers.",
        emailPrivacyRowLabel = "Email (Account & Privacy)"
    )
}
