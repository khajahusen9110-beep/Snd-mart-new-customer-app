package com.example.english.voice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

/**
 * Keeps a live tutor call going when the screen turns off or the learner switches apps ("hands-free").
 * Android only lets an app use the microphone in the background from a foreground service of type
 * microphone, started while the app is on screen. It shows a quiet ongoing notification and does nothing else:
 * the call itself stays in LiveTutorSession.
 */
class TutorCallService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val tutor = intent?.getStringExtra(EXTRA_TUTOR) ?: "your tutor"
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Tutor calls", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shown while you are on a call with your English tutor"
                setShowBadge(false)
            })
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Talking with $tutor")
            .setContentText("Tap to go back to the call")
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .build()
        runCatching {
            ServiceCompat.startForeground(
                this, NOTIFICATION_ID, n,
                if (Build.VERSION.SDK_INT >= 30) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0
            )
        }.onFailure { stopSelf() }   // e.g. started from the background: the call still works on screen
        return START_NOT_STICKY
    }

    companion object {
        private const val CHANNEL = "en_tutor_call"
        private const val NOTIFICATION_ID = 4107
        private const val EXTRA_TUTOR = "tutor"

        fun start(context: Context, tutorName: String) {
            runCatching {
                ContextCompat.startForegroundService(context, Intent(context, TutorCallService::class.java).putExtra(EXTRA_TUTOR, tutorName))
            }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, TutorCallService::class.java)) }
        }
    }
}
