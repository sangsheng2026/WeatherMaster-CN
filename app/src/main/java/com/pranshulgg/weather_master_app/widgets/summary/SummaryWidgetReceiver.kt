package com.pranshulgg.weather_master_app.widgets.summary

import android.appwidget.AppWidgetManager
import android.content.Context
import com.pranshulgg.weather_master_app.widgets.BaseWidgetReceiver
import com.pranshulgg.weather_master_app.data.worker.WeatherWorker


class SummaryWidgetReceiver : BaseWidgetReceiver() {
    override val glanceAppWidget = SummaryWidget()

}