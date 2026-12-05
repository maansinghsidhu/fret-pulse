package io.appfactory.fretpulse.platform.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import io.appfactory.fretpulse.FretPulseApplication
import io.appfactory.fretpulse.MainActivity
import io.appfactory.fretpulse.R
import io.appfactory.fretpulse.platform.AppLocaleManager

data class MediaSyncPayload(
    val title: String,
    val isPlaying: Boolean,
    val speedPercent: Int,
    val positionMs: Long,
    val durationMs: Long,
)

/**
 * Native MediaSession foreground service delivering lock-screen and ongoing notification
 * hands-free practice transport controls: Jump to A, Play/Pause, and -5% Speed step.
 */
class PracticePlaybackService : Service() {
    private var mediaSession: MediaSession? = null
    private var isForegroundStarted: Boolean = false

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        mediaSession =
            MediaSession(this, "FretPulsePracticeSession").apply {
                setCallback(
                    object : MediaSession.Callback() {
                        override fun onPlay() {
                            dispatchAction(ACTION_TOGGLE_PLAY)
                        }

                        override fun onPause() {
                            dispatchAction(ACTION_TOGGLE_PLAY)
                        }

                        override fun onSkipToPrevious() {
                            dispatchAction(ACTION_JUMP_TO_A)
                        }

                        override fun onCustomAction(action: String, extras: android.os.Bundle?) {
                            if (action == ACTION_JUMP_TO_A || action == ACTION_STEP_SPEED_DOWN) {
                                dispatchAction(action)
                            }
                        }
                    },
                )
                isActive = true
            }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SYNC_STATE -> {
                val locCtx = AppLocaleManager.wrapContext(this)
                val payload =
                    MediaSyncPayload(
                        title = intent.getStringExtra(EXTRA_TITLE) ?: locCtx.getString(R.string.media_default_title),
                        isPlaying = intent.getBooleanExtra(EXTRA_IS_PLAYING, false),
                        speedPercent = intent.getIntExtra(EXTRA_SPEED_PERCENT, 100),
                        positionMs = intent.getLongExtra(EXTRA_POSITION_MS, 0L),
                        durationMs = intent.getLongExtra(EXTRA_DURATION_MS, 0L),
                    )
                updateSessionAndNotification(payload)
            }
            ACTION_TOGGLE_PLAY, ACTION_JUMP_TO_A, ACTION_STEP_SPEED_DOWN -> {
                dispatchAction(intent.action ?: return START_NOT_STICKY)
            }
            ACTION_STOP_SERVICE -> {
                val app = application as? FretPulseApplication
                app?.appContainer?.practiceTransportBridge?.onStopPlayback?.invoke()
                if (isForegroundStarted) {
                    runCatching {
                        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    }
                    isForegroundStarted = false
                }
                stopSelf()
            }
            null -> {
                if (!isForegroundStarted) {
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        isForegroundStarted = false
        mediaSession?.isActive = false
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }

    private fun dispatchAction(action: String) {
        val app = application as? FretPulseApplication ?: return
        val controller = app.appContainer.practiceTransportBridge
        when (action) {
            ACTION_TOGGLE_PLAY -> controller.onTogglePlayPause()
            ACTION_JUMP_TO_A -> controller.onJumpToLoopStart()
            ACTION_STEP_SPEED_DOWN -> controller.onStepSpeedDown()
        }
    }

    private fun updateSessionAndNotification(payload: MediaSyncPayload) {
        val session = mediaSession ?: return
        val locCtx = AppLocaleManager.wrapContext(this)
        val playbackState =
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or
                        PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_SKIP_TO_PREVIOUS,
                )
                .setState(
                    if (payload.isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                    payload.positionMs,
                    payload.speedPercent / 100f,
                )
                .addCustomAction(
                    ACTION_JUMP_TO_A,
                    locCtx.getString(R.string.media_action_jump_a_long),
                    android.R.drawable.ic_media_previous,
                )
                .addCustomAction(
                    ACTION_STEP_SPEED_DOWN,
                    locCtx.getString(R.string.media_action_speed_down_long),
                    android.R.drawable.ic_media_rew,
                )
                .build()
        session.setPlaybackState(playbackState)

        val meta =
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, payload.title)
                .putString(
                    MediaMetadata.METADATA_KEY_ARTIST,
                    locCtx.getString(R.string.media_artist_speed_format, payload.speedPercent),
                )
                .putLong(MediaMetadata.METADATA_KEY_DURATION, payload.durationMs)
                .build()
        session.setMetadata(meta)

        val notification = buildNotification(session, payload, locCtx)
        val started =
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceCompat.startForeground(
                        this,
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
                true
            } catch (_: SecurityException) {
                false
            } catch (_: IllegalStateException) {
                // Covers ForegroundServiceStartNotAllowedException on API 31+
                false
            }
        if (started) {
            isForegroundStarted = true
        } else {
            isForegroundStarted = false
            stopSelf()
        }
    }

    private fun buildNotification(session: MediaSession, payload: MediaSyncPayload, locCtx: Context): Notification {
        val openLooper =
            PendingIntent.getActivity(
                this,
                10,
                Intent(this, MainActivity::class.java).apply {
                    action = MainActivity.ACTION_OPEN_LOOPER
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val jumpIntent = servicePendingIntent(11, ACTION_JUMP_TO_A)
        val playPauseIntent = servicePendingIntent(12, ACTION_TOGGLE_PLAY)
        val speedDownIntent = servicePendingIntent(13, ACTION_STEP_SPEED_DOWN)
        val stopIntent = servicePendingIntent(14, ACTION_STOP_SERVICE)

        val playLabel =
            if (payload.isPlaying) {
                locCtx.getString(R.string.action_pause)
            } else {
                locCtx.getString(R.string.action_play)
            }
        val playIcon =
            if (payload.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play

        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_fretpulse_notif)
            .setContentTitle(payload.title)
            .setContentText(locCtx.getString(R.string.media_notif_text_format, payload.speedPercent))
            .setContentIntent(openLooper)
            .setOngoing(payload.isPlaying)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setStyle(
                Notification.MediaStyle()
                    .setMediaSession(session.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2),
            )
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, android.R.drawable.ic_media_previous),
                    locCtx.getString(R.string.looper_jump_a),
                    jumpIntent,
                ).build(),
            )
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, playIcon),
                    playLabel,
                    playPauseIntent,
                ).build(),
            )
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, android.R.drawable.ic_media_rew),
                    "-5%",
                    speedDownIntent,
                ).build(),
            )
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel),
                    locCtx.getString(R.string.action_close),
                    stopIntent,
                ).build(),
            )
            .build()
    }

    private fun servicePendingIntent(requestCode: Int, action: String): PendingIntent = PendingIntent.getService(
        this,
        requestCode,
        Intent(this, PracticePlaybackService::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun ensureChannel() {
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
            val locCtx = AppLocaleManager.wrapContext(this)
            val channel =
                NotificationChannel(
                    CHANNEL_ID,
                    locCtx.getString(R.string.media_channel_name),
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = locCtx.getString(R.string.media_channel_desc)
                    setShowBadge(false)
                }
            mgr.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL_ID = "fretpulse_practice_media"
        private const val NOTIFICATION_ID = 4102

        const val ACTION_SYNC_STATE = "io.appfactory.fretpulse.action.SYNC_MEDIA"
        const val ACTION_TOGGLE_PLAY = "io.appfactory.fretpulse.action.TOGGLE_PLAY"
        const val ACTION_JUMP_TO_A = "io.appfactory.fretpulse.action.JUMP_A"
        const val ACTION_STEP_SPEED_DOWN = "io.appfactory.fretpulse.action.STEP_SPEED_DOWN"
        const val ACTION_STOP_SERVICE = "io.appfactory.fretpulse.action.STOP_MEDIA"

        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_IS_PLAYING = "extra_is_playing"
        private const val EXTRA_SPEED_PERCENT = "extra_speed_percent"
        private const val EXTRA_POSITION_MS = "extra_pos_ms"
        private const val EXTRA_DURATION_MS = "extra_dur_ms"

        fun syncNotification(context: Context, payload: MediaSyncPayload) {
            val intent =
                Intent(context, PracticePlaybackService::class.java).apply {
                    action = ACTION_SYNC_STATE
                    putExtra(EXTRA_TITLE, payload.title)
                    putExtra(EXTRA_IS_PLAYING, payload.isPlaying)
                    putExtra(EXTRA_SPEED_PERCENT, payload.speedPercent)
                    putExtra(EXTRA_POSITION_MS, payload.positionMs)
                    putExtra(EXTRA_DURATION_MS, payload.durationMs)
                }
            runCatching { context.startForegroundService(intent) }
        }

        fun stopNotification(context: Context) {
            val intent = Intent(context, PracticePlaybackService::class.java)
            runCatching { context.stopService(intent) }
        }
    }
}

class PracticeTransportBridge {
    var onTogglePlayPause: () -> Unit = {}
    var onJumpToLoopStart: () -> Unit = {}
    var onStepSpeedDown: () -> Unit = {}
    var onStopPlayback: () -> Unit = {}
}
