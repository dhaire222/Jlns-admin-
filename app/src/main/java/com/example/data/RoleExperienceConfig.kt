package com.example.data

import com.example.localization.AppLanguage

/**
 * Central policy & UX helper for the 5 official JLNS Track account categories:
 * - `moderator` (المشرفون)
 * - `team_manager` (إدارة الفريق)
 * - `coach` (مدرب فريق)
 * - `athlete` (رياضي)
 * - `member` (عضو)
 *
 * Server / Rules alignment note (`firestore.rules` untouched as instructed):
 * - Training sport is persisted into the already-whitelisted `users/{uid}.specialty` field
 *   (string <= 40 chars) so saves succeed without `PERMISSION_DENIED`. When deployed rules add
 *   `trainingSport`, both fields can be synchronized on the server side.
 * - Direct-message follow gating is enforced here on the client and should also be mirrored
 *   in deployed Cloud Functions / Firestore rules for `conversations`.
 */
object RoleExperienceConfig {

    val officialCategories: List<JlsnRole> = listOf(
        JlsnRole.MODERATOR,
        JlsnRole.TEAM_MANAGER,
        JlsnRole.COACH,
        JlsnRole.ATHLETE,
        JlsnRole.MEMBER
    )

    data class TrainingSportOption(
        val key: String,
        val ar: String,
        val fr: String,
        val en: String
    ) {
        fun label(language: AppLanguage): String = when (language) {
            AppLanguage.AR -> ar
            AppLanguage.FR -> fr
            AppLanguage.EN -> en
        }
    }

    val trainingSportOptions: List<TrainingSportOption> = listOf(
        TrainingSportOption("", "غير محدد (اختياري)", "Non précisé (optionnel)", "Not specified (optional)"),
        TrainingSportOption("SPRINT", "العدو السريع", "Sprint", "Sprint"),
        TrainingSportOption("HURDLES", "الحواجز", "Haies", "Hurdles"),
        TrainingSportOption("RELAY", "التتابع", "Relais", "Relay"),
        TrainingSportOption("DISTANCE", "المسافات الطويلة", "Fond / Demi-fond", "Distance Running"),
        TrainingSportOption("JUMPS", "الوثب", "Sauts", "Jumps"),
        TrainingSportOption("THROWS", "الرمي", "Lancers", "Throws"),
        TrainingSportOption("FOOTBALL", "كرة القدم", "Football", "Football"),
        TrainingSportOption("BASKETBALL", "كرة السلة", "Basketball", "Basketball"),
        TrainingSportOption("SWIMMING", "السباحة", "Natation", "Swimming"),
        TrainingSportOption("CYCLING", "الدراجات", "Cyclisme", "Cycling"),
        TrainingSportOption("BOXING", "الملاكمة", "Boxe", "Boxing"),
        TrainingSportOption("FITNESS", "اللياقة البدنية", "Fitness", "Fitness"),
        TrainingSportOption("TRAINING", "تدريب عام", "Entraînement général", "General Training")
    )

    fun trainingSportLabel(rawKey: String?, language: AppLanguage): String {
        val clean = rawKey?.trim().orEmpty()
        if (clean.isBlank()) return ""
        val match = trainingSportOptions.firstOrNull { it.key.equals(clean, ignoreCase = true) }
        return match?.label(language) ?: clean
    }

    /**
     * Visibility rule for "training sport" / discipline badges:
     * Visible ONLY when the **viewer** is `athlete` or an approved supervisory role
     * (`jlns-admin`, `moderator`, `coach`, `team_manager`). Hidden strictly from `member`.
     */
    fun canViewTrainingSport(viewerRole: JlsnRole): Boolean = when (viewerRole) {
        JlsnRole.ATHLETE,
        JlsnRole.COACH,
        JlsnRole.TEAM_MANAGER,
        JlsnRole.MODERATOR,
        JlsnRole.ADMIN -> true
        JlsnRole.MEMBER -> false
    }

    /** Dynamic Messages inbox header title per selected category (null = ALL). */
    fun messagesHeaderTitle(category: JlsnRole?, language: AppLanguage): String = when (category) {
        null -> when (language) {
            AppLanguage.AR -> "الرسائل"
            AppLanguage.FR -> "Messages"
            AppLanguage.EN -> "Messages"
        }
        JlsnRole.MODERATOR -> when (language) {
            AppLanguage.AR -> "مجلس الإشراف"
            AppLanguage.FR -> "Conseil de modération"
            AppLanguage.EN -> "Moderation Council"
        }
        JlsnRole.TEAM_MANAGER -> when (language) {
            AppLanguage.AR -> "مكتب الإدارة"
            AppLanguage.FR -> "Bureau de gestion"
            AppLanguage.EN -> "Management Office"
        }
        JlsnRole.COACH -> when (language) {
            AppLanguage.AR -> "طاقم التدريب"
            AppLanguage.FR -> "Staff technique"
            AppLanguage.EN -> "Coaching Staff"
        }
        JlsnRole.ATHLETE -> when (language) {
            AppLanguage.AR -> "أبطال المضمار"
            AppLanguage.FR -> "Champions de la piste"
            AppLanguage.EN -> "Track Athletes"
        }
        JlsnRole.MEMBER -> when (language) {
            AppLanguage.AR -> "دائرة التواصل"
            AppLanguage.FR -> "Cercle communautaire"
            AppLanguage.EN -> "Community Circle"
        }
        JlsnRole.ADMIN -> when (language) {
            AppLanguage.AR -> "مكتب الإدارة العليا"
            AppLanguage.FR -> "Direction"
            AppLanguage.EN -> "Administration"
        }
    }

    fun categoryAllLabel(language: AppLanguage): String = when (language) {
        AppLanguage.AR -> "الكل"
        AppLanguage.FR -> "Tous"
        AppLanguage.EN -> "All"
    }

    fun trainingSportFieldLabel(language: AppLanguage): String = when (language) {
        AppLanguage.AR -> "الرياضة التي يتدرب عليها (اختياري)"
        AppLanguage.FR -> "Sport pratiqué (optionnel)"
        AppLanguage.EN -> "Training sport (optional)"
    }

    fun followRequiredToDmMessage(language: AppLanguage): String = when (language) {
        AppLanguage.AR -> "يمكنك مراسلة هذا الحساب فقط بعد متابعته أو وجود متابعة متبادلة."
        AppLanguage.FR -> "Vous ne pouvez contacter ce compte qu'après un abonnement."
        AppLanguage.EN -> "You can only message this account when there is a follow connection."
    }

    fun noFollowedInCategoryHint(language: AppLanguage): String = when (language) {
        AppLanguage.AR -> "لا يوجد حسابات متابَعة ضمن هذه الفئة حالياً."
        AppLanguage.FR -> "Aucun compte suivi dans cette catégorie pour le moment."
        AppLanguage.EN -> "No followed accounts in this category yet."
    }

    /**
     * Follow gating for initiating or listing a peer inside Messages:
     * Allowed ONLY when:
     * - one-way or mutual follow exists (`followingIds` or `followerIds`), OR
     * - an existing conversation already exists with that peer, OR
     * - peer is a moderation/support exception (`moderator`), while keeping `jlns-admin`
     *   strictly protected for non-admins.
     */
    fun canMessagePeer(
        currentUserId: String,
        peerUid: String,
        peerProfile: AthleteProfile?,
        adminUids: Set<String>,
        followingIds: Set<String>,
        followerIds: Set<String>,
        existingConversationPeerUids: Set<String>
    ): Boolean {
        if (peerUid.isBlank() || peerUid == currentUserId) return false
        val isSuperAdminViewer = currentUserId == SuperAdminPolicy.SUPER_ADMIN_UID
        if (!isSuperAdminViewer && isJlnsAdminTarget(peerProfile, peerUid, adminUids)) return false
        if (isSuperAdminViewer) return true
        if (existingConversationPeerUids.contains(peerUid)) return true
        if (followingIds.contains(peerUid) || followerIds.contains(peerUid)) return true
        // Support / moderation exception
        val peerRole = JlsnRole.fromKey(peerProfile?.role)
        return peerRole == JlsnRole.MODERATOR
    }

    /** Role-customized publish screen copy & field visibility across the 5 official roles. */
    data class RolePublishConfig(
        val heading: String,
        val captionHint: String,
        val statFieldLabel: String,
        val statFieldHint: String,
        val showDisciplineChips: Boolean,
        val showStatField: Boolean,
        val showLocationField: Boolean,
        val quickTags: List<String>
    )

    fun publishConfigFor(role: JlsnRole, language: AppLanguage): RolePublishConfig = when (role) {
        JlsnRole.ATHLETE -> RolePublishConfig(
            heading = when (language) {
                AppLanguage.AR -> "منشور إنجاز أو تدريب"
                AppLanguage.FR -> "Performance ou séance"
                AppLanguage.EN -> "Performance or training"
            },
            captionHint = when (language) {
                AppLanguage.AR -> "شارك نتيجتك، إحساسك بعد التمرين، أو لقطة من يومك الرياضي..."
                AppLanguage.FR -> "Partagez votre chrono, ressenti ou moment sportif..."
                AppLanguage.EN -> "Share your result, training vibe, or sports moment..."
            },
            statFieldLabel = when (language) {
                AppLanguage.AR -> "الإنجاز / التوقيت (اختياري)"
                AppLanguage.FR -> "Performance / Chrono (optionnel)"
                AppLanguage.EN -> "Achievement / Time (optional)"
            },
            statFieldHint = when (language) {
                AppLanguage.AR -> "مثال: 100م • 10.84ث أو رقم شخصي جديد"
                AppLanguage.FR -> "Ex : 100m • 10.84s ou record personnel"
                AppLanguage.EN -> "e.g., 100m • 10.84s or new PB"
            },
            showDisciplineChips = true,
            showStatField = true,
            showLocationField = true,
            quickTags = when (language) {
                AppLanguage.AR -> listOf("رقم قياسي", "حصة صباحية", "استشفاء", "سباق")
                AppLanguage.FR -> listOf("Record", "Séance matinale", "Récupération", "Compétition")
                AppLanguage.EN -> listOf("Personal Best", "Morning Session", "Recovery", "Race Day")
            }
        )
        JlsnRole.COACH -> RolePublishConfig(
            heading = when (language) {
                AppLanguage.AR -> "حصة تدريبية أو خطة فنية"
                AppLanguage.FR -> "Séance ou plan d'entraînement"
                AppLanguage.EN -> "Training session or plan"
            },
            captionHint = when (language) {
                AppLanguage.AR -> "اكتب تفاصيل الحصة، التوجيهات الفنية، أو ملاحظات المجموعة..."
                AppLanguage.FR -> "Détaillez la séance, les consignes ou le suivi..."
                AppLanguage.EN -> "Share session details, coaching cues, or group notes..."
            },
            statFieldLabel = when (language) {
                AppLanguage.AR -> "عنوان الحصة / الهدف"
                AppLanguage.FR -> "Objectif de la séance"
                AppLanguage.EN -> "Session focus / target"
            },
            statFieldHint = when (language) {
                AppLanguage.AR -> "مثال: سرعة × 6 • راحة 3 د"
                AppLanguage.FR -> "Ex : 6×150m • récup 3 min"
                AppLanguage.EN -> "e.g., 6×150m • 3m rest"
            },
            showDisciplineChips = true,
            showStatField = true,
            showLocationField = true,
            quickTags = when (language) {
                AppLanguage.AR -> listOf("خطة أسبوعية", "حصة سرعة", "تحمّل", "توجيه فني")
                AppLanguage.FR -> listOf("Plan semaine", "Vitesse", "Endurance", "Consigne")
                AppLanguage.EN -> listOf("Weekly Plan", "Speed Work", "Endurance", "Coach Tip")
            }
        )
        JlsnRole.TEAM_MANAGER -> RolePublishConfig(
            heading = when (language) {
                AppLanguage.AR -> "تنظيم الفريق والإعلانات"
                AppLanguage.FR -> "Organisation et annonces"
                AppLanguage.EN -> "Team ops & updates"
            },
            captionHint = when (language) {
                AppLanguage.AR -> "شارك مواعيد التجمّع، الترتيبات اللوجستية، أو أخبار الفريق..."
                AppLanguage.FR -> "Partagez l'organisation, les horaires ou les infos du club..."
                AppLanguage.EN -> "Post schedules, logistics, or team updates..."
            },
            statFieldLabel = when (language) {
                AppLanguage.AR -> "تاريخ / بند تنظيمي"
                AppLanguage.FR -> "Date / repère"
                AppLanguage.EN -> "Schedule / tag"
            },
            statFieldHint = when (language) {
                AppLanguage.AR -> "مثال: السبت 17:00"
                AppLanguage.FR -> "Ex : Samedi 17h00"
                AppLanguage.EN -> "e.g., Sat 17:00"
            },
            showDisciplineChips = false,
            showStatField = true,
            showLocationField = true,
            quickTags = when (language) {
                AppLanguage.AR -> listOf("تنظيم", "موعد سفر", "تسجيل", "اجتماع")
                AppLanguage.FR -> listOf("Organisation", "Déplacement", "Inscription", "Réunion")
                AppLanguage.EN -> listOf("Logistics", "Travel", "Registration", "Meeting")
            }
        )
        JlsnRole.MODERATOR, JlsnRole.ADMIN -> RolePublishConfig(
            heading = when (language) {
                AppLanguage.AR -> "تحديث إشرافي للمجتمع"
                AppLanguage.FR -> "Note de modération"
                AppLanguage.EN -> "Moderation update"
            },
            captionHint = when (language) {
                AppLanguage.AR -> "اكتب توجيهاً تنظيمياً، تذكيراً باللوائح، أو إشعاراً عاماً..."
                AppLanguage.FR -> "Publiez un rappel de règles ou une note de modération..."
                AppLanguage.EN -> "Share community guidelines or a moderation notice..."
            },
            statFieldLabel = when (language) {
                AppLanguage.AR -> "تصنيف الإشعار (اختياري)"
                AppLanguage.FR -> "Catégorie (optionnel)"
                AppLanguage.EN -> "Notice tag (optional)"
            },
            statFieldHint = when (language) {
                AppLanguage.AR -> "مثال: تذكير / تنبيه"
                AppLanguage.FR -> "Ex : Rappel / Alerte"
                AppLanguage.EN -> "e.g., Reminder / Alert"
            },
            showDisciplineChips = false,
            showStatField = true,
            showLocationField = false,
            quickTags = when (language) {
                AppLanguage.AR -> listOf("توجيه عام", "قوانين المجتمع", "تنبيه مهم", "متابعة")
                AppLanguage.FR -> listOf("Note générale", "Règles", "Alerte", "Suivi")
                AppLanguage.EN -> listOf("Notice", "Guidelines", "Alert", "Follow-up")
            }
        )
        JlsnRole.MEMBER -> RolePublishConfig(
            heading = when (language) {
                AppLanguage.AR -> "يوميات ومشاركة جديدة"
                AppLanguage.FR -> "Partage du quotidien"
                AppLanguage.EN -> "Daily post"
            },
            captionHint = when (language) {
                AppLanguage.AR -> "شارك فكرة، لحظة جميلة، أو صورة من يومك مع المجتمع..."
                AppLanguage.FR -> "Partagez une pensée, un moment ou une photo..."
                AppLanguage.EN -> "Share a thought, moment, or photo with the community..."
            },
            statFieldLabel = "",
            statFieldHint = "",
            showDisciplineChips = false,
            showStatField = false,
            showLocationField = true,
            quickTags = when (language) {
                AppLanguage.AR -> listOf("يوميات", "تحفيز", "صورة", "مناقشة")
                AppLanguage.FR -> listOf("Quotidien", "Motivation", "Photo", "Discussion")
                AppLanguage.EN -> listOf("Daily", "Motivation", "Photo", "Discussion")
            }
        )
    }

    fun ownPhotoPromptLabel(language: AppLanguage): String = when (language) {
        AppLanguage.AR -> "اختر صورة من جهازك (اختياري)"
        AppLanguage.FR -> "Choisir une photo de votre appareil (optionnel)"
        AppLanguage.EN -> "Choose a photo from your device (optional)"
    }

    fun removePhotoLabel(language: AppLanguage): String = when (language) {
        AppLanguage.AR -> "إزالة الصورة"
        AppLanguage.FR -> "Retirer la photo"
        AppLanguage.EN -> "Remove photo"
    }

    fun roleAccentChipLabel(role: JlsnRole, language: AppLanguage): String = when (role) {
        JlsnRole.MODERATOR -> when (language) {
            AppLanguage.AR -> "مشرف"
            AppLanguage.FR -> "Modérateur"
            AppLanguage.EN -> "Moderator"
        }
        JlsnRole.TEAM_MANAGER -> when (language) {
            AppLanguage.AR -> "إدارة الفريق"
            AppLanguage.FR -> "Gestion"
            AppLanguage.EN -> "Manager"
        }
        JlsnRole.COACH -> when (language) {
            AppLanguage.AR -> "مدرب"
            AppLanguage.FR -> "Coach"
            AppLanguage.EN -> "Coach"
        }
        JlsnRole.ATHLETE -> when (language) {
            AppLanguage.AR -> "رياضي"
            AppLanguage.FR -> "Athlète"
            AppLanguage.EN -> "Athlete"
        }
        JlsnRole.MEMBER -> when (language) {
            AppLanguage.AR -> "عضو"
            AppLanguage.FR -> "Membre"
            AppLanguage.EN -> "Member"
        }
        JlsnRole.ADMIN -> "JLNS"
    }
}
