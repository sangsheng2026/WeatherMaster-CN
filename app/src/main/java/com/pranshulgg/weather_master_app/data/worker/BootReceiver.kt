package com.pranshulgg.weather_master_app.data.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.pranshulgg.weather_master_app.core.prefs.helper.PreferencesHelper
import com.pranshulgg.weather_master_app.data.worker.widgets.WidgetUpdateScheduler
import com.pranshulgg.weather_master_app.feature.notifications.scheduled.NotificationScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * AlarmManager alarms do not survive a reboot or an app update, and WorkManager
 * periodic work is re-armed by its own boot receiver only when the work still
 * exists. Both forecast alarms and the widget refresh worker are restored here.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return

        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != "android.intent.action.QUICKBOOT_POWERON"
        ) return

        PreferencesHelper.init(context)

        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                NotificationScheduler.rescheduleAll(context)
                WidgetUpdateScheduler.ensureScheduled(context)
            } catch (e: Exception) {
                Log.e(TAG, "Could not restore scheduled work", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        const val TAG = "BootReceiver"
    }
}