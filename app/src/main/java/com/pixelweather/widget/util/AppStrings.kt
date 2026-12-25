package com.pixelweather.widget.util

import com.pixelweather.widget.data.CityLandmark
import com.pixelweather.widget.data.SceneTheme
import com.pixelweather.widget.data.WeatherState
import java.util.Locale

object AppStrings {
    val isSpanish: Boolean
        get() = Locale.getDefault().language.equals("es", ignoreCase = true)

    fun apiLanguage(): String = Locale.getDefault().language.takeIf { it.isNotBlank() } ?: "en"

    fun weatherState(state: WeatherState): String = if (isSpanish) {
        when (state) {
            WeatherState.DAWN_FOG -> "Amanecer con niebla"
            WeatherState.SUNNY -> "Soleado"
            WeatherState.CLOUDY_WINDY -> "Nublado y ventoso"
            WeatherState.RAIN -> "Lluvia"
            WeatherState.THUNDERSTORM -> "Tormenta eléctrica"
            WeatherState.SNOW -> "Nieve"
            WeatherState.SUNSET -> "Atardecer"
            WeatherState.CLEAR_NIGHT -> "Noche despejada"
        }
    } else {
        when (state) {
            WeatherState.DAWN_FOG -> "Dawn fog"
            WeatherState.SUNNY -> "Sunny"
            WeatherState.CLOUDY_WINDY -> "Cloudy & windy"
            WeatherState.RAIN -> "Rain"
            WeatherState.THUNDERSTORM -> "Thunderstorm"
            WeatherState.SNOW -> "Snow"
            WeatherState.SUNSET -> "Sunset"
            WeatherState.CLEAR_NIGHT -> "Clear night"
        }
    }

    fun sceneTheme(theme: SceneTheme): String = if (isSpanish) {
        when (theme) {
            SceneTheme.LANDMARK -> "Lugar icónico"
            SceneTheme.COAST -> "Costa y Faro"
            SceneTheme.MOUNTAIN -> "Montaña"
            SceneTheme.CITY -> "Ciudad"
        }
    } else {
        when (theme) {
            SceneTheme.LANDMARK -> "Landmark"
            SceneTheme.COAST -> "Coast & Lighthouse"
            SceneTheme.MOUNTAIN -> "Mountain"
            SceneTheme.CITY -> "City"
        }
    }

    fun landmark(landmark: CityLandmark): String = if (isSpanish) {
        when (landmark) {
            CityLandmark.CDMX_ANGEL -> "Ángel de la Independencia"
            CityLandmark.MORELIA_AQUEDUCT -> "Acueducto de Morelia"
            CityLandmark.PARICUTIN_VOLCANO -> "Volcán Paricutín"
            CityLandmark.CHICHEN_ITZA -> "Pirámide Maya"
            CityLandmark.PARIS_EIFFEL -> "Torre Eiffel"
            CityLandmark.NYC_LIBERTY -> "Estatua de la Libertad"
            CityLandmark.LONDON_BIG_BEN -> "Big Ben"
            CityLandmark.TOKYO_FUJI -> "Monte Fuji y Pagoda"
            CityLandmark.ROME_COLOSSEUM -> "Coliseo Romano"
            CityLandmark.MADRID_PUERTA -> "Puerta de Alcalá"
            CityLandmark.RIO_CHRIST -> "Cristo Redentor"
        }
    } else {
        when (landmark) {
            CityLandmark.CDMX_ANGEL -> "Angel of Independence"
            CityLandmark.MORELIA_AQUEDUCT -> "Morelia Aqueduct"
            CityLandmark.PARICUTIN_VOLCANO -> "Paricutín Volcano"
            CityLandmark.CHICHEN_ITZA -> "Mayan Pyramid"
            CityLandmark.PARIS_EIFFEL -> "Eiffel Tower"
            CityLandmark.NYC_LIBERTY -> "Statue of Liberty"
            CityLandmark.LONDON_BIG_BEN -> "Big Ben"
            CityLandmark.TOKYO_FUJI -> "Mt. Fuji & Pagoda"
            CityLandmark.ROME_COLOSSEUM -> "Roman Colosseum"
            CityLandmark.MADRID_PUERTA -> "Puerta de Alcalá"
            CityLandmark.RIO_CHRIST -> "Christ the Redeemer"
        }
    }

    fun todayLabel(): String = if (isSpanish) "Hoy" else "Today"
    fun dayFallback(index: Int): String = if (isSpanish) "D+$index" else "D+$index"

    fun alertStorm(hour: String): String = if (isSpanish) "Tormenta ~$hour" else "Storm ~$hour"
    fun alertRain(hour: String): String = if (isSpanish) "Lluvia ~$hour" else "Rain ~$hour"
    fun alertSnow(hour: String): String = if (isSpanish) "Nieve ~$hour" else "Snow ~$hour"
    fun alertWind(hour: String): String = if (isSpanish) "Viento ~$hour" else "Wind ~$hour"

    fun uvLabel(uv: Int): String = if (isSpanish) {
        when {
            uv <= 2 -> "$uv · Bajo"
            uv <= 5 -> "$uv · Moderado"
            uv <= 7 -> "$uv · Alto"
            uv <= 10 -> "$uv · Muy alto"
            else -> "$uv · Extremo"
        }
    } else {
        when {
            uv <= 2 -> "$uv · Low"
            uv <= 5 -> "$uv · Moderate"
            uv <= 7 -> "$uv · High"
            uv <= 10 -> "$uv · Very high"
            else -> "$uv · Extreme"
        }
    }

    fun aqiLabel(aqi: Int): String = if (isSpanish) {
        when {
            aqi <= 50 -> "$aqi · Buena"
            aqi <= 100 -> "$aqi · Moderada"
            aqi <= 150 -> "$aqi · Dañina (sens.)"
            else -> "$aqi · Mala"
        }
    } else {
        when {
            aqi <= 50 -> "$aqi · Good"
            aqi <= 100 -> "$aqi · Moderate"
            aqi <= 150 -> "$aqi · Sensitive"
            else -> "$aqi · Poor"
        }
    }

    // Widget strings
    val updating: String get() = if (isSpanish) "Actualizando…" else "Updating…"
    val updatingShort: String get() = if (isSpanish) "Actualizando" else "Updating"
    val updatingWeather: String get() = if (isSpanish) "Actualizando clima…" else "Updating weather…"
    val refreshDesc: String get() = if (isSpanish) "Actualizar" else "Refresh"
    val refreshWeatherDesc: String get() = if (isSpanish) "Actualizar clima" else "Refresh weather"
    val fiveDaysTitle: String get() = if (isSpanish) "5 Días" else "5 Days"
    val view24h: String get() = if (isSpanish) "Ver 24h" else "24h"
    val fiveDaysBtn: String get() = if (isSpanish) "5 días" else "5 days"
    val noonLabel: String get() = if (isSpanish) "Noon" else "Noon"
    val yourLocation: String get() = if (isSpanish) "Tu ubicación" else "Your location"

    fun feelsShort(temp: Int): String = if (isSpanish) "ST ${temp}°" else "FL ${temp}°"
    fun wideMetrics(feels: Int, humidity: Int, precip: Int, wind: Int): String =
        if (isSpanish) "ST ${feels}° · Hum $humidity% · Lluvia $precip% · $wind km/h"
        else "FL ${feels}° · Hum $humidity% · Rain $precip% · $wind km/h"

    // Details screen strings
    val deskExitHint: String
        get() = if (isSpanish) "Toca la pantalla para salir del modo escritorio"
        else "Tap anywhere to exit desk mode"
    val deskBtn: String get() = if (isSpanish) "⛶ Escritorio" else "⛶ Desk"
    val refreshBtn: String get() = if (isSpanish) "Actualizar" else "Refresh"
    val settingsBtn: String get() = if (isSpanish) "Ajustes" else "Settings"
    fun updatedAt(time: String): String = if (isSpanish) "Actualizado $time" else "Updated $time"
    fun upcomingAlert(alert: String): String =
        if (isSpanish) "Aviso próximo: $alert" else "Upcoming alert: $alert"
    val feelsLikeTitle: String get() = if (isSpanish) "Sensación" else "Feels like"
    val humidityTitle: String get() = if (isSpanish) "Humedad" else "Humidity"
    val rainProbTitle: String get() = if (isSpanish) "Prob. lluvia" else "Rain chance"
    val windTitle: String get() = if (isSpanish) "Viento" else "Wind"
    val uvTitle: String get() = if (isSpanish) "Índice UV" else "UV Index"
    val aqiTitle: String get() = if (isSpanish) "Calidad aire" else "Air quality"
    val next24hTitle: String get() = if (isSpanish) "Próximas 24 horas" else "Next 24 hours"
    val fiveDayForecastTitle: String get() = if (isSpanish) "Pronóstico de 5 días" else "5-day forecast"

    // Config screen strings
    val configTitle: String get() = if (isSpanish) "Configurar Pixel Weather" else "Configure Pixel Weather"
    val cityTitle: String get() = if (isSpanish) "Ciudad" else "City"
    val gpsActive: String get() = if (isSpanish) "Modo: GPS automático" else "Mode: Auto GPS"
    val useGps: String get() = if (isSpanish) "Usar GPS" else "Use GPS"
    val autoLocationGps: String get() = if (isSpanish) "Ubicación automática (GPS)" else "Automatic location (GPS)"
    val searchCityHint: String
        get() = if (isSpanish) "Buscar ciudad (ej. Morelia, Madrid...)" else "Search city (e.g. London, Tokyo...)"
    val favoriteCitiesHint: String
        get() = if (isSpanish) "Ciudades favoritas (toca el nombre en el widget para alternar)"
        else "Favorite cities (tap city name on widget to cycle)"
    val tempUnitTitle: String get() = if (isSpanish) "Unidad de temperatura" else "Temperature unit"
    val sceneThemeTitle: String get() = if (isSpanish) "Escena pixel art" else "Pixel art scene"
    val saveAndUpdate: String
        get() = if (isSpanish) "Guardar y actualizar widget" else "Save & update widget"
}
