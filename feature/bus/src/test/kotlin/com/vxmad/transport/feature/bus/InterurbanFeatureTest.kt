package com.vxmad.transport.feature.bus

import com.vxmad.transport.core.common.TransportMode
import org.junit.Assert.assertEquals
import org.junit.Test

class InterurbanFeatureTest {
    @Test
    fun `the feature shows the network of the interurban buses`() {
        assertEquals(TransportMode.INTERURBAN_BUS, InterurbanFeature.mode)
    }
}
