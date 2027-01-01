package com.example.agora

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.view.SurfaceView
import io.agora.rtc2.ChannelMediaOptions
import io.agora.rtc2.Constants
import io.agora.rtc2.IRtcEngineEventHandler
import io.agora.rtc2.RtcEngine
import io.agora.rtc2.RtcEngineConfig
import io.agora.rtc2.video.VideoCanvas
import io.agora.rtc2.video.VideoEncoderConfiguration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class AgoraConnectionState {
    IDLE,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    FAILED
}

data class AgoraCallState(
    val connectionState: AgoraConnectionState = AgoraConnectionState.IDLE,
    val localUid: Int = 0,
    val joinedChannel: String = "",
    val remoteUids: Set<Int> = emptySet(),
    val remoteVideoMuted: Set<Int> = emptySet(),
    val remoteAudioMuted: Set<Int> = emptySet(),
    val activeSpeakerUids: Set<Int> = emptySet(),
    val isWeakNetwork: Boolean = false,
    val isMutedByUser: Boolean = false,
    val isVideoEnabled: Boolean = false,
    val isSpeakerEnabled: Boolean = true,
    val audioFocusPaused: Boolean = false,
    val lastErrorCode: Int = 0,
    val tokenExpiringSoon: Boolean = false
) {
    /** Effective mic mute state combining manual user mute and system audio-focus pause. */
    val isMicMuted: Boolean
        get() = isMutedByUser || audioFocusPaused
}

/**
 * Production Agora RTC Engine manager for JLNS Track (1-on-1, Group, and Team calls).
 *
 * Security & anti-recording guarantees:
 * - Zero local or cloud recording APIs exist in this manager (never calls startAudioRecording or RTMP/Cloud Recording).
 * - Configures OS audio focus with ALLOW_CAPTURE_BY_NONE on API 29+ to discourage OS playback capture.
 * - Automatically mutes local audio if another app/system service steals audio focus.
 * - Fully releases RtcEngine resources when the call ends (no background streams).
 */
class AgoraCallManager(private val appContext: Context) {
    private val context = appContext.applicationContext
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val engineLock = Any()
    private var focusRequest: AudioFocusRequest? = null

    @Volatile
    private var engine: RtcEngine? = null

    private val _state = MutableStateFlow(AgoraCallState())
    val state: StateFlow<AgoraCallState> = _state.asStateFlow()

    @Volatile
    private var audioModeChanged = false

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                _state.update { it.copy(audioFocusPaused = true) }
                synchronized(engineLock) {
                    engine?.muteLocalAudioStream(true)
                }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                var shouldMute = false
                _state.update {
                    shouldMute = it.isMutedByUser
                    it.copy(audioFocusPaused = false)
                }
                synchronized(engineLock) {
                    engine?.muteLocalAudioStream(shouldMute)
                }
            }
        }
    }

    private val eventHandler = object : IRtcEngineEventHandler() {
        override fun onJoinChannelSuccess(channel: String?, uid: Int, elapsed: Int) {
            _state.update {
                it.copy(
                    connectionState = AgoraConnectionState.CONNECTED,
                    localUid = uid,
                    joinedChannel = channel.orEmpty(),
                    lastErrorCode = 0
                )
            }
        }

        override fun onUserJoined(uid: Int, elapsed: Int) {
            _state.update { it.copy(remoteUids = it.remoteUids + uid) }
        }

        override fun onUserOffline(uid: Int, reason: Int) {
            _state.update {
                it.copy(
                    remoteUids = it.remoteUids - uid,
                    remoteVideoMuted = it.remoteVideoMuted - uid,
                    remoteAudioMuted = it.remoteAudioMuted - uid,
                    activeSpeakerUids = it.activeSpeakerUids - uid
                )
            }
        }

        override fun onConnectionStateChanged(state: Int, reason: Int) {
            val mapped = when (state) {
                Constants.CONNECTION_STATE_CONNECTING -> AgoraConnectionState.CONNECTING
                Constants.CONNECTION_STATE_CONNECTED -> AgoraConnectionState.CONNECTED
                Constants.CONNECTION_STATE_RECONNECTING -> AgoraConnectionState.RECONNECTING
                Constants.CONNECTION_STATE_FAILED -> AgoraConnectionState.FAILED
                else -> AgoraConnectionState.IDLE
            }
            _state.update { it.copy(connectionState = mapped) }
        }

        override fun onNetworkQuality(uid: Int, txQuality: Int, rxQuality: Int) {
            val worst = maxOf(txQuality, rxQuality)
            val weak = worst == Constants.QUALITY_POOR ||
                worst == Constants.QUALITY_BAD ||
                worst == Constants.QUALITY_VBAD ||
                worst == Constants.QUALITY_DOWN
            _state.update { it.copy(isWeakNetwork = weak) }
        }

        override fun onUserMuteVideo(uid: Int, muted: Boolean) {
            _state.update {
                val next = if (muted) it.remoteVideoMuted + uid else it.remoteVideoMuted - uid
                it.copy(remoteVideoMuted = next)
            }
        }

        override fun onUserMuteAudio(uid: Int, muted: Boolean) {
            _state.update {
                val next = if (muted) it.remoteAudioMuted + uid else it.remoteAudioMuted - uid
                it.copy(remoteAudioMuted = next)
            }
        }

        override fun onAudioVolumeIndication(speakers: Array<out AudioVolumeInfo>?, totalVolume: Int) {
            val active = speakers
                ?.filter { it.volume > 12 }
                ?.map { it.uid }
                ?.toSet()
                .orEmpty()
            _state.update { it.copy(activeSpeakerUids = active) }
        }

        override fun onTokenPrivilegeWillExpire(token: String?) {
            _state.update { it.copy(tokenExpiringSoon = true) }
        }

        override fun onError(err: Int) {
            _state.update {
                it.copy(
                    lastErrorCode = err,
                    connectionState = if (it.connectionState == AgoraConnectionState.CONNECTING) {
                        AgoraConnectionState.FAILED
                    } else {
                        it.connectionState
                    }
                )
            }
        }
    }

    private fun ensureEngine(): RtcEngine? = synchronized(engineLock) {
        engine?.let { return@synchronized it }
        if (!AgoraCallConfig.isAppIdConfigured()) return@synchronized null
        return@synchronized try {
            val config = RtcEngineConfig().apply {
                mContext = context
                mAppId = AgoraCallConfig.appId
                mEventHandler = eventHandler
            }
            RtcEngine.create(config).apply {
                setChannelProfile(Constants.CHANNEL_PROFILE_COMMUNICATION)
                setAudioScenario(Constants.AUDIO_SCENARIO_CHATROOM)
                enableAudio()
                enableAudioVolumeIndication(350, 3, true)
                setVideoEncoderConfiguration(
                    VideoEncoderConfiguration(
                        VideoEncoderConfiguration.VD_640x360,
                        VideoEncoderConfiguration.FRAME_RATE.FRAME_RATE_FPS_24,
                        VideoEncoderConfiguration.STANDARD_BITRATE,
                        VideoEncoderConfiguration.ORIENTATION_MODE.ORIENTATION_MODE_FIXED_PORTRAIT
                    )
                )
            }.also { engine = it }
        } catch (_: Throwable) {
            _state.update {
                it.copy(connectionState = AgoraConnectionState.FAILED, lastErrorCode = -1)
            }
            null
        }
    }

    private fun requestProtectedAudioFocus() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrBuilder = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    attrBuilder.setAllowedCapturePolicy(AudioAttributes.ALLOW_CAPTURE_BY_NONE)
                }
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                    .setAudioAttributes(attrBuilder.build())
                    .setOnAudioFocusChangeListener(audioFocusListener)
                    .setAcceptsDelayedFocusGain(false)
                    .build()
                focusRequest = req
                audioManager.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                audioManager.requestAudioFocus(
                    audioFocusListener,
                    AudioManager.STREAM_VOICE_CALL,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE
                )
            }
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            audioModeChanged = true
        } catch (_: Throwable) {
            // Safe fallback if system denies focus hint
        }
    }

    private fun abandonProtectedAudioFocus() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
                focusRequest = null
            } else {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus(audioFocusListener)
            }
            if (audioModeChanged) {
                audioManager.mode = AudioManager.MODE_NORMAL
                audioModeChanged = false
            }
        } catch (_: Throwable) {
            // Ignore cleanup exceptions
        }
    }

    fun joinChannel(
        token: String,
        channelName: String,
        agoraUid: Int,
        enableVideo: Boolean,
        speakerOn: Boolean = enableVideo
    ): Boolean {
        ensureEngine() ?: return false
        requestProtectedAudioFocus()

        _state.update {
            it.copy(
                connectionState = AgoraConnectionState.CONNECTING,
                localUid = agoraUid,
                joinedChannel = channelName,
                isVideoEnabled = enableVideo,
                isMutedByUser = false,
                audioFocusPaused = false,
                isSpeakerEnabled = speakerOn,
                lastErrorCode = 0,
                tokenExpiringSoon = false
            )
        }

        val code: Int? = synchronized(engineLock) {
            val active = engine ?: return@synchronized null
            if (enableVideo) {
                active.enableVideo()
                active.startPreview()
            } else {
                active.disableVideo()
            }
            active.setEnableSpeakerphone(speakerOn)
            active.muteLocalAudioStream(false)
            active.muteLocalVideoStream(!enableVideo)

            val options = ChannelMediaOptions().apply {
                channelProfile = Constants.CHANNEL_PROFILE_COMMUNICATION
                clientRoleType = Constants.CLIENT_ROLE_BROADCASTER
                autoSubscribeAudio = true
                autoSubscribeVideo = true
                publishMicrophoneTrack = true
                publishCameraTrack = enableVideo
            }
            active.joinChannel(token, channelName, agoraUid, options)
        }
        if (code == null || code != 0) {
            synchronized(engineLock) {
                runCatching { engine?.stopPreview() }
            }
            abandonProtectedAudioFocus()
            _state.update {
                it.copy(
                    connectionState = AgoraConnectionState.FAILED,
                    isVideoEnabled = false,
                    audioFocusPaused = false,
                    lastErrorCode = code ?: -7
                )
            }
            return false
        }
        return true
    }

    fun renewToken(newToken: String) {
        engine?.renewToken(newToken)
        _state.update { it.copy(tokenExpiringSoon = false) }
    }

    fun setMicMuted(muted: Boolean) {
        var effectiveMuted = muted
        _state.update {
            val next = it.copy(isMutedByUser = muted)
            effectiveMuted = next.isMicMuted
            next
        }
        synchronized(engineLock) {
            engine?.muteLocalAudioStream(effectiveMuted)
        }
    }

    fun setVideoEnabled(enabled: Boolean) {
        val rtc = engine
        if (enabled) {
            rtc?.enableVideo()
            rtc?.startPreview()
            rtc?.muteLocalVideoStream(false)
        } else {
            rtc?.muteLocalVideoStream(true)
            rtc?.stopPreview()
        }
        _state.update { it.copy(isVideoEnabled = enabled) }
    }

    fun switchCamera() {
        engine?.switchCamera()
    }

    fun setSpeakerEnabled(enabled: Boolean) {
        engine?.setEnableSpeakerphone(enabled)
        _state.update { it.copy(isSpeakerEnabled = enabled) }
    }

    fun setupLocalVideo(surfaceView: SurfaceView, localUid: Int) {
        surfaceView.setZOrderMediaOverlay(true)
        engine?.setupLocalVideo(VideoCanvas(surfaceView, VideoCanvas.RENDER_MODE_HIDDEN, localUid))
    }

    fun setupRemoteVideo(surfaceView: SurfaceView, remoteUid: Int) {
        engine?.setupRemoteVideo(VideoCanvas(surfaceView, VideoCanvas.RENDER_MODE_HIDDEN, remoteUid))
    }

    fun createRendererSurface(): SurfaceView = SurfaceView(context)

    fun leaveChannel() {
        synchronized(engineLock) {
            runCatching { engine?.stopPreview() }
            runCatching { engine?.leaveChannel() }
        }
        abandonProtectedAudioFocus()
        _state.value = AgoraCallState()
    }

    fun release() {
        synchronized(engineLock) {
            val rtc = engine
            runCatching { rtc?.stopPreview() }
            runCatching { rtc?.leaveChannel() }
            if (rtc != null) {
                runCatching { RtcEngine.destroy() }
                engine = null
            }
        }
        abandonProtectedAudioFocus()
        _state.value = AgoraCallState()
    }

    companion object {
        fun describeErrorCode(code: Int): String = when (code) {
            0 -> ""
            -1 -> "Agora Engine initialization failed (-1)"
            -2 -> "Invalid argument (-2)"
            -7 -> "Agora Engine not initialized (-7)"
            17 -> "Join channel rejected (17)"
            101 -> "Invalid Agora App ID (101)"
            102 -> "Invalid channel name (102)"
            103 -> "No Agora server resource (103)"
            109 -> "Agora token expired (109)"
            110 -> "Invalid Agora token (110)"
            120 -> "Agora token rejected / expired (120)"
            else -> "Agora RTC error ($code)"
        }
    }
}
