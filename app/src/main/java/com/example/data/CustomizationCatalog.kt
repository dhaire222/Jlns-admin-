package com.example.data

import com.example.localization.AppLanguage

/**
 * RBAC-Scoped Customization Catalog & Secondary Cosmetic Titles (Zero Cross-Leakage).
 *
 * SECURITY ARCHITECTURE:
 *  - Every customization item belongs strictly to one `CustomizationSection`.
 *  - `member` accounts can NEVER see, purchase, or activate items belonging to
 *    `ATHLETE_COACH`, `TEAM_MANAGER`, or `MODERATOR` (unless explicitly granted by
 *    `jlns-admin` via `users/{uid}.featureOverrides`).
 *  - All purchases execute atomically server-side via `purchaseCustomItemWithApexTkn`
 *    Cloud Function (`us-central1`) using Firestore Transaction + `idempotencyKey`
 *    + `audit_logs`, enforcing role eligibility on the server as well.
 *  - Secondary cosmetic titles are 100% decorative (Zero RBAC, zero balance/permission impact).
 *  - Private team `GUID: 01–99` frames are strictly for visual display & belonging only.
 */
enum class CustomizationSection(val key: String) {
    MEMBER("member"),
    ATHLETE_COACH("athlete_coach"),
    TEAM_MANAGER("team_manager"),
    MODERATOR("moderator");

    companion object {
        fun fromKey(raw: String?): CustomizationSection =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: MEMBER
    }
}

enum class CustomizationItemType(val key: String) {
    THEME("THEME"),
    FRAME("FRAME"),
    BUBBLE("BUBBLE"),
    WALLPAPER("WALLPAPER"),
    FONT("FONT"),
    EMOJI_PACK("EMOJI_PACK"),
    REACTION_FX("REACTION_FX"),
    STOPWATCH("STOPWATCH"),
    SHARE_COVER("SHARE_COVER"),
    CHANNEL_STYLE("CHANNEL_STYLE"),
    MOD_DIVIDER("MOD_DIVIDER")
}

data class ScopedCustomizationItem(
    val id: String,
    val section: CustomizationSection,
    val type: CustomizationItemType,
    val costApexTkn: Long,
    val titleAr: String,
    val titleFr: String,
    val titleEn: String,
    val descAr: String,
    val descFr: String,
    val descEn: String,
    val accentHex: Long,
    val secondaryHex: Long = 0xFF262A34L
) {
    fun titleFor(lang: AppLanguage): String = when (lang) {
        AppLanguage.AR -> titleAr
        AppLanguage.FR -> titleFr
        AppLanguage.EN -> titleEn
    }

    fun descFor(lang: AppLanguage): String = when (lang) {
        AppLanguage.AR -> descAr
        AppLanguage.FR -> descFr
        AppLanguage.EN -> descEn
    }
}

/**
 * Secondary cosmetic titles strictly isolated per section (Zero RBAC — decoration only).
 */
data class RoleCosmeticTitle(
    val key: String,
    val section: CustomizationSection,
    val labelAr: String,
    val labelFr: String,
    val labelEn: String
) {
    fun labelFor(lang: AppLanguage): String = when (lang) {
        AppLanguage.AR -> labelAr
        AppLanguage.FR -> labelFr
        AppLanguage.EN -> labelEn
    }
}

/**
 * Sticky local + synced snapshot of user's active customization picks.
 * Never wiped automatically on restart or subscription expiry.
 */
data class CustomizationStateSnapshot(
    val activeThemeId: String = "",
    val activeFrameId: String = "",
    val activeBubbleId: String = "",
    val activeWallpaperId: String = "",
    val activeEmojiPackId: String = "",
    val activeStopwatchColorId: String = "sw_gold",
    val stopwatchHighContrast: Boolean = false,
    val stopwatchAltBeep: Boolean = false,
    val activeSecondaryTitleKey: String = ""
)

object CustomizationCatalog {

    val allItems: List<ScopedCustomizationItem> = listOf(
        // ==================== A) MEMBER ONLY (Zero track/race/team/GUID leakage) ====================
        ScopedCustomizationItem(
            id = "mem_theme_obsidian_night",
            section = CustomizationSection.MEMBER,
            type = CustomizationItemType.THEME,
            costApexTkn = 2L,
            titleAr = "ليل أوبسيديان",
            titleFr = "Nuit Obsidienne",
            titleEn = "Obsidian Night",
            descAr = "واجهة داكنة عميقة بحدود رفيعة وتباين مريح.",
            descFr = "Interface sombre profonde à bordures fines.",
            descEn = "Deep obsidian dark theme with hairline borders.",
            accentHex = 0xFF94A3B8L,
            secondaryHex = 0xFF0F1115L
        ),
        ScopedCustomizationItem(
            id = "mem_theme_calm_ember",
            section = CustomizationSection.MEMBER,
            type = CustomizationItemType.THEME,
            costApexTkn = 2L,
            titleAr = "غسق برتقالي هادئ",
            titleFr = "Crépuscule Ambre Doux",
            titleEn = "Calm Ember Dusk",
            descAr = "لمسات برتقالية دافئة بحدود دقيقة بدون إجهاد بصري.",
            descFr = "Touches orange douces à bordures nettes.",
            descEn = "Warm muted orange accents with crisp hairline trim.",
            accentHex = 0xFFFF6B2CL,
            secondaryHex = 0xFF181B22L
        ),
        ScopedCustomizationItem(
            id = "mem_theme_midnight_blue",
            section = CustomizationSection.MEMBER,
            type = CustomizationItemType.THEME,
            costApexTkn = 2L,
            titleAr = "أزرق منتصف الليل",
            titleFr = "Bleu de Minuit",
            titleEn = "Midnight Blue",
            descAr = "ثيم ليلي أنيق بتدرجات كحلية متوازنة.",
            descFr = "Thème nocturne élégant aux nuances bleues.",
            descEn = "Refined midnight-blue hairline interface theme.",
            accentHex = 0xFF38BDF8L,
            secondaryHex = 0xFF0B1320L
        ),
        ScopedCustomizationItem(
            id = "mem_frame_elegant_sheen",
            section = CustomizationSection.MEMBER,
            type = CustomizationItemType.FRAME,
            costApexTkn = 2L,
            titleAr = "إطار الأناقة بلمعة اللمس",
            titleFr = "Cadre Élégant (Reflet)",
            titleEn = "Elegant Touch-Sheen Frame",
            descAr = "إطار ملف شخصي بلمعة خفيفة عند اللمس فقط بدون Blur.",
            descFr = "Cadre de profil avec reflet léger au toucher.",
            descEn = "Hairline profile frame with touch-only light sheen.",
            accentHex = 0xFFE2E8F0L,
            secondaryHex = 0xFF262A34L
        ),
        ScopedCustomizationItem(
            id = "mem_bubble_soft_glass",
            section = CustomizationSection.MEMBER,
            type = CustomizationItemType.BUBBLE,
            costApexTkn = 1L,
            titleAr = "فقاعات زجاجي داكن خفيف",
            titleFr = "Bulles Verre Sombre Doux",
            titleEn = "Soft Dark Glass Bubbles",
            descAr = "نمط فقاعات دردشة ناعم بحدود رفيعة خفيفة الأداء.",
            descFr = "Bulles de chat douces à bordures fines.",
            descEn = "Lightweight dark glass chat bubbles with crisp edges.",
            accentHex = 0xFF64748BL,
            secondaryHex = 0xFF1C212BL
        ),
        ScopedCustomizationItem(
            id = "mem_bubble_gold_trim",
            section = CustomizationSection.MEMBER,
            type = CustomizationItemType.BUBBLE,
            costApexTkn = 2L,
            titleAr = "فقاعات ذهبي",
            titleFr = "Bulles Or",
            titleEn = "Gold Bubbles",
            descAr = "تحديد ذهبي أنيق للرسائل الصادرة في الدردشة.",
            descFr = "Contour doré élégant pour vos messages.",
            descEn = "Sleek golden chat bubbles for outgoing messages.",
            accentHex = 0xFFF5C451L,
            secondaryHex = 0xFF1E1A0FL
        ),
        ScopedCustomizationItem(
            id = "mem_bubble_orange_trim",
            section = CustomizationSection.MEMBER,
            type = CustomizationItemType.BUBBLE,
            costApexTkn = 2L,
            titleAr = "فقاعات برتقالي",
            titleFr = "Bulles Orange",
            titleEn = "Orange Bubbles",
            descAr = "فقاعات دردشة بهوية برتقالية دافئة متناسقة مع التطبيق.",
            descFr = "Bulles de chat orange chaleureuses.",
            descEn = "Warm orange chat bubbles matching app identity.",
            accentHex = 0xFFFF6B2CL,
            secondaryHex = 0xFF1F140EL
        ),
        ScopedCustomizationItem(
            id = "mem_bubble_teal_trim",
            section = CustomizationSection.MEMBER,
            type = CustomizationItemType.BUBBLE,
            costApexTkn = 1L,
            titleAr = "فقاعات أزرق-أخضر",
            titleFr = "Bulles Sarcelle",
            titleEn = "Teal Bubbles",
            descAr = "نمط هادئ بألوان أزرق-أخضر عالية الوضوح.",
            descFr = "Style sarcelle lisible et apaisant.",
            descEn = "Clean high-clarity teal chat bubble style.",
            accentHex = 0xFF19B59EL,
            secondaryHex = 0xFF0C1D1BL
        ),
        ScopedCustomizationItem(
            id = "mem_wall_geometric_dark",
            section = CustomizationSection.MEMBER,
            type = CustomizationItemType.WALLPAPER,
            costApexTkn = 1L,
            titleAr = "خلفية هندسية متدرجة",
            titleFr = "Fond Géométrique Doux",
            titleEn = "Geometric Gradient Wallpaper",
            descAr = "خلفية دردشة عالية الدقة وخفيفة البطارية.",
            descFr = "Fond de chat haute netteté et léger.",
            descEn = "Crisp lightweight geometric gradient chat backdrop.",
            accentHex = 0xFF6366F1L,
            secondaryHex = 0xFF12151FL
        ),
        ScopedCustomizationItem(
            id = "mem_font_readable_trio",
            section = CustomizationSection.MEMBER,
            type = CustomizationItemType.FONT,
            costApexTkn = 1L,
            titleAr = "خطوط مقروءة للسيرة والدردشة",
            titleFr = "Polices Lisibles Bio & Chat",
            titleEn = "Readable Bio & Chat Fonts",
            descAr = "مجموعة خطوط متوازنة للعربية والفرنسية والإنجليزية.",
            descFr = "Polices équilibrées AR / FR / EN.",
            descEn = "Balanced crisp typography pack for AR / FR / EN.",
            accentHex = 0xFFCBD5E1L,
            secondaryHex = 0xFF181B22L
        ),
        ScopedCustomizationItem(
            id = "mem_emoji_social_pack",
            section = CustomizationSection.MEMBER,
            type = CustomizationItemType.EMOJI_PACK,
            costApexTkn = 1L,
            titleAr = "حزمة إيموجي وتفاعلات عامة",
            titleFr = "Pack Emoji & Réactions",
            titleEn = "Social Emoji & Reactions Pack",
            descAr = "تفاعلات اجتماعية مميّزة للدردشة والقصص العامة.",
            descFr = "Réactions sociales exclusives pour le chat.",
            descEn = "Curated social reactions for everyday chat.",
            accentHex = 0xFFF472B6L,
            secondaryHex = 0xFF231722L
        ),

        // ==================== B) ATHLETE & COACH ONLY ====================
        ScopedCustomizationItem(
            id = "theme_track_gold",
            section = CustomizationSection.ATHLETE_COACH,
            type = CustomizationItemType.THEME,
            costApexTkn = 2L,
            titleAr = "ثيم المضمار الذهبي",
            titleFr = "Thème Piste Or",
            titleEn = "Gold Track Theme",
            descAr = "ثيم تنافسي عالي التباين مستوحى من ميداليات الذهب.",
            descFr = "Thème compétitif haute lisibilité couleur or.",
            descEn = "High-contrast competitive theme inspired by gold medals.",
            accentHex = 0xFFF5C451L,
            secondaryHex = 0xFF1B170CL
        ),
        ScopedCustomizationItem(
            id = "theme_flame_dark",
            section = CustomizationSection.ATHLETE_COACH,
            type = CustomizationItemType.THEME,
            costApexTkn = 3L,
            titleAr = "ثيم اللهب الداكن",
            titleFr = "Thème Flamme Sombre",
            titleEn = "Dark Flame Theme",
            descAr = "تباين رياضي قوي بلمسات اللهب البرتقالي.",
            descFr = "Contraste sportif intense à accents flamme.",
            descEn = "Bold athletic contrast with glowing ember orange.",
            accentHex = 0xFFFF6B4AL,
            secondaryHex = 0xFF1E1310L
        ),
        ScopedCustomizationItem(
            id = "ath_theme_race_carbon",
            section = CustomizationSection.ATHLETE_COACH,
            type = CustomizationItemType.THEME,
            costApexTkn = 3L,
            titleAr = "كربون السباق",
            titleFr = "Carbone de Course",
            titleEn = "Race Carbon",
            descAr = "مظهر ألياف كربون داكنة بحدة عالية لجلسات التدريب.",
            descFr = "Look carbone sombre ultra-net pour l'entraînement.",
            descEn = "Razor-sharp dark carbon styling built for race day.",
            accentHex = 0xFF34D399L,
            secondaryHex = 0xFF121817L
        ),
        ScopedCustomizationItem(
            id = "ath_theme_stadium_lights",
            section = CustomizationSection.ATHLETE_COACH,
            type = CustomizationItemType.THEME,
            costApexTkn = 3L,
            titleAr = "أضواء الملعب الليلي",
            titleFr = "Projecteurs du Stade",
            titleEn = "Night Stadium Lights",
            descAr = "ثيم ليلي مستوحى من إضاءة الملاعب الأولمبية.",
            descFr = "Thème nocturne inspiré des stades olympiques.",
            descEn = "Night track theme inspired by stadium floodlights.",
            accentHex = 0xFF38BDF8L,
            secondaryHex = 0xFF0E1726L
        ),
        ScopedCustomizationItem(
            id = "ath_frame_starting_line",
            section = CustomizationSection.ATHLETE_COACH,
            type = CustomizationItemType.FRAME,
            costApexTkn = 2L,
            titleAr = "إطار خط البداية",
            titleFr = "Cadre Ligne de Départ",
            titleEn = "Starting Line Frame",
            descAr = "إطار مستوحى من خطوط المضمار مع لمعة عند اللمس.",
            descFr = "Cadre inspiré de la piste avec reflet au toucher.",
            descEn = "Starting-block inspired frame with touch sheen.",
            accentHex = 0xFFFF6B2CL,
            secondaryHex = 0xFF1D1512L
        ),
        ScopedCustomizationItem(
            id = "ath_frame_medal_relay",
            section = CustomizationSection.ATHLETE_COACH,
            type = CustomizationItemType.FRAME,
            costApexTkn = 3L,
            titleAr = "إطار الميدالية والتتابع",
            titleFr = "Cadre Médaille & Relais",
            titleEn = "Medal & Relay Frame",
            descAr = "حافة ذهبية ثلاثية الأطياف مستوحاة من سباقات التتابع.",
            descFr = "Bordure dorée inspirée du relais.",
            descEn = "Metallic gold trim inspired by relay podiums.",
            accentHex = 0xFFF5C451L,
            secondaryHex = 0xFF1F190CL
        ),
        ScopedCustomizationItem(
            id = "ath_stopwatch_pro_pack",
            section = CustomizationSection.ATHLETE_COACH,
            type = CustomizationItemType.STOPWATCH,
            costApexTkn = 2L,
            titleAr = "تخصيص الكرونومتر الاحترافي",
            titleFr = "Pack Chrono Pro",
            titleEn = "Pro Stopwatch Pack",
            descAr = "ألوان مؤشرات اللفات (Splits)، وضع ليلي عالي التباين، ونغمة صفارة بديلة.",
            descFr = "Couleurs des Splits, mode nuit contrasté et bip alternatif.",
            descEn = "Split indicator colors, evening high-contrast digits & alt beep tone.",
            accentHex = 0xFF34D399L,
            secondaryHex = 0xFF0E1D19L
        ),
        ScopedCustomizationItem(
            id = "ath_share_cover_pr",
            section = CustomizationSection.ATHLETE_COACH,
            type = CustomizationItemType.SHARE_COVER,
            costApexTkn = 2L,
            titleAr = "أغلفة مشاركة الأرقام القياسية",
            titleFr = "Couvertures Records (PR)",
            titleEn = "PR & Race Share Covers",
            descAr = "بطاقات مشاركة للسباقات والأرقام مع إخفاء البيانات الحساسة تلقائياً.",
            descFr = "Cartes de partage PR avec masquage auto des données privées.",
            descEn = "Race & PR share templates with automatic privacy masking.",
            accentHex = 0xFFFFB74DL,
            secondaryHex = 0xFF1C1610L
        ),
        ScopedCustomizationItem(
            id = "chat_sprint_ember",
            section = CustomizationSection.ATHLETE_COACH,
            type = CustomizationItemType.WALLPAPER,
            costApexTkn = 2L,
            titleAr = "خلفية دردشة السباق",
            titleFr = "Thème Chat Sprint",
            titleEn = "Sprint Chat Wallpaper",
            descAr = "تدرج مسارات السباق الخفيف للرسائل الرياضية.",
            descFr = "Dégradé de couloirs de piste léger pour le chat.",
            descEn = "Lightweight sprint-lane gradient chat wallpaper.",
            accentHex = 0xFFD9381EL,
            secondaryHex = 0xFF1A100EL
        ),
        ScopedCustomizationItem(
            id = "emoji_athletics_pack",
            section = CustomizationSection.ATHLETE_COACH,
            type = CustomizationItemType.EMOJI_PACK,
            costApexTkn = 1L,
            titleAr = "حزمة إيموجي العدو",
            titleFr = "Pack Emoji Athlé",
            titleEn = "Athletics Emoji Pack",
            descAr = "رموز عدو وسباقات ومضمار حصرية للمجموعات الرياضية.",
            descFr = "Emojis exclusifs de sprint et d'athlétisme.",
            descEn = "Exclusive sprint, track, and hurdle emoji set.",
            accentHex = 0xFF34D399L,
            secondaryHex = 0xFF111C18L
        ),
        ScopedCustomizationItem(
            id = "fx_medal_burst",
            section = CustomizationSection.ATHLETE_COACH,
            type = CustomizationItemType.REACTION_FX,
            costApexTkn = 3L,
            titleAr = "تفاعل الميدالية المتحرك",
            titleFr = "Réaction Médaille",
            titleEn = "Medal Reaction FX",
            descAr = "ومضة ميدالية خفيفة عند التفاعل بدون استهلاك بطارية.",
            descFr = "Effet médaille léger au clic.",
            descEn = "Lightweight medal burst animation on tap reaction.",
            accentHex = 0xFFD99B26L,
            secondaryHex = 0xFF1C160BL
        ),

        // ==================== C) TEAM MANAGER & PRIVATE TEAMS (GUID: 01–99 ONLY) ====================
        ScopedCustomizationItem(
            id = "tm_theme_team_crest",
            section = CustomizationSection.TEAM_MANAGER,
            type = CustomizationItemType.THEME,
            costApexTkn = 3L,
            titleAr = "ثيم هوية وشعار الفريق",
            titleFr = "Thème Identité d'Équipe",
            titleEn = "Team Identity Theme",
            descAr = "أغلفة تنظيمية داخلية بطابع الفريق وحدود رفيعة بلمعة خفيفة.",
            descFr = "Thème interne d'équipe à bordures fines sans flou.",
            descEn = "Internal team theme with crest trim and touch sheen.",
            accentHex = 0xFFF59E0BL,
            secondaryHex = 0xFF1B170EL
        ),
        ScopedCustomizationItem(
            id = "tm_frame_guid_badge",
            section = CustomizationSection.TEAM_MANAGER,
            type = CustomizationItemType.FRAME,
            costApexTkn = 2L,
            titleAr = "إطار عرض الفريق (GUID 01–99)",
            titleFr = "Cadre Équipe (GUID 01–99)",
            titleEn = "Team Display Frame (GUID 01–99)",
            descAr = "للعرض والانتماء التنظيمي فقط — ليس أداة دخول أو تجاوز عزل.",
            descFr = "Affichage et appartenance uniquement (aucun accès/contournement).",
            descEn = "Display & belonging badge only — never grants access bypass.",
            accentHex = 0xFFFF6B2CL,
            secondaryHex = 0xFF1D1410L
        ),
        ScopedCustomizationItem(
            id = "tm_channel_pinned_bubbles",
            section = CustomizationSection.TEAM_MANAGER,
            type = CustomizationItemType.CHANNEL_STYLE,
            costApexTkn = 2L,
            titleAr = "فقاعات إعلانات وجداول الفريق",
            titleFr = "Bulles Annonces & Planning",
            titleEn = "Team Pinned & Schedule Bubbles",
            descAr = "تمييز بصري لإعلانات الفريق المثبتة والتشكيلة داخل القناة الخاصة فقط.",
            descFr = "Style dédié aux annonces épinglées dans le canal privé.",
            descEn = "Distinct bubble style for pinned announcements & lineups.",
            accentHex = 0xFF38BDF8L,
            secondaryHex = 0xFF0E1A24L
        ),

        // ==================== D) MODERATOR ONLY (Cosmetic Only — Zero Extra Permissions) ====================
        ScopedCustomizationItem(
            id = "mod_theme_calm_dark",
            section = CustomizationSection.MODERATOR,
            type = CustomizationItemType.THEME,
            costApexTkn = 2L,
            titleAr = "الإشراف الهادئ الداكن",
            titleFr = "Modération Sombre Apaisée",
            titleEn = "Calm Dark Moderation",
            descAr = "واجهة عالية الوضوح للمراجعة الطويلة وتقليل إجهاد العين (تجميلية فقط).",
            descFr = "Interface haute clarté pour longues revues (cosmétique).",
            descEn = "Low-strain high-clarity theme for long review sessions (cosmetic).",
            accentHex = 0xFF2DD4BFL,
            secondaryHex = 0xFF0D1919L
        ),
        ScopedCustomizationItem(
            id = "mod_frame_official_hairline",
            section = CustomizationSection.MODERATOR,
            type = CustomizationItemType.FRAME,
            costApexTkn = 2L,
            titleAr = "إطار الإشراف الرسمي الرفيع",
            titleFr = "Cadre Officiel Modération",
            titleEn = "Official Moderator Hairline Frame",
            descAr = "إطار رفيع بلون مخصّص للإشراف مع لمعة خفيفة عند اللمس.",
            descFr = "Bordure fine dédiée à la modération avec reflet léger.",
            descEn = "Refined moderator hairline frame with touch-only light sheen.",
            accentHex = 0xFF14B8A6L,
            secondaryHex = 0xFF0F1A1BL
        ),
        ScopedCustomizationItem(
            id = "mod_bubble_alert_format",
            section = CustomizationSection.MODERATOR,
            type = CustomizationItemType.BUBBLE,
            costApexTkn = 2L,
            titleAr = "تنسيق فقاعات رسائل الإشراف",
            titleFr = "Bulles Alertes Modération",
            titleEn = "Moderation Alert Bubbles",
            descAr = "وضوح بصري يميّز تنبيهات الإشراف عن الرسائل العادية (بدون صلاحيات إضافية).",
            descFr = "Style distinctif pour messages de modération.",
            descEn = "Visually distinct moderation alert bubbles (zero extra perms).",
            accentHex = 0xFF06B6D4L,
            secondaryHex = 0xFF0A1B21L
        ),
        ScopedCustomizationItem(
            id = "mod_divider_report_cards",
            section = CustomizationSection.MODERATOR,
            type = CustomizationItemType.MOD_DIVIDER,
            costApexTkn = 1L,
            titleAr = "فواصل وبطاقات بلاغات المحتوى",
            titleFr = "Séparateurs Rapports Modération",
            titleEn = "Report Card Dividers",
            descAr = "تنسيق منظم لفواصل بطاقات البلاغات لتسهيل الفرز السريع.",
            descFr = "Séparateurs organisés pour les cartes de signalement.",
            descEn = "Clean organized dividers for reviewing content report cards.",
            accentHex = 0xFF64748BL,
            secondaryHex = 0xFF161B24L
        )
    )

    val secondaryTitles: List<RoleCosmeticTitle> = listOf(
        // A) Member social cosmetic titles (6)
        RoleCosmeticTitle("sec_mem_elegant", CustomizationSection.MEMBER, "حضور أنيق", "Présence Élégante", "Elegant Presence"),
        RoleCosmeticTitle("sec_mem_taste", CustomizationSection.MEMBER, "ذوق رفيع", "Goût Raffiné", "Refined Taste"),
        RoleCosmeticTitle("sec_mem_notable", CustomizationSection.MEMBER, "عضو مميز", "Membre Distingué", "Notable Member"),
        RoleCosmeticTitle("sec_mem_calm", CustomizationSection.MEMBER, "لمسة هادئة", "Touche Calme", "Calm Touch"),
        RoleCosmeticTitle("sec_mem_voice", CustomizationSection.MEMBER, "صوت المجتمع", "Voix Communauté", "Community Voice"),
        RoleCosmeticTitle("sec_mem_chatmate", CustomizationSection.MEMBER, "رفيق الدردشة", "Compagnon Chat", "Chat Companion"),

        // B) Athlete & Coach sports cosmetic titles (6)
        RoleCosmeticTitle("sec_ath_runner", CustomizationSection.ATHLETE_COACH, "عدّاء المسار", "Coureur de Piste", "Lane Runner"),
        RoleCosmeticTitle("sec_ath_timer", CustomizationSection.ATHLETE_COACH, "صانع التوقيت", "Maître du Chrono", "Pace Maker"),
        RoleCosmeticTitle("sec_ath_breath", CustomizationSection.ATHLETE_COACH, "نفس أخير", "Dernier Souffle", "Final Kick"),
        RoleCosmeticTitle("sec_ath_finish", CustomizationSection.ATHLETE_COACH, "خط النهاية", "Ligne d'Arrivée", "Finish Line"),
        RoleCosmeticTitle("sec_ath_pulse", CustomizationSection.ATHLETE_COACH, "نبض المضمار", "Pouls de la Piste", "Track Pulse"),
        RoleCosmeticTitle("sec_ath_relay", CustomizationSection.ATHLETE_COACH, "قائد التتابع", "Chef du Relais", "Relay Lead"),

        // C) Team Manager & Private Teams cosmetic titles (5)
        RoleCosmeticTitle("sec_tm_coord", CustomizationSection.TEAM_MANAGER, "منسّق الفريق", "Coordinateur", "Team Coordinator"),
        RoleCosmeticTitle("sec_tm_lineup", CustomizationSection.TEAM_MANAGER, "رئيس التشكيلة", "Chef de Roster", "Lineup Head"),
        RoleCosmeticTitle("sec_tm_group", CustomizationSection.TEAM_MANAGER, "قائد المجموعة", "Chef de Groupe", "Group Lead"),
        RoleCosmeticTitle("sec_tm_room", CustomizationSection.TEAM_MANAGER, "صوت الغرفة", "Voix du Salon", "Room Voice"),
        RoleCosmeticTitle("sec_tm_sessions", CustomizationSection.TEAM_MANAGER, "منظّم الحصص", "Organisateur", "Session Planner"),

        // D) Moderator cosmetic titles (6)
        RoleCosmeticTitle("sec_mod_eye", CustomizationSection.MODERATOR, "عين النظام", "Œil du Système", "System Eye"),
        RoleCosmeticTitle("sec_mod_guardian", CustomizationSection.MODERATOR, "حارس الهدوء", "Gardien du Calme", "Calm Guardian"),
        RoleCosmeticTitle("sec_mod_balance", CustomizationSection.MODERATOR, "ميزان الصف", "Équilibre du Rang", "Rank Balance"),
        RoleCosmeticTitle("sec_mod_rhythm", CustomizationSection.MODERATOR, "ضبط الإيقاع", "Maître du Rythme", "Pace Keeper"),
        RoleCosmeticTitle("sec_mod_ref", CustomizationSection.MODERATOR, "مرجع الغرفة", "Référence Salon", "Room Reference"),
        RoleCosmeticTitle("sec_mod_shield", CustomizationSection.MODERATOR, "درع النقاش", "Bouclier Débat", "Discussion Shield")
    )

    fun itemsForSection(section: CustomizationSection): List<ScopedCustomizationItem> =
        allItems.filter { it.section == section }

    fun titlesForSection(section: CustomizationSection): List<RoleCosmeticTitle> =
        secondaryTitles.filter { it.section == section }

    fun findItem(id: String): ScopedCustomizationItem? =
        allItems.firstOrNull { it.id == id }

    fun findTitle(key: String): RoleCosmeticTitle? =
        secondaryTitles.firstOrNull { it.key == key }
}

/**
 * Strict RBAC access policy preventing any cross-leakage between sections.
 * Mirrored server-side in `purchaseCustomItemWithApexTkn` Cloud Function.
 */
object CustomizationAccessPolicy {
    private val validTeamGuidRegex = Regex("^(0[1-9]|[1-9][0-9])$")

    fun hasValidPrivateTeamGuid(teamGuid: String?): Boolean {
        val clean = teamGuid?.trim().orEmpty()
        return validTeamGuidRegex.matches(clean)
    }

    fun formatTeamGuidDisplay(teamGuid: String?): String? {
        val digits = teamGuid?.trim()?.filter(Char::isDigit).orEmpty()
        val num = digits.toIntOrNull() ?: return null
        return if (num in 1..99) num.toString().padStart(2, '0') else null
    }

    fun allowedSections(
        role: JlsnRole,
        teamGuid: String?,
        featureOverrides: Map<String, Boolean>,
        isVerifiedAdmin: Boolean
    ): List<CustomizationSection> {
        if (isVerifiedAdmin) return CustomizationSection.entries

        val result = linkedSetOf<CustomizationSection>()
        val hasPrivateTeam = hasValidPrivateTeamGuid(teamGuid)

        when (role) {
            JlsnRole.MEMBER -> {
                // STRICT: member NEVER sees track/race/team/GUID or moderator sections by default
                result.add(CustomizationSection.MEMBER)
            }
            JlsnRole.ATHLETE, JlsnRole.COACH -> {
                result.add(CustomizationSection.ATHLETE_COACH)
                if (hasPrivateTeam) result.add(CustomizationSection.TEAM_MANAGER)
            }
            JlsnRole.TEAM_MANAGER -> {
                result.add(CustomizationSection.TEAM_MANAGER)
                result.add(CustomizationSection.ATHLETE_COACH)
            }
            JlsnRole.MODERATOR -> {
                result.add(CustomizationSection.MODERATOR)
                if (hasPrivateTeam) result.add(CustomizationSection.TEAM_MANAGER)
            }
            JlsnRole.ADMIN -> {
                result.addAll(CustomizationSection.entries)
            }
        }

        // Optional explicit jlns-admin featureOverrides per account
        if (featureOverrides["custom_section_member"] == true) result.add(CustomizationSection.MEMBER)
        if (featureOverrides["custom_section_athlete"] == true) result.add(CustomizationSection.ATHLETE_COACH)
        if (featureOverrides["custom_section_team"] == true) result.add(CustomizationSection.TEAM_MANAGER)
        if (featureOverrides["custom_section_moderator"] == true) result.add(CustomizationSection.MODERATOR)

        if (featureOverrides["custom_section_team"] == false) result.remove(CustomizationSection.TEAM_MANAGER)
        if (featureOverrides["custom_section_athlete"] == false) result.remove(CustomizationSection.ATHLETE_COACH)
        if (featureOverrides["custom_section_moderator"] == false) result.remove(CustomizationSection.MODERATOR)

        return if (result.isEmpty()) listOf(CustomizationSection.MEMBER) else result.toList()
    }

    fun canAccessItem(
        item: ScopedCustomizationItem,
        allowed: List<CustomizationSection>
    ): Boolean = allowed.contains(item.section)
}
