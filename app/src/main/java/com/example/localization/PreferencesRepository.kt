package com.example.localization

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.jlsnPrefsDataStore by preferencesDataStore(name = "jlsn_track_prefs")

class PreferencesRepository(private val context: Context) {
    private val keyLanguage = stringPreferencesKey("language")
    private val keyDarkTheme = booleanPreferencesKey("dark_theme")
    private val keyNotifAnnouncements = booleanPreferencesKey("notif_announcements")
    private val keyNotifTeamChat = booleanPreferencesKey("notif_team_chat")
    private val keyNotifActivity = booleanPreferencesKey("notif_activity")
    private val keyAdminDemoMode = booleanPreferencesKey("admin_demo_mode")
    private val keyDataSaver = booleanPreferencesKey("data_saver_enabled")
    private val keyDisplayModePaused = booleanPreferencesKey("display_mode_paused")
    private val keySoundConfirm = booleanPreferencesKey("sound_confirm_enabled")
    private val keyLinkedPhone = stringPreferencesKey("linked_phone_number")
    private val keyPhoneVerified = booleanPreferencesKey("phone_verified")
    private val keyTermsAccepted = booleanPreferencesKey("terms_fair_play_accepted")
    private val keyDeviceSessionId = stringPreferencesKey("active_device_session_id")
    private val keySessionsRevokedAtMs = stringPreferencesKey("sessions_revoked_at_ms")
    private val keyCustomColorsExpiresAtMs = stringPreferencesKey("apex_custom_colors_expires_ms")
    private val keyCustomColorsFrozen = booleanPreferencesKey("apex_custom_colors_frozen")
    private val keyCustomColorsActiveSlot = stringPreferencesKey("apex_custom_colors_active_slot")
    private val keyPresetABubbleStyle = stringPreferencesKey("apex_preset_a_bubble_style")
    private val keyPresetBBubbleStyle = stringPreferencesKey("apex_preset_b_bubble_style")
    private val keyPresetAAccentHex = stringPreferencesKey("apex_preset_a_accent_hex")
    private val keyPresetBAccentHex = stringPreferencesKey("apex_preset_b_accent_hex")
    // JLNS ++ local customization preferences
    private val keyJlnsPlusGhostStory = booleanPreferencesKey("jlns_plus_ghost_story")
    private val keyJlnsPlusGhostChat = booleanPreferencesKey("jlns_plus_ghost_chat")
    private val keyJlnsPlusStoryFont = stringPreferencesKey("jlns_plus_story_font")
    private val keyJlnsPlusBioFont = stringPreferencesKey("jlns_plus_bio_font")
    private val keyJlnsPlusChatFont = stringPreferencesKey("jlns_plus_chat_font")
    private val keyJlnsPlusAppIcon = stringPreferencesKey("jlns_plus_app_icon")
    private val keyJlnsPlusWatchAlertUid = stringPreferencesKey("jlns_plus_watch_alert_uid")
    private val keyJlnsPlusLocalExpiresAtMs = stringPreferencesKey("jlns_plus_local_expires_ms")
    private val keyJlnsPlusLocalFrozen = booleanPreferencesKey("jlns_plus_local_frozen")
    // Social, Luxury Vault & Referral local preferences
    private val keyCosmeticTitle = stringPreferencesKey("cosmetic_title_key")
    private val keyVisitorLogEnabled = booleanPreferencesKey("visitor_log_enabled")
    private val keyLuxuryEffectsEnabled = booleanPreferencesKey("luxury_effects_enabled")
    private val keyPendingReferralCode = stringPreferencesKey("pending_referral_code")
    // Sticky Profile Experience preferences (never cleared on tab switch, restart, or plan expiry)
    private val keyAvatar3dEnabled = booleanPreferencesKey("avatar_3d_mode_enabled")
    private val keyMediaQuality = stringPreferencesKey("media_quality_preset")
    private val keyStartTab = stringPreferencesKey("preferred_start_tab")
    private val keyVipFrameEnabled = booleanPreferencesKey("vip_frame_enabled")
    private val keyStoryNotesRaw = stringPreferencesKey("sticky_story_notes_raw")
    private val keyChatWallpapersRaw = stringPreferencesKey("sticky_chat_wallpapers_raw")
    private val keyMutedUidsRaw = stringPreferencesKey("sticky_muted_uids_raw")
    private val keyBlockedUidsRaw = stringPreferencesKey("sticky_blocked_uids_raw")
    // Expanded sticky preferences (themes, kill-switch cache, badges cache, optional activity indicator)
    private val keyActiveInAppTheme = stringPreferencesKey("active_in_app_theme")
    private val keyOwnedInAppThemesRaw = stringPreferencesKey("owned_in_app_themes_raw")
    private val keyLiveGamesEnabled = booleanPreferencesKey("live_games_enabled")
    private val keyCustomBadgesRaw = stringPreferencesKey("custom_badges_raw")
    private val keyActivityIndicatorEnabled = booleanPreferencesKey("activity_indicator_enabled")
    // Teams Command Center Sticky State (picode unlock session stays strictly in memory)
    private val keyTeamsCommandStateRaw = stringPreferencesKey("teams_command_state_raw")

    val languageFlow: Flow<AppLanguage> = context.jlsnPrefsDataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[keyLanguage])
    }

    val darkThemeFlow: Flow<Boolean?> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyDarkTheme]
    }

    val notifAnnouncementsFlow: Flow<Boolean> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyNotifAnnouncements] ?: true
    }

    val notifTeamChatFlow: Flow<Boolean> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyNotifTeamChat] ?: true
    }

    val notifActivityFlow: Flow<Boolean> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyNotifActivity] ?: true
    }

    val adminDemoModeFlow: Flow<Boolean> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyAdminDemoMode] ?: false
    }

    val dataSaverFlow: Flow<Boolean> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyDataSaver] ?: true
    }

    val displayModePausedFlow: Flow<Boolean> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyDisplayModePaused] ?: false
    }

    val soundConfirmFlow: Flow<Boolean> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keySoundConfirm] ?: false
    }

    val linkedPhoneFlow: Flow<String> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyLinkedPhone].orEmpty()
    }

    val phoneVerifiedFlow: Flow<Boolean> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyPhoneVerified] ?: false
    }

    val termsAcceptedFlow: Flow<Boolean> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyTermsAccepted] ?: false
    }

    val deviceSessionIdFlow: Flow<String> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyDeviceSessionId] ?: "S-${android.os.Build.MODEL.take(6).uppercase()}-01"
    }

    val sessionsRevokedAtMsFlow: Flow<String> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keySessionsRevokedAtMs].orEmpty()
    }

    val customColorsExpiresAtMsFlow: Flow<Long> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyCustomColorsExpiresAtMs]?.toLongOrNull() ?: 0L
    }

    val customColorsFrozenFlow: Flow<Boolean> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyCustomColorsFrozen] ?: false
    }

    val customColorsActiveSlotFlow: Flow<String> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyCustomColorsActiveSlot] ?: "A"
    }

    val presetABubbleStyleFlow: Flow<String> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyPresetABubbleStyle] ?: "TRACK_GOLD"
    }

    val presetBBubbleStyleFlow: Flow<String> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyPresetBBubbleStyle] ?: "EMBER_OUTLINE"
    }

    val presetAAccentHexFlow: Flow<String> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyPresetAAccentHex] ?: "FFB300"
    }

    val presetBAccentHexFlow: Flow<String> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyPresetBAccentHex] ?: "FF6A1A"
    }

    val jlnsPlusGhostStoryFlow: Flow<Boolean> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyJlnsPlusGhostStory] ?: false
    }

    val jlnsPlusGhostChatFlow: Flow<Boolean> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyJlnsPlusGhostChat] ?: false
    }

    val jlnsPlusStoryFontFlow: Flow<String> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyJlnsPlusStoryFont] ?: "DEFAULT"
    }

    val jlnsPlusBioFontFlow: Flow<String> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyJlnsPlusBioFont] ?: "DEFAULT"
    }

    val jlnsPlusChatFontFlow: Flow<String> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyJlnsPlusChatFont] ?: "DEFAULT"
    }

    val jlnsPlusAppIconFlow: Flow<String> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyJlnsPlusAppIcon] ?: "DEFAULT"
    }

    val jlnsPlusWatchAlertUidFlow: Flow<String> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyJlnsPlusWatchAlertUid].orEmpty()
    }

    val jlnsPlusLocalExpiresAtMsFlow: Flow<Long> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyJlnsPlusLocalExpiresAtMs]?.toLongOrNull() ?: 0L
    }

    val jlnsPlusLocalFrozenFlow: Flow<Boolean> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyJlnsPlusLocalFrozen] ?: false
    }

    val cosmeticTitleFlow: Flow<String> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyCosmeticTitle] ?: "NONE"
    }

    val visitorLogEnabledFlow: Flow<Boolean> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyVisitorLogEnabled] ?: true
    }

    val luxuryEffectsEnabledFlow: Flow<Boolean> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyLuxuryEffectsEnabled] ?: true
    }

    val pendingReferralCodeFlow: Flow<String> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyPendingReferralCode].orEmpty()
    }

    val avatar3dEnabledFlow: Flow<Boolean> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyAvatar3dEnabled] ?: false
    }

    val mediaQualityFlow: Flow<String> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyMediaQuality] ?: "STANDARD"
    }

    val startTabFlow: Flow<String> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyStartTab] ?: "FEED"
    }

    val vipFrameEnabledFlow: Flow<Boolean> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyVipFrameEnabled] ?: true
    }

    val storyNotesRawFlow: Flow<String> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyStoryNotesRaw].orEmpty()
    }

    val chatWallpapersRawFlow: Flow<String> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyChatWallpapersRaw].orEmpty()
    }

    val mutedUidsFlow: Flow<Set<String>> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyMutedUidsRaw].orEmpty().split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()
    }

    val blockedUidsFlow: Flow<Set<String>> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyBlockedUidsRaw].orEmpty().split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()
    }

    val activeInAppThemeFlow: Flow<String> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyActiveInAppTheme] ?: "DEFAULT"
    }

    val ownedInAppThemesFlow: Flow<Set<String>> = context.jlsnPrefsDataStore.data.map { prefs ->
        val raw = prefs[keyOwnedInAppThemesRaw].orEmpty()
        (raw.split(",").map { it.trim() }.filter { it.isNotBlank() } + "DEFAULT").toSet()
    }

    val liveGamesEnabledFlow: Flow<Boolean> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyLiveGamesEnabled] ?: true
    }

    val customBadgesRawFlow: Flow<String> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyCustomBadgesRaw] ?: ""
    }

    val activityIndicatorEnabledFlow: Flow<Boolean> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyActivityIndicatorEnabled] ?: true
    }

    val teamsCommandStateRawFlow: Flow<String> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyTeamsCommandStateRaw].orEmpty()
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.jlsnPrefsDataStore.edit { prefs ->
            prefs[keyLanguage] = language.code
        }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.jlsnPrefsDataStore.edit { prefs ->
            prefs[keyDarkTheme] = enabled
        }
    }

    suspend fun setNotifAnnouncements(enabled: Boolean) {
        context.jlsnPrefsDataStore.edit { prefs ->
            prefs[keyNotifAnnouncements] = enabled
        }
    }

    suspend fun setNotifTeamChat(enabled: Boolean) {
        context.jlsnPrefsDataStore.edit { prefs ->
            prefs[keyNotifTeamChat] = enabled
        }
    }

    suspend fun setNotifActivity(enabled: Boolean) {
        context.jlsnPrefsDataStore.edit { prefs ->
            prefs[keyNotifActivity] = enabled
        }
    }

    suspend fun setAdminDemoMode(enabled: Boolean) {
        context.jlsnPrefsDataStore.edit { prefs ->
            prefs[keyAdminDemoMode] = enabled
        }
    }

    suspend fun setDataSaver(enabled: Boolean) {
        context.jlsnPrefsDataStore.edit { prefs ->
            prefs[keyDataSaver] = enabled
        }
    }

    suspend fun setDisplayModePaused(enabled: Boolean) {
        context.jlsnPrefsDataStore.edit { prefs ->
            prefs[keyDisplayModePaused] = enabled
        }
    }

    suspend fun setSoundConfirm(enabled: Boolean) {
        context.jlsnPrefsDataStore.edit { prefs ->
            prefs[keySoundConfirm] = enabled
        }
    }

    suspend fun setLinkedPhone(phone: String, verified: Boolean) {
        context.jlsnPrefsDataStore.edit { prefs ->
            prefs[keyLinkedPhone] = phone
            prefs[keyPhoneVerified] = verified
        }
    }

    suspend fun setTermsAccepted(accepted: Boolean) {
        context.jlsnPrefsDataStore.edit { prefs ->
            prefs[keyTermsAccepted] = accepted
        }
    }

    suspend fun revokeAllLocalSessions() {
        context.jlsnPrefsDataStore.edit { prefs ->
            prefs[keySessionsRevokedAtMs] = System.currentTimeMillis().toString()
            prefs[keyDeviceSessionId] = "S-${(1000..9999).random()}"
        }
    }

    suspend fun setCustomColorsExpiry(expiresAtMs: Long) {
        context.jlsnPrefsDataStore.edit { prefs ->
            prefs[keyCustomColorsExpiresAtMs] = expiresAtMs.toString()
        }
    }

    suspend fun setCustomColorsFrozen(frozen: Boolean) {
        context.jlsnPrefsDataStore.edit { prefs ->
            prefs[keyCustomColorsFrozen] = frozen
        }
    }

    suspend fun setCustomColorsActiveSlot(slot: String) {
        val safe = if (slot == "B") "B" else "A"
        context.jlsnPrefsDataStore.edit { prefs ->
            prefs[keyCustomColorsActiveSlot] = safe
        }
    }

    suspend fun saveApexPreset(slot: String, bubbleStyle: String, accentHex: String) {
        context.jlsnPrefsDataStore.edit { prefs ->
            if (slot == "B") {
                prefs[keyPresetBBubbleStyle] = bubbleStyle
                prefs[keyPresetBAccentHex] = accentHex
                prefs[keyCustomColorsActiveSlot] = "B"
            } else {
                prefs[keyPresetABubbleStyle] = bubbleStyle
                prefs[keyPresetAAccentHex] = accentHex
                prefs[keyCustomColorsActiveSlot] = "A"
            }
        }
    }

    suspend fun setJlnsPlusGhostStory(enabled: Boolean) {
        context.jlsnPrefsDataStore.edit { it[keyJlnsPlusGhostStory] = enabled }
    }

    suspend fun setJlnsPlusGhostChat(enabled: Boolean) {
        context.jlsnPrefsDataStore.edit { it[keyJlnsPlusGhostChat] = enabled }
    }

    suspend fun setJlnsPlusStoryFont(fontKey: String) {
        context.jlsnPrefsDataStore.edit { it[keyJlnsPlusStoryFont] = fontKey }
    }

    suspend fun setJlnsPlusBioFont(fontKey: String) {
        context.jlsnPrefsDataStore.edit { it[keyJlnsPlusBioFont] = fontKey }
    }

    suspend fun setJlnsPlusChatFont(fontKey: String) {
        context.jlsnPrefsDataStore.edit { it[keyJlnsPlusChatFont] = fontKey }
    }

    suspend fun setJlnsPlusAppIcon(iconKey: String) {
        context.jlsnPrefsDataStore.edit { it[keyJlnsPlusAppIcon] = iconKey }
    }

    suspend fun setJlnsPlusWatchAlertUid(uid: String) {
        context.jlsnPrefsDataStore.edit { it[keyJlnsPlusWatchAlertUid] = uid }
    }

    suspend fun setJlnsPlusLocalExpiry(expiresAtMs: Long) {
        context.jlsnPrefsDataStore.edit { it[keyJlnsPlusLocalExpiresAtMs] = expiresAtMs.toString() }
    }

    suspend fun setJlnsPlusLocalFrozen(frozen: Boolean) {
        context.jlsnPrefsDataStore.edit { it[keyJlnsPlusLocalFrozen] = frozen }
    }

    suspend fun setCosmeticTitle(titleKey: String) {
        context.jlsnPrefsDataStore.edit { it[keyCosmeticTitle] = titleKey }
    }

    suspend fun setVisitorLogEnabled(enabled: Boolean) {
        context.jlsnPrefsDataStore.edit { it[keyVisitorLogEnabled] = enabled }
    }

    suspend fun setLuxuryEffectsEnabled(enabled: Boolean) {
        context.jlsnPrefsDataStore.edit { it[keyLuxuryEffectsEnabled] = enabled }
    }

    suspend fun setPendingReferralCode(code: String) {
        context.jlsnPrefsDataStore.edit { it[keyPendingReferralCode] = code.trim().uppercase() }
    }

    suspend fun setAvatar3dEnabled(enabled: Boolean) {
        context.jlsnPrefsDataStore.edit { it[keyAvatar3dEnabled] = enabled }
    }

    suspend fun setMediaQuality(presetKey: String) {
        context.jlsnPrefsDataStore.edit { it[keyMediaQuality] = presetKey }
    }

    suspend fun setStartTab(tabKey: String) {
        context.jlsnPrefsDataStore.edit { it[keyStartTab] = tabKey }
    }

    suspend fun setVipFrameEnabled(enabled: Boolean) {
        context.jlsnPrefsDataStore.edit { it[keyVipFrameEnabled] = enabled }
    }

    suspend fun saveStoryNotesRaw(raw: String) {
        context.jlsnPrefsDataStore.edit { it[keyStoryNotesRaw] = raw }
    }

    suspend fun saveChatWallpapersRaw(raw: String) {
        context.jlsnPrefsDataStore.edit { it[keyChatWallpapersRaw] = raw }
    }

    suspend fun toggleMutedUid(uid: String) {
        context.jlsnPrefsDataStore.edit { prefs ->
            val current = prefs[keyMutedUidsRaw].orEmpty().split(",").map { it.trim() }.filter { it.isNotBlank() }.toMutableSet()
            if (!current.add(uid)) current.remove(uid)
            prefs[keyMutedUidsRaw] = current.joinToString(",")
        }
    }

    suspend fun toggleBlockedUid(uid: String) {
        context.jlsnPrefsDataStore.edit { prefs ->
            val current = prefs[keyBlockedUidsRaw].orEmpty().split(",").map { it.trim() }.filter { it.isNotBlank() }.toMutableSet()
            if (!current.add(uid)) current.remove(uid)
            prefs[keyBlockedUidsRaw] = current.joinToString(",")
        }
    }

    suspend fun setActiveInAppTheme(themeKey: String) {
        context.jlsnPrefsDataStore.edit { it[keyActiveInAppTheme] = themeKey }
    }

    suspend fun addOwnedInAppTheme(themeKey: String) {
        context.jlsnPrefsDataStore.edit { prefs ->
            val current = prefs[keyOwnedInAppThemesRaw].orEmpty().split(",").map { it.trim() }.filter { it.isNotBlank() }.toMutableSet()
            current.add("DEFAULT")
            current.add(themeKey)
            prefs[keyOwnedInAppThemesRaw] = current.joinToString(",")
        }
    }

    suspend fun setLiveGamesEnabled(enabled: Boolean) {
        context.jlsnPrefsDataStore.edit { it[keyLiveGamesEnabled] = enabled }
    }

    suspend fun saveCustomBadgesRaw(raw: String) {
        context.jlsnPrefsDataStore.edit { it[keyCustomBadgesRaw] = raw }
    }

    suspend fun setActivityIndicatorEnabled(enabled: Boolean) {
        context.jlsnPrefsDataStore.edit { it[keyActivityIndicatorEnabled] = enabled }
    }

    suspend fun saveTeamsCommandStateRaw(raw: String) {
        context.jlsnPrefsDataStore.edit { it[keyTeamsCommandStateRaw] = raw }
    }
}
