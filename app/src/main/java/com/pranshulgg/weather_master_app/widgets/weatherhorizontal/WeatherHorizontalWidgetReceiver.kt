package com.pranshulgg.weather_master_app.widgets.weatherhorizontal

import android.appwidget.AppWidgetManager
import android.content.Context
import com.pranshulgg.weather_master_app.widgets.BaseWidgetReceiver
import com.pranshulgg.weather_master_app.data.worker.WeatherWorker


class WeatherHorizontalWidgetReceiver : BaseWidgetReceiver() {
    override val glanceAppWidget = WeatherHorizontalWidget()

}