package com.jplayer.app

import android.app.PendingIntent
import android.content.Intent
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * Background playback service (Media3). Handles the media notification,
 * lock-screen / headset controls, and the sleep timer so playback keeps
 * going with the screen off and stops on time even if the UI is closed.
 */
class PlaybackService : MediaSessionService() {

    companion object {
        const val ACTION_SET_SLEEP_TIMER = "com.jplayer.app.SET_SLEEP_TIMER"
        const val ACTION_CANCEL_SLEEP_TIMER = "com.jplayer.app.CANCEL_SLEEP_TIMER"
        const val ACTION_STOP_AFTER_CURRENT = "com.jplayer.app.STOP_AFTER_CURRENT"
        const val EXTRA_MINUTES = "minutes"

        /** Remaining sleep-timer time in ms, or null when no timer is running. */
        val sleepRemainingMs = MutableStateFlow<Long?>(null)

        /** True when playback should pause at the end of the current song. */
        val stopAfterCurrent = MutableStateFlow(false)
    }

    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var timerJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        player = ExoPlayer.Builder(this)
            .setHandleAudioBecomingNoisy(true) // pause when headphones are unplugged
            .build()
        player.setWakeMode(C.WAKE_MODE_LOCAL) // keep playing with the screen off

        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
                if (stopAfterCurrent.value &&
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
                ) {
                    stopAfterCurrent.value = false
                    player.pause()
                    player.seekToPreviousMediaItem()
                }
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (stopAfterCurrent.value && state == Player.STATE_ENDED) {
                    stopAfterCurrent.value = false
                }
            }
        })
        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SET_SLEEP_TIMER -> {
                startSleepTimer(intent.getIntExtra(EXTRA_MINUTES, 30))
                return START_STICKY
            }
            ACTION_CANCEL_SLEEP_TIMER -> {
                cancelSleepTimer()
                return START_STICKY
            }
            ACTION_STOP_AFTER_CURRENT -> {
                // Toggle: picking it again cancels.
                stopAfterCurrent.value = !stopAfterCurrent.value
                if (stopAfterCurrent.value) cancelSleepTimer()
                return START_STICKY
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun startSleepTimer(minutes: Int) {
        stopAfterCurrent.value = false
        timerJob?.cancel()
        player.volume = 1f
        val endAt = SystemClock.elapsedRealtime() + minutes * 60_000L
        timerJob = scope.launch {
            while (true) {
                val remaining = endAt - SystemClock.elapsedRealtime()
                if (remaining <= 0) break
                sleepRemainingMs.value = remaining
                // Fade out gently over the last 10 seconds instead of cutting off.
                if (remaining <= 10_000L) {
                    player.volume = (remaining / 10_000f).coerceIn(0.05f, 1f)
                }
                delay(250)
            }
            player.pause()
            player.volume = 1f
            sleepRemainingMs.value = null
        }
    }

    private fun cancelSleepTimer() {
        timerJob?.cancel()
        timerJob = null
        if (::player.isInitialized) player.volume = 1f
        sleepRemainingMs.value = null
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Swiping the app away while paused stops the service;
        // while playing, playback (and the sleep timer) continue.
        if (!player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        timerJob?.cancel()
        sleepRemainingMs.value = null
        stopAfterCurrent.value = false
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        scope.cancel()
        super.onDestroy()
    }
}
