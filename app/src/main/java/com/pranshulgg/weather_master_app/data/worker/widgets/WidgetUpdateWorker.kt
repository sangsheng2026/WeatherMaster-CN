package com.pranshulgg.weather_master_app.data.worker.widgets

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.pranshulgg.weather_master_app.core.model.domain.weather.Weather
import com.pranshulgg.weather_master_app.core.model.weather.WeatherResult
import com.pranshulgg.weather_master_app.core.prefs.helper.PreferencesHelper
import com.pranshulgg.weather_master_app.data.repository.WeatherContextRepository
import com.pranshulgg.weather_master_app.data.repository.WeatherUnitsRepository
import com.pranshulgg.weather_master_app.data.repository.data.SourceDataRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Refreshes the home-screen widgets without posting any notification.
 *
 * [com.pranshulgg.weather_master_app.data.worker.WeatherWorker] does the same
 * job but also raises an ongoing notification and honours the "background
 * updates" switch; widgets must work without either.
 */
@HiltWorker
class WidgetUpdateWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val weatherContextRepository: WeatherContextRepository,
    private val weatherUnitsRepository: WeatherUnitsRepository,
    private val sourceDataRepository: SourceDataRepository
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        PreferencesHelper.init(applicationContext)

        return try {
            if (WidgetUpdateScheduler.widgetCount(applicationContext) == 0) {
                return Result.success()
            }

            val locations = weatherContextRepository.getLocationsOnce()
            val default = locations.find { it.isDefault } ?: return Result.success()
            val units = weatherUnitsRepository.getUnitsOnce() ?: return Result.success()

            var weather: Weather? = null

            sourceDataRepository.getData(
                location = default,
                isManualRefresh = false,
                onAlerts = {},
                onAirQuality = {},
                onWeather = {
                    if (it is WeatherResult.RefreshNotAvailable) {
                        weather = it.weather
                    } else if (it is WeatherResult.Success) {
                        weather = it.weather
                    }
                }
            )

            val data = weather ?: return Result.success()

            val json = widgetWeatherMapper(data, applicationContext, units)
            WeatherWidgetUpdater(applicationContext).update(json)

            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Widget refresh failed", e)
            Result.success()
        }
    }

    private companion object {
        const val TAG = "WidgetUpdateWorker"
    }
}