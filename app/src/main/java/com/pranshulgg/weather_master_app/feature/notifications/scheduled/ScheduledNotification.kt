package com.pranshulgg.weather_master_app.feature.notifications.scheduled

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.pranshulgg.weather_master_app.MainActivity
import com.pranshulgg.weather_master_app.core.model.domain.weather.Weather
import com.pranshulgg.weather_master_app.core.model.weather.WeatherResult
import com.pranshulgg.weather_master_app.core.prefs.helper.PreferencesHelper
import com.pranshulgg.weather_master_app.data.repository.WeatherContextRepository
import com.pranshulgg.weather_master_app.data.repository.WeatherUnitsRepository
import com.pranshulgg.weather_master_app.data.repository.data.SourceDataRepository
import com.pranshulgg.weather_master_app.feature.notifications.NotificationConfig
import com.pranshulgg.weather_master_app.feature.notifications.mapper.notificationWeatherMapper
import com.pranshulgg.weather_master_app.feature.notifications.model.NotificationWeatherModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject


@AndroidEntryPoint
class ScheduledNotification : BroadcastReceiver() {

    @Inject
    lateinit var weatherContextRepository: WeatherContextRepository

    @Inject
    lateinit var sourceDataRepository: SourceDataRepository

    @Inject
    lateinit var weatherUnitsRepository: WeatherUnitsRepository


    override fun onReceive(context: Context, intent: Intent) {
        val type = intent.getStringExtra("TYPE") ?: return
        val time = intent.getLongExtra("TIME", -1L)
        PreferencesHelper.init(context)

        // A BroadcastReceiver only lives until onReceive returns. The weather
        // fetch below is a network round-trip, so without holding the async
        // result the process can be reclaimed before the notification is ever
        // posted - which is exactly why nothing used to arrive.
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                deliver(context.applicationContext, type, time)
            } catch (e: Exception) {
                Log.e(TAG, "Scheduled notification failed for $type", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun deliver(context: Context, type: String, time: Long) {
        val locations = weatherContextRepository.getLocationsOnce()
        val default = locations.find { it.isDefault }
        val units = weatherUnitsRepository.getUnitsOnce()

        if (default == null || units == null) {
            rescheduleIfNeeded(context, type, time)
            return
        }

        var data: Weather? = null

        sourceDataRepository.getData(
            location = default,
            isManualRefresh = false,
            onAlerts = {},
            onAirQuality = {},
            onWeather = {
                if (it is WeatherResult.RefreshNotAvailable) {
                    data = it.weather
                } else if (it is WeatherResult.Success) {
                    data = it.weather
                }
            }
        )

        val weather = data

        if (weather != null) {
            val mapped = notificationWeatherMapper(
                weather = weather,
                applicationContext = context,
                units = units
            )

            showNotification(
                context = context,
                weather = mapped,
                isToday = type == NotificationConfig.TODAY_FORECAST
            )
        }

        rescheduleIfNeeded(context, type, time)
    }

    /**
     * Chains the next occurrence. Only re-arms when the user still has this
     * notification switched on, so turning it off in the app actually stops it.
     */
    private fun rescheduleIfNeeded(context: Context, type: String, time: Long) {
        if (time == -1L) return

        val enabled = when (type) {
            NotificationConfig.TODAY_FORECAST ->
                PreferencesHelper.getBool("isTodayForecastNotificationEnabled") ?: false

            NotificationConfig.NEXT_DAY_FORECAST ->
                PreferencesHelper.getBool("isNextDayForecastNotificationEnabled") ?: false

            else -> false
        }

        if (!enabled) return

        NotificationScheduler.scheduleNotification(context, calculateNextDay(time), type)
    }

    private fun showNotification(
        context: Context,
        weather: NotificationWeatherModel,
        isToday: Boolean
    ) {

        val index = if (isToday) 0 else 1

        if (weather.daily.size <= index) return

        val day = weather.daily[index]

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = buildString {
            append(if (isToday) "今天：" else "明天：")
            append(day.condition)
            append(" · ")
            append(day.maxTemp)
            append("/")
            append(day.minTemp)
        }

        val id = if (isToday) {
            NotificationConfig.TODAY_FORECAST_ID
        } else {
            NotificationConfig.NEXT_DAY_FORECAST_ID
        }

        val message = day.summary

        val largeIconBitmap = BitmapFactory.decodeResource(
            context.resources,
            day.conditionIcon
        )

        val notification = NotificationCompat.Builder(context, NotificationConfig.FORECAST_CHANNEL_ID)
            .setSmallIcon(weather.current.currentConditionIcon)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(message)
                    .setBigContentTitle(title)
            )
            .setContentIntent(pendingIntent)
            .setLargeIcon(largeIconBitmap)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        @SuppressLint("MissingPermission")
        runCatching {
            NotificationManagerCompat.from(context).notify(id, notification)
        }.onFailure {
            Log.e(TAG, "Could not post the forecast notification", it)
        }
    }

    private companion object {
        const val TAG = "ScheduledNotification"
    }
}

internal fun calculateNextDay(time: Long): Long {
    val instant = Instant.ofEpochMilli(time)
    val nextDayInstant = instant.atZone(ZoneId.systemDefault())
        .plus(1, ChronoUnit.DAYS)
        .toInstant()


    return nextDayInstant.toEpochMilli()

}