package com.pixelweather.widget.ui

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.appwidget.updateAll
import com.pixelweather.widget.data.LocationProvider
import com.pixelweather.widget.data.OpenMeteoClient
import com.pixelweather.widget.data.ResolvedLocation
import com.pixelweather.widget.data.WeatherSyncWorker
import com.pixelweather.widget.data.WidgetWeatherData
import com.pixelweather.widget.ui.PixelWeatherWidget.Companion.KEY_FRAME
import com.pixelweather.widget.ui.PixelWeatherWidget.Companion.KEY_REFRESHING
import com.pixelweather.widget.ui.PixelWeatherWidget.Companion.KEY_SHOW_FORECAST
import com.pixelweather.widget.ui.PixelWeatherWidget.Companion.KEY_WEATHER_JSON
import com.pixelweather.widget.util.SystemAnimationPolicy
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Shared refresh flow with a visible "updating" animation on the widget:
 * while the request is in flight, the scene frame advances and the refresh
 * button turns into a rotating pixel spinner.
 */
internal object WidgetRefresher {
    // Widget action callbacks run inside a short-lived receiver, so keep the whole flow bounded.
    private const val MAX_FETCH_MS = 8_000L
    private const val MIN_ANIMATION_MS = 1_200L
    private const val FRAME_INTERVAL_MS = 220L

    suspend fun refreshWithAnimation(
        context: Context,
        resolveLocation: suspend () -> ResolvedLocation
    ) {
        val manager = GlanceAppWidgetManager(context)
        val ids = manager.getGlanceIds(PixelWeatherWidget::class.java)
        val canAnimate = SystemAnimationPolicy.canAnimate(context)

        ids.forEach { id ->
            updateAppWidgetState(context, id) { prefs -> prefs[KEY_REFRESHING] = true }
        }
        PixelWeatherWidget().updateAll(context)

        val result: WidgetWeatherData? = coroutineScope {
            val fetch = async {
                withTimeoutOrNull(MAX_FETCH_MS) {
                    runCatching {
                        val loc = resolveLocation()
                        OpenMeteoClient.fetchHourly(city = loc.city, lat = loc.lat, lon = loc.lon)
                    }.getOrNull()
                }
            }

            val start = System.currentTimeMillis()
            while (fetch.isActive || System.currentTimeMillis() - start < MIN_ANIMATION_MS) {
                delay(FRAME_INTERVAL_MS)
                ids.forEach { id ->
                    updateAppWidgetState(context, id) { prefs ->
                        // Spinner always advances; scene frames only if system animations are on
                        prefs[KEY_FRAME] = ((prefs[KEY_FRAME] ?: 0) + 1) % 24
                    }
                }
                PixelWeatherWidget().updateAll(context)
                if (!canAnimate && !fetch.isActive) break
            }
            fetch.await()
        }

        ids.forEach { id ->
            updateAppWidgetState(context, id) { prefs ->
                if (result != null) prefs[KEY_WEATHER_JSON] = result.toJson()
                prefs[KEY_REFRESHING] = false
            }
        }
        PixelWeatherWidget().updateAll(context)

        if (result == null) {
            WeatherSyncWorker.enqueueImmediate(context)
        }
    }
}

class RefreshWeatherAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        WidgetRefresher.refreshWithAnimation(context) {
            LocationProvider.resolveLocation(context)
        }
    }
}

class ToggleForecastAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        updateAppWidgetState(context, glanceId) { prefs ->
            val current = prefs[KEY_SHOW_FORECAST] ?: false
            prefs[KEY_SHOW_FORECAST] = !current
        }
        PixelWeatherWidget().update(context, glanceId)
    }
}

class CycleCityAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val next = LocationProvider.cycleNextFavorite(context) ?: return
        WidgetRefresher.refreshWithAnimation(context) { next }
    }
}
