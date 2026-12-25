package com.pixelweather.widget.ui

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.Preferences
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.appwidget.updateAll
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.lifecycle.lifecycleScope
import com.pixelweather.widget.data.*
import com.pixelweather.widget.ui.PixelWeatherWidget.Companion.KEY_SCENE_THEME
import com.pixelweather.widget.ui.PixelWeatherWidget.Companion.KEY_USE_FAHRENHEIT
import com.pixelweather.widget.util.AppStrings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class WidgetConfigActivity : ComponentActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        setContent {
            var initialFahrenheit by remember { mutableStateOf(false) }
            var initialSceneTheme by remember { mutableStateOf(SceneTheme.COAST) }

            LaunchedEffect(Unit) {
                val manager = GlanceAppWidgetManager(this@WidgetConfigActivity)
                val firstId = manager.getGlanceIds(PixelWeatherWidget::class.java).firstOrNull()
                if (firstId != null) {
                    val prefs: Preferences = getAppWidgetState(
                        this@WidgetConfigActivity,
                        PreferencesGlanceStateDefinition,
                        firstId
                    )
                    initialFahrenheit = prefs[KEY_USE_FAHRENHEIT] ?: false
                    initialSceneTheme = SceneTheme.fromId(prefs[KEY_SCENE_THEME])
                }
            }

            WidgetConfigScreen(
                initialCity = remember { LocationProvider.getManualCity(this) },
                initialUseFahrenheit = initialFahrenheit,
                initialSceneTheme = initialSceneTheme,
                onSaveAndFinish = { selectedCity, useFahrenheit, sceneTheme ->
                    saveAndFinish(selectedCity, useFahrenheit, sceneTheme)
                }
            )
        }
    }

    private fun saveAndFinish(
        selectedCity: ResolvedLocation?,
        useFahrenheit: Boolean,
        sceneTheme: SceneTheme
    ) {
        lifecycleScope.launch {
            if (selectedCity != null) {
                LocationProvider.saveManualCity(
                    this@WidgetConfigActivity,
                    selectedCity.city,
                    selectedCity.lat,
                    selectedCity.lon
                )
            } else {
                LocationProvider.clearManualCity(this@WidgetConfigActivity)
            }

            val manager = GlanceAppWidgetManager(this@WidgetConfigActivity)
            val glanceIds = manager.getGlanceIds(PixelWeatherWidget::class.java)
            glanceIds.forEach { id ->
                updateAppWidgetState(this@WidgetConfigActivity, id) { prefs ->
                    prefs[KEY_USE_FAHRENHEIT] = useFahrenheit
                    prefs[KEY_SCENE_THEME] = sceneTheme.id
                }
            }

            PixelWeatherWidget().updateAll(this@WidgetConfigActivity)
            WeatherSyncWorker.schedule(this@WidgetConfigActivity)
            WeatherSyncWorker.enqueueImmediate(this@WidgetConfigActivity)

            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                val resultValue = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                setResult(RESULT_OK, resultValue)
            }
            finish()
        }
    }
}

@Composable
private fun WidgetConfigScreen(
    initialCity: ResolvedLocation?,
    initialUseFahrenheit: Boolean,
    initialSceneTheme: SceneTheme,
    onSaveAndFinish: (selectedCity: ResolvedLocation?, useFahrenheit: Boolean, sceneTheme: SceneTheme) -> Unit
) {
    val context = LocalContext.current

    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<CitySearchResult>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }

    var selectedCity by remember { mutableStateOf(initialCity) }
    var favorites by remember { mutableStateOf(LocationProvider.getFavorites(context)) }
    var useFahrenheit by remember(initialUseFahrenheit) { mutableStateOf(initialUseFahrenheit) }
    var sceneTheme by remember(initialSceneTheme) { mutableStateOf(initialSceneTheme) }

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasLocationPermission = granted
        if (granted) {
            selectedCity = null
            searchQuery = ""
            searchResults = emptyList()
        }
    }

    LaunchedEffect(searchQuery) {
        val q = searchQuery.trim()
        if (q.length < 2) {
            searchResults = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        delay(350)
        searchResults = OpenMeteoGeocodingClient.searchCities(q)
        isSearching = false
    }

    val bgDark = Color(0xFF111322)
    val cardDark = Color(0xFF1B1F36)
    val surfaceDark = Color(0xFF232845)
    val cream = Color(0xFFFFF4E6)
    val accent = Color(0xFFFF9E75)
    val muted = Color(0xFF8C94B8)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgDark)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(cardDark)
                .verticalScroll(rememberScrollState())
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                text = AppStrings.configTitle,
                color = cream,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = AppStrings.cityTitle,
                        color = cream,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (selectedCity == null) AppStrings.gpsActive else AppStrings.useGps,
                        color = accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable {
                            if (hasLocationPermission) {
                                selectedCity = null
                                searchQuery = ""
                                searchResults = emptyList()
                            } else {
                                permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                            }
                        }
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(surfaceDark)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = selectedCity?.city ?: AppStrings.autoLocationGps,
                        color = cream,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(AppStrings.searchCityHint, color = muted, fontSize = 13.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = cream,
                        unfocusedTextColor = cream,
                        focusedBorderColor = accent,
                        unfocusedBorderColor = Color(0xFF32395C),
                        cursorColor = accent
                    ),
                    trailingIcon = {
                        if (isSearching) {
                            CircularProgressIndicator(
                                color = accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                if (searchResults.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(surfaceDark)
                    ) {
                        searchResults.forEachIndexed { index, result ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val loc = ResolvedLocation(
                                            city = result.name,
                                            lat = result.lat,
                                            lon = result.lon
                                        )
                                        selectedCity = loc
                                        LocationProvider.addFavorite(context, loc)
                                        favorites = LocationProvider.getFavorites(context)
                                        searchQuery = ""
                                        searchResults = emptyList()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = result.name,
                                    color = cream,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                val sub = result.subtitle()
                                if (sub.isNotBlank()) {
                                    Text(text = sub, color = muted, fontSize = 12.sp)
                                }
                            }
                            if (index < searchResults.lastIndex) {
                                HorizontalDivider(color = Color(0xFF2E3559), thickness = 1.dp)
                            }
                        }
                    }
                }
                if (favorites.isNotEmpty()) {
                    Text(
                        text = AppStrings.favoriteCitiesHint,
                        color = muted,
                        fontSize = 11.sp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        favorites.forEach { fav ->
                            val isSel = selectedCity?.city?.equals(fav.city, ignoreCase = true) == true
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSel) accent.copy(alpha = 0.2f) else surfaceDark)
                                    .border(
                                        1.dp,
                                        if (isSel) accent else Color(0xFF32395C),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable { selectedCity = fav }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    fav.city,
                                    color = if (isSel) accent else cream,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal
                                )
                                Text(
                                    "×",
                                    color = muted,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable {
                                        LocationProvider.removeFavorite(context, fav.city)
                                        favorites = LocationProvider.getFavorites(context)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = AppStrings.tempUnitTitle,
                    color = cream,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    UnitOptionChip(
                        label = "Celsius (°C)",
                        selected = !useFahrenheit,
                        accent = accent,
                        cream = cream,
                        modifier = Modifier.weight(1f),
                        onClick = { useFahrenheit = false }
                    )
                    UnitOptionChip(
                        label = "Fahrenheit (°F)",
                        selected = useFahrenheit,
                        accent = accent,
                        cream = cream,
                        modifier = Modifier.weight(1f),
                        onClick = { useFahrenheit = true }
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = AppStrings.sceneThemeTitle,
                    color = cream,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                SceneTheme.entries.chunked(2).forEach { rowThemes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowThemes.forEach { theme ->
                            UnitOptionChip(
                                label = theme.label,
                                selected = sceneTheme == theme,
                                accent = accent,
                                cream = cream,
                                modifier = Modifier.weight(1f),
                                onClick = { sceneTheme = theme }
                            )
                        }
                    }
                }
            }

            Button(
                onClick = { onSaveAndFinish(selectedCity, useFahrenheit, sceneTheme) },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = bgDark
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(AppStrings.saveAndUpdate, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun UnitOptionChip(
    label: String,
    selected: Boolean,
    accent: Color,
    cream: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val borderColor = if (selected) accent else Color(0xFF32395C)
    val bgColor = if (selected) accent.copy(alpha = 0.16f) else Color.Transparent

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(1.5.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) accent else cream,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}
