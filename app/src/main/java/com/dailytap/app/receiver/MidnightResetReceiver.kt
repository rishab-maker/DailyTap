package com.dailytap.app.receiver

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.dailytap.app.widget.DailyTapWidgetProvider
import java.util.Calendar

object MidnightScheduler {

    const val ACTION_MIDNIGHT_RESET = "com.dailytap.app.ACTION_MIDNIGHT_RESET"
    private const val REQUEST_CODE = 4200

    fun scheduleNextMidnight(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, MidnightResetReceiver::class.java).apply {
            action = ACTION_MIDNIGHT_RESET
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nextMidnight = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 5)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        // Inexact alarm avoids needing SCHEDULE_EXACT_ALARM permission on Android 12+.
        alarmManager.set(AlarmManager.RTC, nextMidnight, pendingIntent)
    }
}

class MidnightResetReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (
            action == MidnightScheduler.ACTION_MIDNIGHT_RESET ||
            action == Intent.ACTION_DATE_CHANGED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_BOOT_COMPLETED
        ) {
            DailyTapWidgetProvider.updateAllWidgets(context)
            MidnightScheduler.scheduleNextMidnight(context)
        }
    }
}
