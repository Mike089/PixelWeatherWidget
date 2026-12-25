package com.pixelweather.widget.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixelweather.widget.art.PixelPalettes
import com.pixelweather.widget.art.PixelSceneRenderer
import com.pixelweather.widget.art.PixelTextRenderer
import com.pixelweather.widget.data.SceneTheme
import com.pixelweather.widget.data.WeatherState
import com.pixelweather.widget.data.WidgetWeatherData

@Composable
fun PixelWeatherPreviewCard(
    state: WeatherState,
    selectedHour: Int,
    theme: SceneTheme = SceneTheme.COAST,
    cityName: String = "Faro Costa"
) {
    val data = remember(state, selectedHour, cityName) {
        WidgetWeatherData.sampleData(forcedState = state, selectedHour = selectedHour).copy(city = cityName)
    }
    val active = data.activeHour
    val palette = PixelPalettes.forState(state)
    val scene = remember(state, theme, cityName) {
        PixelSceneRenderer.render(state, frame = 1, theme = theme, cityName = cityName).asImageBitmap()
    }
    val tempBmp = remember(active.tempC) {
        PixelTextRenderer.renderTemperature(active.tempC).asImageBitmap()
    }
    val iconBmp = remember(active.markerIcon) {
        PixelTextRenderer.renderMarkerIcon(active.markerIcon).asImageBitmap()
    }

    val cream = Color(0xFFFFF4E6)
    val minT = data.hours.minOf { it.tempC }
    val maxT = data.hours.maxOf { it.tempC }.coerceAtLeast(minT + 1)

    Column(
        modifier = Modifier
            .size(280.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(Color(palette.panelBg))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.72f)
        ) {
            Image(
                bitmap = scene,
                contentDescription = state.label,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.None,
                modifier = Modifier.fillMaxSize()
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(data.city, color = cream, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(state.label, color = cream, fontSize = 11.sp)
                }
                Image(
                    bitmap = tempBmp,
                    contentDescription = "${active.tempC}°",
                    filterQuality = FilterQuality.None,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.height(48.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.28f)
                .background(Color(palette.panelBg))
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(active.formattedHour(), color = cream, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(4.dp))
                    Image(
                        bitmap = iconBmp,
                        contentDescription = null,
                        filterQuality = FilterQuality.None,
                        modifier = Modifier.size(12.dp)
                    )
                }
                Text(
                    "ST ${active.feelsLikeC}° · ${active.humidity}% · ${active.windKmh}km/h",
                    color = cream.copy(alpha = 0.75f),
                    fontSize = 9.sp
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalAlignment = Alignment.Bottom
            ) {
                data.hours.forEach { h ->
                    val ratio = (h.tempC - minT).toFloat() / (maxT - minT).toFloat()
                    val color = when {
                        h.hour == data.selectedHour -> Color(palette.barSelected)
                        h.hour < data.currentHour -> Color(palette.barPast)
                        else -> Color(palette.barFuture)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(horizontal = 1.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(0.25f + ratio * 0.75f)
                                .background(color, RoundedCornerShape(2.dp))
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("12 am", "6 am", "Noon", "6 pm").forEach { lbl ->
                    Text(lbl, color = cream, fontSize = 9.sp, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 1200, heightDp = 620)
@Composable
fun AllStatesPreview() {
    Column(
        modifier = Modifier
            .background(Color(0xFF1A1A1A))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            PixelWeatherPreviewCard(WeatherState.DAWN_FOG, selectedHour = 6, theme = SceneTheme.COAST)
            PixelWeatherPreviewCard(WeatherState.SUNNY, selectedHour = 13, theme = SceneTheme.COAST)
            PixelWeatherPreviewCard(WeatherState.CLOUDY_WINDY, selectedHour = 14, theme = SceneTheme.MOUNTAIN)
            PixelWeatherPreviewCard(WeatherState.RAIN, selectedHour = 16, theme = SceneTheme.CITY)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            PixelWeatherPreviewCard(WeatherState.THUNDERSTORM, selectedHour = 17, theme = SceneTheme.CITY)
            PixelWeatherPreviewCard(WeatherState.SNOW, selectedHour = 11, theme = SceneTheme.MOUNTAIN)
            PixelWeatherPreviewCard(WeatherState.SUNSET, selectedHour = 19, theme = SceneTheme.COAST)
            PixelWeatherPreviewCard(WeatherState.CLEAR_NIGHT, selectedHour = 23, theme = SceneTheme.CITY)
        }
    }
}
