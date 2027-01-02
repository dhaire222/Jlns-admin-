package com.example.data

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.example.localization.AppLanguage

/**
 * 12 bespoke vector/Compose icons included in the Kairo++ icon library.
 *
 * SECURITY / SERVER CONTRACT:
 * - Access to selecting/equipping these icons is gated behind `isKairoPlusPlus`,
 *   which in production is derived strictly from the server-backed Firestore
 *   subscription state (`jlnsPlusExpiresAt > nowMs && !jlnsPlusFrozen`).
 * - Cross-device sync of `kairoBadgeIcon` should be added to `users/{uid}` update
 *   rules in Firestore once server schema migration is scheduled.
 */
enum class KairoIconPreset(
    val key: String,
    val labelEn: String,
    val labelAr: String,
    val labelFr: String,
    val defaultTintHex: Long
) {
    KAIRO_CROWN("KAIRO_CROWN", "Kairo Crown", "تاج كايرو", "Couronne Kairo", 0xFFF5B841),
    NEON_PULSE("NEON_PULSE", "Neon Pulse", "نبض نيون", "Pouls Néon", 0xFF22D3EE),
    PRISM_LENS("PRISM_LENS", "Prism Lens", "عدسة المنشور", "Lentille Prisme", 0xFFA78BFA),
    ORBIT_CHAT("ORBIT_CHAT", "Orbit Chat", "مدار الدردشة", "Chat Orbite", 0xFF38BDF8),
    VELVET_WAVE("VELVET_WAVE", "Velvet Wave", "موجة مخملية", "Onde Velours", 0xFFF472B6),
    NOVA_STAR("NOVA_STAR", "Nova Star", "نجمة نوفا", "Étoile Nova", 0xFFFBBF24),
    AURA_RING("AURA_RING", "Aura Ring", "حلقة الهالة", "Anneau Aura", 0xFF34D399),
    ECHO_MIC("ECHO_MIC", "Echo Mic", "ميكروفون الصدى", "Micro Écho", 0xFFFB7185),
    VAULT_LOCK("VAULT_LOCK", "Vault Lock", "قفل الخزنة", "Coffre Fort", 0xFF94A3B8),
    CREST_SHIELD("CREST_SHIELD", "Crest Shield", "درع الشعار", "Bouclier Crest", 0xFF60A5FA),
    HORIZON_GRID("HORIZON_GRID", "Horizon Grid", "شبكة الأفق", "Grille Horizon", 0xFF2DD4BF),
    SPARK_FLAME("SPARK_FLAME", "Spark Flame", "شرارة اللهب", "Flamme Spark", 0xFFFF6B2C);

    fun label(language: AppLanguage): String = when (language) {
        AppLanguage.AR -> labelAr
        AppLanguage.FR -> labelFr
        AppLanguage.EN -> labelEn
    }

    val defaultTint: Color
        get() = Color(defaultTintHex)

    companion object {
        fun fromKey(key: String?): KairoIconPreset? {
            val clean = key?.trim().orEmpty()
            if (clean.isEmpty() || clean.equals("NONE", ignoreCase = true)) return null
            return entries.firstOrNull { it.key.equals(clean, ignoreCase = true) }
        }
    }
}

/**
 * Locale-independent Kairo++ writing color presets supporting ALL Unicode scripts
 * (Arabic, Latin, Hangul, Cyrillic, etc.) with calibrated contrast for both dark and
 * light surfaces and preserved RTL/LTR directionality.
 *
 * SECURITY / SERVER CONTRACT:
 * - Equipping any non-DEFAULT preset requires verified `isKairoPlusPlus` entitlement
 *   from the trusted Firestore subscription document.
 * - Messages persist the preset safely inside the existing `fontStyle` field via
 *   [KairoFontColorCodec] (<= 30 chars, zero `firestore.rules` breakage).
 */
enum class KairoTextColorPreset(
    val key: String,
    val labelAr: String,
    val labelFr: String,
    val labelEn: String
) {
    DEFAULT("DEFAULT", "افتراضي", "Défaut", "Default"),
    GOLD("GOLD", "ذهبي مميز", "Or Prestige", "Signature Gold"),
    AQUA("AQUA", "مائي", "Aqua", "Aqua"),
    SILVER("SILVER", "فضي", "Argent", "Silver"),
    ICONIC("ICONIC", "أيقوني Kairo", "Iconique Kairo", "Kairo Iconic"),
    OLIVE("OLIVE", "زيتي", "Olive", "Olive");

    fun label(language: AppLanguage): String = when (language) {
        AppLanguage.AR -> labelAr
        AppLanguage.FR -> labelFr
        AppLanguage.EN -> labelEn
    }

    /**
     * Multi-stop linear gradient tuned for crisp legibility on both dark and light backdrops.
     * Never depends on Locale or script type.
     */
    fun gradientColors(isDarkTheme: Boolean): List<Color> = when (this) {
        DEFAULT -> emptyList()
        GOLD -> if (isDarkTheme) {
            listOf(Color(0xFFFFE082), Color(0xFFF5B841), Color(0xFFD98A1C))
        } else {
            listOf(Color(0xFF9A6700), Color(0xFFB7791F), Color(0xFF7A4F01))
        }
        AQUA -> if (isDarkTheme) {
            listOf(Color(0xFF7DD3FC), Color(0xFF22D3EE), Color(0xFF14B8A6))
        } else {
            listOf(Color(0xFF0E7490), Color(0xFF0284C7), Color(0xFF0F766E))
        }
        SILVER -> if (isDarkTheme) {
            listOf(Color(0xFFF8FAFC), Color(0xFFCBD5E1), Color(0xFF94A3B8))
        } else {
            listOf(Color(0xFF334155), Color(0xFF475569), Color(0xFF1E293B))
        }
        ICONIC -> if (isDarkTheme) {
            listOf(Color(0xFFFF8C42), Color(0xFFF5B841), Color(0xFFFF5F6D))
        } else {
            listOf(Color(0xFFC2410C), Color(0xFF9A3412), Color(0xFFBE123C))
        }
        OLIVE -> if (isDarkTheme) {
            listOf(Color(0xFFD9E6A3), Color(0xFFA3B18A), Color(0xFF84A955))
        } else {
            listOf(Color(0xFF4D5D1E), Color(0xFF3F4F1A), Color(0xFF5A6B2C))
        }
    }

    fun brush(isDarkTheme: Boolean): Brush? {
        val stops = gradientColors(isDarkTheme)
        return if (stops.isEmpty()) null else Brush.linearGradient(colors = stops)
    }

    fun solidColor(isDarkTheme: Boolean, fallback: Color = Color.Unspecified): Color = when (this) {
        DEFAULT -> fallback
        GOLD -> if (isDarkTheme) Color(0xFFF5C451) else Color(0xFF9A6700)
        AQUA -> if (isDarkTheme) Color(0xFF22D3EE) else Color(0xFF0E7490)
        SILVER -> if (isDarkTheme) Color(0xFFE2E8F0) else Color(0xFF334155)
        ICONIC -> if (isDarkTheme) Color(0xFFFF8C42) else Color(0xFFC2410C)
        OLIVE -> if (isDarkTheme) Color(0xFFB5C97B) else Color(0xFF4D5D1E)
    }

    fun cursorColor(isDarkTheme: Boolean, fallback: Color): Color = when (this) {
        DEFAULT -> fallback
        else -> solidColor(isDarkTheme, fallback)
    }

    /**
     * When a custom text color preset is rendered inside an outgoing chat bubble,
     * swap to a calibrated high-contrast backdrop so GOLD/ICONIC never disappear on orange.
     */
    fun chatBubbleBackdropColor(isDarkTheme: Boolean): Color? = when (this) {
        DEFAULT -> null
        else -> if (isDarkTheme) Color(0xFF151922) else Color(0xFFF8FAFC)
    }

    fun swatchColor(): Color = when (this) {
        DEFAULT -> Color(0xFF64748B)
        GOLD -> Color(0xFFF5B841)
        AQUA -> Color(0xFF22D3EE)
        SILVER -> Color(0xFFCBD5E1)
        ICONIC -> Color(0xFFFF6B2C)
        OLIVE -> Color(0xFF8A9A5B)
    }

    /**
     * Builds an [AnnotatedString] styled with this preset's [Brush] without touching
     * directionality or Locale rules (safe for Arabic RTL, Latin LTR, Hangul, and mixed text).
     */
    fun buildStyledText(
        text: String,
        isDarkTheme: Boolean,
        baseSpanStyle: SpanStyle = SpanStyle()
    ): AnnotatedString {
        val activeBrush = brush(isDarkTheme)
        return buildAnnotatedString {
            val style = if (activeBrush != null) {
                baseSpanStyle.copy(brush = activeBrush)
            } else {
                baseSpanStyle
            }
            withStyle(style) {
                append(text)
            }
        }
    }

    companion object {
        val paidPresets: List<KairoTextColorPreset> = listOf(GOLD, AQUA, SILVER, ICONIC, OLIVE)

        fun fromKey(key: String?): KairoTextColorPreset {
            val clean = key?.trim().orEmpty()
            return entries.firstOrNull { it.key.equals(clean, ignoreCase = true) } ?: DEFAULT
        }
    }
}

/**
 * Backward-compatible codec packing font family key and [KairoTextColorPreset] key
 * inside the existing Firestore `fontStyle` field (`max 30 chars`, e.g. `"SERIF|GOLD"`).
 * Keeps full compatibility with legacy values like `"SERIF"` or `"BOLD"`.
 */
object KairoFontColorCodec {
    private const val SEP = "|"

    fun encode(fontKey: String?, colorKey: String?): String? {
        val safeFont = JlnsPlusFontStyle.fromKey(fontKey).key
        val safeColor = KairoTextColorPreset.fromKey(colorKey).key
        return when {
            safeColor == KairoTextColorPreset.DEFAULT.key && safeFont == JlnsPlusFontStyle.DEFAULT.key -> null
            safeColor == KairoTextColorPreset.DEFAULT.key -> safeFont
            else -> "${safeFont}${SEP}${safeColor}".take(30)
        }
    }

    fun parseFontKey(raw: String?): String {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty()) return JlnsPlusFontStyle.DEFAULT.key
        return clean.substringBefore(SEP).ifBlank { JlnsPlusFontStyle.DEFAULT.key }
    }

    fun parseColorPreset(raw: String?): KairoTextColorPreset {
        val clean = raw?.trim().orEmpty()
        if (!clean.contains(SEP)) return KairoTextColorPreset.DEFAULT
        return KairoTextColorPreset.fromKey(clean.substringAfter(SEP))
    }
}
