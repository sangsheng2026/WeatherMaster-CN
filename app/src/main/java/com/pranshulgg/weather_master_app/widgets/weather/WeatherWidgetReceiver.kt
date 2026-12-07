package com.pranshulgg.weather_master_app.widgets.weather

import android.appwidget.AppWidgetManager
import android.content.Context
import com.pranshulgg.weather_master_app.widgets.BaseWidgetReceiver
import com.pranshulgg.weather_master_app.data.worker.WeatherWorker

class WeatherWidgetReceiver : BaseWidgetReceiver() {
    override val glanceAppWidget = WeatherWidget()
}