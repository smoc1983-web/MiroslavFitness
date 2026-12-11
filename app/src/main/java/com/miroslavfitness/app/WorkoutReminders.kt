package com.miroslavfitness.app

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
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

internal data class ReminderSettings(val enabled: Boolean, val time: LocalTime)
internal object WorkoutReminders {
    private const val CHANNEL = "workout_reminders_v1"
    private const val ALARM = 451
    private const val NOTIFICATION = 452
    private const val ACTION = "com.miroslavfitness.app.WORKOUT_REMINDER"
    private fun prefs(c: Context) = c.getSharedPreferences("workout_reminders", 0)
    private fun progress(c: Context) = c.getSharedPreferences("fitness_v1", 0)
    private fun manager(c: Context) = requireNotNull(c.getSystemService(AlarmManager::class.java))
    fun settings(c: Context): ReminderSettings {
        val p = prefs(c)
        return ReminderSettings(p.getBoolean("enabled", false),
            LocalTime.of(p.getInt("hour", 18).coerceIn(0,23), p.getInt("minute", 0).coerceIn(0,59)))
    }
    fun notificationsAllowed(c: Context) =
        (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
        NotificationManagerCompat.from(c).areNotificationsEnabled()
    fun exactAllowed(c: Context) = Build.VERSION.SDK_INT < 31 || manager(c).canScheduleExactAlarms()
    fun channel(c: Context) {
        requireNotNull(c.getSystemService(NotificationManager::class.java)).createNotificationChannel(
            NotificationChannel(CHANNEL, "Напоминания о тренировках", NotificationManager.IMPORTANCE_DEFAULT))
    }
    private fun alarmIntent(c: Context, key: String = "", at: Long = 0L) =
        PendingIntent.getBroadcast(c, ALARM, Intent(c, WorkoutReminderReceiver::class.java)
            .setAction(ACTION).putExtra("key", key).putExtra("at", at),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    fun set(c: Context, enabled: Boolean, time: LocalTime) {
        prefs(c).edit().putBoolean("enabled", enabled).putInt("hour", time.hour).putInt("minute", time.minute).apply()
        refresh(c)
    }
    private fun readPlan(c: Context): Triple<Program, LocalDate, Set<Int>> {
        val program = Program.parse(c.assets.open("program.json").bufferedReader().use { it.readText() })
        val p = progress(c)
        val start = runCatching { LocalDate.parse(p.getString("start", program.defaultStart.toString())) }.getOrDefault(program.defaultStart)
        val done = p.getStringSet("completed", emptySet()).orEmpty().mapNotNull { it.toIntOrNull() }.toSet()
        return Triple(program, start, done)
    }
    fun refresh(c: Context) {
        val am = manager(c)
        am.cancel(alarmIntent(c))
        val s = settings(c)
        if (!s.enabled) {
            requireNotNull(c.getSystemService(NotificationManager::class.java)).cancel(NOTIFICATION)
            return
        }
        channel(c)
        val (program, start, done) = readPlan(c)
        val next = nextWorkoutReminder(program.days, start, done, s.time, ZonedDateTime.now(), prefs(c).getString("last", null))
            ?: return
        val at = next.at.toInstant().toEpochMilli()
        val pi = alarmIntent(c, reminderKey(start, next.day), at)
        if (exactAllowed(c)) {
            try { am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi); return }
            catch (_: SecurityException) { /* Exact permission may have been revoked. */ }
        }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }
    fun progressChanged(c: Context) {
        requireNotNull(c.getSystemService(NotificationManager::class.java)).cancel(NOTIFICATION)
        refresh(c)
    }
    fun onReceive(c: Context, intent: Intent) {
        if (intent.action != ACTION) { refresh(c); return }
        val s = settings(c)
        if (!s.enabled) return
        val (program, start, done) = readPlan(c)
        val now = ZonedDateTime.now()
        val day = program.days.firstOrNull {
            start.plusDays(it.index.toLong()) == now.toLocalDate() && it.type in listOf("strength","cardio")
        }
        val key = day?.let { reminderKey(start, it) }
        val p = prefs(c)
        if (day != null && day.index !in done && progress(c).getInt("day",-1) != day.index &&
            key == intent.getStringExtra("key") && key != p.getString("last",null) &&
            now.toInstant().toEpochMilli() >= intent.getLongExtra("at", Long.MAX_VALUE) && notificationsAllowed(c)) {
            channel(c)
            val open = PendingIntent.getActivity(c, NOTIFICATION, Intent(c, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val notification = NotificationCompat.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_reminder)
                .setContentTitle("Время тренировки!")
                .setContentText("${dayLabel(day.type)} · неделя ${day.week}. Начни, когда будешь готов.")
                .setContentIntent(open).setAutoCancel(true).setPriority(NotificationCompat.PRIORITY_DEFAULT).build()
            try {
                requireNotNull(c.getSystemService(NotificationManager::class.java)).notify(NOTIFICATION, notification)
                p.edit().putString("last", key).apply()
            } catch (_: SecurityException) { }
        }
        refresh(c)
    }
}
class WorkoutReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        WorkoutReminders.onReceive(context, intent)
    }
}
