package com.example

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.Conversation
import com.example.data.UiState
import com.example.localization.AppLanguage

/**
 * Tracks whether the user is currently reading a specific chat thread in the foreground
 * so we suppress duplicate notifications for the active conversation.
 */
object ActiveChatTracker {
    @Volatile
    var isAppInForeground: Boolean = false

    @Volatile
    var isMessagesScreenOpen: Boolean = false

    @Volatile
    var activePeerUid: String? = null

    fun isViewingPeerInForeground(peerUid: String): Boolean {
        if (!isAppInForeground || !isMessagesScreenOpen) return false
        val clean = peerUid.trim()
        return clean.isNotBlank() && activePeerUid == clean
    }
}

/**
 * Manages Android 8+ notification channels, Android 13+ (API 33+) `POST_NOTIFICATIONS` checks,
 * direct message notifications using the user's device notification sound (`DEFAULT_SOUND`),
 * and incoming call notifications linked to the custom JLNS Track ringtone (`res/raw/jlns_ringtone`).
 */
object NotificationHelper {
    const val CHANNEL_ANNOUNCEMENTS = "jlsn_announcements"
    const val CHANNEL_TEAM_CHAT = "jlsn_team_chat"
    const val CHANNEL_ACTIVITY = "jlsn_activity"
    const val CHANNEL_INCOMING_CALLS = "jlsn_incoming_calls"

    const val EXTRA_OPEN_CHAT_PEER_UID = "extra_open_chat_peer_uid"
    const val EXTRA_OPEN_CHAT_CONVERSATION_ID = "extra_open_chat_conversation_id"
    const val EXTRA_INCOMING_CALL_ID = "extra_incoming_call_id"

    private const val INCOMING_CALL_NOTIF_ID = 41001
    private val notifiedMessageKeys = LinkedHashSet<String>()
    private const val MAX_DEDUP_KEYS = 200

    fun customRingtoneUri(context: Context): Uri =
        Uri.parse("android.resource://${context.packageName}/${R.raw.jlns_ringtone}")

    fun ensureChannels(context: Context, language: AppLanguage = AppLanguage.AR) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val (annName, chatName, actName, callName) = when (language) {
            AppLanguage.AR -> listOf(
                "إعلانات النادي",
                "رسائل الملف الشخصي والدردشة",
                "النشاط والمتابعات",
                "المكالمات الواردة"
            )
            AppLanguage.FR -> listOf(
                "Annonces du club",
                "Messages du profil et discussions",
                "Activité et abonnements",
                "Appels entrants"
            )
            AppLanguage.EN -> listOf(
                "Club Announcements",
                "Profile Messages & Chat",
                "Activity & Follows",
                "Incoming Calls"
            )
        }

        // Message channel strictly uses the device's default notification sound (no fixed app audio).
        val defaultNotifSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val notifAudioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val chatChannel = NotificationChannel(
            CHANNEL_TEAM_CHAT,
            chatName,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            setSound(defaultNotifSound, notifAudioAttrs)
            enableVibration(true)
        }

        // Incoming calls channel binds the custom JLNS Track ringtone for background FCM alerts.
        val callAudioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val incomingCallChannel = NotificationChannel(
            CHANNEL_INCOMING_CALLS,
            callName,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            setSound(customRingtoneUri(context), callAudioAttrs)
            enableVibration(true)
        }

        val channels = listOf(
            NotificationChannel(CHANNEL_ANNOUNCEMENTS, annName, NotificationManager.IMPORTANCE_DEFAULT),
            chatChannel,
            NotificationChannel(CHANNEL_ACTIVITY, actName, NotificationManager.IMPORTANCE_DEFAULT),
            incomingCallChannel
        )
        runCatching { manager.createNotificationChannels(channels) }
    }

    fun hasRuntimePermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun needsRuntimePrompt(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED

    fun formatMessageSnippet(
        rawText: String,
        messageType: String,
        language: AppLanguage
    ): String {
        val type = messageType.trim().lowercase()
        val text = rawText.trim()
        return when {
            type == "audio" || type == "voice" || text.startsWith("[voice]", ignoreCase = true) -> when (language) {
                AppLanguage.AR -> "رسالة صوتية"
                AppLanguage.FR -> "Message vocal"
                AppLanguage.EN -> "Voice message"
            }
            type == "image" || type == "photo" || text.startsWith("[image]", ignoreCase = true) -> when (language) {
                AppLanguage.AR -> "صورة"
                AppLanguage.FR -> "Photo"
                AppLanguage.EN -> "Photo"
            }
            type == "reel" -> when (language) {
                AppLanguage.AR -> "مقطع Reel مشترك"
                AppLanguage.FR -> "Reel partagé"
                AppLanguage.EN -> "Shared Reel"
            }
            text.isNotBlank() -> text.take(140)
            else -> when (language) {
                AppLanguage.AR -> "رسالة جديدة"
                AppLanguage.FR -> "Nouveau message"
                AppLanguage.EN -> "New message"
            }
        }
    }

    @Synchronized
    private fun markMessageNotified(dedupKey: String): Boolean {
        if (dedupKey.isBlank()) return true
        if (notifiedMessageKeys.contains(dedupKey)) return false
        if (notifiedMessageKeys.size >= MAX_DEDUP_KEYS) {
            val iter = notifiedMessageKeys.iterator()
            if (iter.hasNext()) {
                iter.next()
                iter.remove()
            }
        }
        notifiedMessageKeys.add(dedupKey)
        return true
    }

    fun showDirectMessageNotification(
        context: Context,
        conversationId: String,
        senderUid: String,
        senderName: String,
        messageText: String,
        messageType: String = "text",
        dedupKey: String = "",
        language: AppLanguage = AppLanguage.AR
    ) {
        if (senderUid.isBlank() || ActiveChatTracker.isViewingPeerInForeground(senderUid)) return
        if (!hasRuntimePermission(context)) return
        if (dedupKey.isNotBlank() && !markMessageNotified(dedupKey)) return

        val appCtx = context.applicationContext ?: context
        ensureChannels(appCtx, language)

        val snippet = formatMessageSnippet(messageText, messageType, language)
        val title = senderName.trim().ifBlank { "JLSN Track" }
        val openIntent = Intent(appCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_CHAT_PEER_UID, senderUid)
            putExtra(EXTRA_OPEN_CHAT_CONVERSATION_ID, conversationId)
        }
        val requestCode = (conversationId.ifBlank { senderUid }).hashCode()
        val pendingIntent = PendingIntent.getActivity(
            appCtx,
            requestCode,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Do NOT force any custom raw sound here: strictly use the user's device notification sound.
        val defaultSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val notification = NotificationCompat.Builder(appCtx, CHANNEL_TEAM_CHAT)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(snippet)
            .setStyle(NotificationCompat.BigTextStyle().bigText(snippet))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setSound(defaultSound)
            .setDefaults(NotificationCompat.DEFAULT_VIBRATE or NotificationCompat.DEFAULT_LIGHTS)
            .build()

        runCatching {
            NotificationManagerCompat.from(appCtx).notify(requestCode, notification)
        }
    }

    /**
     * Posts an incoming call notification.
     * - In foreground (`silent = true`), audio is played in a loop by `JlnsCallRingtonePlayer`
     *   using `res/raw/jlns_ringtone.wav` to prevent double playback.
     * - In background (`silent = false`), the `jlsn_incoming_calls` channel itself plays
     *   `res/raw/jlns_ringtone.wav`.
     */
    fun showIncomingCallNotification(
        context: Context,
        callId: String,
        callerName: String,
        subtitle: String,
        silent: Boolean,
        language: AppLanguage = AppLanguage.AR
    ) {
        if (!hasRuntimePermission(context)) return
        val appCtx = context.applicationContext ?: context
        ensureChannels(appCtx, language)

        val openIntent = Intent(appCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_INCOMING_CALL_ID, callId)
        }
        val pendingIntent = PendingIntent.getActivity(
            appCtx,
            INCOMING_CALL_NOTIF_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(appCtx, CHANNEL_INCOMING_CALLS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(callerName.ifBlank { "JLSN Track" })
            .setContentText(subtitle)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(pendingIntent)

        if (silent) {
            builder.setSilent(true)
        } else {
            builder.setSound(customRingtoneUri(appCtx))
        }

        runCatching {
            NotificationManagerCompat.from(appCtx).notify(INCOMING_CALL_NOTIF_ID, builder.build())
        }
    }

    fun cancelIncomingCallNotification(context: Context) {
        val appCtx = context.applicationContext ?: context
        runCatching {
            NotificationManagerCompat.from(appCtx).cancel(INCOMING_CALL_NOTIF_ID)
        }
    }

    fun extractChatPeerUidFromIntent(intent: Intent?): String? =
        intent?.getStringExtra(EXTRA_OPEN_CHAT_PEER_UID)?.trim()?.takeIf { it.isNotBlank() }

    /**
     * Opens Android system notification sound settings directly for the message channel
     * so users can customize their notification sound using the device settings.
     */
    fun openChannelNotificationSettings(
        context: Context,
        channelId: String = CHANNEL_TEAM_CHAT
    ) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
            }
        } else {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra("app_package", context.packageName)
                putExtra("app_uid", context.applicationInfo.uid)
            }
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            val fallback = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(fallback) }
        }
    }
}

/**
 * Lightweight Compose observer bridging Firestore `conversationsState` to system-sound
 * direct message notifications without bloating `JlsnAuthenticatedShell` bytecode.
 */
@Composable
fun JlsnMessageNotificationWatcher(
    context: Context,
    selectedLanguage: AppLanguage,
    currentUserId: String,
    notifEnabled: Boolean,
    showMessages: Boolean,
    activeChatPeerUid: String?,
    blockedUids: Set<String>,
    conversationsState: UiState<List<Conversation>>
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> {
                    ActiveChatTracker.isAppInForeground = true
                }
                Lifecycle.Event.ON_STOP -> {
                    ActiveChatTracker.isAppInForeground = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        ActiveChatTracker.isAppInForeground =
            lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(showMessages, activeChatPeerUid) {
        ActiveChatTracker.isMessagesScreenOpen = showMessages
        ActiveChatTracker.activePeerUid = activeChatPeerUid
    }

    val seenSnapshots = remember(currentUserId) { mutableMapOf<String, String>() }
    val initializedFlag = remember(currentUserId) { booleanArrayOf(false) }

    LaunchedEffect(conversationsState, notifEnabled, currentUserId, blockedUids, selectedLanguage) {
        val list = (conversationsState as? UiState.Success)?.data ?: return@LaunchedEffect
        if (!initializedFlag[0]) {
            list.forEach { conv ->
                val stamp = conv.updatedAt?.toDate()?.time ?: 0L
                seenSnapshots[conv.id] = "${conv.lastSenderUid}|$stamp|${conv.lastMessage}"
            }
            initializedFlag[0] = true
            return@LaunchedEffect
        }

        list.forEach { conv ->
            val stamp = conv.updatedAt?.toDate()?.time ?: 0L
            val sig = "${conv.lastSenderUid}|$stamp|${conv.lastMessage}"
            val prev = seenSnapshots[conv.id]
            seenSnapshots[conv.id] = sig

            if (prev == sig) return@forEach
            if (!notifEnabled) return@forEach
            val senderUid = conv.lastSenderUid.trim()
            if (senderUid.isBlank() || senderUid == currentUserId) return@forEach
            if (blockedUids.contains(senderUid)) return@forEach
            if (ActiveChatTracker.isViewingPeerInForeground(senderUid)) return@forEach

            val senderName = conv.participantNames[senderUid].orEmpty().ifBlank { "JLSN Member" }
            val inferredType = when {
                conv.lastMessage.startsWith("[voice]", ignoreCase = true) -> "audio"
                conv.lastMessage.startsWith("[image]", ignoreCase = true) -> "image"
                conv.lastMessage.contains("Reel", ignoreCase = true) && conv.lastMessage.length <= 24 -> "reel"
                else -> "text"
            }
            NotificationHelper.showDirectMessageNotification(
                context = context,
                conversationId = conv.id,
                senderUid = senderUid,
                senderName = senderName,
                messageText = conv.lastMessage,
                messageType = inferredType,
                dedupKey = "${conv.id}|$sig",
                language = selectedLanguage
            )
        }
    }
}
