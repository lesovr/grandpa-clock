package com.grandpa.clockwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.util.TypedValue
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

class GrandpaWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        WeatherSyncWorker.schedule(context)
        for (appWidgetId in appWidgetIds) {
            updateWidgetView(context, appWidgetManager, appWidgetId)
        }
        refreshWeatherAsync(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_REFRESH_WEATHER -> refreshWeatherAsync(context)
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_BOOT_COMPLETED -> {
                WeatherSyncWorker.schedule(context)
                updateAllWidgets(context)
            }
        }
    }

    companion object {
        const val ACTION_REFRESH_WEATHER = "com.grandpa.clockwidget.ACTION_REFRESH_WEATHER"

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, GrandpaWidgetProvider::class.java))
            for (id in ids) {
                updateWidgetView(context, manager, id)
            }
        }

        fun refreshWeatherAsync(context: Context) {
            val appCtx = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                val city = WidgetPrefs.getCityName(appCtx)
                val lat = WidgetPrefs.getCityLat(appCtx)
                val lon = WidgetPrefs.getCityLon(appCtx)
                val summary = WeatherRepository.fetchWeatherSummary(city, lat, lon)
                if (summary != null) {
                    WidgetPrefs.saveWeatherText(appCtx, summary)
                }
                updateAllWidgets(appCtx)
            }
        }

        private fun updateWidgetView(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val layoutMode = WidgetPrefs.getLayoutMode(context)
            val layoutRes = if (layoutMode == WidgetPrefs.LAYOUT_STACKED) {
                R.layout.widget_grandpa_stacked
            } else {
                R.layout.widget_grandpa_split
            }
            val views = RemoteViews(context.packageName, layoutRes)

            val today = LocalDate.now()
            val lunar = LunarCalendar.fromSolar(today)
            val solarText = if (layoutMode == WidgetPrefs.LAYOUT_STACKED) {
                LunarCalendar.formatSolarFull(today)
            } else {
                LunarCalendar.formatSolarCompact(today)
            }
            val lunarText = if (layoutMode == WidgetPrefs.LAYOUT_STACKED) {
                lunar.formatFull()
            } else {
                lunar.formatCompact()
            }
            val weatherText = WidgetPrefs.getCachedWeatherText(context)

            views.setTextViewText(R.id.tv_solar_date, solarText)
            views.setTextViewText(R.id.tv_lunar_date, lunarText)
            views.setTextViewText(R.id.tv_weather, weatherText)

            val timeSp = WidgetPrefs.getTimeSizeSp(context)
            val dateSp = WidgetPrefs.getDateSizeSp(context)
            val weatherSp = WidgetPrefs.getWeatherSizeSp(context)

            views.setTextViewTextSize(R.id.tc_time, TypedValue.COMPLEX_UNIT_SP, timeSp)
            views.setTextViewTextSize(R.id.tv_solar_date, TypedValue.COMPLEX_UNIT_SP, dateSp)
            views.setTextViewTextSize(R.id.tv_lunar_date, TypedValue.COMPLEX_UNIT_SP, dateSp)
            views.setTextViewTextSize(R.id.tv_weather, TypedValue.COMPLEX_UNIT_SP, weatherSp)

            when (WidgetPrefs.getTheme(context)) {
                WidgetPrefs.THEME_DARK -> {
                    views.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.widget_bg_dark)
                    views.setTextColor(R.id.tc_time, Color.parseColor("#FFFFFF"))
                    views.setTextColor(R.id.tv_solar_date, Color.parseColor("#F8FAFC"))
                    views.setTextColor(R.id.tv_lunar_date, Color.parseColor("#FDE047"))
                    views.setTextColor(R.id.tv_weather, Color.parseColor("#7DD3FC"))
                    if (layoutMode == WidgetPrefs.LAYOUT_SPLIT) {
                        views.setInt(R.id.iv_divider, "setBackgroundColor", Color.parseColor("#66FFFFFF"))
                    }
                }
                WidgetPrefs.THEME_LIGHT -> {
                    views.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.widget_bg_light)
                    views.setTextColor(R.id.tc_time, Color.parseColor("#000000"))
                    views.setTextColor(R.id.tv_solar_date, Color.parseColor("#111827"))
                    views.setTextColor(R.id.tv_lunar_date, Color.parseColor("#B91C1C"))
                    views.setTextColor(R.id.tv_weather, Color.parseColor("#0369A1"))
                    if (layoutMode == WidgetPrefs.LAYOUT_SPLIT) {
                        views.setInt(R.id.iv_divider, "setBackgroundColor", Color.parseColor("#66000000"))
                    }
                }
                WidgetPrefs.THEME_WARM -> {
                    views.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.widget_bg_warm)
                    views.setTextColor(R.id.tc_time, Color.parseColor("#1C1917"))
                    views.setTextColor(R.id.tv_solar_date, Color.parseColor("#292524"))
                    views.setTextColor(R.id.tv_lunar_date, Color.parseColor("#9A3412"))
                    views.setTextColor(R.id.tv_weather, Color.parseColor("#1D4ED8"))
                    if (layoutMode == WidgetPrefs.LAYOUT_SPLIT) {
                        views.setInt(R.id.iv_divider, "setBackgroundColor", Color.parseColor("#669A3412"))
                    }
                }
                else -> {
                    // 图片同款：透明背景 + 纯白立体阴影字体 + 半透明白竖线
                    views.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.widget_bg_transparent)
                    views.setTextColor(R.id.tc_time, Color.parseColor("#FFFFFF"))
                    views.setTextColor(R.id.tv_solar_date, Color.parseColor("#FFFFFF"))
                    views.setTextColor(R.id.tv_lunar_date, Color.parseColor("#FFFFFF"))
                    views.setTextColor(R.id.tv_weather, Color.parseColor("#FFFFFF"))
                    if (layoutMode == WidgetPrefs.LAYOUT_SPLIT) {
                        views.setInt(R.id.iv_divider, "setBackgroundColor", Color.parseColor("#B3FFFFFF"))
                    }
                }
            }

            // 点击时间区打开设置
            val settingsIntent = Intent(context, MainActivity::class.java)
            val settingsPending = PendingIntent.getActivity(
                context, 1001, settingsIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.layout_clock_area, settingsPending)

            // 点击天气/信息区刷新天气
            val refreshIntent = Intent(context, GrandpaWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_WEATHER
            }
            val refreshPending = PendingIntent.getBroadcast(
                context, 1002, refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.layout_weather_area, refreshPending)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
