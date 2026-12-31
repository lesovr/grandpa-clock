package com.grandpa.clockwidget

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

class WeatherSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val city = WidgetPrefs.getCityName(applicationContext)
        val lat = WidgetPrefs.getCityLat(applicationContext)
        val lon = WidgetPrefs.getCityLon(applicationContext)
        val weather = WeatherRepository.fetchWeatherSummary(city, lat, lon)
        if (weather != null) {
            WidgetPrefs.saveWeatherText(applicationContext, weather)
        }
        GrandpaWidgetProvider.updateAllWidgets(applicationContext)
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "grandpa_weather_periodic_sync"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<WeatherSyncWorker>(30, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
