package com.vxmad.transport.core.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StopDirectionsTest {
    private val stop = StopRef(TransportMode.EMT_BUS, "81")

    @Test
    fun `each stop remembers its direction, also in a new instance`() = runBlocking {
        create().choose(stop, 0)

        assertEquals(0, create().direction(stop).first())
        assertNull(create().direction(StopRef(TransportMode.INTERURBAN_BUS, "81")).first())
    }

    @Test
    fun `a change arrives to who is looking, and all the directions can be chosen again`() = runBlocking {
        val directions = create()
        directions.choose(stop, 1)
        val changes = directions.direction(stop)
        assertEquals(1, changes.first())

        directions.choose(stop, null)

        assertNull(changes.first())
    }

    private fun create() =
        StopDirections(ApplicationProvider.getApplicationContext<Context>(), Dispatchers.Unconfined)
}
