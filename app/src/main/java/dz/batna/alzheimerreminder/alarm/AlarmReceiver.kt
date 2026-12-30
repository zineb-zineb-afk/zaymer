package dz.batna.alzheimerreminder.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import dz.batna.alzheimerreminder.R
import dz.batna.alzheimerreminder.data.DatabaseHelper
import dz.batna.alzheimerreminder.ui.ReminderActivity

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val activityId = intent.getLongExtra(AlarmScheduler.EXTRA_ACTIVITY_ID, -1L)
        val attempt = intent.getIntExtra(AlarmScheduler.EXTRA_ATTEMPT, 1)
        val isOneShot = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_ONESHOT, false)
        if (activityId == -1L) return

        val db = DatabaseHelper(context)
        val item = db.getActivity(activityId) ?: return
        if (!item.enabled) return

        // Schedule next day's regular occurrence right away
        if (!isOneShot) {
            AlarmScheduler.scheduleNext(context, item)
        }

        val fullScreenIntent = Intent(context, ReminderActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(AlarmScheduler.EXTRA_ACTIVITY_ID, activityId)
            putExtra(AlarmScheduler.EXTRA_ATTEMPT, attempt)
        }

        val fullScreenPending = PendingIntent.getActivity(
            context,
            activityId.toInt() + 10000,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "alzheimer_reminder_alarm"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                channelId,
                context.getString(R.string.app_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                setSound(null, null) // Audio is played on USAGE_ALARM inside ReminderActivity
                enableVibration(true)
            }
            nm.createNotificationChannel(ch)
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(item.title)
            .setContentText(String.format("%02d:%02d", item.hour, item.minute))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setFullScreenIntent(fullScreenPending, true)
            .setAutoCancel(true)
            .build()

        nm.notify(activityId.toInt(), notification)
        context.startActivity(fullScreenIntent)
    }
}
