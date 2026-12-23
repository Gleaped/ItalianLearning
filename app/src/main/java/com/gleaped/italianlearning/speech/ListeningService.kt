package com.gleaped.italianlearning.speech

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.gleaped.italianlearning.MainActivity
import com.gleaped.italianlearning.R
import com.gleaped.italianlearning.reminders.Notifications

/** What the lock screen, the notification and the earbuds' button can do to the round being played. */
class ListeningControls(
    val title: String,
    val play: () -> Unit,
    val pause: () -> Unit,
    /** On to the next line or word. */
    val next: () -> Unit,
    /** The same one once more. */
    val again: () -> Unit,
)

/**
 * Keeps "Radio" and "In cammino" playing with the screen off. The screen's own player makes the
 * sound; this service only keeps the phone awake for it, shows the pause button on the lock
 * screen, and pauses for a phone call or when the earbuds come out.
 *
 * It runs only while a round plays, or for a few minutes after a pause so that it can be resumed
 * from the earbuds.
 */
class ListeningService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val endAfterPause = Runnable { stopSelf() }
    private lateinit var session: MediaSession
    private lateinit var focus: SpeechFocus
    private var wakeLock: PowerManager.WakeLock? = null

    private val earbudsOut = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            controls?.pause?.invoke()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        focus = SpeechFocus(this) { controls?.pause?.invoke() }
        session = MediaSession(this, "Italiano").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    controls?.play?.invoke()
                }

                override fun onPause() {
                    controls?.pause?.invoke()
                }

                override fun onSkipToNext() {
                    controls?.next?.invoke()
                }

                override fun onSkipToPrevious() {
                    controls?.again?.invoke()
                }

                override fun onStop() {
                    controls?.pause?.invoke()
                }
            })
            isActive = true
        }
        wakeLock = getSystemService(PowerManager::class.java)
            ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "italiano:listening")
            ?.apply { setReferenceCounted(false) }
        ContextCompat.registerReceiver(
            this,
            earbudsOut,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val current = controls
        if (current == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        when (intent?.action) {
            // The notification's button; the player then reports its new state through [setPlaying].
            ACTION_TOGGLE -> if (playing) current.pause() else current.play()
            ACTION_AGAIN -> current.again()
            ACTION_NEXT -> current.next()
            else -> show(current)
        }
        return START_NOT_STICKY
    }

    private fun show(current: ListeningControls) {
        val state = if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
        session.setMetadata(MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, current.title).build())
        session.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS,
                )
                .setState(state, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f)
                .build(),
        )
        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification(current),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } catch (e: Exception) {
            // The round still plays while the app is on screen.
            Log.w(TAG, "Cannot keep playing in the background", e)
        }
        handler.removeCallbacks(endAfterPause)
        if (playing) {
            focus.take()
            wakeLock?.acquire(LONGEST_ROUND_MS)
        } else {
            focus.release()
            wakeLock?.let { if (it.isHeld) it.release() }
            handler.postDelayed(endAfterPause, KEPT_AFTER_PAUSE_MS)
        }
    }

    private fun notification(current: ListeningControls): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        fun button(code: Int, action: String, icon: Int, label: String) = Notification.Action.Builder(
            Icon.createWithResource(this, icon),
            label,
            PendingIntent.getService(
                this,
                code,
                Intent(this, ListeningService::class.java).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ),
        ).build()
        val icon = if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        return Notification.Builder(this, Notifications.CHANNEL_LISTENING)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(current.title)
            .setContentText(if (playing) "Playing" else "Paused")
            .setContentIntent(open)
            .setOngoing(playing)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(button(2, ACTION_AGAIN, android.R.drawable.ic_media_previous, "Again"))
            .addAction(button(1, ACTION_TOGGLE, icon, if (playing) "Pause" else "Play"))
            .addAction(button(3, ACTION_NEXT, android.R.drawable.ic_media_next, "Next"))
            .setStyle(Notification.MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(0, 1, 2))
            .build()
    }

    /** The app was swiped away: its screens are gone, so nothing is left to play. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        controls?.pause?.invoke()
        stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        runCatching { unregisterReceiver(earbudsOut) }
        focus.release()
        wakeLock?.let { if (it.isHeld) it.release() }
        session.release()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "ListeningService"
        private const val NOTIFICATION_ID = 1002
        private const val ACTION_TOGGLE = "com.gleaped.italianlearning.action.LISTENING_TOGGLE"
        private const val ACTION_AGAIN = "com.gleaped.italianlearning.action.LISTENING_AGAIN"
        private const val ACTION_NEXT = "com.gleaped.italianlearning.action.LISTENING_NEXT"

        /** Longer than any round, so a fault can never keep the phone awake all night. */
        private const val LONGEST_ROUND_MS = 60 * 60_000L
        private const val KEPT_AFTER_PAUSE_MS = 10 * 60_000L

        private var controls: ListeningControls? = null
        private var playing = false

        /** Announces the round on screen. Nothing starts until it plays. Main thread, like all of these. */
        fun attach(controls: ListeningControls) {
            this.controls = controls
            playing = false
        }

        /** The player started or stopped. Started while the app is on screen, so Android allows it. */
        fun setPlaying(context: Context, nowPlaying: Boolean) {
            if (controls == null || nowPlaying == playing) return
            playing = nowPlaying
            // A plain start: the service goes to the foreground by itself in [show].
            runCatching { context.startService(Intent(context, ListeningService::class.java)) }
                .onFailure { Log.w(TAG, "Service not started", it) }
        }

        fun detach(context: Context, controls: ListeningControls) {
            if (this.controls !== controls) return
            this.controls = null
            playing = false
            context.stopService(Intent(context, ListeningService::class.java))
        }
    }
}
