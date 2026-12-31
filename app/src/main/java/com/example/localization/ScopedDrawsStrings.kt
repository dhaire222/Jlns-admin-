package com.example.localization

import com.example.data.DrawPoolKind
import com.example.data.DrawTicketSection
import com.example.data.ScopedDrawError

data class ScopedDrawsStrings(
    val nonTransferableBadge: String,
    val sectionLabel: String,
    val restDayBadge: String,
    val openNowBadge: String,
    val freeSpinAvailable: String,
    val freeSpinUsedToday: String,
    val useTicketBtn: String,
    val spinFreeBtn: String,
    val jourOddsNote: String,
    val fridayOddsExact: String,
    val winLossBalanceWarning: String,
    val rareTokenIsolationNote: String,
    val adminControlsTitle: String,
    val adminGrantTicketTitle: String,
    val adminReasonRequiredHint: String,
    val adminGrantTicketBtn: String,
    val adminToggleJourLabel: String,
    val adminToggleFridayLabel: String,
    val adminToggleWinLossLabel: String,
    val adminToggleRareLabel: String,
    val adminTicketGrantedToast: String,
    val weeklyPrizeRank1: String,
    val weeklyPrizeRank2: String,
    val weeklyPrizeRank3: String,
    val claimPrizeBtn: String,
    val teamGuidBadgePrefix: String,
    val noTransferNotice: String,
    val ticketCountFormat: String
) {
    fun sectionName(section: DrawTicketSection): String = when (section) {
        DrawTicketSection.MEMBER_DRAW -> when {
            restDayBadge == "راحة" -> "قسم الأعضاء (member_draw)"
            restDayBadge == "Repos" -> "Section Membres (member_draw)"
            else -> "Members Draw (member_draw)"
        }
        DrawTicketSection.ATHLETE_COACH_DRAW -> when {
            restDayBadge == "راحة" -> "قسم الرياضيين والمدربين (athlete_coach_draw)"
            restDayBadge == "Repos" -> "Athlètes & Coachs (athlete_coach_draw)"
            else -> "Athletes & Coaches (athlete_coach_draw)"
        }
        DrawTicketSection.TEAM_DRAW -> when {
            restDayBadge == "راحة" -> "قسم الفريق (team_draw)"
            restDayBadge == "Repos" -> "Section Équipe (team_draw)"
            else -> "Team Draw (team_draw)"
        }
        DrawTicketSection.MODERATOR_DRAW -> when {
            restDayBadge == "راحة" -> "قسم المشرفين (moderator_draw)"
            restDayBadge == "Repos" -> "Section Modérateurs (moderator_draw)"
            else -> "Moderators Draw (moderator_draw)"
        }
        DrawTicketSection.EVENT_DRAW -> when {
            restDayBadge == "راحة" -> "قسم الفعاليات (event_draw)"
            restDayBadge == "Repos" -> "Événements (event_draw)"
            else -> "Event Draw (event_draw)"
        }
    }

    fun poolName(pool: DrawPoolKind): String = when (pool) {
        DrawPoolKind.JOUR -> when {
            restDayBadge == "راحة" -> "سحبة jour"
            restDayBadge == "Repos" -> "Tirage jour"
            else -> "Jour Draw"
        }
        DrawPoolKind.FRIDAY -> when {
            restDayBadge == "راحة" -> "سحبة الجمعة"
            restDayBadge == "Repos" -> "Tirage Vendredi"
            else -> "Friday Draw"
        }
        DrawPoolKind.WIN_LOSS -> when {
            restDayBadge == "راحة" -> "ربح / خسارة"
            restDayBadge == "Repos" -> "Gain / Perte"
            else -> "Win / Loss"
        }
        DrawPoolKind.RARE_TOKEN -> when {
            restDayBadge == "راحة" -> "التوكن النادر"
            restDayBadge == "Repos" -> "Jeton rare"
            else -> "Rare Token"
        }
    }

    fun errorMessage(error: ScopedDrawError): String = when (error) {
        ScopedDrawError.DISABLED_BY_ADMIN -> when {
            restDayBadge == "راحة" -> "هذه السحبة موقوفة مؤقتاً من الإدارة."
            restDayBadge == "Repos" -> "Ce tirage est temporairement désactivé par l'admin."
            else -> "This draw is temporarily paused by admin."
        }
        ScopedDrawError.REST_DAY_JOUR -> when {
            restDayBadge == "راحة" -> "يوم راحة (الجمعة والسبت) بتوقيت Africa/Algiers."
            restDayBadge == "Repos" -> "Jour de repos (ven/sam) heure Africa/Algiers."
            else -> "Rest day (Fri/Sat) in Africa/Algiers."
        }
        ScopedDrawError.NOT_FRIDAY -> when {
            restDayBadge == "راحة" -> "سحبة الجمعة متاحة يوم الجمعة فقط (Africa/Algiers)."
            restDayBadge == "Repos" -> "Ouvert uniquement le vendredi (Africa/Algiers)."
            else -> "Friday draw is open on Fridays only (Africa/Algiers)."
        }
        ScopedDrawError.TEAM_CLOSED -> when {
            restDayBadge == "راحة" -> "هذا الفريق مغلق حالياً: السحبات متوقفة."
            restDayBadge == "Repos" -> "Équipe fermée : tirages suspendus."
            else -> "Team is closed: draws are paused."
        }
        ScopedDrawError.ADMIN_EXCLUDED -> when {
            restDayBadge == "راحة" -> "حساب الإدارة مستبعد من السحبات والتحديات."
            restDayBadge == "Repos" -> "Le compte admin est exclu des tirages."
            else -> "Admin account is excluded from draws."
        }
        ScopedDrawError.CROSS_SECTION_FORBIDDEN -> when {
            restDayBadge == "راحة" -> "غير مسموح بالوصول إلى تذاكر قسم آخر."
            restDayBadge == "Repos" -> "Accès interdit à une autre section."
            else -> "Cross-section draw access is forbidden."
        }
        ScopedDrawError.INSUFFICIENT_TICKETS -> when {
            restDayBadge == "راحة" -> "لا توجد تذاكر متاحة لهذا القسم."
            restDayBadge == "Repos" -> "Aucun ticket disponible pour cette section."
            else -> "No tickets available for this section."
        }
        ScopedDrawError.INSUFFICIENT_JL_BALANCE -> when {
            restDayBadge == "راحة" -> "الرصيد غير كافٍ (مطلوب 100 JL على الأقل لمنع الرصيد السالب)."
            restDayBadge == "Repos" -> "Solde insuffisant (minimum 100 JL requis)."
            else -> "Insufficient balance (minimum 100 JL required to prevent negative balance)."
        }
        ScopedDrawError.ALREADY_USED_FREE_TODAY -> when {
            restDayBadge == "راحة" -> "استخدمت اللفة المجانية لهذا اليوم بالفعل."
            restDayBadge == "Repos" -> "Tirage gratuit déjà utilisé aujourd'hui."
            else -> "Free spin already used today."
        }
        ScopedDrawError.DUPLICATE_REQUEST -> when {
            restDayBadge == "راحة" -> "تمت معالجة هذا الطلب مسبقاً."
            restDayBadge == "Repos" -> "Demande déjà traitée."
            else -> "This request was already processed."
        }
        ScopedDrawError.TRANSACTION_FAILED -> when {
            restDayBadge == "راحة" -> "تعذّر تنفيذ المعاملة الذرية، حاول مجدداً."
            restDayBadge == "Repos" -> "Échec de la transaction atomique."
            else -> "Atomic transaction failed, please retry."
        }
    }
}

fun scopedDrawsStringsFor(language: AppLanguage): ScopedDrawsStrings = when (language) {
    AppLanguage.AR -> ScopedDrawsStrings(
        nonTransferableBadge = "غير قابلة للتحويل أو الإهداء",
        sectionLabel = "القسم المعزول",
        restDayBadge = "راحة",
        openNowBadge = "مفتوح الآن",
        freeSpinAvailable = "سحب مجاني متاح اليوم",
        freeSpinUsedToday = "استُخدم السحب المجاني اليوم",
        useTicketBtn = "استخدام تذكرة القسم",
        spinFreeBtn = "سحب مجاني",
        jourOddsNote = "25% تذكرة سحب ضمن قسمك • 75% حظ أوفر (0 JL) — المجموع 100%. لا يؤثر على الستريك أو الرتب.",
        fridayOddsExact = "100 JL (50%) • 200 JL (10%) • 500 JL (1.5%) • 10000 JL (0.01%) • حظ أوفر 0 JL (38.49%) — لا تولّد تذاكر.",
        winLossBalanceWarning = "يتطلب رصيد 100 JL على الأقل لمنع الرصيد السالب (النتائج: -100 / -50 / +25 / +50 JL).",
        rareTokenIsolationNote = "من 0 إلى 5 توكن نادر كحد أقصى — معزولة تماماً عن رصيد JL ولا تولّد تذاكر.",
        adminControlsTitle = "تحكم السحبات الأربع (حصري لـ jlns-admin)",
        adminGrantTicketTitle = "منح تذاكر يدوياً حسب القسم (مع سجل تدقيق)",
        adminReasonRequiredHint = "سبب المنح الإلزامي (adminReason ≥ 3 أحرف)",
        adminGrantTicketBtn = "منح التذاكر",
        adminToggleJourLabel = "تفعيل سحبة jour",
        adminToggleFridayLabel = "تفعيل سحبة الجمعة",
        adminToggleWinLossLabel = "تفعيل سحبة ربح / خسارة",
        adminToggleRareLabel = "تفعيل سحبة التوكن النادر",
        adminTicketGrantedToast = "تم منح التذاكر وتسجيلها في سجل التدقيق.",
        weeklyPrizeRank1 = "تذكرتا jour",
        weeklyPrizeRank2 = "تذكرة ربح/خسارة",
        weeklyPrizeRank3 = "+60 JL",
        claimPrizeBtn = "استلام الجائزة",
        teamGuidBadgePrefix = "GUID",
        noTransferNotice = "منح التذاكر حصري لـ jlns-admin ولا يُسمح بالتحويل أو البيع أو المشاركة بين المستخدمين.",
        ticketCountFormat = "تذاكر القسم: %d"
    )
    AppLanguage.FR -> ScopedDrawsStrings(
        nonTransferableBadge = "Non transférable",
        sectionLabel = "Section isolée",
        restDayBadge = "Repos",
        openNowBadge = "Ouvert",
        freeSpinAvailable = "1 tirage gratuit disponible",
        freeSpinUsedToday = "Tirage gratuit utilisé",
        useTicketBtn = "Utiliser 1 ticket",
        spinFreeBtn = "Tirage gratuit",
        jourOddsNote = "25% ticket de votre section • 75% 0 JL (total 100%). Sans impact sur le streak.",
        fridayOddsExact = "100 JL (50%) • 200 JL (10%) • 500 JL (1.5%) • 10000 JL (0.01%) • 0 JL (38.49%) — aucun ticket généré.",
        winLossBalanceWarning = "Solde min. 100 JL requis pour éviter tout solde négatif (-100 / -50 / +25 / +50 JL).",
        rareTokenIsolationNote = "0 à 5 jetons rares max — isolés du solde JL, aucun ticket généré.",
        adminControlsTitle = "Interrupteurs des 4 tirages (jlns-admin)",
        adminGrantTicketTitle = "Don manuel de tickets par section (audit)",
        adminReasonRequiredHint = "Motif obligatoire (adminReason ≥ 3 car.)",
        adminGrantTicketBtn = "Accorder tickets",
        adminToggleJourLabel = "Activer tirage jour",
        adminToggleFridayLabel = "Activer tirage Vendredi",
        adminToggleWinLossLabel = "Activer Gain / Perte",
        adminToggleRareLabel = "Activer Jeton rare",
        adminTicketGrantedToast = "Tickets accordés et journalisés.",
        weeklyPrizeRank1 = "2 tickets jour",
        weeklyPrizeRank2 = "1 ticket Gain/Perte",
        weeklyPrizeRank3 = "+60 JL",
        claimPrizeBtn = "Réclamer",
        teamGuidBadgePrefix = "GUID",
        noTransferNotice = "Don de tickets réservé à jlns-admin. Aucun transfert, vente ou partage entre membres.",
        ticketCountFormat = "Tickets section : %d"
    )
    AppLanguage.EN -> ScopedDrawsStrings(
        nonTransferableBadge = "Non-transferable",
        sectionLabel = "Isolated Section",
        restDayBadge = "Rest",
        openNowBadge = "Open Now",
        freeSpinAvailable = "1 free spin available today",
        freeSpinUsedToday = "Free spin already used today",
        useTicketBtn = "Use Section Ticket",
        spinFreeBtn = "Free Spin",
        jourOddsNote = "25% +1 ticket in your own section • 75% 0 JL (total 100%). Zero streak or role impact.",
        fridayOddsExact = "100 JL (50%) • 200 JL (10%) • 500 JL (1.5%) • 10000 JL (0.01%) • 0 JL (38.49%) — zero tickets generated.",
        winLossBalanceWarning = "Requires at least 100 JL balance to prevent negative balance (-100 / -50 / +25 / +50 JL).",
        rareTokenIsolationNote = "Integer 0 to 5 rare tokens max — strictly isolated from JL balance, no tickets generated.",
        adminControlsTitle = "4 Independent Draw Switches (jlns-admin)",
        adminGrantTicketTitle = "Manual Scoped Ticket Grant (audited)",
        adminReasonRequiredHint = "Mandatory adminReason (≥ 3 chars)",
        adminGrantTicketBtn = "Grant Tickets",
        adminToggleJourLabel = "Enable jour draw",
        adminToggleFridayLabel = "Enable Friday draw",
        adminToggleWinLossLabel = "Enable Win / Loss draw",
        adminToggleRareLabel = "Enable Rare Token draw",
        adminTicketGrantedToast = "Tickets granted and logged to audit_logs.",
        weeklyPrizeRank1 = "2x jour tickets",
        weeklyPrizeRank2 = "1x win/loss ticket",
        weeklyPrizeRank3 = "+60 JL",
        claimPrizeBtn = "Claim Prize",
        teamGuidBadgePrefix = "GUID",
        noTransferNotice = "Ticket gifting is exclusive to jlns-admin. No transfers, sales, or sharing between users.",
        ticketCountFormat = "Section tickets: %d"
    )
}
