package com.example.notifications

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
import com.example.data.model.HomeworkItem
import com.example.domain.StudyDate
import com.example.domain.StudyLogic
import java.util.Calendar
import kotlin.math.abs

class HomeworkReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Homework Reminder"
        val subject = intent.getStringExtra(EXTRA_SUBJECT) ?: "Study Buddy"
        val slotLabel = intent.getStringExtra(EXTRA_SLOT_LABEL) ?: "Due soon"
        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, 1001)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        ensureChannel(context)

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            context,
            notifId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("$subject: $title")
            .setContentText(slotLabel)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(contentPending)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(notifId, notification)
    }

    companion object {
        const val CHANNEL_ID = "study_buddy_homework_reminders"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_SUBJECT = "extra_subject"
        const val EXTRA_SLOT_LABEL = "extra_slot_label"
        const val EXTRA_NOTIF_ID = "extra_notif_id"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notification_channel_homework),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Evening-before and morning-of homework reminders"
                }
                manager.createNotificationChannel(channel)
            }
        }
    }
}

class ReminderScheduler(context: Context) {
    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun syncHomeworkReminders(
        items: List<HomeworkItem>,
        subjectNames: Map<String, String>,
        eveningHhMm: String,
        morningHhMm: String
    ) {
        HomeworkReminderReceiver.ensureChannel(appContext)
        items.forEach { item ->
            if (item.done || !item.reminderEnabled) {
                cancelForHomework(item.id)
            } else {
                scheduleForHomework(
                    item = item,
                    subjectName = subjectNames[item.subjectId] ?: "Study",
                    eveningHhMm = eveningHhMm,
                    morningHhMm = morningHhMm
                )
            }
        }
    }

    fun scheduleForHomework(
        item: HomeworkItem,
        subjectName: String,
        eveningHhMm: String,
        morningHhMm: String
    ) {
        cancelForHomework(item.id)
        if (item.done || !item.reminderEnabled || item.id.isBlank()) return

        val dueDate = StudyDate.parse(item.dueDate) ?: return
        val eveningMinutes = StudyLogic.parseHhMmToMinutes(eveningHhMm) ?: (19 * 60)
        val morningMinutes = StudyLogic.parseHhMmToMinutes(morningHhMm) ?: (7 * 60)
        val nowMillis = System.currentTimeMillis()

        val eveningDate = dueDate.minusDays(1)
        val eveningTrigger = toLocalEpochMillis(eveningDate, eveningMinutes / 60, eveningMinutes % 60)
        if (eveningTrigger > nowMillis) {
            scheduleAlarm(
                requestCode = requestCode(item.id, SLOT_EVENING),
                triggerAtMillis = eveningTrigger,
                title = item.title,
                subjectName = subjectName,
                slotLabel = "Due tomorrow (${dueDate.toDisplayString()})"
            )
        }

        val morningTrigger = toLocalEpochMillis(dueDate, morningMinutes / 60, morningMinutes % 60)
        if (morningTrigger > nowMillis) {
            scheduleAlarm(
                requestCode = requestCode(item.id, SLOT_MORNING),
                triggerAtMillis = morningTrigger,
                title = item.title,
                subjectName = subjectName,
                slotLabel = "Due today (${dueDate.toDisplayString()})"
            )
        }
    }

    fun cancelForHomework(homeworkId: String) {
        if (homeworkId.isBlank()) return
        listOf(SLOT_EVENING, SLOT_MORNING).forEach { slot ->
            val code = requestCode(homeworkId, slot)
            val intent = Intent(appContext, HomeworkReminderReceiver::class.java)
            val pending = PendingIntent.getBroadcast(
                appContext,
                code,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pending != null) {
                alarmManager.cancel(pending)
                pending.cancel()
            }
        }
    }

    private fun scheduleAlarm(
        requestCode: Int,
        triggerAtMillis: Long,
        title: String,
        subjectName: String,
        slotLabel: String
    ) {
        val intent = Intent(appContext, HomeworkReminderReceiver::class.java).apply {
            putExtra(HomeworkReminderReceiver.EXTRA_TITLE, title)
            putExtra(HomeworkReminderReceiver.EXTRA_SUBJECT, subjectName)
            putExtra(HomeworkReminderReceiver.EXTRA_SLOT_LABEL, slotLabel)
            putExtra(HomeworkReminderReceiver.EXTRA_NOTIF_ID, requestCode)
        }
        val pending = PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
    }

    private fun toLocalEpochMillis(date: StudyDate, hour: Int, minute: Int): Long {
        return Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, date.year)
            set(Calendar.MONTH, date.month - 1)
            set(Calendar.DAY_OF_MONTH, date.day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun requestCode(homeworkId: String, slot: Int): Int {
        val hash = abs(homeworkId.hashCode()) % 1_000_000
        return hash * 10 + slot
    }

    companion object {
        private const val SLOT_EVENING = 1
        private const val SLOT_MORNING = 2
    }
}
