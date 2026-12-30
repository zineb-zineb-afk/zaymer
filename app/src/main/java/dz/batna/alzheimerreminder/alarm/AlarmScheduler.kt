package dz.batna.alzheimerreminder.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import dz.batna.alzheimerreminder.data.ActivityItem
import dz.batna.alzheimerreminder.data.DatabaseHelper
import dz.batna.alzheimerreminder.ui.MainActivity
import java.util.Calendar

object AlarmScheduler {

    const val EXTRA_ACTIVITY_ID = "extra_activity_id"
    const val EXTRA_ATTEMPT = "extra_attempt"
    const val EXTRA_IS_ONESHOT = "extra_is_oneshot"

    fun scheduleNext(context: Context, item: ActivityItem) {
        cancel(context, item.id)
        if (!item.enabled) return

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, item.hour)
            set(Calendar.MINUTE, item.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis() + 1000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        setExactAlarm(context, item.id, cal.timeInMillis, attempt = 1, isOneShot = false)
    }

    fun scheduleFollowUp(context: Context, activityId: Long, delayMinutes: Int, attempt: Int) {
        val triggerAt = System.currentTimeMillis() + delayMinutes * 60_000L
        setExactAlarm(context, activityId, triggerAt, attempt = attempt, isOneShot = true)
    }

    private fun setExactAlarm(
        context: Context,
        activityId: Long,
        triggerAtMillis: Long,
        attempt: Int,
        isOneShot: Boolean
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(EXTRA_ACTIVITY_ID, activityId)
            putExtra(EXTRA_ATTEMPT, attempt)
            putExtra(EXTRA_IS_ONESHOT, isOneShot)
        }
        val reqCode = if (isOneShot) (activityId * 100 + attempt).toInt() else activityId.toInt()
        val pending = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val showIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // setAlarmClock gives the highest Doze/lockscreen reliability on Android 8-15
        try {
            alarmManager.setAlarmClock(
                AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent),
                pending
            )
        } catch (e: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
        }
    }

    fun cancel(context: Context, activityId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            context,
            activityId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pending)
    }

    fun rescheduleAll(context: Context) {
        val db = DatabaseHelper(context)
        db.getAllActivities().forEach { scheduleNext(context, it) }
    }
}
