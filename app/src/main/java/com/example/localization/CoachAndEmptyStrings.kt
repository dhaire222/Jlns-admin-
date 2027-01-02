package com.example.localization

import androidx.compose.runtime.Immutable

enum class CoachVerificationLifecycle {
    UNVERIFIED,
    PENDING,
    REJECTED,
    VERIFIED,
    SUSPENDED
}

@Immutable
data class CoachLifecycleStrings(
    // Lifecycle status labels
    val statusUnverified: String,
    val statusPending: String,
    val statusRejected: String,
    val statusVerified: String,
    val statusSuspended: String,
    // Lifecycle status descriptions
    val descUnverified: String,
    val descPending: String,
    val descRejected: String,
    val descVerified: String,
    val descSuspended: String,
    val rejectionReasonPrefix: String,
    val lifecycleSectionTitle: String,
    // Validation helper messages explaining why submit is disabled
    val submitDisabledHeader: String,
    val reasonNeedTitle: String,
    val reasonNeedLicense: String,
    val reasonNeedPortrait: String,
    val reasonNeedNationalId: String,
    val reasonPendingLock: String,
    val reasonAlreadyVerified: String,
    val reasonSuspendedLock: String,
    val reasonBusy: String,
    val readyToSubmit: String,
    // Document retention & transparency
    val docRetentionTitle: String,
    val docRetentionBody: String,
    val docRetentionViewerNote: String,
    // Empty state actions
    val emptyPostsSubtitle: String,
    val emptySavedSubtitle: String,
    val createShotAction: String,
    val exploreTeamAction: String
) {
    fun label(state: CoachVerificationLifecycle): String = when (state) {
        CoachVerificationLifecycle.UNVERIFIED -> statusUnverified
        CoachVerificationLifecycle.PENDING -> statusPending
        CoachVerificationLifecycle.REJECTED -> statusRejected
        CoachVerificationLifecycle.VERIFIED -> statusVerified
        CoachVerificationLifecycle.SUSPENDED -> statusSuspended
    }

    fun description(state: CoachVerificationLifecycle): String = when (state) {
        CoachVerificationLifecycle.UNVERIFIED -> descUnverified
        CoachVerificationLifecycle.PENDING -> descPending
        CoachVerificationLifecycle.REJECTED -> descRejected
        CoachVerificationLifecycle.VERIFIED -> descVerified
        CoachVerificationLifecycle.SUSPENDED -> descSuspended
    }
}

fun coachLifecycleStringsFor(language: AppLanguage): CoachLifecycleStrings = when (language) {
    AppLanguage.AR -> CoachLifecycleStrings(
        statusUnverified = "غير موثّق",
        statusPending = "قيد المراجعة",
        statusRejected = "مرفوض",
        statusVerified = "موثّق",
        statusSuspended = "موقوف مؤقتاً",
        descUnverified = "أكمل البيانات وارفع صورتك الشخصية وصورة البطاقة الوطنية لإرسال طلب التوثيق.",
        descPending = "تم استلام طلبك وهو حالياً قيد المراجعة من قِبل الإدارة.",
        descRejected = "تم رفض الطلب السابق. يمكنك تعديل البيانات وإعادة الإرسال بعد معالجة السبب.",
        descVerified = "تم توثيق هويتك بنجاح وشارة المدرب الموثّق مفعّلة في حسابك.",
        descSuspended = "تم إيقاف صلاحيات التوثيق مؤقتاً. تواصل مع إدارة الفريق لإعادة التفعيل.",
        rejectionReasonPrefix = "سبب الرفض:",
        lifecycleSectionTitle = "حالة توثيق الهوية",
        submitDisabledHeader = "زر الإرسال معطّل للأسباب التالية:",
        reasonNeedTitle = "أدخل صفة المدرب (حرفان على الأقل).",
        reasonNeedLicense = "أدخل رقم الرخصة أو الاعتماد الرياضي.",
        reasonNeedPortrait = "التقط أو ارفع صورة شخصية واضحة لوجه المدرب.",
        reasonNeedNationalId = "التقط أو ارفع صورة واضحة لبطاقة التعريف الوطنية.",
        reasonPendingLock = "يوجد طلب توثيق قيد المراجعة حالياً.",
        reasonAlreadyVerified = "تم توثيق هذا الحساب مسبقاً ولا يحتاج لإرسال جديد.",
        reasonSuspendedLock = "الحساب موقوف مؤقتاً ولا يمكن إرسال طلب توثيق الآن.",
        reasonBusy = "جاري معالجة الطلب، يرجى الانتظار...",
        readyToSubmit = "جميع المتطلبات مكتملة — يمكنك إرسال طلب التوثيق الآن.",
        docRetentionTitle = "خصوصية وحفظ صور الهوية",
        docRetentionBody = "تُستخدم صورتك وصورة بطاقة التعريف الوطنية للتحقق من الهوية لمرة واحدة فقط ولا تظهر لأعضاء الفريق. بعد اكتمال المراجعة تُجدوَل الصور الحساسة للحذف التلقائي مع الاحتفاظ بنتيجة التوثيق فقط (ملاحظة تقنية: ربط التخزين الخاص وسياسة الحذف الآلي يتم على الخادم).",
        docRetentionViewerNote = "عرض خاص بصاحب الحساب فقط — تُحذف صور الهوية بعد انتهاء المراجعة.",
        emptyPostsSubtitle = "شارك أول تدريب أو سباق أو لقطة مع أعضاء مجتمع Kairo.",
        emptySavedSubtitle = "احفظ اللقطات المفضلة من الفريق لتنظيمها داخل مجلداتك هنا.",
        createShotAction = "نشر لقطة",
        exploreTeamAction = "استكشاف الفريق"
    )

    AppLanguage.FR -> CoachLifecycleStrings(
        statusUnverified = "Non vérifié",
        statusPending = "En cours",
        statusRejected = "Refusé",
        statusVerified = "Vérifié",
        statusSuspended = "Suspendu",
        descUnverified = "Complétez les informations et ajoutez votre selfie ainsi que votre pièce d'identité pour soumettre la demande.",
        descPending = "Votre demande a été reçue et est en cours de vérification par l'administration.",
        descRejected = "La demande précédente a été refusée. Corrigez le motif ci-dessous puis soumettez à nouveau.",
        descVerified = "Votre identité est vérifiée et le badge Coach vérifié est actif sur votre profil.",
        descSuspended = "Votre vérification est temporairement suspendue. Contactez l'administration Kairo.",
        rejectionReasonPrefix = "Motif du refus :",
        lifecycleSectionTitle = "Cycle de vérification",
        submitDisabledHeader = "Bouton d'envoi désactivé car :",
        reasonNeedTitle = "Renseignez le titre du coach (au moins 2 caractères).",
        reasonNeedLicense = "Saisissez le numéro de licence ou d'accréditation.",
        reasonNeedPortrait = "Ajoutez une photo portrait claire du coach.",
        reasonNeedNationalId = "Ajoutez une photo lisible de la carte d'identité nationale.",
        reasonPendingLock = "Une demande est déjà en cours de vérification.",
        reasonAlreadyVerified = "Ce compte est déjà vérifié.",
        reasonSuspendedLock = "Le compte est temporairement suspendu.",
        reasonBusy = "Traitement en cours, veuillez patienter...",
        readyToSubmit = "Tout est prêt — vous pouvez soumettre votre vérification.",
        docRetentionTitle = "Confidentialité et conservation des documents",
        docRetentionBody = "Votre portrait et votre carte d'identité servent uniquement à la vérification unique et ne sont jamais affichés publiquement. Après validation, les images sensibles sont prévues pour être supprimées automatiquement tout en conservant le statut vérifié.",
        docRetentionViewerNote = "Visible uniquement par vous — suppression prévue après la révision.",
        emptyPostsSubtitle = "Partagez votre premier entraînement, chrono ou moment avec la communauté Kairo.",
        emptySavedSubtitle = "Enregistrez des publications du club pour les classer dans vos dossiers.",
        createShotAction = "Publier",
        exploreTeamAction = "Explorer l'équipe"
    )

    AppLanguage.EN -> CoachLifecycleStrings(
        statusUnverified = "Unverified",
        statusPending = "Pending Review",
        statusRejected = "Rejected",
        statusVerified = "Verified",
        statusSuspended = "Suspended",
        descUnverified = "Complete the fields and upload your portrait selfie and national ID to submit verification.",
        descPending = "Your verification request has been received and is awaiting admin review.",
        descRejected = "Your previous request was rejected. Review the reason below and resubmit.",
        descVerified = "Your identity is verified and the Verified Coach badge is active on your profile.",
        descSuspended = "Your verification is temporarily suspended. Contact Kairo administration.",
        rejectionReasonPrefix = "Rejection reason:",
        lifecycleSectionTitle = "Verification Lifecycle",
        submitDisabledHeader = "Submit is disabled because:",
        reasonNeedTitle = "Enter your coach title (at least 2 characters).",
        reasonNeedLicense = "Enter your coaching license or accreditation ID.",
        reasonNeedPortrait = "Capture or upload a clear portrait photo of the coach.",
        reasonNeedNationalId = "Capture or upload a clear photo of the national ID card.",
        reasonPendingLock = "A verification request is already pending review.",
        reasonAlreadyVerified = "This account is already verified.",
        reasonSuspendedLock = "This account is temporarily suspended.",
        reasonBusy = "Processing request, please wait...",
        readyToSubmit = "All requirements met — ready to submit verification.",
        docRetentionTitle = "Identity Document Privacy & Retention",
        docRetentionBody = "Your portrait and national ID photo are used solely for one-time coach verification and are never shown to team members. After review completes, sensitive ID images are scheduled for automatic deletion while keeping only the verification status.",
        docRetentionViewerNote = "Private owner-only view — ID images are scheduled for cleanup after review.",
        emptyPostsSubtitle = "Share your first workout, race mark, or track highlight with Kairo Community.",
        emptySavedSubtitle = "Bookmark team posts to organize them into your personal folders here.",
        createShotAction = "Create Post",
        exploreTeamAction = "Explore Team"
    )
}
