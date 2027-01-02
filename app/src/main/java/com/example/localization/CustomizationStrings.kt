package com.example.localization

import com.example.data.CustomizationItemType
import com.example.data.CustomizationSection

data class CustomizationStrings(
    val language: AppLanguage,
    val apexTknBrand: String,
    val previewBtn: String,
    val previewTitle: String,
    val acquireBtn: String,
    val ownedPill: String,
    val activateBtn: String,
    val activeBtn: String,
    val stickyNote: String,
    val packReadyStatus: String,
    val packActiveStatus: String,
    val packExpiredPreserved: String,
    val cosmeticTitlesTitle: String,
    val cosmeticTitlesZeroRbacNote: String,
    val clearTitleBtn: String,
    val titleUpdatedMsg: String,
    val itemActivatedMsg: String,
    val itemPurchasedMsg: String,
    val insufficientApexMsg: String,
    val roleBlockedMsg: String,
    val touchSheenHint: String,
    val guidDisplayOnlyNote: String,
    val stopwatchSettingsTitle: String,
    val stopwatchHighContrastLabel: String,
    val stopwatchAltBeepLabel: String,
    val stopwatchSplitColorLabel: String,
    val modCosmeticOnlyNote: String,
    val closeBtn: String,
    val cancelBtn: String,
    val confirmBuyTitle: String,
    val confirmBuyBodyFormat: String,
    val confirmBuyBtn: String
) {
    fun sectionLabel(section: CustomizationSection): String = when (language) {
        AppLanguage.AR -> when (section) {
            CustomizationSection.MEMBER -> "الأعضاء"
            CustomizationSection.ATHLETE_COACH -> "الرياضيون والمدربون"
            CustomizationSection.TEAM_MANAGER -> "الفرق الخاصة"
            CustomizationSection.MODERATOR -> "المشرفون"
        }
        AppLanguage.FR -> when (section) {
            CustomizationSection.MEMBER -> "Membres"
            CustomizationSection.ATHLETE_COACH -> "Athlètes & Coachs"
            CustomizationSection.TEAM_MANAGER -> "Équipes privées"
            CustomizationSection.MODERATOR -> "Modérateurs"
        }
        AppLanguage.EN -> when (section) {
            CustomizationSection.MEMBER -> "Members"
            CustomizationSection.ATHLETE_COACH -> "Athletes & Coaches"
            CustomizationSection.TEAM_MANAGER -> "Private Teams"
            CustomizationSection.MODERATOR -> "Moderators"
        }
    }

    fun itemTypeLabel(type: CustomizationItemType): String = when (language) {
        AppLanguage.AR -> when (type) {
            CustomizationItemType.THEME -> "ثيم"
            CustomizationItemType.FRAME -> "إطار ملف"
            CustomizationItemType.BUBBLE -> "فقاعات دردشة"
            CustomizationItemType.WALLPAPER -> "خلفية دردشة"
            CustomizationItemType.FONT -> "خطوط"
            CustomizationItemType.EMOJI_PACK -> "إيموجي"
            CustomizationItemType.REACTION_FX -> "تفاعل"
            CustomizationItemType.STOPWATCH -> "كرونومتر"
            CustomizationItemType.SHARE_COVER -> "غلاف مشاركة"
            CustomizationItemType.CHANNEL_STYLE -> "قناة الفريق"
            CustomizationItemType.MOD_DIVIDER -> "فواصل بلاغات"
        }
        AppLanguage.FR -> when (type) {
            CustomizationItemType.THEME -> "Thème"
            CustomizationItemType.FRAME -> "Cadre"
            CustomizationItemType.BUBBLE -> "Bulles"
            CustomizationItemType.WALLPAPER -> "Fond chat"
            CustomizationItemType.FONT -> "Polices"
            CustomizationItemType.EMOJI_PACK -> "Emojis"
            CustomizationItemType.REACTION_FX -> "Réaction"
            CustomizationItemType.STOPWATCH -> "Chrono"
            CustomizationItemType.SHARE_COVER -> "Couverture"
            CustomizationItemType.CHANNEL_STYLE -> "Canal privé"
            CustomizationItemType.MOD_DIVIDER -> "Séparateurs"
        }
        AppLanguage.EN -> when (type) {
            CustomizationItemType.THEME -> "Theme"
            CustomizationItemType.FRAME -> "Frame"
            CustomizationItemType.BUBBLE -> "Bubbles"
            CustomizationItemType.WALLPAPER -> "Wallpaper"
            CustomizationItemType.FONT -> "Fonts"
            CustomizationItemType.EMOJI_PACK -> "Emoji Pack"
            CustomizationItemType.REACTION_FX -> "FX"
            CustomizationItemType.STOPWATCH -> "Stopwatch"
            CustomizationItemType.SHARE_COVER -> "Share Cover"
            CustomizationItemType.CHANNEL_STYLE -> "Team Channel"
            CustomizationItemType.MOD_DIVIDER -> "Dividers"
        }
    }
}

fun customizationStringsFor(language: AppLanguage): CustomizationStrings = when (language) {
    AppLanguage.AR -> CustomizationStrings(
        language = language,
        apexTknBrand = "Apex TKN",
        previewBtn = "معاينة فورية",
        previewTitle = "معاينة عنصر التخصيص",
        acquireBtn = "اقتناء",
        ownedPill = "مملوك",
        activateBtn = "تفعيل",
        activeBtn = "مفعّل",
        stickyNote = "تفضيلاتك محفوظة دائماً (Sticky State) ولا تُصفّر تلقائياً عند انتهاء الباقة.",
        packReadyStatus = "متاح للاقتناء أو التفعيل بالاشتراك",
        packActiveStatus = "مفعّل ونشط على حسابك",
        packExpiredPreserved = "منتهي — تفضيلاتك محفوظة محلياً",
        cosmeticTitlesTitle = "الألقاب الثانوية التجميلية",
        cosmeticTitlesZeroRbacNote = "تجميلية بحتة حسب قسمك ولغتك — لا تمنح أي صلاحيات ولا تعدّل الأرصدة.",
        clearTitleBtn = "إخفاء اللقب",
        titleUpdatedMsg = "تم تحديث اللقب الثانوي التجميلي.",
        itemActivatedMsg = "تم تفعيل وحفظ عنصر التخصيص.",
        itemPurchasedMsg = "تم اقتناء العنصر بنجاح وتسجيل العملية.",
        insufficientApexMsg = "رصيد Apex TKN غير كافٍ لاقتناء هذا العنصر.",
        roleBlockedMsg = "هذا العنصر غير مخصّص لدور حسابك الحالي.",
        touchSheenHint = "المس المعاينة لرؤية اللمعة الخفيفة (بدون Blur)",
        guidDisplayOnlyNote = "بطاقات GUID (01–99) للعرض والانتماء فقط وليست أداة دخول أو تجاوز عزل.",
        stopwatchSettingsTitle = "إعدادات الكرونومتر المخصّص",
        stopwatchHighContrastLabel = "أرقام عالية التباين للجلسات المسائية",
        stopwatchAltBeepLabel = "نغمة صفارة بداية/لفة بديلة",
        stopwatchSplitColorLabel = "لون مؤشرات اللفات (Splits)",
        modCosmeticOnlyNote = "عناصر إشراف تجميلية بحتة — بدون أي صلاحيات إضافية.",
        closeBtn = "إغلاق",
        cancelBtn = "إلغاء",
        confirmBuyTitle = "تأكيد الاقتناء بـ Apex TKN",
        confirmBuyBodyFormat = "سيتم خصم %d Apex TKN عبر معاملة آمنة لاقتناء «%s» وربطه بحسابك.",
        confirmBuyBtn = "تأكيد الاقتناء"
    )
    AppLanguage.FR -> CustomizationStrings(
        language = language,
        apexTknBrand = "Apex TKN",
        previewBtn = "Aperçu",
        previewTitle = "Aperçu de personnalisation",
        acquireBtn = "Acquérir",
        ownedPill = "Possédé",
        activateBtn = "Activer",
        activeBtn = "Activé",
        stickyNote = "Vos préférences restent sauvegardées (Sticky State) même après expiration.",
        packReadyStatus = "Disponible via abonnement ou acquisition",
        packActiveStatus = "Actif sur votre compte",
        packExpiredPreserved = "Expiré — préférences conservées",
        cosmeticTitlesTitle = "Titres secondaires cosmétiques",
        cosmeticTitlesZeroRbacNote = "100% décoratif selon votre section — aucun droit ni impact solde.",
        clearTitleBtn = "Masquer",
        titleUpdatedMsg = "Titre secondaire mis à jour.",
        itemActivatedMsg = "Élément activé et sauvegardé.",
        itemPurchasedMsg = "Élément acquis et enregistré.",
        insufficientApexMsg = "Solde Apex TKN insuffisant.",
        roleBlockedMsg = "Élément non autorisé pour votre rôle.",
        touchSheenHint = "Touchez l'aperçu pour le reflet léger (sans flou)",
        guidDisplayOnlyNote = "Les cadres GUID (01–99) sont purement décoratifs (aucun contournement).",
        stopwatchSettingsTitle = "Réglages du Chronomètre",
        stopwatchHighContrastLabel = "Chiffres haute visibilité (soir)",
        stopwatchAltBeepLabel = "Bip de départ / tour alternatif",
        stopwatchSplitColorLabel = "Couleur des indicateurs Splits",
        modCosmeticOnlyNote = "Cosmétique uniquement — aucun droit supplémentaire.",
        closeBtn = "Fermer",
        cancelBtn = "Annuler",
        confirmBuyTitle = "Confirmer avec Apex TKN",
        confirmBuyBodyFormat = "%d Apex TKN seront débités via transaction sécurisée pour « %s ».",
        confirmBuyBtn = "Confirmer"
    )
    AppLanguage.EN -> CustomizationStrings(
        language = language,
        apexTknBrand = "Apex TKN",
        previewBtn = "Preview",
        previewTitle = "Customization Preview",
        acquireBtn = "Acquire",
        ownedPill = "Owned",
        activateBtn = "Activate",
        activeBtn = "Active",
        stickyNote = "Your preferences stay saved (Sticky State) and never reset automatically.",
        packReadyStatus = "Available via active pack or Apex TKN",
        packActiveStatus = "Active on your account",
        packExpiredPreserved = "Expired — preferences preserved",
        cosmeticTitlesTitle = "Secondary Cosmetic Titles",
        cosmeticTitlesZeroRbacNote = "Purely decorative per role & language — zero permissions or balance impact.",
        clearTitleBtn = "Clear",
        titleUpdatedMsg = "Cosmetic title updated.",
        itemActivatedMsg = "Item activated and saved.",
        itemPurchasedMsg = "Item acquired and recorded.",
        insufficientApexMsg = "Insufficient Apex TKN balance.",
        roleBlockedMsg = "This item is restricted to another role section.",
        touchSheenHint = "Tap preview for touch-only light sheen (no blur)",
        guidDisplayOnlyNote = "GUID (01–99) frames are display/belonging badges only — never an access bypass.",
        stopwatchSettingsTitle = "Custom Stopwatch Settings",
        stopwatchHighContrastLabel = "High-contrast evening digits",
        stopwatchAltBeepLabel = "Alternate start / lap beep tone",
        stopwatchSplitColorLabel = "Split indicator color",
        modCosmeticOnlyNote = "Purely cosmetic moderation styling — zero extra permissions.",
        closeBtn = "Close",
        cancelBtn = "Cancel",
        confirmBuyTitle = "Confirm Apex TKN Purchase",
        confirmBuyBodyFormat = "%d Apex TKN will be deducted via atomic transaction for “%s”.",
        confirmBuyBtn = "Confirm"
    )
}
