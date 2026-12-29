package com.example

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.localization.AppLanguage

/**
 * Manages Android 8+ notification channels and Android 13+ (API 33+)
 * `POST_NOTIFICATIONS` permission checks cleanly without blocking app startup.
 */
object NotificationHelper {
    const val CHANNEL_ANNOUNCEMENTS = "jlsn_announcements"
    const val CHANNEL_TEAM_CHAT = "jlsn_team_chat"
    const val CHANNEL_ACTIVITY = "jlsn_activity"

    fun ensureChannels(context: Context, language: AppLanguage = AppLanguage.AR) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val (annName, chatName, actName) = when (language) {
            AppLanguage.AR -> Triple("إعلانات النادي", "رسائل الفريق والدردشة", "النشاط والمتابعات")
            AppLanguage.FR -> Triple("Annonces du club", "Messages et discussions", "Activité et abonnements")
            AppLanguage.EN -> Triple("Club Announcements", "Team Chat & DMs", "Activity & Follows")
        }

        val channels = listOf(
            NotificationChannel(CHANNEL_ANNOUNCEMENTS, annName, NotificationManager.IMPORTANCE_DEFAULT),
            NotificationChannel(CHANNEL_TEAM_CHAT, chatName, NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(CHANNEL_ACTIVITY, actName, NotificationManager.IMPORTANCE_DEFAULT)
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
}
