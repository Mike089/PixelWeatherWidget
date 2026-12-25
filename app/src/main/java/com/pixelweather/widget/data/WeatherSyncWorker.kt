package com.pixelweather.widget.data

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.appwidget.updateAll
import androidx.work.*
import com.pixelweather.widget.ui.PixelWeatherWidget
import com.pixelweather.widget.ui.PixelWeatherWidget.Companion.KEY_FRAME
import com.pixelweather.widget.ui.PixelWeatherWidget.Companion.KEY_WEATHER_JSON
import com.pixelweather.widget.util.SystemAnimationPolicy
import java.util.concurrent.TimeUnit

class WeatherSyncWorker(
    private val context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            val loc = LocationProvider.resolveLocation(context)
            val data = OpenMeteoClient.fetchHourly(
                city = loc.city,
                lat = loc.lat,
                lon = loc.lon
            )

            val manager = GlanceAppWidgetManager(context)
            val ids = manager.getGlanceIds(PixelWeatherWidget::class.java)
            val canAnimate = SystemAnimationPolicy.canAnimate(context)

            ids.forEach { id ->
                updateAppWidgetState(context, id) { prefs ->
                    prefs[KEY_WEATHER_JSON] = data.toJson()
                    if (canAnimate) {
                        val nextFrame = ((prefs[KEY_FRAME] ?: 0) + 1) % 8
                        prefs[KEY_FRAME] = nextFrame
                    }
                }
            }
            PixelWeatherWidget().updateAll(context)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "pixel_weather_hourly_sync"
        private const val IMMEDIATE_WORK_NAME = "pixel_weather_immediate_sync"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<WeatherSyncWorker>(
                30, TimeUnit.MINUTES
            )
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun enqueueImmediate(context: Context) {
            val request = OneTimeWorkRequestBuilder<WeatherSyncWorker>()
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
