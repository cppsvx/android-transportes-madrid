package com.vxmad.transport.feature.metro

import com.vxmad.transport.core.common.TransportMode
import org.junit.Assert.assertEquals
import org.junit.Test

class MetroFeatureTest {
    @Test
    fun `the feature shows the metro network`() {
        assertEquals(TransportMode.METRO, MetroFeature.mode)
    }
}
