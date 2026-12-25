package com.pixelweather.widget.ui

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.state.updateAppWidgetState
import com.pixelweather.widget.data.WidgetWeatherData
import com.pixelweather.widget.ui.PixelWeatherWidget.Companion.KEY_FRAME
import com.pixelweather.widget.ui.PixelWeatherWidget.Companion.KEY_WEATHER_JSON
import com.pixelweather.widget.util.SystemAnimationPolicy

class SelectHourAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val hour = parameters[HOUR_PARAM_KEY] ?: return
        val canAnimate = SystemAnimationPolicy.canAnimate(context)

        updateAppWidgetState(context, glanceId) { prefs ->
            val current = WidgetWeatherData.fromJson(prefs[KEY_WEATHER_JSON])
            val updated = current.copy(selectedHour = hour.coerceIn(0, 23))
            prefs[KEY_WEATHER_JSON] = updated.toJson()
            if (canAnimate) {
                prefs[KEY_FRAME] = ((prefs[KEY_FRAME] ?: 0) + 1) % 8
            }
        }
        PixelWeatherWidget().update(context, glanceId)
    }

    companion object {
        val HOUR_PARAM_KEY = ActionParameters.Key<Int>("selected_hour")
    }
}
