package com.grandpa.clockwidget

import android.content.Context

object WidgetPrefs {
    private const val PREF_NAME = "grandpa_clock_widget_prefs"

    const val LAYOUT_SPLIT = 0    // 图片同款：左右分栏 + 竖分隔线
    const val LAYOUT_STACKED = 1  // 上下左对齐
    const val LAYOUT_CENTERED = 2 // 上下居中

    const val THEME_TRANSPARENT = 0 // 图片同款：透明无底框 + 立体白字
    const val THEME_DARK = 1
    const val THEME_LIGHT = 2
    const val THEME_WARM = 3

    private const val KEY_LAYOUT = "layout_mode"
    private const val KEY_TIME_SP = "time_sp"
    private const val KEY_DATE_SP = "date_sp"
    private const val KEY_WEATHER_SP = "weather_sp"
    private const val KEY_THEME = "theme"
    private const val KEY_CITY_NAME = "city_name"
    private const val KEY_CITY_LAT = "city_lat"
    private const val KEY_CITY_LON = "city_lon"
    private const val KEY_WEATHER_TEXT = "weather_text"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun getLayoutMode(context: Context): Int = prefs(context).getInt(KEY_LAYOUT, LAYOUT_SPLIT)
    fun getTimeSizeSp(context: Context): Float = prefs(context).getFloat(KEY_TIME_SP, 58f)
    fun getDateSizeSp(context: Context): Float = prefs(context).getFloat(KEY_DATE_SP, 21f)
    fun getWeatherSizeSp(context: Context): Float = prefs(context).getFloat(KEY_WEATHER_SP, 20f)
    fun getTheme(context: Context): Int = prefs(context).getInt(KEY_THEME, THEME_TRANSPARENT)

    fun getCityName(context: Context): String = prefs(context).getString(KEY_CITY_NAME, "枣阳") ?: "枣阳"
    fun getCityLat(context: Context): Double = java.lang.Double.longBitsToDouble(
        prefs(context).getLong(KEY_CITY_LAT, java.lang.Double.doubleToRawLongBits(32.1286))
    )
    fun getCityLon(context: Context): Double = java.lang.Double.longBitsToDouble(
        prefs(context).getLong(KEY_CITY_LON, java.lang.Double.doubleToRawLongBits(112.7581))
    )

    fun getCachedWeatherText(context: Context): String =
        prefs(context).getString(KEY_WEATHER_TEXT, "${getCityName(context)} 点此刷新天气")
            ?: "${getCityName(context)} 点此刷新天气"

    fun saveSettings(
        context: Context,
        layoutMode: Int,
        timeSp: Float,
        dateSp: Float,
        weatherSp: Float,
        theme: Int,
        cityName: String,
        lat: Double,
        lon: Double
    ) {
        prefs(context).edit()
            .putInt(KEY_LAYOUT, layoutMode)
            .putFloat(KEY_TIME_SP, timeSp)
            .putFloat(KEY_DATE_SP, dateSp)
            .putFloat(KEY_WEATHER_SP, weatherSp)
            .putInt(KEY_THEME, theme)
            .putString(KEY_CITY_NAME, cityName)
            .putLong(KEY_CITY_LAT, java.lang.Double.doubleToRawLongBits(lat))
            .putLong(KEY_CITY_LON, java.lang.Double.doubleToRawLongBits(lon))
            .apply()
    }

    fun saveWeatherText(context: Context, text: String) {
        prefs(context).edit().putString(KEY_WEATHER_TEXT, text).apply()
    }
}
