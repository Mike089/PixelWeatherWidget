package com.pixelweather.widget.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.*
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.*
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.pixelweather.widget.art.PixelPalettes
import com.pixelweather.widget.art.PixelSceneRenderer
import com.pixelweather.widget.art.PixelTextRenderer
import com.pixelweather.widget.data.SceneTheme
import com.pixelweather.widget.data.WidgetWeatherData
import com.pixelweather.widget.util.AppStrings

class PixelWeatherWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition

    override val sizeMode = SizeMode.Responsive(
        setOf(SMALL_2X2, MEDIUM_4X2, LARGE_4X4)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val prefs = currentState<Preferences>()
            val data = WidgetWeatherData.fromJson(prefs[KEY_WEATHER_JSON])
            val frame = prefs[KEY_FRAME] ?: 0
            val useFahrenheit = prefs[KEY_USE_FAHRENHEIT] ?: false
            val sceneTheme = SceneTheme.fromId(prefs[KEY_SCENE_THEME])
            val showForecast = prefs[KEY_SHOW_FORECAST] ?: false
            val isRefreshing = prefs[KEY_REFRESHING] ?: false
            val size = LocalSize.current

            when {
                size.height < 170.dp && size.width < 200.dp -> Compact2x2Content(
                    data = data,
                    frame = frame,
                    useFahrenheit = useFahrenheit,
                    sceneTheme = sceneTheme,
                    isRefreshing = isRefreshing
                )
                size.height < 170.dp -> Wide4x2Content(
                    data = data,
                    frame = frame,
                    useFahrenheit = useFahrenheit,
                    sceneTheme = sceneTheme,
                    isRefreshing = isRefreshing
                )
                else -> Full4x4Content(
                    data = data,
                    frame = frame,
                    useFahrenheit = useFahrenheit,
                    sceneTheme = sceneTheme,
                    showForecast = showForecast,
                    isRefreshing = isRefreshing
                )
            }
        }
    }

    companion object {
        private val SMALL_2X2 = DpSize(110.dp, 110.dp)
        private val MEDIUM_4X2 = DpSize(240.dp, 110.dp)
        private val LARGE_4X4 = DpSize(240.dp, 220.dp)

        val KEY_WEATHER_JSON = stringPreferencesKey("weather_json")
        val KEY_FRAME = intPreferencesKey("anim_frame")
        val KEY_USE_FAHRENHEIT = booleanPreferencesKey("use_fahrenheit")
        val KEY_SCENE_THEME = stringPreferencesKey("scene_theme")
        val KEY_SHOW_FORECAST = booleanPreferencesKey("show_forecast")
        val KEY_REFRESHING = booleanPreferencesKey("is_refreshing")
    }
}

@Composable
private fun Compact2x2Content(
    data: WidgetWeatherData,
    frame: Int,
    useFahrenheit: Boolean,
    sceneTheme: SceneTheme,
    isRefreshing: Boolean = false
) {
    val active = data.activeHour
    val palette = PixelPalettes.forState(active.state)
    val sceneBitmap = PixelSceneRenderer.render(active.state, frame, sceneTheme, data.city)
    val displayTemp = WidgetWeatherData.formatTemp(active.tempC, useFahrenheit)
    val tempBitmap = PixelTextRenderer.renderTemperature(displayTemp, pixelScale = 12)
    val tempHeightDp = 36.dp
    val tempWidthDp = (36f * tempBitmap.width / tempBitmap.height.coerceAtLeast(1)).dp
    val refreshBitmap = if (isRefreshing) {
        PixelTextRenderer.renderSpinnerIcon(frame)
    } else {
        PixelTextRenderer.renderRefreshIcon(pixelScale = 3)
    }
    val cream = ColorProvider(Color(0xFFFFF4E6))

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(24.dp)
            .background(ColorProvider(Color(palette.panelBg)))
            .clickable(actionStartActivity<WeatherDetailsActivity>())
    ) {
        Image(
            provider = ImageProvider(sceneBitmap),
            contentDescription = active.state.label,
            contentScale = ContentScale.Crop,
            modifier = GlanceModifier.fillMaxSize()
        )

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                horizontalAlignment = Alignment.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = data.city,
                        maxLines = 1,
                        style = TextStyle(
                            color = cream,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = if (isRefreshing) AppStrings.updating else active.state.label,
                        maxLines = 1,
                        style = TextStyle(color = cream, fontSize = 10.sp)
                    )
                }

                Box(
                    modifier = GlanceModifier
                        .size(26.dp)
                        .cornerRadius(8.dp)
                        .background(ColorProvider(Color(0x55000000)))
                        .clickable(actionRunCallback<RefreshWeatherAction>()),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(refreshBitmap),
                        contentDescription = AppStrings.refreshDesc,
                        modifier = GlanceModifier.size(12.dp)
                    )
                }
            }

            Spacer(GlanceModifier.defaultWeight())

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                horizontalAlignment = Alignment.End,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "${AppStrings.feelsShort(WidgetWeatherData.formatTemp(active.feelsLikeC, useFahrenheit))} · ${active.precipProb}%",
                    style = TextStyle(color = cream, fontSize = 10.sp),
                    modifier = GlanceModifier.defaultWeight()
                )
                Image(
                    provider = ImageProvider(tempBitmap),
                    contentDescription = "${displayTemp}°",
                    contentScale = ContentScale.Fit,
                    modifier = GlanceModifier.width(tempWidthDp).height(tempHeightDp)
                )
            }
        }
    }
}

@Composable
private fun Wide4x2Content(
    data: WidgetWeatherData,
    frame: Int,
    useFahrenheit: Boolean,
    sceneTheme: SceneTheme,
    isRefreshing: Boolean = false
) {
    val active = data.activeHour
    val palette = PixelPalettes.forState(active.state)
    val sceneBitmap = PixelSceneRenderer.render(active.state, frame, sceneTheme, data.city)
    val displayTemp = WidgetWeatherData.formatTemp(active.tempC, useFahrenheit)
    val tempBitmap = PixelTextRenderer.renderTemperature(displayTemp, pixelScale = 12)
    val tempHeightDp = 42.dp
    val tempWidthDp = (42f * tempBitmap.width / tempBitmap.height.coerceAtLeast(1)).dp
    val refreshBitmap = if (isRefreshing) {
        PixelTextRenderer.renderSpinnerIcon(frame)
    } else {
        PixelTextRenderer.renderRefreshIcon(pixelScale = 3)
    }
    val cream = ColorProvider(Color(0xFFFFF4E6))
    val panelColor = ColorProvider(Color(palette.panelBg))

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(24.dp)
            .background(panelColor)
            .clickable(actionStartActivity<WeatherDetailsActivity>())
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight()
        ) {
            Image(
                provider = ImageProvider(sceneBitmap),
                contentDescription = active.state.label,
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier.fillMaxSize()
            )

            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = data.city,
                        style = TextStyle(
                            color = cream,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = if (isRefreshing) AppStrings.updating else active.state.label,
                        style = TextStyle(color = cream, fontSize = 11.sp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        provider = ImageProvider(tempBitmap),
                        contentDescription = "${displayTemp}°",
                        contentScale = ContentScale.Fit,
                        modifier = GlanceModifier.width(tempWidthDp).height(tempHeightDp)
                    )
                    Spacer(GlanceModifier.width(8.dp))
                    Box(
                        modifier = GlanceModifier
                            .size(28.dp)
                            .cornerRadius(9.dp)
                            .background(ColorProvider(Color(0x55000000)))
                            .clickable(actionRunCallback<RefreshWeatherAction>()),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            provider = ImageProvider(refreshBitmap),
                            contentDescription = AppStrings.refreshDesc,
                            modifier = GlanceModifier.size(13.dp)
                        )
                    }
                }
            }
        }

        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(38.dp)
                .background(panelColor)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val feels = WidgetWeatherData.formatTemp(active.feelsLikeC, useFahrenheit)
            Text(
                text = AppStrings.wideMetrics(feels, active.humidity, active.precipProb, active.windKmh),
                maxLines = 1,
                style = TextStyle(color = cream, fontSize = 10.sp)
            )
        }
    }
}

@Composable
private fun Full4x4Content(
    data: WidgetWeatherData,
    frame: Int,
    useFahrenheit: Boolean,
    sceneTheme: SceneTheme,
    showForecast: Boolean,
    isRefreshing: Boolean = false
) {
    val active = data.activeHour
    val palette = PixelPalettes.forState(active.state)
    val sceneBitmap = PixelSceneRenderer.render(active.state, frame, sceneTheme, data.city)
    val displayTemp = WidgetWeatherData.formatTemp(active.tempC, useFahrenheit)
    val feelsTemp = WidgetWeatherData.formatTemp(active.feelsLikeC, useFahrenheit)
    val tempBitmap = PixelTextRenderer.renderTemperature(displayTemp, pixelScale = 14)
    val tempHeightDp = 54.dp
    val tempWidthDp = (54f * tempBitmap.width / tempBitmap.height.coerceAtLeast(1)).dp
    val markerBitmap = PixelTextRenderer.renderMarkerIcon(active.markerIcon)
    val refreshBitmap = if (isRefreshing) {
        PixelTextRenderer.renderSpinnerIcon(frame)
    } else {
        PixelTextRenderer.renderRefreshIcon(pixelScale = 3)
    }

    val cream = ColorProvider(Color(0xFFFFF4E6))
    val mutedCream = ColorProvider(Color(0xFFD9CBB8))
    val panelColor = ColorProvider(Color(palette.panelBg))
    val pillBg = ColorProvider(Color(0x33FFFFFF))

    val minT = data.hours.minOf { it.tempC }
    val maxT = data.hours.maxOf { it.tempC }.coerceAtLeast(minT + 1)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(28.dp)
            .background(panelColor)
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight()
                .clickable(actionStartActivity<WeatherDetailsActivity>())
        ) {
            Image(
                provider = ImageProvider(sceneBitmap),
                contentDescription = active.state.label,
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier.fillMaxSize()
            )

            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .clickable(actionRunCallback<CycleCityAction>())
                ) {
                    Text(
                        text = data.city,
                        style = TextStyle(
                            color = cream,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = if (isRefreshing) AppStrings.updating else active.state.label,
                        style = TextStyle(
                            color = cream,
                            fontSize = 11.sp
                        )
                    )
                    val alert = data.smartAlert()
                    if (alert != null) {
                        Spacer(GlanceModifier.height(4.dp))
                        Box(
                            modifier = GlanceModifier
                                .cornerRadius(6.dp)
                                .background(ColorProvider(Color(0x88000000)))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = alert,
                                style = TextStyle(
                                    color = ColorProvider(Color(0xFFFFE066)),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        provider = ImageProvider(tempBitmap),
                        contentDescription = "${displayTemp}°",
                        contentScale = ContentScale.Fit,
                        modifier = GlanceModifier.width(tempWidthDp).height(tempHeightDp)
                    )
                    Spacer(GlanceModifier.width(8.dp))
                    Box(
                        modifier = GlanceModifier
                            .size(28.dp)
                            .cornerRadius(9.dp)
                            .background(ColorProvider(Color(0x55000000)))
                            .clickable(actionRunCallback<RefreshWeatherAction>()),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            provider = ImageProvider(refreshBitmap),
                            contentDescription = AppStrings.refreshWeatherDesc,
                            modifier = GlanceModifier.size(13.dp)
                        )
                    }
                }
            }
        }

        Column(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(102.dp)
                .background(panelColor)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            // Top bar: hour/marker + metrics + 24h/5d toggle
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = GlanceModifier.defaultWeight()
                ) {
                    Text(
                        text = if (showForecast) AppStrings.fiveDaysTitle else active.formattedHour(),
                        style = TextStyle(color = cream, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    )
                    if (!showForecast) {
                        Spacer(GlanceModifier.width(4.dp))
                        Image(
                            provider = ImageProvider(markerBitmap),
                            contentDescription = null,
                            modifier = GlanceModifier.size(12.dp)
                        )
                    }
                    Spacer(GlanceModifier.width(6.dp))
                    Text(
                        text = "${AppStrings.feelsShort(feelsTemp)} · ${active.humidity}% · ${active.windKmh}km/h",
                        maxLines = 1,
                        style = TextStyle(color = mutedCream, fontSize = 9.sp)
                    )
                }

                Box(
                    modifier = GlanceModifier
                        .cornerRadius(8.dp)
                        .background(pillBg)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                        .clickable(actionRunCallback<ToggleForecastAction>())
                ) {
                    Text(
                        text = if (showForecast) AppStrings.view24h else AppStrings.fiveDaysBtn,
                        style = TextStyle(color = cream, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    )
                }
            }

            Spacer(GlanceModifier.height(6.dp))

            if (!showForecast) {
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(38.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    data.hours.forEach { item ->
                        val ratio = (item.tempC - minT).toFloat() / (maxT - minT).toFloat()
                        val barHeight = (6 + ratio * 28).dp
                        val barColor = when {
                            item.hour == data.selectedHour -> Color(palette.barSelected)
                            item.hour < data.currentHour -> Color(palette.barPast)
                            else -> Color(palette.barFuture)
                        }

                        Box(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .fillMaxHeight()
                                .padding(horizontal = 1.dp)
                                .clickable(
                                    actionRunCallback<SelectHourAction>(
                                        actionParametersOf(SelectHourAction.HOUR_PARAM_KEY to item.hour)
                                    )
                                ),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .height(barHeight)
                                    .cornerRadius(2.dp)
                                    .background(ColorProvider(barColor))
                            ) {}
                        }
                    }
                }

                Spacer(GlanceModifier.height(4.dp))

                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    listOf("12 am", "6 am", "Noon", "6 pm").forEach { label ->
                        Text(
                            text = label,
                            style = TextStyle(color = mutedCream, fontSize = 9.sp),
                            modifier = GlanceModifier.defaultWeight()
                        )
                    }
                }
            } else {
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    data.daily.take(5).forEach { day ->
                        val dayIcon = PixelTextRenderer.renderMarkerIcon(
                            when (day.state) {
                                com.pixelweather.widget.data.WeatherState.THUNDERSTORM -> com.pixelweather.widget.data.MarkerIcon.STORM
                                com.pixelweather.widget.data.WeatherState.SNOW -> com.pixelweather.widget.data.MarkerIcon.SNOW
                                com.pixelweather.widget.data.WeatherState.RAIN -> com.pixelweather.widget.data.MarkerIcon.RAIN
                                com.pixelweather.widget.data.WeatherState.CLOUDY_WINDY -> com.pixelweather.widget.data.MarkerIcon.CLOUD
                                else -> com.pixelweather.widget.data.MarkerIcon.SUN
                            },
                            pixelScale = 3
                        )
                        val minD = WidgetWeatherData.formatTemp(day.minTempC, useFahrenheit)
                        val maxD = WidgetWeatherData.formatTemp(day.maxTempC, useFahrenheit)

                        Column(
                            modifier = GlanceModifier.defaultWeight(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = day.dayLabel,
                                style = TextStyle(color = cream, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            )
                            Spacer(GlanceModifier.height(3.dp))
                            Image(
                                provider = ImageProvider(dayIcon),
                                contentDescription = day.state.label,
                                modifier = GlanceModifier.size(14.dp)
                            )
                            Spacer(GlanceModifier.height(3.dp))
                            Text(
                                text = "${maxD}°/${minD}°",
                                style = TextStyle(color = cream, fontSize = 9.sp)
                            )
                            Text(
                                text = "${day.precipProb}%",
                                style = TextStyle(color = mutedCream, fontSize = 8.sp)
                            )
                        }
                    }
                }
            }
        }
    }
}
