package com.example.english.voice

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.english.EnglishAppSwitch
import java.util.Calendar

/**
 * Daily practice reminder, on the phone only (no server, no cost). One inexact alarm a day at the
 * learner's chosen hour; it only shows a notification if they haven't practised today, so a learner
 * who already practised is never nagged. Needs no exact-alarm permission.
 */
object DailyReminder {
    private const val CHANNEL = "en_daily_reminder"
    private const val PREFS = "english_learner"

    fun isOn(context: Context) = prefs(context).getBoolean("reminder_on", true)
    fun hour(context: Context) = prefs(context).getInt("reminder_hour", 19)

    fun set(context: Context, on: Boolean, hour: Int = hour(context)) {
        prefs(context).edit().putBoolean("reminder_on", on).putInt("reminder_hour", hour.coerceIn(5, 22)).apply()
        schedule(context)
    }

    /** Safe to call often (every app start, after boot): it replaces the one alarm. */
    fun schedule(context: Context) {
        if (!EnglishAppSwitch.ON) return
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = alarmIntent(context)
        am.cancel(pi)
        if (!isOn(context) || !prefs(context).getBoolean("onboarded", false)) return
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour(context)); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis() + 60_000) add(Calendar.DAY_OF_YEAR, 1)
        }
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, next.timeInMillis, AlarmManager.INTERVAL_DAY, pi)
    }

    fun canNotify(context: Context) =
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** What the notification says: streak first, because that's what brings people back. */
    fun message(streak: Int, tutorName: String): Pair<String, String> = when {
        streak >= 2 -> "Keep your $streak-day streak 🔥" to "Just 3 minutes with $tutorName today. You're doing great."
        else -> "Time for English practice" to "$tutorName is ready. Talk for 3 minutes, no pressure."
    }

    internal fun showIfNeeded(context: Context) {
        val p = prefs(context)
        if (!isOn(context) || !canNotify(context)) return
        val today = System.currentTimeMillis() / 86_400_000L
        val done = p.getStringSet("done_$today", emptySet()).orEmpty()
        if (done.any { it in setOf("call", "talk60", "readaloud", "quiz", "mistakes") }) return   // already practised
        val tutor = if (p.getString("tutor", "Female") == "Male") "Arjun" else "Meera"
        val (title, text) = message(p.getInt("streak", 0), tutor)
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Daily practice reminder", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val open = PendingIntent.getActivity(
            context, 7, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title).setContentText(text)
            .setContentIntent(open).setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(7101, n) }
    }

    private fun alarmIntent(context: Context) = PendingIntent.getBroadcast(
        context, 7100, Intent(context, ReminderReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

/** Fires once a day for the reminder, and after a phone restart to set the alarm again. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> DailyReminder.schedule(context)
            else -> DailyReminder.showIfNeeded(context)
        }
    }
}
