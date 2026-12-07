package com.pranshulgg.weather_master_app.data.worker.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.pranshulgg.weather_master_app.widgets.froggy.FroggyWidgetReceiver
import com.pranshulgg.weather_master_app.widgets.glance.GlanceWidgetReceiver
import com.pranshulgg.weather_master_app.widgets.hourly.WidgetHourlyReceiver
import com.pranshulgg.weather_master_app.widgets.pill.WidgetPillReceiver
import com.pranshulgg.weather_master_app.widgets.summary.SummaryWidgetReceiver
import com.pranshulgg.weather_master_app.widgets.uvindex.UvIndexWidgetReceiver
import com.pranshulgg.weather_master_app.widgets.weather.WeatherWidgetReceiver
import com.pranshulgg.weather_master_app.widgets.weather3.Weather3WidgetReceiver
import com.pranshulgg.weather_master_app.widgets.weather4.Weather4WidgerReceiver
import com.pranshulgg.weather_master_app.widgets.weather5.Weather5WidgetReceiver
import com.pranshulgg.weather_master_app.widgets.weatherhorizontal.WeatherHorizontalWidgetReceiver
import java.util.concurrent.TimeUnit

/**
 * Keeps home-screen widgets fresh on their own.
 *
 * Upstream only refreshed them from [com.pranshulgg.weather_master_app.data.worker.WeatherWorker],
 * which is scheduled exclusively when the user turns on "background updates"
 * (off by default) - and the widget XML declares no updatePeriodMillis, so a
 * widget on the home screen never got new data. This scheduler is tied to widget
 * lifetime instead: it arms when a widget is added and disarms when the last one
 * is removed.
 */
object WidgetUpdateScheduler {

    private const val TAG = "WidgetUpdateScheduler"

    const val PERIODIC_WORK_NAME = "@pranshulgg_weather_master_widget_updates"

    private const val ONE_SHOT_WORK_NAME = "@pranshulgg_weather_master_widget_updates_now"

    /** 15 minutes is the shortest interval WorkManager allows for periodic work. */
    private const val INTERVAL_MINUTES = 15L

    private val RECEIVERS = listOf(
        WeatherWidgetReceiver::class.java,
        WeatherHorizontalWidgetReceiver::class.java,
        Weather3WidgetReceiver::class.java,
        Weather4WidgerReceiver::class.java,
        Weather5WidgetReceiver::class.java,
        GlanceWidgetReceiver::class.java,
        WidgetPillReceiver::class.java,
        SummaryWidgetReceiver::class.java,
        WidgetHourlyReceiver::class.java,
        UvIndexWidgetReceiver::class.java,
        FroggyWidgetReceiver::class.java
    )

    fun widgetCount(context: Context): Int {
        val manager = AppWidgetManager.getInstance(context) ?: return 0

        return RECEIVERS.sumOf { receiver ->
            runCatching {
                manager.getAppWidgetIds(ComponentName(context, receiver)).size
            }.getOrDefault(0)
        }
    }

    /** Called whenever a widget is added, or the app notices widgets exist. */
    fun ensureScheduled(context: Context) {
        if (widgetCount(context) == 0) {
            cancel(context)
            return
        }

        val request = PeriodicWorkRequestBuilder<WidgetUpdateWorker>(
            INTERVAL_MINUTES,
            TimeUnit.MINUTES
        )
            .setConstraints(networkConstraints())
            .setBackoffCriteria(BackoffPolicy.LINEAR, 1, TimeUnit.MINUTES)
            .build()

        runCatching {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }.onFailure { Log.e(TAG, "Could not schedule widget refreshes", it) }
    }

    /** One immediate refresh, e.g. right after a widget is placed. */
    fun refreshNow(context: Context) {
        if (widgetCount(context) == 0) return

        val request = OneTimeWorkRequestBuilder<WidgetUpdateWorker>()
            .setConstraints(networkConstraints())
            .build()

        runCatching {
            WorkManager.getInstance(context).enqueueUniqueWork(
                ONE_SHOT_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }.onFailure { Log.e(TAG, "Could not enqueue a widget refresh", it) }
    }

    fun onWidgetEnabled(context: Context) {
        ensureScheduled(context)
        refreshNow(context)
    }

    fun onWidgetDisabled(context: Context) {
        if (widgetCount(context) == 0) cancel(context)
    }

    fun cancel(context: Context) {
        runCatching {
            WorkManager.getInstance(context).cancelUniqueWork(PERIODIC_WORK_NAME)
            WorkManager.getInstance(context).cancelUniqueWork(ONE_SHOT_WORK_NAME)
        }
    }

    private fun networkConstraints() = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()
}