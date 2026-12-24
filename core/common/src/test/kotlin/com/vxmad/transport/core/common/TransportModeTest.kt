package com.vxmad.transport.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

class TransportModeTest {
    @Test
    fun `the app covers four networks, in display order`() {
        assertEquals(
            listOf("METRO", "CERCANIAS", "EMT_BUS", "INTERURBAN_BUS"),
            TransportMode.entries.map { it.name },
        )
    }
}
