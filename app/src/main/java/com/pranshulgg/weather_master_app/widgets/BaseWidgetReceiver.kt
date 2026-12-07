package com.pranshulgg.weather_master_app.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.pranshulgg.weather_master_app.data.worker.widgets.WidgetUpdateScheduler

/**
 * Shared receiver behaviour: every widget arms the refresh worker when it is
 * added and asks for one immediate refresh, so a freshly placed widget stops
 * showing stale (or placeholder) data.
 */
abstract class BaseWidgetReceiver : GlanceAppWidgetReceiver() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetUpdateScheduler.onWidgetEnabled(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        WidgetUpdateScheduler.onWidgetDisabled(context)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        WidgetUpdateScheduler.ensureScheduled(context)
        WidgetUpdateScheduler.refreshNow(context)
    }
}