package com.pixelweather.widget.data

import com.pixelweather.widget.util.AppStrings
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

enum class Season(val label: String) {
    SPRING("Primavera"),
    SUMMER("Verano"),
    AUTUMN("Otoño"),
    WINTER("Invierno");

    companion object {
        fun current(lat: Double = 20.0): Season {
            val month = LocalDate.now().monthValue
            val north = when (month) {
                3, 4, 5 -> SPRING
                6, 7, 8 -> SUMMER
                9, 10, 11 -> AUTUMN
                else -> WINTER
            }
            if (lat >= 0.0) return north
            return when (north) {
                SPRING -> AUTUMN
                SUMMER -> WINTER
                AUTUMN -> SPRING
                WINTER -> SUMMER
            }
        }
    }
}

enum class SceneTheme(val id: String) {
    LANDMARK("landmark"),
    COAST("coast"),
    MOUNTAIN("mountain"),
    CITY("city");

    val label: String
        get() = AppStrings.sceneTheme(this)

    companion object {
        fun fromId(id: String?): SceneTheme =
            entries.firstOrNull { it.id == id } ?: LANDMARK
    }
}

enum class CityLandmark {
    CDMX_ANGEL,
    MORELIA_AQUEDUCT,
    PARICUTIN_VOLCANO,
    CHICHEN_ITZA,
    PARIS_EIFFEL,
    NYC_LIBERTY,
    LONDON_BIG_BEN,
    TOKYO_FUJI,
    ROME_COLOSSEUM,
    MADRID_PUERTA,
    RIO_CHRIST;

    val label: String
        get() = AppStrings.landmark(this)

    companion object {
        private val combiningMarks = Regex("\\p{InCombiningDiacriticalMarks}+")

        fun fromCity(city: String): CityLandmark? {
            val norm = Normalizer.normalize(city.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
                .replace(combiningMarks, "")
            return when {
                "mexico" in norm || "cdmx" in norm -> CDMX_ANGEL
                "morelia" in norm -> MORELIA_AQUEDUCT
                "uruapan" in norm || "paricutin" in norm -> PARICUTIN_VOLCANO
                "cancun" in norm || "merida" in norm || "chichen" in norm || "tulum" in norm -> CHICHEN_ITZA
                "paris" in norm -> PARIS_EIFFEL
                "new york" in norm || "nueva york" in norm || "manhattan" in norm -> NYC_LIBERTY
                "london" in norm || "londres" in norm -> LONDON_BIG_BEN
                "tokyo" in norm || "tokio" in norm || "kyoto" in norm || "kioto" in norm -> TOKYO_FUJI
                "rome" in norm || "roma" in norm -> ROME_COLOSSEUM
                "madrid" in norm -> MADRID_PUERTA
                "rio" in norm -> RIO_CHRIST
                else -> null
            }
        }
    }
}

enum class WeatherState {
    DAWN_FOG,
    SUNNY,
    CLOUDY_WINDY,
    RAIN,
    THUNDERSTORM,
    SNOW,
    SUNSET,
    CLEAR_NIGHT;

    val label: String
        get() = AppStrings.weatherState(this)

    companion object {
        fun fromWmoAndHour(wmoCode: Int, hour: Int, windKmh: Int = 0): WeatherState {
            return when {
                wmoCode in 95..99 -> THUNDERSTORM
                wmoCode in 71..77 || wmoCode in 85..86 -> SNOW
                wmoCode in 51..67 || wmoCode in 80..82 -> RAIN
                wmoCode in 2..3 || wmoCode in 45..48 || windKmh >= 28 -> {
                    when (hour) {
                        in 5..7 -> DAWN_FOG
                        in 18..20 -> SUNSET
                        else -> CLOUDY_WINDY
                    }
                }
                else -> when (hour) {
                    in 5..7 -> DAWN_FOG
                    in 8..17 -> SUNNY
                    in 18..20 -> SUNSET
                    else -> CLEAR_NIGHT
                }
            }
        }
    }
}

enum class MarkerIcon { SUN, CLOUD, RAIN, STORM, SNOW, MOON }

data class HourlyWeather(
    val hour: Int,
    val tempC: Int,
    val state: WeatherState,
    val feelsLikeC: Int = tempC,
    val humidity: Int = 55,
    val precipProb: Int = 0,
    val windKmh: Int = 8,
    val uvIndex: Int = 3,
    val aqi: Int = 25
) {
    val markerIcon: MarkerIcon
        get() = when (state) {
            WeatherState.THUNDERSTORM -> MarkerIcon.STORM
            WeatherState.SNOW -> MarkerIcon.SNOW
            WeatherState.RAIN -> MarkerIcon.RAIN
            WeatherState.CLOUDY_WINDY -> MarkerIcon.CLOUD
            WeatherState.CLEAR_NIGHT -> MarkerIcon.MOON
            else -> MarkerIcon.SUN
        }

    fun formattedHour(): String = when (hour) {
        0 -> "12 am"
        12 -> "12 pm"
        in 1..11 -> "$hour am"
        else -> "${hour - 12} pm"
    }
}

data class DailyWeather(
    val dateIso: String,
    val dayLabel: String,
    val minTempC: Int,
    val maxTempC: Int,
    val precipProb: Int,
    val state: WeatherState
)

data class WidgetWeatherData(
    val city: String,
    val currentHour: Int,
    val selectedHour: Int,
    val hours: List<HourlyWeather>,
    val daily: List<DailyWeather> = emptyList(),
    val updatedAtLabel: String = ""
) {
    val activeHour: HourlyWeather
        get() = hours.getOrElse(selectedHour.coerceIn(0, 23)) { hours.first() }

    fun smartAlert(): String? {
        val upcoming = hours.filter { it.hour >= currentHour }
        val storm = upcoming.firstOrNull { it.state == WeatherState.THUNDERSTORM }
        if (storm != null) return AppStrings.alertStorm(storm.formattedHour())
        val rain = upcoming.firstOrNull { it.state == WeatherState.RAIN || it.precipProb >= 65 }
        if (rain != null) return AppStrings.alertRain(rain.formattedHour())
        val snow = upcoming.firstOrNull { it.state == WeatherState.SNOW }
        if (snow != null) return AppStrings.alertSnow(snow.formattedHour())
        val wind = upcoming.firstOrNull { it.windKmh >= 35 }
        if (wind != null) return AppStrings.alertWind(wind.formattedHour())
        return null
    }

    fun toJson(): String = JSONObject().apply {
        put("city", city)
        put("currentHour", currentHour)
        put("selectedHour", selectedHour)
        put("updatedAtLabel", updatedAtLabel)
        put("hours", JSONArray().apply {
            hours.forEach { h ->
                put(JSONObject().apply {
                    put("hour", h.hour)
                    put("tempC", h.tempC)
                    put("state", h.state.name)
                    put("feelsLikeC", h.feelsLikeC)
                    put("humidity", h.humidity)
                    put("precipProb", h.precipProb)
                    put("windKmh", h.windKmh)
                    put("uvIndex", h.uvIndex)
                    put("aqi", h.aqi)
                })
            }
        })
        put("daily", JSONArray().apply {
            daily.forEach { d ->
                put(JSONObject().apply {
                    put("dateIso", d.dateIso)
                    put("dayLabel", d.dayLabel)
                    put("minTempC", d.minTempC)
                    put("maxTempC", d.maxTempC)
                    put("precipProb", d.precipProb)
                    put("state", d.state.name)
                })
            }
        })
    }.toString()

    companion object {
        fun formatTemp(tempC: Int, useFahrenheit: Boolean): Int =
            if (useFahrenheit) Math.round(tempC * 9.0 / 5.0 + 32.0).toInt() else tempC

        fun moonPhaseFraction(): Float {
            // Known new moon: 2000-01-06T18:14:00Z (947182440s)
            val synodicDays = 29.53058867
            val diffDays = (Instant.now().epochSecond - 947182440L) / 86400.0
            val phase = ((diffDays % synodicDays) + synodicDays) % synodicDays
            return (phase / synodicDays).toFloat()
        }

        fun uvLabel(uv: Int): String = AppStrings.uvLabel(uv)

        fun aqiLabel(aqi: Int): String = AppStrings.aqiLabel(aqi)

        fun fromJson(raw: String?): WidgetWeatherData {
            if (raw.isNullOrBlank()) return sampleData()
            return runCatching {
                val obj = JSONObject(raw)
                val arr = obj.getJSONArray("hours")
                val list = List(arr.length()) { i ->
                    val item = arr.getJSONObject(i)
                    val tempC = item.getInt("tempC")
                    HourlyWeather(
                        hour = item.getInt("hour"),
                        tempC = tempC,
                        state = runCatching {
                            WeatherState.valueOf(item.getString("state"))
                        }.getOrDefault(WeatherState.SUNNY),
                        feelsLikeC = item.optInt("feelsLikeC", tempC),
                        humidity = item.optInt("humidity", 55),
                        precipProb = item.optInt("precipProb", 0),
                        windKmh = item.optInt("windKmh", 8),
                        uvIndex = item.optInt("uvIndex", 3),
                        aqi = item.optInt("aqi", 25)
                    )
                }
                val dailyArr = obj.optJSONArray("daily")
                val dailyList = if (dailyArr != null) {
                    List(dailyArr.length()) { i ->
                        val d = dailyArr.getJSONObject(i)
                        DailyWeather(
                            dateIso = d.optString("dateIso", ""),
                            dayLabel = d.optString("dayLabel", "Día"),
                            minTempC = d.getInt("minTempC"),
                            maxTempC = d.getInt("maxTempC"),
                            precipProb = d.optInt("precipProb", 0),
                            state = runCatching {
                                WeatherState.valueOf(d.getString("state"))
                            }.getOrDefault(WeatherState.SUNNY)
                        )
                    }
                } else {
                    sampleDaily()
                }
                WidgetWeatherData(
                    city = obj.getString("city"),
                    currentHour = obj.getInt("currentHour"),
                    selectedHour = obj.getInt("selectedHour"),
                    hours = list,
                    daily = dailyList,
                    updatedAtLabel = obj.optString("updatedAtLabel", "")
                )
            }.getOrElse { sampleData() }
        }

        fun formatDayLabel(dateIso: String, index: Int): String {
            if (index == 0) return AppStrings.todayLabel()
            return runCatching {
                val date = LocalDate.parse(dateIso)
                date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                    .replace(".", "")
                    .replaceFirstChar { it.uppercase() }
            }.getOrElse { AppStrings.dayFallback(index) }
        }

        private fun sampleDaily(): List<DailyWeather> = listOf(
            DailyWeather("2026-01-01", "Hoy", 13, 27, 10, WeatherState.SUNNY),
            DailyWeather("2026-01-02", "Vie", 12, 24, 30, WeatherState.CLOUDY_WINDY),
            DailyWeather("2026-01-03", "Sáb", 11, 19, 80, WeatherState.RAIN),
            DailyWeather("2026-01-04", "Dom", 10, 18, 70, WeatherState.THUNDERSTORM),
            DailyWeather("2026-01-05", "Lun", 12, 23, 5, WeatherState.SUNNY)
        )

        fun sampleData(forcedState: WeatherState? = null, selectedHour: Int = 14): WidgetWeatherData {
            val temps = listOf(
                14, 13, 13, 12, 12, 13, 15, 17, 19, 21, 23, 25,
                26, 27, 27, 26, 25, 23, 21, 19, 18, 17, 16, 15
            )
            val hours = temps.mapIndexed { h, t ->
                val st = forcedState ?: when (h) {
                    in 5..7 -> WeatherState.DAWN_FOG
                    in 8..13 -> WeatherState.SUNNY
                    14 -> WeatherState.CLOUDY_WINDY
                    in 15..16 -> WeatherState.RAIN
                    17 -> WeatherState.THUNDERSTORM
                    in 18..20 -> WeatherState.SUNSET
                    else -> WeatherState.CLEAR_NIGHT
                }
                HourlyWeather(
                    hour = h,
                    tempC = t,
                    state = st,
                    feelsLikeC = t - 1,
                    humidity = if (st == WeatherState.RAIN || st == WeatherState.THUNDERSTORM) 84 else 52,
                    precipProb = when (st) {
                        WeatherState.THUNDERSTORM -> 90
                        WeatherState.RAIN -> 75
                        WeatherState.SNOW -> 70
                        WeatherState.CLOUDY_WINDY -> 25
                        else -> 5
                    },
                    windKmh = if (st == WeatherState.CLOUDY_WINDY || st == WeatherState.THUNDERSTORM) 32 else 11
                )
            }
            return WidgetWeatherData(
                city = "Faro Costa",
                currentHour = 14,
                selectedHour = selectedHour,
                hours = hours,
                daily = sampleDaily(),
                updatedAtLabel = "14:00"
            )
        }
    }
}
