package com.pranshulgg.weather_master_app.widgets.pill

import android.appwidget.AppWidgetManager
import android.content.Context
import com.pranshulgg.weather_master_app.widgets.BaseWidgetReceiver
import com.pranshulgg.weather_master_app.data.worker.WeatherWorker
import com.pranshulgg.weather_master_app.widgets.weather.WeatherWidget


class WidgetPillReceiver : BaseWidgetReceiver() {
    override val glanceAppWidget = WidgetPill()

}