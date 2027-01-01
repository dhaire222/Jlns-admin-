package com.example

import com.example.localization.AppLanguage
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Handles background & foreground FCM payloads for JLNS Track:
 * - Incoming direct/profile messages -> posted on `CHANNEL_TEAM_CHAT` using the device's default notification sound.
 * - Incoming calls (direct / group / team) -> posted on `CHANNEL_INCOMING_CALLS` using `res/raw/jlns_ringtone.wav`.
 *
 * Security note:
 * Server-side Cloud Functions MUST verify participant membership and exclude `jlns-admin`
 * (`O1MrBd5ctxecoX97JUuzkwgQjrX2`) before sending any call/message push payload.
 */
class JlsnFirebaseMessagingService : FirebaseMessagingService() {

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val data = remoteMessage.data
        val payloadType = data["type"].orEmpty().trim().lowercase()
        val lang = AppLanguage.fromCode(data["lang"])

        when (payloadType) {
            "call" -> {
                val callId = data["callId"].orEmpty().trim()
                val callerName = data["callerName"].orEmpty().ifBlank {
                    remoteMessage.notification?.title.orEmpty().ifBlank { "JLSN Track" }
                }
                val subtitle = data["subtitle"].orEmpty().ifBlank {
                    remoteMessage.notification?.body.orEmpty().ifBlank {
                        when (lang) {
                            AppLanguage.AR -> "مكالمة واردة"
                            AppLanguage.FR -> "Appel entrant"
                            AppLanguage.EN -> "Incoming call"
                        }
                    }
                }
                if (callId.isNotBlank() && !ActiveChatTracker.isAppInForeground) {
                    NotificationHelper.showIncomingCallNotification(
                        context = applicationContext,
                        callId = callId,
                        callerName = callerName,
                        subtitle = subtitle,
                        silent = false,
                        language = lang
                    )
                }
            }
            "call_ended", "call_cancelled", "call_missed", "missed" -> {
                NotificationHelper.cancelIncomingCallNotification(applicationContext)
            }
            else -> {
                val senderUid = data["senderUid"].orEmpty().trim()
                val conversationId = data["conversationId"].orEmpty().trim()
                val senderName = data["senderName"].orEmpty().ifBlank {
                    remoteMessage.notification?.title.orEmpty().ifBlank { "JLSN Track" }
                }
                val messageText = data["text"].orEmpty().ifBlank {
                    remoteMessage.notification?.body.orEmpty()
                }
                val messageType = data["messageType"].orEmpty().ifBlank { "text" }
                val messageId = data["messageId"].orEmpty().ifBlank { remoteMessage.messageId.orEmpty() }
                if (senderUid.isNotBlank()) {
                    NotificationHelper.showDirectMessageNotification(
                        context = applicationContext,
                        conversationId = conversationId,
                        senderUid = senderUid,
                        senderName = senderName,
                        messageText = messageText,
                        messageType = messageType,
                        dedupKey = "fcm|$conversationId|$messageId",
                        language = lang
                    )
                }
            }
        }
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        // Token refresh hook: save securely under the signed-in user's document only via
        // server-authorized rules/Cloud Functions when Firebase Cloud Functions push is enabled.
    }
}
