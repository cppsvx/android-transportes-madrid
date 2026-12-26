package com.vxmad.transport.feature.cercanias

import com.vxmad.transport.core.common.TransportMode
import org.junit.Assert.assertEquals
import org.junit.Test

class CercaniasFeatureTest {
    @Test
    fun `the feature shows the network of Cercanías`() {
        assertEquals(TransportMode.CERCANIAS, CercaniasFeature.mode)
    }
}
