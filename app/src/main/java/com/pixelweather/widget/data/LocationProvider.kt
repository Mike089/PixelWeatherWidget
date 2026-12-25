package com.pixelweather.widget.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.pixelweather.widget.util.AppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.coroutines.resume

data class ResolvedLocation(
    val city: String,
    val lat: Double,
    val lon: Double
)

object LocationProvider {
    private const val PREFS_NAME = "pixel_weather_location_cache"
    private const val KEY_CITY = "last_city"
    private const val KEY_LAT = "last_lat"
    private const val KEY_LON = "last_lon"

    private const val KEY_USE_MANUAL = "use_manual_city"
    private const val KEY_MANUAL_CITY = "manual_city"
    private const val KEY_MANUAL_LAT = "manual_lat"
    private const val KEY_MANUAL_LON = "manual_lon"
    private const val KEY_FAVORITES_JSON = "favorite_cities_json"

    private val DEFAULT_LOCATION = ResolvedLocation(
        city = "Uruapan",
        lat = 19.4112,
        lon = -102.0564
    )

    fun saveManualCity(context: Context, city: String, lat: Double, lon: Double) {
        addFavorite(context, ResolvedLocation(city, lat, lon))
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_USE_MANUAL, true)
            .putString(KEY_MANUAL_CITY, city)
            .putString(KEY_MANUAL_LAT, lat.toString())
            .putString(KEY_MANUAL_LON, lon.toString())
            .apply()
    }

    fun getFavorites(context: Context): List<ResolvedLocation> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_FAVORITES_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                ResolvedLocation(
                    city = obj.getString("city"),
                    lat = obj.getDouble("lat"),
                    lon = obj.getDouble("lon")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun addFavorite(context: Context, loc: ResolvedLocation) {
        val current = getFavorites(context).toMutableList()
        if (current.none { it.city.equals(loc.city, ignoreCase = true) }) {
            current.add(loc)
            saveFavoritesList(context, current.take(6))
        }
    }

    fun removeFavorite(context: Context, city: String) {
        val updated = getFavorites(context).filterNot { it.city.equals(city, ignoreCase = true) }
        saveFavoritesList(context, updated)
    }

    fun cycleNextFavorite(context: Context): ResolvedLocation? {
        val favs = getFavorites(context)
        if (favs.isEmpty()) return null
        val current = getManualCity(context)
        val next = if (current == null) {
            favs.first()
        } else {
            val idx = favs.indexOfFirst { it.city.equals(current.city, ignoreCase = true) }
            if (idx == -1 || idx + 1 >= favs.size) {
                favs.first()
            } else {
                favs[idx + 1]
            }
        }
        saveManualCity(context, next.city, next.lat, next.lon)
        return next
    }

    private fun saveFavoritesList(context: Context, list: List<ResolvedLocation>) {
        val arr = JSONArray().apply {
            list.forEach { loc ->
                put(JSONObject().apply {
                    put("city", loc.city)
                    put("lat", loc.lat)
                    put("lon", loc.lon)
                })
            }
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FAVORITES_JSON, arr.toString())
            .apply()
    }

    fun clearManualCity(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_USE_MANUAL, false)
            .apply()
    }

    fun getManualCity(context: Context): ResolvedLocation? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_USE_MANUAL, false)) return null
        val city = prefs.getString(KEY_MANUAL_CITY, null) ?: return null
        val lat = prefs.getString(KEY_MANUAL_LAT, null)?.toDoubleOrNull() ?: return null
        val lon = prefs.getString(KEY_MANUAL_LON, null)?.toDoubleOrNull() ?: return null
        return ResolvedLocation(city, lat, lon)
    }

    suspend fun resolveLocation(context: Context): ResolvedLocation {
        getManualCity(context)?.let { return it }

        if (!hasLocationPermission(context)) {
            return getCachedLocation(context) ?: DEFAULT_LOCATION
        }

        val location = fetchBestLocation(context)
            ?: return getCachedLocation(context) ?: DEFAULT_LOCATION

        val city = reverseGeocodeCity(context, location.latitude, location.longitude)
            ?: getCachedLocation(context)?.city
            ?: AppStrings.yourLocation

        val resolved = ResolvedLocation(
            city = city,
            lat = location.latitude,
            lon = location.longitude
        )
        saveCachedLocation(context, resolved)
        return resolved
    }

    private fun hasLocationPermission(context: Context): Boolean {
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return coarse || fine
    }

    @SuppressLint("MissingPermission")
    private suspend fun fetchBestLocation(context: Context): Location? {
        val client = LocationServices.getFusedLocationProviderClient(context)

        val fresh = withTimeoutOrNull(8_000L) {
            val cts = CancellationTokenSource()
            try {
                client.getCurrentLocation(
                    Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                    cts.token
                ).await()
            } catch (_: Exception) {
                null
            } finally {
                cts.cancel()
            }
        }
        if (fresh != null) return fresh

        return try {
            client.lastLocation.await()
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun reverseGeocodeCity(
        context: Context,
        lat: Double,
        lon: Double
    ): String? = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext null
        val geocoder = Geocoder(context, Locale.getDefault())

        val address: Address? = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(lat, lon, 1) { addresses ->
                        if (cont.isActive) cont.resume(addresses.firstOrNull())
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
            }
        } catch (_: Exception) {
            null
        }

        address?.locality
            ?: address?.subAdminArea
            ?: address?.adminArea
    }

    private fun saveCachedLocation(context: Context, loc: ResolvedLocation) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CITY, loc.city)
            .putString(KEY_LAT, loc.lat.toString())
            .putString(KEY_LON, loc.lon.toString())
            .apply()
    }

    private fun getCachedLocation(context: Context): ResolvedLocation? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val city = prefs.getString(KEY_CITY, null) ?: return null
        val lat = prefs.getString(KEY_LAT, null)?.toDoubleOrNull() ?: return null
        val lon = prefs.getString(KEY_LON, null)?.toDoubleOrNull() ?: return null
        return ResolvedLocation(city, lat, lon)
    }
}
