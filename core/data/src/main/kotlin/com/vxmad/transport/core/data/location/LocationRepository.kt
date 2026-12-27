package com.vxmad.transport.core.data.location

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.location.LocationRequestCompat
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.UserLocation
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.seconds

private val updateInterval = 2.seconds

/** An older location says little about where the user is now. */
private val maxInitialAge = 2.minutes

/** After it, a location that is less precise is better than the old one. */
private val maxPreciseAge = 10.seconds

sealed interface LocationState {
    /** The location of the phone is off, for every app. */
    data object Disabled : LocationState

    data object Searching : LocationState

    data class Found(val location: UserLocation) : LocationState
}

/** Where the phone is, according to Android and not to the services of Google (docs/DECISIONS.md, D15). */
class LocationRepository(private val context: Context) {
    private val manager by lazy { checkNotNull(context.getSystemService<LocationManager>()) }

    /**
     * It uses the battery while somebody collects it, so do it only while the screen is visible. It is
     * empty without permission: collect it again when the permission changes.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun states(): Flow<LocationState> {
        if (!isGranted(ACCESS_FINE_LOCATION) && !isGranted(ACCESS_COARSE_LOCATION)) return flowOf()
        return isEnabled().flatMapLatest { isEnabled ->
            if (isEnabled) {
                locations().map<_, LocationState>(LocationState::Found).onStart { emit(LocationState.Searching) }
            } else {
                flowOf(LocationState.Disabled)
            }
        }.conflate()
    }

    private fun isEnabled(): Flow<Boolean> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(LocationManagerCompat.isLocationEnabled(manager))
            }
        }
        val changes = IntentFilter(LocationManager.MODE_CHANGED_ACTION)
        ContextCompat.registerReceiver(context, receiver, changes, ContextCompat.RECEIVER_NOT_EXPORTED)
        trySend(LocationManagerCompat.isLocationEnabled(manager))
        awaitClose { context.unregisterReceiver(receiver) }
    }.distinctUntilChanged()

    /** Lint does not see that [isGranted] checks the permission. */
    @SuppressLint("MissingPermission")
    private fun locations(): Flow<UserLocation> = callbackFlow {
        var latest: Location? = null
        val listener = LocationListenerCompat { location ->
            if (location.isBetterThan(latest)) {
                latest = location
                trySend(location.toUserLocation())
            }
        }
        val request = LocationRequestCompat.Builder(updateInterval.inWholeMilliseconds)
            .setQuality(LocationRequestCompat.QUALITY_HIGH_ACCURACY)
            .build()
        val executor = ContextCompat.getMainExecutor(context)
        // Checked again here because the user can take the permission away at any time.
        if (isGranted(ACCESS_FINE_LOCATION) || isGranted(ACCESS_COARSE_LOCATION)) {
            providers().forEach { provider ->
                manager.getLastKnownLocation(provider)
                    ?.takeIf { it.age() < maxInitialAge }
                    ?.let(listener::onLocationChanged)
                LocationManagerCompat.requestLocationUpdates(manager, provider, request, executor, listener)
            }
        }
        awaitClose { LocationManagerCompat.removeUpdates(manager, listener) }
    }

    private fun providers(): List<String> {
        val available = manager.allProviders
        // It already chooses the best of the others.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && LocationManager.FUSED_PROVIDER in available) {
            return listOf(LocationManager.FUSED_PROVIDER)
        }
        // Before Android 12, GPS throws an exception without the permission for the precise location.
        val wanted = listOfNotNull(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.GPS_PROVIDER.takeIf { isGranted(ACCESS_FINE_LOCATION) },
        )
        return wanted.filter { it in available }
    }

    private fun isGranted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PERMISSION_GRANTED
}

private fun Location.age() = (SystemClock.elapsedRealtimeNanos() - elapsedRealtimeNanos).nanoseconds

/** With two providers, the less precise one must not move the user back and forth. */
internal fun Location.isBetterThan(other: Location?): Boolean = other == null ||
    provider == other.provider ||
    accuracy <= other.accuracy ||
    (elapsedRealtimeNanos - other.elapsedRealtimeNanos).nanoseconds > maxPreciseAge

private fun Location.toUserLocation() =
    UserLocation(GeoPoint(latitude, longitude), accuracyMetres = if (hasAccuracy()) accuracy else null)
