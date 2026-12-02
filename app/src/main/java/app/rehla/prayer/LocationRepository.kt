package app.rehla.prayer

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import app.rehla.data.prefs.SavedLocation
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

data class Place(val name: String, val detail: String, val latitude: Double, val longitude: Double)

/**
 * Device location without Google Play services: uses the platform LocationManager
 * (network provider first, then GPS) and the platform Geocoder for city search.
 * Coarse location is enough for prayer times.
 */
@Singleton
class LocationRepository @Inject constructor(@ApplicationContext private val context: Context) {

    private val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun isLocationEnabled(): Boolean = LocationManagerCompat.isLocationEnabled(lm)

    fun geocoderAvailable(): Boolean = Geocoder.isPresent()

    /** Current position, falling back to the last known fix. Null if unavailable. */
    @SuppressLint("MissingPermission")
    suspend fun currentLocation(): Location? {
        if (!hasPermission()) return null
        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.FUSED_PROVIDER)
            .filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
        for (p in providers) {
            val fix = withTimeoutOrNull(12_000) {
                suspendCancellableCoroutine<Location?> { cont ->
                    val signal = CancellationSignal()
                    cont.invokeOnCancellation { signal.cancel() }
                    LocationManagerCompat.getCurrentLocation(lm, p, signal, ContextCompat.getMainExecutor(context)) {
                        if (cont.isActive) cont.resume(it)
                    }
                }
            }
            if (fix != null) return fix
        }
        return providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
    }

    suspend fun toSavedLocation(lat: Double, lng: Double, manual: Boolean, fallbackName: String): SavedLocation {
        val name = reverseGeocode(lat, lng) ?: fallbackName
        return SavedLocation(lat, lng, name, manual, TimeZone.getDefault().id)
    }

    suspend fun reverseGeocode(lat: Double, lng: Double): String? = geocode { g ->
        if (Build.VERSION.SDK_INT >= 33) suspendCancellableCoroutine { cont ->
            g.getFromLocation(lat, lng, 1, object : Geocoder.GeocodeListener {
                override fun onGeocode(addresses: MutableList<Address>) { if (cont.isActive) cont.resume(addresses) }
                override fun onError(errorMessage: String?) { if (cont.isActive) cont.resume(emptyList()) }
            })
        } else @Suppress("DEPRECATION") g.getFromLocation(lat, lng, 1).orEmpty()
    }?.firstOrNull()?.let { a -> a.locality ?: a.subAdminArea ?: a.adminArea ?: a.countryName }

    suspend fun search(query: String): List<Place> {
        if (query.isBlank()) return emptyList()
        return geocode { g ->
            if (Build.VERSION.SDK_INT >= 33) suspendCancellableCoroutine { cont ->
                g.getFromLocationName(query, 8, object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) { if (cont.isActive) cont.resume(addresses) }
                    override fun onError(errorMessage: String?) { if (cont.isActive) cont.resume(emptyList()) }
                })
            } else @Suppress("DEPRECATION") g.getFromLocationName(query, 8).orEmpty()
        }.orEmpty().filter { it.hasLatitude() && it.hasLongitude() }.map { a ->
            Place(
                name = a.locality ?: a.subAdminArea ?: a.adminArea ?: a.featureName ?: query,
                detail = listOfNotNull(a.adminArea, a.countryName).distinct().joinToString(", "),
                latitude = a.latitude, longitude = a.longitude,
            )
        }.distinctBy { "${it.name}|${it.detail}" }
    }

    private suspend fun <T> geocode(block: suspend (Geocoder) -> T): T? = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext null
        withTimeoutOrNull(10_000) { runCatching { block(Geocoder(context, Locale.getDefault())) }.getOrNull() }
    }
}
