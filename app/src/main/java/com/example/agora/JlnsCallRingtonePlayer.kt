package com.example.agora

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.util.Log
import com.example.R

/**
 * Plays the custom JLNS Track incoming call ringtone (`res/raw/jlns_ringtone.wav`)
 * in a loop using `USAGE_NOTIFICATION_RINGTONE`, strictly respecting the device's
 * Silent / Vibrate ringer modes and abandoning audio focus immediately on stop.
 *
 * To replace the ringtone later:
 * Simply replace `app/src/main/res/raw/jlns_ringtone.wav` with your custom `.mp3`, `.ogg`,
 * or `.wav` file while keeping the resource name `jlns_ringtone`.
 */
class JlnsCallRingtonePlayer {
    private var mediaPlayer: MediaPlayer? = null
    private var audioManager: AudioManager? = null
    private var focusRequest: AudioFocusRequest? = null
    private var activeCallId: String? = null

    @Synchronized
    fun startForCall(context: Context, callId: String) {
        if (callId.isBlank()) return
        val currentlyPlaying = runCatching { mediaPlayer?.isPlaying == true }.getOrDefault(false)
        if (activeCallId == callId && currentlyPlaying) return
        stop()

        val appContext = context.applicationContext ?: context
        val am = appContext.getSystemService(AudioManager::class.java) ?: return
        audioManager = am

        // Respect device Silent / Vibrate modes — never force audio through silent mode.
        if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
            activeCallId = callId
            return
        }

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        runCatching {
            requestRingtoneAudioFocus(am, attrs)
            val uri = Uri.parse("android.resource://${appContext.packageName}/${R.raw.jlns_ringtone}")
            val player = MediaPlayer().apply {
                setAudioAttributes(attrs)
                isLooping = true
                setDataSource(appContext, uri)
                setOnErrorListener { _, what, extra ->
                    Log.w(TAG, "Ringtone playback error what=$what extra=$extra")
                    stop()
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = player
            activeCallId = callId
        }.onFailure { err ->
            Log.w(TAG, "Unable to start custom JLNS ringtone", err)
            stop()
        }
    }

    @Synchronized
    fun stop() {
        activeCallId = null
        val player = mediaPlayer
        mediaPlayer = null
        if (player != null) {
            runCatching {
                if (player.isPlaying) {
                    player.stop()
                }
            }
            runCatching { player.reset() }
            runCatching { player.release() }
        }
        abandonRingtoneAudioFocus()
    }

    private fun requestRingtoneAudioFocus(am: AudioManager, attrs: AudioAttributes) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(attrs)
                .setAcceptsDelayedFocusGain(false)
                .build()
            focusRequest = req
            runCatching { am.requestAudioFocus(req) }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                am.requestAudioFocus(null, AudioManager.STREAM_RING, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            }
        }
    }

    private fun abandonRingtoneAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { req -> runCatching { am.abandonAudioFocusRequest(req) } }
            focusRequest = null
        } else {
            @Suppress("DEPRECATION")
            runCatching { am.abandonAudioFocus(null) }
        }
    }

    companion object {
        private const val TAG = "JlnsRingtonePlayer"
    }
}
