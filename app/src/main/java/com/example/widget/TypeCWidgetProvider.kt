package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.service.MonitorStateStore
import java.util.Locale

// 12. Home Screen Widget: Battery %, Status, Temperature dikhaye
class TypeCWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val componentName = ComponentName(context, TypeCWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(componentName)
            if (ids.isNotEmpty()) {
                for (id in ids) {
                    updateSingleWidget(context, manager, id)
                }
            }
        }

        private fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val live = MonitorStateStore.state.value
            val batteryIntent = context.registerReceiver(
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            )
            val percent = if (live.batteryPercent > 0) {
                live.batteryPercent
            } else {
                val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
                if (level >= 0 && scale > 0) (level * 100) / scale else 0
            }

            val tempC = if (live.temperatureC > 0f) {
                live.temperatureC
            } else {
                val rawTemp = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300) ?: 300
                rawTemp / 10f
            }

            val statusText = when {
                live.isOverheatWarning -> "Overheat Alert!"
                live.isCableLooseWarning -> "Loose Cable!"
                live.isCharging -> "${live.pluggedType} • Charging"
                live.otgConnectedName != null -> "OTG: ${live.otgConnectedName}"
                live.earphoneConnected -> live.earphoneLabel
                else -> "Monitoring Ready"
            }

            val views = RemoteViews(context.packageName, R.layout.widget_typec_status).apply {
                setTextViewText(R.id.widget_battery_percent, "$percent%")
                setTextViewText(R.id.widget_status, statusText)
                setTextViewText(
                    R.id.widget_temp,
                    String.format(Locale.US, "%.1f°C", tempC)
                )

                val openAppIntent = Intent(context, MainActivity::class.java)
                val pendingIntent = PendingIntent.getActivity(
                    context,
                    0,
                    openAppIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                setOnClickPendingIntent(R.id.widget_root, pendingIntent)
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
