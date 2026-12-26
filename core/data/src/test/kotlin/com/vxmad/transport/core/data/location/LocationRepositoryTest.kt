package com.vxmad.transport.core.data.location

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.app.Application
import android.location.Location
import android.location.LocationManager
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.UserLocation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@RunWith(RobolectricTestRunner::class)
class LocationRepositoryTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val manager = app.getSystemService(LocationManager::class.java)
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val states = mutableListOf<LocationState>()

    @After
    fun stop() = scope.cancel()

    @Test
    fun `without permission there is nothing, and it does not fail`() {
        collect()

        assertEquals(emptyList<LocationState>(), states)
    }

    @Test
    fun `it searches, and then follows the phone`() {
        allow()
        shadowOf(manager).setProviderEnabled(LocationManager.FUSED_PROVIDER, true)
        collect()
        assertEquals(listOf(LocationState.Searching), states)

        SystemClock.setCurrentTimeMillis(SystemClock.uptimeMillis() + 5.seconds.inWholeMilliseconds)
        shadowOf(manager).simulateLocation(LocationManager.FUSED_PROVIDER, locationAt(40.4168))
        ShadowLooper.idleMainLooper()

        assertEquals(LocationState.Found(UserLocation(GeoPoint(40.4168, -3.7), 10f)), states.last())
    }

    @Test
    fun `it says that the location of the phone is off`() {
        allow()
        shadowOf(manager).setLocationEnabled(false)

        collect()

        assertEquals(listOf(LocationState.Disabled), states)
    }

    @Test
    fun `nobody uses the battery after it stops`() {
        allow()
        shadowOf(manager).setProviderEnabled(LocationManager.FUSED_PROVIDER, true)
        collect()
        assertFalse(shadowOf(manager).getLocationRequests(LocationManager.FUSED_PROVIDER).isEmpty())

        scope.cancel()

        assertTrue(shadowOf(manager).getLocationRequests(LocationManager.FUSED_PROVIDER).isEmpty())
    }

    @Test
    fun `a less precise provider does not replace a recent location`() {
        val precise = locationAt(40.4, "gps", accuracy = 10f)

        assertTrue(precise.isBetterThan(null))
        assertFalse(locationAt(40.5, "network", accuracy = 50f, later = 5.seconds).isBetterThan(precise))
        assertTrue(locationAt(40.5, "network", accuracy = 5f, later = 5.seconds).isBetterThan(precise))
        // It is still the best that there is.
        assertTrue(locationAt(40.5, "network", accuracy = 50f, later = 1.minutes).isBetterThan(precise))
        // The user is moving.
        assertTrue(locationAt(40.5, "gps", accuracy = 50f, later = 2.seconds).isBetterThan(precise))
    }

    private fun allow() = shadowOf(app).grantPermissions(ACCESS_COARSE_LOCATION)

    private fun collect() {
        scope.launch { LocationRepository(app).states().collect { states += it } }
        ShadowLooper.idleMainLooper()
    }

    private fun locationAt(
        latitude: Double,
        provider: String = LocationManager.FUSED_PROVIDER,
        accuracy: Float = 10f,
        later: Duration = Duration.ZERO,
    ) = Location(provider).also {
        it.latitude = latitude
        it.longitude = -3.7
        it.accuracy = accuracy
        it.time = System.currentTimeMillis()
        it.elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos() + later.inWholeNanoseconds
    }
}
