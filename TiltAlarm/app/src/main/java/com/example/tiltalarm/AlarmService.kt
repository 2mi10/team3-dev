package com.example.tiltalarm

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat

/** アラーム音のループ再生を担う ForegroundService。ミッションクリア時のみ停止する。 */
class AlarmService : Service() {

    companion object {
        const val ACTION_START = "com.example.tiltalarm.ACTION_START"
        const val ACTION_STOP = "com.example.tiltalarm.ACTION_STOP"
        private const val CHANNEL_ID = "ALARM_CHANNEL_ID"
        private const val NOTIF_ID = 1

        @Volatile
        var isRinging = false
            private set
    }

    private var mediaPlayer: MediaPlayer? = null
    private var isMissionCleared = false
    private val handler = Handler(Looper.getMainLooper())

    // 鳴動中は音量を0に下げられないよう、1秒ごとにアラーム音量を最大へ戻す
    private val volumeGuard = object : Runnable {
        override fun run() {
            try {
                val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                am.setStreamVolume(
                    AudioManager.STREAM_ALARM,
                    am.getStreamMaxVolume(AudioManager.STREAM_ALARM),
                    0
                )
            } catch (_: SecurityException) {
            }
            handler.postDelayed(this, 1000)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            isMissionCleared = true
            stopAlarm()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        isMissionCleared = false
        createChannel()
        val notification = createNotification()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIF_ID, notification)
        }
        isRinging = true
        startAlarmSound()
        handler.removeCallbacks(volumeGuard)
        handler.post(volumeGuard)

        // OSにメモリ不足で落とされても自動再起動させる
        return START_STICKY
    }

    private fun startAlarmSound() {
        if (mediaPlayer != null) return
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(applicationContext, uri)
                isLooping = true
                prepare()
                start()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun stopAlarm() {
        handler.removeCallbacks(volumeGuard)
        mediaPlayer?.let {
            try {
                it.stop()
            } catch (_: IllegalStateException) {
            }
            it.release()
        }
        mediaPlayer = null
        isRinging = false
    }

    /** 履歴からスワイプ終了されたら、ミッション未完了の場合 1 秒後に自分を再起動する */
    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!isMissionCleared && isRinging) {
            val restart = PendingIntent.getForegroundService(
                this, 2,
                Intent(applicationContext, AlarmService::class.java).setAction(ACTION_START),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val show = PendingIntent.getActivity(
                this, 3, Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.setAlarmClock(AlarmManager.AlarmClockInfo(System.currentTimeMillis() + 1000, show), restart)
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        stopAlarm()
        super.onDestroy()
    }

    private fun createChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID, getString(R.string.channel_name), NotificationManager.IMPORTANCE_HIGH
            ).apply {
                setSound(null, null) // 音は MediaPlayer で鳴らす
                enableVibration(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        val gameIntent = Intent(this, AlarmActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(
            this, 0, gameIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text))
            .setSmallIcon(R.drawable.ic_alarm)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setContentIntent(pi)
            .setFullScreenIntent(pi, true) // ロック画面でもゲーム画面を即表示
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
