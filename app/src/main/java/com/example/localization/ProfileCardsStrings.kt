package com.example.localization

import com.example.data.CardCategory
import com.example.data.CardOwnershipStatus
import com.example.data.CardRarity

data class ProfileCardsStrings(
    val language: AppLanguage,
    val navLabel: String,
    val screenTitle: String,
    val screenSubtitle: String,
    val tabStore: String,
    val tabMyCards: String,
    val emptyStoreTitle: String,
    val emptyStoreSubtitle: String,
    val emptyOwnedTitle: String,
    val emptyOwnedSubtitle: String,
    val filterAll: String,
    val jlBalancePrefix: String,
    val buyBtn: String,
    val ownedBadge: String,
    val soldOutBadge: String,
    val supplyFormat: String,
    val unlimitedSupply: String,
    val confirmBuyTitle: String,
    val confirmBuyBody: String,
    val confirmBuyAction: String,
    val cancelBtn: String,
    val insufficientJlMsg: String,
    val alreadyOwnedMsg: String,
    val frozenWalletMsg: String,
    val purchaseSuccessTitle: String,
    val receiptSerialLabel: String,
    val receiptVerifyLabel: String,
    val receiptRefLabel: String,
    val receiptPaidLabel: String,
    val receiptRemainingLabel: String,
    val closeBtn: String,
    val pinCardBtn: String,
    val unpinCardBtn: String,
    val pinnedBadge: String,
    val pinnedUpdatedMsg: String,
    val shareCardBtn: String,
    val sharePrivacyNote: String,
    val syncedAutoNote: String,
    val profileIdLabel: String,
    val editionLabel: String,
    val serialLabel: String,
    val touchShimmerHint: String,
    val pinnedSectionTitle: String,
    val statusFrozenMsg: String,
    val statusRevokedMsg: String,
    // Admin Manager
    val adminManageBtn: String,
    val adminSheetTitle: String,
    val adminSheetSubtitle: String,
    val adminTabCatalog: String,
    val adminTabOwnership: String,
    val adminCreateCardBtn: String,
    val adminEditCardTitle: String,
    val adminTitleHint: String,
    val adminSubtitleHint: String,
    val adminPriceHint: String,
    val adminMaxSupplyHint: String,
    val adminSeasonHint: String,
    val adminEditionHint: String,
    val adminPublishedSwitch: String,
    val adminHiddenSwitch: String,
    val adminReasonHint: String,
    val adminReasonRequired: String,
    val adminSaveBtn: String,
    val adminDeleteBtn: String,
    val adminHideBtn: String,
    val adminShowBtn: String,
    val adminGrantCardTitle: String,
    val adminSelectMember: String,
    val adminSelectCard: String,
    val adminGrantBtn: String,
    val adminFreezeBtn: String,
    val adminUnfreezeBtn: String,
    val adminRevokeBtn: String,
    val adminSavedMsg: String,
    val adminNoMembers: String,
    val adminNoCatalogItems: String,
    val adminNoOwnedItems: String
) {
    fun rarityLabel(rarity: CardRarity): String = when (language) {
        AppLanguage.AR -> when (rarity) {
            CardRarity.BASIC -> "أساسية"
            CardRarity.RARE -> "نادرة"
            CardRarity.EPIC -> "ملحمية"
            CardRarity.SEASONAL_LIMITED -> "موسمية / محدودة"
        }
        AppLanguage.FR -> when (rarity) {
            CardRarity.BASIC -> "Basique"
            CardRarity.RARE -> "Rare"
            CardRarity.EPIC -> "Épique"
            CardRarity.SEASONAL_LIMITED -> "Saisonnière / Limitée"
        }
        AppLanguage.EN -> when (rarity) {
            CardRarity.BASIC -> "Basic"
            CardRarity.RARE -> "Rare"
            CardRarity.EPIC -> "Epic"
            CardRarity.SEASONAL_LIMITED -> "Seasonal / Limited"
        }
    }

    fun categoryLabel(category: CardCategory): String = when (language) {
        AppLanguage.AR -> when (category) {
            CardCategory.PERFORMANCE_IDENTITY -> "هوية الأداء"
            CardCategory.SEASON -> "المواسم"
            CardCategory.TEAM -> "الفريق"
            CardCategory.ACHIEVEMENT -> "الإنجاز"
            CardCategory.DISPLAY_FRAME -> "إطارات عرض"
        }
        AppLanguage.FR -> when (category) {
            CardCategory.PERFORMANCE_IDENTITY -> "Identité perf."
            CardCategory.SEASON -> "Saisons"
            CardCategory.TEAM -> "Équipe"
            CardCategory.ACHIEVEMENT -> "Exploit"
            CardCategory.DISPLAY_FRAME -> "Cadre vitrine"
        }
        AppLanguage.EN -> when (category) {
            CardCategory.PERFORMANCE_IDENTITY -> "Performance ID"
            CardCategory.SEASON -> "Seasons"
            CardCategory.TEAM -> "Team"
            CardCategory.ACHIEVEMENT -> "Achievement"
            CardCategory.DISPLAY_FRAME -> "Display Frame"
        }
    }

    fun statusLabel(status: CardOwnershipStatus): String = when (language) {
        AppLanguage.AR -> when (status) {
            CardOwnershipStatus.ACTIVE -> "نشطة"
            CardOwnershipStatus.FROZEN -> "مجمّدة"
            CardOwnershipStatus.REVOKED -> "مسحوبة"
        }
        AppLanguage.FR -> when (status) {
            CardOwnershipStatus.ACTIVE -> "Active"
            CardOwnershipStatus.FROZEN -> "Gelée"
            CardOwnershipStatus.REVOKED -> "Révoquée"
        }
        AppLanguage.EN -> when (status) {
            CardOwnershipStatus.ACTIVE -> "Active"
            CardOwnershipStatus.FROZEN -> "Frozen"
            CardOwnershipStatus.REVOKED -> "Revoked"
        }
    }
}

fun profileCardsStringsFor(language: AppLanguage): ProfileCardsStrings = when (language) {
    AppLanguage.AR -> ProfileCardsStrings(
        language = language,
        navLabel = "البطاقات",
        screenTitle = "بطاقات الهوية الرياضية",
        screenSubtitle = "مربوطة بـ ID ملفك الشخصي • شراء يدوي بـ JL فقط",
        tabStore = "المتجر",
        tabMyCards = "بطاقاتي",
        emptyStoreTitle = "لا توجد بطاقات منشورة بعد",
        emptyStoreSubtitle = "تقوم إدارة JLNS بإضافة ونشر البطاقات الحصرية من هنا فور جاهزيتها.",
        emptyOwnedTitle = "مجموعتك فارغة حالياً",
        emptyOwnedSubtitle = "استكشف المتجر واختر بطاقة لتثبيتها على ملفك الشخصي.",
        filterAll = "الكل",
        jlBalancePrefix = "الرصيد:",
        buyBtn = "شراء بـ JL",
        ownedBadge = "مملوكة",
        soldOutBadge = "نفدت الكمية",
        supplyFormat = "متبقي %d / %d",
        unlimitedSupply = "إصدار مفتوح",
        confirmBuyTitle = "تأكيد شراء البطاقة",
        confirmBuyBody = "سيتم خصم %d JL من رصيدك الشخصي لإصدار بطاقة «%s» برقم تسلسلي وختم تحقق مرتبط بـ ID ملفك الشخصي.",
        confirmBuyAction = "تأكيد الشراء",
        cancelBtn = "إلغاء",
        insufficientJlMsg = "رصيد JL غير كافٍ لشراء هذه البطاقة.",
        alreadyOwnedMsg = "تمتلك هذه البطاقة بالفعل (تم منع الخصم المزدوج).",
        frozenWalletMsg = "محفظة JL مجمّدة حالياً؛ لا يمكن إتمام الشراء.",
        purchaseSuccessTitle = "تم إصدار البطاقة بنجاح",
        receiptSerialLabel = "الرقم التسلسلي",
        receiptVerifyLabel = "معرّف التحقق",
        receiptRefLabel = "مرجع الإيصال",
        receiptPaidLabel = "المبلغ المدفوع",
        receiptRemainingLabel = "الرصيد المتبقي",
        closeBtn = "إغلاق",
        pinCardBtn = "تثبيت في الملف",
        unpinCardBtn = "إلغاء التثبيت",
        pinnedBadge = "مثبتة",
        pinnedUpdatedMsg = "تم تحديث البطاقة المثبتة على ملفك الشخصي.",
        shareCardBtn = "مشاركة آمنة",
        sharePrivacyNote = "تُخفى البيانات الحساسة (البريد، الهاتف، الرصيد، رموز الفريق) تلقائياً عند المشاركة.",
        syncedAutoNote = "البيانات الرياضية واللقب التجميلي تتزامن تلقائياً دون إعادة شراء.",
        profileIdLabel = "ID الملف",
        editionLabel = "ختم الإصدار",
        serialLabel = "التسلسل",
        touchShimmerHint = "المس البطاقة لرؤية الانعكاس الضوئي",
        pinnedSectionTitle = "البطاقة المثبتة",
        statusFrozenMsg = "هذه البطاقة مجمّدة مؤقتاً من قِبل الإدارة.",
        statusRevokedMsg = "تم سحب هذه البطاقة من قِبل الإدارة.",
        adminManageBtn = "إدارة البطاقات",
        adminSheetTitle = "إدارة البطاقات (jlns-admin)",
        adminSheetSubtitle = "تحكم حصري في المتجر والمنح والتجميد والسحب مع تدقيق إلزامي",
        adminTabCatalog = "الكتالوج والأسعار",
        adminTabOwnership = "المنح والملكية",
        adminCreateCardBtn = "+ إنشاء بطاقة جديدة",
        adminEditCardTitle = "تعديل / إنشاء بطاقة",
        adminTitleHint = "اسم البطاقة",
        adminSubtitleHint = "وصف مختصر",
        adminPriceHint = "السعر بـ JL",
        adminMaxSupplyHint = "الحد الأقصى (0 = غير محدود)",
        adminSeasonHint = "الموسم",
        adminEditionHint = "ختم الإصدار (مثال S27-V1)",
        adminPublishedSwitch = "منشورة في المتجر",
        adminHiddenSwitch = "مخفية مؤقتاً",
        adminReasonHint = "سبب الإدارة الإلزامي (3 أحرف على الأقل)",
        adminReasonRequired = "يرجى إدخال سبب إداري واضح (3 أحرف على الأقل).",
        adminSaveBtn = "حفظ البطاقة",
        adminDeleteBtn = "حذف",
        adminHideBtn = "إخفاء",
        adminShowBtn = "إظهار",
        adminGrantCardTitle = "منح بطاقة لعضو",
        adminSelectMember = "اختر العضو",
        adminSelectCard = "اختر البطاقة",
        adminGrantBtn = "منح البطاقة",
        adminFreezeBtn = "تجميد",
        adminUnfreezeBtn = "فك التجميد",
        adminRevokeBtn = "سحب",
        adminSavedMsg = "تم تنفيذ العملية وتسجيلها في سجل التدقيق.",
        adminNoMembers = "لا يوجد أعضاء.",
        adminNoCatalogItems = "لم تقم الإدارة بإضافة أي بطاقات بعد.",
        adminNoOwnedItems = "لا توجد بطاقات مملوكة مسجلة بعد."
    )
    AppLanguage.FR -> ProfileCardsStrings(
        language = language,
        navLabel = "Cartes",
        screenTitle = "Cartes d'identité sportive",
        screenSubtitle = "Liées à votre ID profil • Achat manuel en JL uniquement",
        tabStore = "Boutique",
        tabMyCards = "Mes cartes",
        emptyStoreTitle = "Aucune carte publiée",
        emptyStoreSubtitle = "L'administration JLNS ajoute et publie les cartes exclusives depuis cet espace.",
        emptyOwnedTitle = "Votre collection est vide",
        emptyOwnedSubtitle = "Parcourez la boutique pour épingler une carte sur votre profil.",
        filterAll = "Tout",
        jlBalancePrefix = "Solde :",
        buyBtn = "Acheter en JL",
        ownedBadge = "Possédée",
        soldOutBadge = "Épuisée",
        supplyFormat = "Restant %d / %d",
        unlimitedSupply = "Édition ouverte",
        confirmBuyTitle = "Confirmer l'achat",
        confirmBuyBody = "%d JL seront débités pour émettre « %s » avec numéro de série et sceau liés à votre ID profil.",
        confirmBuyAction = "Confirmer",
        cancelBtn = "Annuler",
        insufficientJlMsg = "Solde JL insuffisant.",
        alreadyOwnedMsg = "Vous possédez déjà cette carte (double débit bloqué).",
        frozenWalletMsg = "Portefeuille JL gelé.",
        purchaseSuccessTitle = "Carte émise avec succès",
        receiptSerialLabel = "N° de série",
        receiptVerifyLabel = "ID vérification",
        receiptRefLabel = "Réf. reçu",
        receiptPaidLabel = "Payé",
        receiptRemainingLabel = "Solde restant",
        closeBtn = "Fermer",
        pinCardBtn = "Épingler au profil",
        unpinCardBtn = "Désépingler",
        pinnedBadge = "Épinglée",
        pinnedUpdatedMsg = "Carte épinglée mise à jour.",
        shareCardBtn = "Partager (sécurisé)",
        sharePrivacyNote = "Les données sensibles sont automatiquement masquées lors du partage.",
        syncedAutoNote = "Stats sportives et titre cosmétique synchronisés automatiquement.",
        profileIdLabel = "ID Profil",
        editionLabel = "Édition",
        serialLabel = "Série",
        touchShimmerHint = "Touchez la carte pour le reflet lumineux",
        pinnedSectionTitle = "Carte épinglée",
        statusFrozenMsg = "Cette carte est temporairement gelée par l'administration.",
        statusRevokedMsg = "Cette carte a été révoquée par l'administration.",
        adminManageBtn = "Gérer les cartes",
        adminSheetTitle = "Gestion des cartes (jlns-admin)",
        adminSheetSubtitle = "Contrôle exclusif catalogue, attribution, gel et révocation",
        adminTabCatalog = "Catalogue & Prix",
        adminTabOwnership = "Attribution & Propriété",
        adminCreateCardBtn = "+ Créer une carte",
        adminEditCardTitle = "Créer / Modifier",
        adminTitleHint = "Titre de la carte",
        adminSubtitleHint = "Sous-titre",
        adminPriceHint = "Prix (JL)",
        adminMaxSupplyHint = "Stock max (0 = illimité)",
        adminSeasonHint = "Saison",
        adminEditionHint = "Sceau d'édition (ex S27-V1)",
        adminPublishedSwitch = "Publiée",
        adminHiddenSwitch = "Masquée",
        adminReasonHint = "Motif admin obligatoire (min. 3 car.)",
        adminReasonRequired = "Veuillez saisir un motif admin (min. 3 car.).",
        adminSaveBtn = "Enregistrer",
        adminDeleteBtn = "Supprimer",
        adminHideBtn = "Masquer",
        adminShowBtn = "Afficher",
        adminGrantCardTitle = "Attribuer une carte",
        adminSelectMember = "Choisir un membre",
        adminSelectCard = "Choisir une carte",
        adminGrantBtn = "Attribuer",
        adminFreezeBtn = "Geler",
        adminUnfreezeBtn = "Dégeler",
        adminRevokeBtn = "Révoquer",
        adminSavedMsg = "Action enregistrée dans le journal d'audit.",
        adminNoMembers = "Aucun membre.",
        adminNoCatalogItems = "Aucune carte dans le catalogue.",
        adminNoOwnedItems = "Aucune carte possédée."
    )
    AppLanguage.EN -> ProfileCardsStrings(
        language = language,
        navLabel = "Cards",
        screenTitle = "Sports Identity Cards",
        screenSubtitle = "Linked to your Profile ID • Manual JL purchase only",
        tabStore = "Store",
        tabMyCards = "My Cards",
        emptyStoreTitle = "No cards published yet",
        emptyStoreSubtitle = "JLNS administration controls and publishes exclusive cards directly from here.",
        emptyOwnedTitle = "Your collection is empty",
        emptyOwnedSubtitle = "Explore the store to buy and pin a card on your profile.",
        filterAll = "All",
        jlBalancePrefix = "Balance:",
        buyBtn = "Buy with JL",
        ownedBadge = "Owned",
        soldOutBadge = "Sold out",
        supplyFormat = "%d / %d left",
        unlimitedSupply = "Open edition",
        confirmBuyTitle = "Confirm Purchase",
        confirmBuyBody = "%d JL will be deducted to mint “%s” with a serial number and verification stamp tied to your Profile ID.",
        confirmBuyAction = "Confirm",
        cancelBtn = "Cancel",
        insufficientJlMsg = "Insufficient JL balance.",
        alreadyOwnedMsg = "You already own this card (double charge prevented).",
        frozenWalletMsg = "Your JL wallet is currently frozen.",
        purchaseSuccessTitle = "Card Minted Successfully",
        receiptSerialLabel = "Serial Number",
        receiptVerifyLabel = "Verification ID",
        receiptRefLabel = "Receipt Ref",
        receiptPaidLabel = "Paid",
        receiptRemainingLabel = "Remaining Balance",
        closeBtn = "Close",
        pinCardBtn = "Pin to Profile",
        unpinCardBtn = "Unpin",
        pinnedBadge = "Pinned",
        pinnedUpdatedMsg = "Pinned profile card updated.",
        shareCardBtn = "Safe Share",
        sharePrivacyNote = "Sensitive fields (email, phone, balance, team codes) are hidden automatically.",
        syncedAutoNote = "Sports stats and cosmetic title sync automatically without repurchasing.",
        profileIdLabel = "Profile ID",
        editionLabel = "Edition",
        serialLabel = "Serial",
        touchShimmerHint = "Tap card for subtle light reflection",
        pinnedSectionTitle = "Pinned Card",
        statusFrozenMsg = "This card is temporarily frozen by admin.",
        statusRevokedMsg = "This card has been revoked by admin.",
        adminManageBtn = "Manage Cards",
        adminSheetTitle = "Cards Manager (jlns-admin)",
        adminSheetSubtitle = "Exclusive control over catalog, pricing, grants, freeze & revoke",
        adminTabCatalog = "Catalog & Pricing",
        adminTabOwnership = "Grants & Ownership",
        adminCreateCardBtn = "+ Create New Card",
        adminEditCardTitle = "Create / Edit Card",
        adminTitleHint = "Card Title",
        adminSubtitleHint = "Short Description",
        adminPriceHint = "Price (JL)",
        adminMaxSupplyHint = "Max Supply (0 = unlimited)",
        adminSeasonHint = "Season",
        adminEditionHint = "Edition Stamp (e.g. S27-V1)",
        adminPublishedSwitch = "Published",
        adminHiddenSwitch = "Hidden",
        adminReasonHint = "Mandatory admin reason (min 3 chars)",
        adminReasonRequired = "Please enter a valid admin reason (min 3 chars).",
        adminSaveBtn = "Save Card",
        adminDeleteBtn = "Delete",
        adminHideBtn = "Hide",
        adminShowBtn = "Show",
        adminGrantCardTitle = "Grant Card to Member",
        adminSelectMember = "Select member",
        adminSelectCard = "Select card",
        adminGrantBtn = "Grant",
        adminFreezeBtn = "Freeze",
        adminUnfreezeBtn = "Unfreeze",
        adminRevokeBtn = "Revoke",
        adminSavedMsg = "Action saved and recorded in audit log.",
        adminNoMembers = "No members available.",
        adminNoCatalogItems = "No catalog cards created yet.",
        adminNoOwnedItems = "No owned cards recorded yet."
    )
}
