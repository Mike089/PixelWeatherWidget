package com.pixelweather.widget.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.appwidget.updateAll
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.pixelweather.widget.art.PixelPalettes
import com.pixelweather.widget.art.PixelSceneRenderer
import com.pixelweather.widget.art.PixelTextRenderer
import com.pixelweather.widget.data.*
import com.pixelweather.widget.ui.PixelWeatherWidget.Companion.KEY_FRAME
import com.pixelweather.widget.ui.PixelWeatherWidget.Companion.KEY_SCENE_THEME
import com.pixelweather.widget.ui.PixelWeatherWidget.Companion.KEY_USE_FAHRENHEIT
import com.pixelweather.widget.ui.PixelWeatherWidget.Companion.KEY_WEATHER_JSON
import com.pixelweather.widget.util.AppStrings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class WeatherDetailsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var weatherData by remember { mutableStateOf(WidgetWeatherData.sampleData()) }
            var useFahrenheit by remember { mutableStateOf(false) }
            var sceneTheme by remember { mutableStateOf(SceneTheme.COAST) }
            var isRefreshing by remember { mutableStateOf(false) }
            var favorites by remember { mutableStateOf(LocationProvider.getFavorites(this)) }
            var isGpsMode by remember { mutableStateOf(LocationProvider.getManualCity(this) == null) }
            val scope = rememberCoroutineScope()

            LaunchedEffect(Unit) {
                favorites = LocationProvider.getFavorites(this@WeatherDetailsActivity)
                isGpsMode = LocationProvider.getManualCity(this@WeatherDetailsActivity) == null
                val manager = GlanceAppWidgetManager(this@WeatherDetailsActivity)
                val firstId = manager.getGlanceIds(PixelWeatherWidget::class.java).firstOrNull()
                if (firstId != null) {
                    val prefs: Preferences = getAppWidgetState(
                        this@WeatherDetailsActivity,
                        PreferencesGlanceStateDefinition,
                        firstId
                    )
                    weatherData = WidgetWeatherData.fromJson(prefs[KEY_WEATHER_JSON])
                    useFahrenheit = prefs[KEY_USE_FAHRENHEIT] ?: false
                    sceneTheme = SceneTheme.fromId(prefs[KEY_SCENE_THEME])
                }
            }

            fun loadCityWeather(loc: ResolvedLocation?) {
                scope.launch {
                    isRefreshing = true
                    val refreshStart = System.currentTimeMillis()
                    if (loc == null) {
                        LocationProvider.clearManualCity(this@WeatherDetailsActivity)
                        isGpsMode = true
                    } else {
                        LocationProvider.saveManualCity(this@WeatherDetailsActivity, loc.city, loc.lat, loc.lon)
                        isGpsMode = false
                    }
                    runCatching {
                        val resolved = loc ?: LocationProvider.resolveLocation(this@WeatherDetailsActivity)
                        val fresh = OpenMeteoClient.fetchHourly(resolved.city, resolved.lat, resolved.lon)
                        weatherData = fresh
                        val manager = GlanceAppWidgetManager(this@WeatherDetailsActivity)
                        manager.getGlanceIds(PixelWeatherWidget::class.java).forEach { id ->
                            updateAppWidgetState(this@WeatherDetailsActivity, id) { prefs ->
                                prefs[KEY_WEATHER_JSON] = fresh.toJson()
                                prefs[KEY_FRAME] = ((prefs[KEY_FRAME] ?: 0) + 1) % 8
                            }
                        }
                        PixelWeatherWidget().updateAll(this@WeatherDetailsActivity)
                    }
                    delay((1_000L - (System.currentTimeMillis() - refreshStart)).coerceAtLeast(0L))
                    isRefreshing = false
                }
            }

            WeatherDetailsScreen(
                data = weatherData,
                useFahrenheit = useFahrenheit,
                sceneTheme = sceneTheme,
                favorites = favorites,
                isGpsMode = isGpsMode,
                isRefreshing = isRefreshing,
                onSelectCity = { loc -> loadCityWeather(loc) },
                onRefresh = {
                    scope.launch {
                        isRefreshing = true
                        val refreshStart = System.currentTimeMillis()
                        runCatching {
                            val loc = LocationProvider.resolveLocation(this@WeatherDetailsActivity)
                            val fresh = OpenMeteoClient.fetchHourly(loc.city, loc.lat, loc.lon)
                            weatherData = fresh
                            val manager = GlanceAppWidgetManager(this@WeatherDetailsActivity)
                            manager.getGlanceIds(PixelWeatherWidget::class.java).forEach { id ->
                                updateAppWidgetState(this@WeatherDetailsActivity, id) { prefs ->
                                    prefs[KEY_WEATHER_JSON] = fresh.toJson()
                                    prefs[KEY_FRAME] = ((prefs[KEY_FRAME] ?: 0) + 1) % 8
                                }
                            }
                            PixelWeatherWidget().updateAll(this@WeatherDetailsActivity)
                        }
                        delay((1_000L - (System.currentTimeMillis() - refreshStart)).coerceAtLeast(0L))
                        isRefreshing = false
                    }
                },
                onOpenConfig = {
                    startActivity(Intent(this@WeatherDetailsActivity, WidgetConfigActivity::class.java))
                }
            )
        }
    }
}

@Composable
private fun WeatherDetailsScreen(
    data: WidgetWeatherData,
    useFahrenheit: Boolean,
    sceneTheme: SceneTheme,
    favorites: List<ResolvedLocation>,
    isGpsMode: Boolean,
    isRefreshing: Boolean,
    onSelectCity: (ResolvedLocation?) -> Unit,
    onRefresh: () -> Unit,
    onOpenConfig: () -> Unit
) {
    var isDeskMode by remember { mutableStateOf(false) }
    var selectedHour by remember(data.selectedHour) { mutableIntStateOf(data.selectedHour) }
    val active = data.hours.getOrElse(selectedHour.coerceIn(0, 23)) { data.activeHour }
    val palette = PixelPalettes.forState(active.state)

    var frame by remember { mutableIntStateOf(0) }
    var nowClock by remember { mutableStateOf(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))) }
    LaunchedEffect(isRefreshing) {
        while (true) {
            // Speed up the scene while refreshing so it "feels" like it is updating
            delay(if (isRefreshing) 45L else 100L)
            frame = (frame + 1) % 24
            if (frame % 20 == 0) {
                nowClock = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
            }
        }
    }

    val displayTemp = WidgetWeatherData.formatTemp(active.tempC, useFahrenheit)
    var previousTemp by remember { mutableIntStateOf(displayTemp) }
    var targetTemp by remember { mutableIntStateOf(displayTemp) }
    val rollAnim = remember { Animatable(1f) }

    LaunchedEffect(displayTemp) {
        if (displayTemp != targetTemp) {
            previousTemp = targetTemp
            targetTemp = displayTemp
            rollAnim.snapTo(0f)
            rollAnim.animateTo(1f, animationSpec = tween(durationMillis = 420))
        }
    }

    val feelsTemp = WidgetWeatherData.formatTemp(active.feelsLikeC, useFahrenheit)
    val tempBmp = remember(previousTemp, targetTemp, rollAnim.value) {
        PixelTextRenderer.renderAnimatedTemperature(
            fromTemp = previousTemp,
            toTemp = targetTemp,
            progress = rollAnim.value,
            pixelScale = 14
        ).asImageBitmap()
    }
    val markerBmp = remember(active.markerIcon) {
        PixelTextRenderer.renderMarkerIcon(active.markerIcon, pixelScale = 3).asImageBitmap()
    }
    val minT = data.hours.minOf { it.tempC }
    val maxT = data.hours.maxOf { it.tempC }.coerceAtLeast(minT + 1)

    val bgDark = Color(0xFF111322)
    val cardDark = Color(0xFF1B1F36)
    val surfaceDark = Color(0xFF232845)
    val cream = Color(0xFFFFF4E6)
    val muted = Color(0xFF8C94B8)
    val accent = Color(0xFFFF9E75)
    val unitSuffix = if (useFahrenheit) "°F" else "°C"

    if (isDeskMode) {
        val deskScene = remember(active.state, sceneTheme, frame, data.city) {
            PixelSceneRenderer.render(
                active.state,
                frame = frame,
                theme = sceneTheme,
                cityName = data.city,
                highRes = true
            ).asImageBitmap()
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(palette.panelBg))
                .clickable { isDeskMode = false }
        ) {
            Image(
                bitmap = deskScene,
                contentDescription = active.state.label,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.None,
                modifier = Modifier.fillMaxSize()
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(28.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column {
                        Text(nowClock, color = cream, fontSize = 44.sp, fontWeight = FontWeight.Bold)
                        Text("${data.city} · ${active.state.label}", color = cream.copy(alpha = 0.9f), fontSize = 16.sp)
                    }
                    Image(
                        bitmap = tempBmp,
                        contentDescription = "$displayTemp°",
                        filterQuality = FilterQuality.None,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.height(78.dp)
                    )
                }
                Text(
                    text = AppStrings.deskExitHint,
                    color = cream.copy(alpha = 0.65f),
                    fontSize = 12.sp
                )
            }
        }
        return
    }

    val spinnerBmp = remember(frame, isRefreshing) {
        PixelTextRenderer.renderSpinnerIcon(frame / 2, pixelScale = 3).asImageBitmap()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgDark)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
    ) {
        // Big edge-to-edge pixel art hero (extends behind the status bar; swipe left/right to switch favorite cities)
        val cityTargets = remember(favorites) { listOf<ResolvedLocation?>(null) + favorites }
        val activeCityIdx = remember(isGpsMode, data.city, favorites) {
            if (isGpsMode || favorites.isEmpty()) 0
            else (favorites.indexOfFirst { it.city.equals(data.city, ignoreCase = true) } + 1)
                .coerceAtLeast(0)
        }
        var dragAccumulated by remember { mutableFloatStateOf(0f) }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(440.dp)
                .background(Color(palette.panelBg))
                .pointerInput(cityTargets, activeCityIdx, isRefreshing) {
                    if (cityTargets.size <= 1) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccumulated = 0f },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            dragAccumulated += dragAmount
                        },
                        onDragEnd = {
                            if (isRefreshing) return@detectHorizontalDragGestures
                            if (dragAccumulated < -70f) {
                                val next = (activeCityIdx + 1) % cityTargets.size
                                onSelectCity(cityTargets[next])
                            } else if (dragAccumulated > 70f) {
                                val prev = (activeCityIdx - 1 + cityTargets.size) % cityTargets.size
                                onSelectCity(cityTargets[prev])
                            }
                            dragAccumulated = 0f
                        }
                    )
                }
        ) {
            Crossfade(
                targetState = active.state,
                animationSpec = tween(durationMillis = 350),
                label = "heroCrossfade"
            ) { state ->
                val sceneBmp = remember(state, sceneTheme, frame, data.city) {
                    PixelSceneRenderer.render(
                        state,
                        frame = frame,
                        theme = sceneTheme,
                        cityName = data.city,
                        highRes = true
                    ).asImageBitmap()
                }
                Image(
                    bitmap = sceneBmp,
                    contentDescription = state.label,
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.None,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Soft top scrim so the status bar and title stay legible
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .background(Brush.verticalGradient(listOf(Color(0x8C000000), Color.Transparent)))
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(data.city, color = cream, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (isRefreshing) AppStrings.updating else active.state.label,
                        color = cream,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text("${active.formattedHour()} · $unitSuffix", color = cream.copy(alpha = 0.8f), fontSize = 12.sp)
                }
                Image(
                    bitmap = tempBmp,
                    contentDescription = "$displayTemp°",
                    filterQuality = FilterQuality.None,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.height(104.dp)
                )
            }

            if (isRefreshing) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x99000000))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Image(
                        bitmap = spinnerBmp,
                        contentDescription = null,
                        filterQuality = FilterQuality.None,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(AppStrings.updatingWeather, color = cream, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            // Bottom fade into the page background
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(40.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, bgDark)))
            )

            // City pager dots (visible when favorites exist)
            if (cityTargets.size > 1) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    cityTargets.forEachIndexed { idx, _ ->
                        val isActive = idx == activeCityIdx
                        Box(
                            modifier = Modifier
                                .size(if (isActive) 8.dp else 6.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (isActive) cream else cream.copy(alpha = 0.45f))
                        )
                    }
                }
            }
        }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Action buttons, now below the image
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(surfaceDark)
                    .clickable { isDeskMode = true }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(AppStrings.deskBtn, color = cream, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.18f))
                    .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                    .clickable(enabled = !isRefreshing, onClick = onRefresh)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isRefreshing) {
                        Image(
                            bitmap = spinnerBmp,
                            contentDescription = null,
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        if (isRefreshing) AppStrings.updatingShort else AppStrings.refreshBtn,
                        color = accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(surfaceDark)
                    .clickable(onClick = onOpenConfig)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(AppStrings.settingsBtn, color = cream, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        val updated = if (data.updatedAtLabel.isNotBlank()) AppStrings.updatedAt(data.updatedAtLabel) else ""
        Text(
            listOf(sceneTheme.label, updated).filter { it.isNotBlank() }.joinToString(" · "),
            color = muted,
            fontSize = 12.sp
        )

        // Favorite cities switcher
        if (favorites.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(surfaceDark)
                        .clickable { onSelectCity(null) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("GPS", color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                favorites.forEach { fav ->
                    val isCurrent = fav.city.equals(data.city, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isCurrent) accent.copy(alpha = 0.2f) else surfaceDark)
                            .border(
                                width = 1.dp,
                                color = if (isCurrent) accent else Color.Transparent,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onSelectCity(fav) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            fav.city,
                            color = if (isCurrent) accent else cream,
                            fontSize = 12.sp,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        val smartAlert = data.smartAlert()
        if (smartAlert != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF2B2418))
                    .border(1.dp, Color(0xFFFFE066).copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(
                    text = AppStrings.upcomingAlert(smartAlert),
                    color = Color(0xFFFFE066),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Interactive 24h bar chart (scene now lives in the hero above)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(palette.panelBg))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(palette.panelBg))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(active.formattedHour(), color = cream, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(6.dp))
                    Image(
                        bitmap = markerBmp,
                        contentDescription = null,
                        filterQuality = FilterQuality.None,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
                var chartWidthPx by remember { mutableIntStateOf(1) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .onGloballyPositioned { coords ->
                            chartWidthPx = coords.size.width.coerceAtLeast(1)
                        }
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                val ratio = (change.position.x / chartWidthPx.toFloat()).coerceIn(0f, 0.999f)
                                selectedHour = (ratio * 24f).toInt().coerceIn(0, 23)
                            }
                        },
                    verticalAlignment = Alignment.Bottom
                ) {
                    data.hours.forEach { h ->
                        val ratio = (h.tempC - minT).toFloat() / (maxT - minT).toFloat()
                        val barColor = when {
                            h.hour == selectedHour -> Color(palette.barSelected)
                            h.hour < data.currentHour -> Color(palette.barPast)
                            else -> Color(palette.barFuture)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(horizontal = 1.5.dp)
                                .clickable { selectedHour = h.hour },
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(0.22f + ratio * 0.78f)
                                    .background(barColor, RoundedCornerShape(2.dp))
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("12 am", "6 am", "Noon", "6 pm").forEach { lbl ->
                        Text(lbl, color = cream.copy(alpha = 0.8f), fontSize = 10.sp, modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // Extra weather metrics grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricCard(AppStrings.feelsLikeTitle, "$feelsTemp$unitSuffix", Modifier.weight(1f), cardDark, cream, muted)
            MetricCard(AppStrings.humidityTitle, "${active.humidity}%", Modifier.weight(1f), cardDark, cream, muted)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricCard(AppStrings.rainProbTitle, "${active.precipProb}%", Modifier.weight(1f), cardDark, cream, muted)
            MetricCard(AppStrings.windTitle, "${active.windKmh} km/h", Modifier.weight(1f), cardDark, cream, muted)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricCard(AppStrings.uvTitle, WidgetWeatherData.uvLabel(active.uvIndex), Modifier.weight(1f), cardDark, cream, muted)
            MetricCard(AppStrings.aqiTitle, WidgetWeatherData.aqiLabel(active.aqi), Modifier.weight(1f), cardDark, cream, muted)
        }

        // 24h horizontal forecast
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(cardDark)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(AppStrings.next24hTitle, color = cream, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                data.hours.forEach { h ->
                    val iconBmp = remember(h.markerIcon) {
                        PixelTextRenderer.renderMarkerIcon(h.markerIcon, pixelScale = 3).asImageBitmap()
                    }
                    val hTemp = WidgetWeatherData.formatTemp(h.tempC, useFahrenheit)
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (h.hour == data.currentHour) surfaceDark else Color.Transparent)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(h.formattedHour(), color = muted, fontSize = 11.sp)
                        Image(bitmap = iconBmp, contentDescription = null, filterQuality = FilterQuality.None, modifier = Modifier.size(16.dp))
                        Text("${hTemp}°", color = cream, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("${h.precipProb}%", color = accent, fontSize = 10.sp)
                    }
                }
            }
        }

        // 5-day extended forecast
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(cardDark)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(AppStrings.fiveDayForecastTitle, color = cream, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            data.daily.forEachIndexed { idx, day ->
                val icon = when (day.state) {
                    WeatherState.THUNDERSTORM -> MarkerIcon.STORM
                    WeatherState.SNOW -> MarkerIcon.SNOW
                    WeatherState.RAIN -> MarkerIcon.RAIN
                    WeatherState.CLOUDY_WINDY -> MarkerIcon.CLOUD
                    else -> MarkerIcon.SUN
                }
                val iconBmp = remember(icon) {
                    PixelTextRenderer.renderMarkerIcon(icon, pixelScale = 3).asImageBitmap()
                }
                val minD = WidgetWeatherData.formatTemp(day.minTempC, useFahrenheit)
                val maxD = WidgetWeatherData.formatTemp(day.maxTempC, useFahrenheit)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(day.dayLabel, color = cream, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(56.dp))
                    Image(bitmap = iconBmp, contentDescription = day.state.label, filterQuality = FilterQuality.None, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(day.state.label, color = muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Text("${day.precipProb}%", color = accent, fontSize = 12.sp, modifier = Modifier.padding(end = 12.dp))
                    Text("${maxD}° / ${minD}°", color = cream, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                if (idx < data.daily.lastIndex) {
                    HorizontalDivider(color = Color(0xFF2B3154), thickness = 1.dp)
                }
            }
        }
    }
    }
}

@Composable
private fun MetricCard(
    title: String,
    value: String,
    modifier: Modifier,
    cardColor: Color,
    cream: Color,
    muted: Color
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(cardColor)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, color = muted, fontSize = 12.sp)
        Text(value, color = cream, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}
