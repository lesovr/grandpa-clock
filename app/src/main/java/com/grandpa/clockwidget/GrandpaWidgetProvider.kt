package com.grandpa.clockwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.provider.AlarmClock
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

        private fun resolveAppIntent(
            context: Context,
            preferredPackages: List<String>,
            labelKeywords: List<String>,
            pkgKeywords: List<String>,
            fallback: Intent
        ): Intent {
            val pm = context.packageManager
            // 1. 先按已知官方包名直连
            for (pkg in preferredPackages) {
                val launch = pm.getLaunchIntentForPackage(pkg)
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                    return launch
                }
            }
            // 2. 动态扫描已安装桌面应用（适配鸿蒙 4.2 新版华为天气/时钟/日历换包名）
            try {
                val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                val apps = pm.queryIntentActivities(mainIntent, 0)
                val selfPkg = context.packageName

                fun matchScore(pkg: String, label: String): Int {
                    if (pkg == selfPkg) return -1
                    val lowerPkg = pkg.lowercase()
                    val isHuawei = lowerPkg.startsWith("com.huawei.") || lowerPkg.startsWith("com.hihonor.") || lowerPkg.startsWith("com.ohos.")
                    val labelExact = labelKeywords.any { label.equals(it, ignoreCase = true) }
                    val labelHit = labelKeywords.any { label.contains(it, ignoreCase = true) }
                    val pkgHit = pkgKeywords.any { lowerPkg.contains(it) }
                    if (!labelHit && !pkgHit) return -1
                    var score = 0
                    if (isHuawei) score += 100
                    if (labelExact) score += 50
                    if (pkgHit) score += 20
                    if (labelHit) score += 10
                    return score
                }

                val best = apps
                    .map { info ->
                        val pkg = info.activityInfo.packageName
                        val label = info.loadLabel(pm)?.toString()?.trim() ?: ""
                        Pair(info, matchScore(pkg, label))
                    }
                    .filter { it.second > 0 }
                    .maxByOrNull { it.second }
                    ?.first

                if (best != null) {
                    return Intent(Intent.ACTION_MAIN).apply {
                        addCategory(Intent.CATEGORY_LAUNCHER)
                        component = ComponentName(best.activityInfo.packageName, best.activityInfo.name)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                    }
                }
            } catch (_: Exception) {}

            fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return fallback
        }

        private fun buildClockIntent(context: Context): Intent {
            val fallback = Intent(AlarmClock.ACTION_SHOW_ALARMS)
            return resolveAppIntent(
                context,
                listOf("com.huawei.deskclock", "com.android.deskclock", "com.huawei.hmos.clock"),
                listOf("时钟", "闹钟", "Clock"),
                listOf("deskclock", "clock"),
                fallback
            )
        }

        private fun buildCalendarIntent(context: Context): Intent {
            val fallback = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse("content://com.android.calendar/time/${System.currentTimeMillis()}")
            }
            return resolveAppIntent(
                context,
                listOf("com.huawei.calendar", "com.android.calendar", "com.huawei.hmos.calendar"),
                listOf("日历", "Calendar"),
                listOf("calendar"),
                fallback
            )
        }

        private fun buildWeatherIntent(context: Context): Intent {
            val fallback = Intent(context, MainActivity::class.java)
            return resolveAppIntent(
                context,
                listOf(
                    "com.huawei.android.totemweather",
                    "com.huawei.hmsapp.totemweather",
                    "com.huawei.hmos.weather",
                    "com.huawei.ohos.totemweather",
                    "com.hihonor.android.totemweather"
                ),
                listOf("天气", "华为天气", "Weather"),
                listOf("totemweather", "weather"),
                fallback
            )
        }

        private fun updateWidgetView(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val layoutMode = WidgetPrefs.getLayoutMode(context)
            val layoutRes = when (layoutMode) {
                WidgetPrefs.LAYOUT_STACKED -> R.layout.widget_grandpa_stacked
                WidgetPrefs.LAYOUT_CENTERED -> R.layout.widget_grandpa_centered
                else -> R.layout.widget_grandpa_split
            }
            val views = RemoteViews(context.packageName, layoutRes)

            val today = LocalDate.now()
            val lunar = LunarCalendar.fromSolar(today)
            val isFullRow = layoutMode != WidgetPrefs.LAYOUT_SPLIT
            val solarText = if (isFullRow) {
                LunarCalendar.formatSolarFull(today)
            } else {
                LunarCalendar.formatSolarCompact(today)
            }
            val lunarText = if (isFullRow) {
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

            // 1. 点击时间 -> 跳转手机自带时钟/闹钟
            val clockPending = PendingIntent.getActivity(
                context, 2001, buildClockIntent(context),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.layout_clock_area, clockPending)

            // 2. 点击阳历/阴历 -> 跳转手机自带日历
            val calendarPending = PendingIntent.getActivity(
                context, 2002, buildCalendarIntent(context),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.layout_date_area, calendarPending)

            // 3. 点击天气 -> 跳转手机自带华为天气
            val weatherPending = PendingIntent.getActivity(
                context, 2003, buildWeatherIntent(context),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.layout_weather_area, weatherPending)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
