package com.example.learning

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
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AcademicEventEntity
import com.example.data.local.AcademicEventTypes
import com.example.data.local.SubjectEntity
import com.example.data.local.TimetableSlotEntity
import java.util.Calendar

private const val REMINDER_TAG = "AcademicReminder"

object AcademicNotificationChannels {
    const val CHANNEL_CLASSES = "lunari_school_classes"
    const val CHANNEL_TASKS_EXAMS = "lunari_school_exams_tasks"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_CLASSES,
                    "Pengingat Kelas & Jadwal",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Pengingat sebelum jam pelajaran dimulai di Lunari School"
                }
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_TASKS_EXAMS,
                    "Pengingat Tugas & Ujian",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Pengingat tenggat tugas, ujian, dan sesi belajar"
                }
            )
        }
    }
}

class AcademicReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AcademicNotificationChannels.ensureChannels(context)
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Pengingat Belajar Lunari" }
        val body = intent.getStringExtra(EXTRA_BODY).orEmpty().ifBlank { "Waktunya mengecek jadwal dan catatanmu." }
        val channelId = intent.getStringExtra(EXTRA_CHANNEL_ID) ?: AcademicNotificationChannels.CHANNEL_CLASSES
        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, 2001)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            context,
            notifId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .build()

        val hasPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        if (hasPermission) {
            runCatching {
                NotificationManagerCompat.from(context).notify(notifId, notification)
            }.onFailure { err ->
                Log.w(REMINDER_TAG, "Failed to post academic notification", err)
            }
        }
    }

    companion object {
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_BODY = "extra_body"
        const val EXTRA_CHANNEL_ID = "extra_channel_id"
        const val EXTRA_NOTIF_ID = "extra_notif_id"
    }
}

object AcademicReminderScheduler {

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun syncReminders(
        context: Context,
        subjects: List<SubjectEntity>,
        slots: List<TimetableSlotEntity>,
        events: List<AcademicEventEntity>
    ) {
        AcademicNotificationChannels.ensureChannels(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val subjectMap = subjects.associateBy { it.id }
        val now = System.currentTimeMillis()

        slots.forEach { slot ->
            val requestCode = 40_000 + (slot.id.toInt() and 0x7FFF)
            if (!slot.reminderEnabled) {
                cancelAlarm(context, alarmManager, requestCode)
                return@forEach
            }
            val triggerAt = computeNextSlotTriggerMillis(
                dayOfWeekIso = slot.dayOfWeek,
                startMinutes = slot.startMinutes,
                minutesBefore = slot.reminderMinutesBefore,
                nowMillis = now
            )
            val subjName = subjectMap[slot.subjectId]?.name ?: "Pelajaran"
            val room = slot.roomOverride.ifBlank { subjectMap[slot.subjectId]?.defaultRoom.orEmpty() }
            val startLabel = formatMinutes(slot.startMinutes)
            val body = buildString {
                append("Mulai pukul $startLabel")
                if (room.isNotBlank()) append(" • Ruang $room")
                if (slot.reminderMinutesBefore > 0) append(" (${slot.reminderMinutesBefore} menit lagi)")
            }
            scheduleSingleAlarm(
                context = context,
                alarmManager = alarmManager,
                requestCode = requestCode,
                triggerAtMillis = triggerAt,
                title = "Kelas $subjName sebentar lagi",
                body = body,
                channelId = AcademicNotificationChannels.CHANNEL_CLASSES
            )
        }

        events.forEach { ev ->
            val requestCode = 60_000 + (ev.id.toInt() and 0x7FFF)
            if (!ev.reminderEnabled || ev.isCompleted) {
                cancelAlarm(context, alarmManager, requestCode)
                return@forEach
            }
            val triggerAt = ev.startMillis - ev.reminderMinutesBefore * 60_000L
            if (triggerAt <= now) {
                cancelAlarm(context, alarmManager, requestCode)
                return@forEach
            }
            val typeLabel = when (ev.eventType) {
                AcademicEventTypes.EXAM -> "Ujian"
                AcademicEventTypes.ASSIGNMENT -> "Tugas"
                AcademicEventTypes.STUDY_SESSION -> "Sesi Belajar"
                else -> "Agenda Sekolah"
            }
            val subjName = ev.subjectId?.let { subjectMap[it]?.name }.orEmpty()
            val body = buildString {
                if (subjName.isNotBlank()) append("$subjName • ")
                append(ev.description.ifBlank { "Siapkan catatan & materi belajarmu bersama Lunari." })
            }
            scheduleSingleAlarm(
                context = context,
                alarmManager = alarmManager,
                requestCode = requestCode,
                triggerAtMillis = triggerAt,
                title = "Pengingat $typeLabel: ${ev.title}",
                body = body,
                channelId = AcademicNotificationChannels.CHANNEL_TASKS_EXAMS
            )
        }
    }

    fun sendPreviewNotification(context: Context, title: String, body: String): Boolean {
        AcademicNotificationChannels.ensureChannels(context)
        if (!hasNotificationPermission(context)) return false
        val intent = Intent(context, AcademicReminderReceiver::class.java).apply {
            putExtra(AcademicReminderReceiver.EXTRA_TITLE, title)
            putExtra(AcademicReminderReceiver.EXTRA_BODY, body)
            putExtra(AcademicReminderReceiver.EXTRA_CHANNEL_ID, AcademicNotificationChannels.CHANNEL_CLASSES)
            putExtra(AcademicReminderReceiver.EXTRA_NOTIF_ID, 2099)
        }
        AcademicReminderReceiver().onReceive(context, intent)
        return true
    }

    private fun scheduleSingleAlarm(
        context: Context,
        alarmManager: AlarmManager,
        requestCode: Int,
        triggerAtMillis: Long,
        title: String,
        body: String,
        channelId: String
    ) {
        val intent = Intent(context, AcademicReminderReceiver::class.java).apply {
            putExtra(AcademicReminderReceiver.EXTRA_TITLE, title)
            putExtra(AcademicReminderReceiver.EXTRA_BODY, body)
            putExtra(AcademicReminderReceiver.EXTRA_CHANNEL_ID, channelId)
            putExtra(AcademicReminderReceiver.EXTRA_NOTIF_ID, requestCode)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }.onFailure { err ->
            Log.w(REMINDER_TAG, "Alarm schedule skipped/failed", err)
        }
    }

    private fun cancelAlarm(context: Context, alarmManager: AlarmManager, requestCode: Int) {
        val intent = Intent(context, AcademicReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        runCatching { alarmManager.cancel(pi) }
        pi.cancel()
    }

    fun computeNextSlotTriggerMillis(
        dayOfWeekIso: Int, // 1=Mon .. 7=Sun
        startMinutes: Int,
        minutesBefore: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val targetCalendarDay = when (dayOfWeekIso.coerceIn(1, 7)) {
            1 -> Calendar.MONDAY
            2 -> Calendar.TUESDAY
            3 -> Calendar.WEDNESDAY
            4 -> Calendar.THURSDAY
            5 -> Calendar.FRIDAY
            6 -> Calendar.SATURDAY
            else -> Calendar.SUNDAY
        }
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, (startMinutes / 60).coerceIn(0, 23))
            set(Calendar.MINUTE, (startMinutes % 60).coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        var diffDays = targetCalendarDay - cal.get(Calendar.DAY_OF_WEEK)
        if (diffDays < 0) diffDays += 7
        cal.add(Calendar.DAY_OF_YEAR, diffDays)
        var trigger = cal.timeInMillis - minutesBefore * 60_000L
        if (trigger <= nowMillis) {
            cal.add(Calendar.DAY_OF_YEAR, 7)
            trigger = cal.timeInMillis - minutesBefore * 60_000L
        }
        return trigger
    }

    fun formatMinutes(totalMinutes: Int): String {
        val h = (totalMinutes / 60).coerceIn(0, 23)
        val m = (totalMinutes % 60).coerceIn(0, 59)
        return "%02d:%02d".format(h, m)
    }
}
