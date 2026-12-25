package com.aveonix.app

import android.annotation.SuppressLint
import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder

/**
 * Owns the media notification. It is in the foreground only while music plays or loads,
 * so a paused Aveonix is not listed among the active apps.
 */
class PlaybackService : Service() {
    private var foreground = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val player = Player.get(this)
        instance = this
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.app_name), NotificationManager.IMPORTANCE_LOW))
        val note = build(this, player)
        if (Build.VERSION.SDK_INT >= 29) startForeground(ID, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        else startForeground(ID, note)
        foreground = true
        when (intent?.action) {
            "toggle" -> player.toggle()
            "next" -> player.skip(1)
            "previous" -> player.skip(-1)
            "shuffle" -> player.toggleShuffle()
            "repeat" -> player.nextRepeat()
            "stop" -> player.stop()
        }
        if (player.current == null) stopSelf() else if (player.paused) rest()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        instance = null
    }

    /** Leaves the foreground but keeps the notification and its buttons. */
    private fun rest() {
        stopForeground(STOP_FOREGROUND_DETACH)
        foreground = false
    }

    companion object {
        private const val CHANNEL = "playback"
        private const val ID = 1
        @SuppressLint("StaticFieldLeak") // Cleared in onDestroy.
        private var instance: PlaybackService? = null
        const val OPEN_PLAYER = "com.aveonix.app.OPEN_PLAYER"

        /** A tap on the notification or the media card lands in the music player. */
        fun openPlayer(context: Context): PendingIntent = PendingIntent.getActivity(
            context, 1,
            Intent(context, MainActivity::class.java).setAction(OPEN_PLAYER)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        @SuppressLint("NotificationPermission", "MissingPermission")
        fun show(context: Context, player: Player) {
            val service = instance
            if (service == null || (player.playing && !service.foreground)) {
                runCatching { context.startForegroundService(Intent(context, PlaybackService::class.java)) }
            } else {
                context.getSystemService(NotificationManager::class.java).notify(ID, build(context, player))
                if (player.paused) service.rest()
            }
        }

        /** A detached notification outlives the service, so it is removed by hand. */
        fun close(context: Context) {
            context.stopService(Intent(context, PlaybackService::class.java))
            context.getSystemService(NotificationManager::class.java).cancel(ID)
        }

        private fun build(context: Context, player: Player): Notification {
            fun action(name: String, icon: Int, label: Int) = Notification.Action.Builder(
                Icon.createWithResource(context, icon), context.getString(label),
                PendingIntent.getService(context, 0, Intent(context, PlaybackService::class.java).setAction(name), PendingIntent.FLAG_IMMUTABLE),
            ).build()
            return Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(player.title)
                .setContentText(player.artist)
                .setLargeIcon(player.art ?: player.blank())
                .setDeleteIntent(PendingIntent.getService(context, 0, Intent(context, PlaybackService::class.java).setAction("stop"), PendingIntent.FLAG_IMMUTABLE))
                .setContentIntent(openPlayer(context))
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .addAction(action("shuffle", if (player.shuffled) R.drawable.ic_shuffle_on else R.drawable.ic_shuffle, R.string.shuffle))
                .addAction(action("previous", android.R.drawable.ic_media_previous, R.string.previous))
                .addAction(action("toggle", if (player.playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play, if (player.playing) R.string.pause else R.string.play))
                .addAction(action("next", android.R.drawable.ic_media_next, R.string.next))
                .addAction(action("repeat", player.repeatIcon, R.string.repeat))
                .setStyle(Notification.MediaStyle().setMediaSession(player.session.sessionToken).setShowActionsInCompactView(1, 2, 3))
                .build()
        }
    }
}
