package com.pranshulgg.weather_master_app.widgets.hourly

import com.pranshulgg.weather_master_app.widgets.BaseWidgetReceiver
import com.pranshulgg.weather_master_app.widgets.pill.WidgetPill


class WidgetHourlyReceiver : BaseWidgetReceiver() {
    override val glanceAppWidget = WidgetHourly()

}