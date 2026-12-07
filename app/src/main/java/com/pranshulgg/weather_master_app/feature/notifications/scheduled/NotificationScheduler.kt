package com.pranshulgg.weather_master_app.feature.notifications.scheduled

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat.getSystemService
import com.pranshulgg.weather_master_app.core.prefs.helper.PreferencesHelper
import com.pranshulgg.weather_master_app.feature.notifications.NotificationConfig
import java.util.Calendar

object NotificationScheduler {

    private const val TAG = "NotificationScheduler"

    fun scheduleNotification(context: Context, time: Long, type: String) {

        val alarmManager = getSystemService(context, AlarmManager::class.java) ?: return

        val id = when (type) {
            NotificationConfig.TODAY_FORECAST -> NotificationConfig.TODAY_FORECAST_ID
            NotificationConfig.NEXT_DAY_FORECAST -> NotificationConfig.NEXT_DAY_FORECAST_ID
            else -> throw IllegalArgumentException("Invalid")
        }


        val pendingIntent = PendingIntent.getBroadcast(
            context,
            id,
            Intent(context, ScheduledNotification::class.java).apply {
                putExtra("TYPE", type)
                putExtra("TIME", time)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // The stored time is the timestamp of when the user picked it, so it is
        // usually in the past by the time we arm the alarm. Arming a past time
        // fires immediately, which is not what "daily at 08:30" means.
        val triggerAt = if (time <= System.currentTimeMillis()) nextOccurrence(time) else time

        // Exact alarms can be revoked at any time (and some ROMs ship with them
        // off). Falling back to an inexact alarm still delivers the
        // notification, a few minutes late, instead of silently dropping it.
        val canBeExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                runCatching { alarmManager.canScheduleExactAlarms() }.getOrDefault(false)

        if (canBeExact) {
            runCatching {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent
                )
            }.onFailure {
                Log.w(TAG, "Exact alarm refused, falling back to an inexact one", it)
                runCatching {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAt,
                        pendingIntent
                    )
                }
            }
        } else {
            Log.i(TAG, "Exact alarms unavailable for $type, using an inexact alarm")
            runCatching {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent
                )
            }
        }
    }


    fun cancelScheduledNotification(type: String, context: Context) {
        val alarmManager = getSystemService(context, AlarmManager::class.java)

        val id = when (type) {
            NotificationConfig.TODAY_FORECAST -> NotificationConfig.TODAY_FORECAST_ID
            NotificationConfig.NEXT_DAY_FORECAST -> NotificationConfig.NEXT_DAY_FORECAST_ID
            else -> throw IllegalArgumentException("Invalid")
        }


        val pendingIntent = PendingIntent.getBroadcast(
            context,
            id,
            Intent(context, ScheduledNotification::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        if (pendingIntent != null && alarmManager != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    /**
     * Re-arms everything the user currently has switched on. Alarms do not
     * survive a reboot or an app update, so this runs from a boot receiver -
     * without it the notifications stopped for good after the first restart.
     */
    fun rescheduleAll(context: Context) {
        PreferencesHelper.init(context)

        val todayEnabled =
            PreferencesHelper.getBool("isTodayForecastNotificationEnabled") ?: false
        val nextDayEnabled =
            PreferencesHelper.getBool("isNextDayForecastNotificationEnabled") ?: false

        if (todayEnabled) {
            val stored = PreferencesHelper.getLong("today_forecast_notification_time")
                ?: defaultTimeOfDay(8, 30)
            scheduleNotification(
                context,
                nextOccurrence(stored),
                NotificationConfig.TODAY_FORECAST
            )
        }

        if (nextDayEnabled) {
            val stored = PreferencesHelper.getLong("next_day_forecast_notification_time")
                ?: defaultTimeOfDay(19, 30)
            scheduleNotification(
                context,
                nextOccurrence(stored),
                NotificationConfig.NEXT_DAY_FORECAST
            )
        }
    }

    /**
     * The stored value is a timestamp captured when the user picked the time, so
     * it is usually in the past. Keep only its hour/minute and move it forward.
     */
    private fun nextOccurrence(stored: Long): Long {
        val now = System.currentTimeMillis()
        if (stored > now) return stored

        val saved = Calendar.getInstance().apply { timeInMillis = stored }

        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, saved.get(Calendar.HOUR_OF_DAY))
            set(Calendar.MINUTE, saved.get(Calendar.MINUTE))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        if (target.timeInMillis <= now) {
            target.add(Calendar.DAY_OF_YEAR, 1)
        }

        return target.timeInMillis
    }

    private fun defaultTimeOfDay(hour: Int, minute: Int): Long =
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

}