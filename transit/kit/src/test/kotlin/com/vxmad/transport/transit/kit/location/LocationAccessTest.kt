package com.vxmad.transport.transit.kit.location

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.app.Application
import android.provider.Settings
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.UserLocation
import com.vxmad.transport.core.data.location.LocationState
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w400dp-h900dp")
class LocationAccessTest {
    @get:Rule
    val compose = createComposeRule()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private var requests = 0

    /** What the user allows when Android asks. */
    private var answer = emptyList<String>()

    @Test
    fun `nothing is asked for until the user needs it`() {
        show()

        compose.onNodeWithText("NONE").assertIsDisplayed()
        assertEquals(0, requests)
    }

    @Test
    fun `a refusal gives two ways out`() {
        show()

        compose.onNodeWithText("ask").performClick()

        assertEquals(1, requests)
        compose.onNodeWithText("no tiene permiso", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Seguir sin ubicación").assertIsDisplayed()
        compose.onNodeWithText("Dar permiso en los ajustes").performClick()
        assertEquals(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            shadowOf(app).nextStartedActivity.action,
        )
    }

    @Test
    fun `only the approximate location is enough`() {
        answer = listOf(ACCESS_COARSE_LOCATION)
        show()

        compose.onNodeWithText("ask").performClick()

        compose.onNodeWithText("APPROXIMATE").assertIsDisplayed()
        compose.onNodeWithText("no tiene permiso", substring = true).assertDoesNotExist()
    }

    @Test
    fun `after a refusal it explains why before asking again`() {
        refuseBefore()
        answer = listOf(ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION)
        show()

        compose.onNodeWithText("ask").performClick()
        compose.onNodeWithText("La app no la guarda ni la envía", substring = true).assertIsDisplayed()
        assertEquals(0, requests)

        compose.onNodeWithText("Continuar").performClick()
        assertEquals(1, requests)
        compose.onNodeWithText("PRECISE").assertIsDisplayed()
    }

    @Test
    fun `who does not want to be asked is not asked`() {
        refuseBefore()
        show()

        compose.onNodeWithText("ask").performClick()
        compose.onNodeWithText("Ahora no").performClick()

        assertEquals(0, requests)
        compose.onNodeWithText("no tiene permiso", substring = true).assertIsDisplayed()
    }

    @Test
    fun `the location of the phone can be off`() {
        val allowed = LocationAccess(LocationPermission.PRECISE, wasDenied = false) {}
        val found = LocationState.Found(UserLocation(GeoPoint(40.4, -3.7), accuracyMetres = null))

        assertEquals(LocationProblem.DISABLED, locationProblem(allowed, LocationState.Disabled))
        assertNull(locationProblem(allowed, LocationState.Searching))
        assertNull(locationProblem(allowed, found))
    }

    private fun refuseBefore() =
        shadowOf(app.packageManager).setShouldShowRequestPermissionRationale(ACCESS_COARSE_LOCATION, true)

    private fun show() = compose.setContent {
        CompositionLocalProvider(LocalActivityResultRegistryOwner provides user) {
            TransporteMadridTheme {
                val access = rememberLocationAccess()
                Column {
                    Text(access.permission.name)
                    Button(onClick = access.request) { Text("ask") }
                    locationProblem(access, location = null)?.let { LocationProblemBanner(it, onDismiss = {}) }
                }
            }
        }
    }

    /** Answers instead of the dialog of Android. */
    private val user = object : ActivityResultRegistryOwner {
        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?,
            ) {
                requests++
                shadowOf(app).grantPermissions(*answer.toTypedArray())
                @Suppress("UNCHECKED_CAST")
                dispatchResult(requestCode, answer.associateWith { true } as O)
            }
        }
    }
}
