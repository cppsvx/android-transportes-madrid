package com.vxmad.transport.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

class PolylineEncoderTest {
    @Test
    fun `encodes the example of Google's documentation`() {
        val encoder = PolylineEncoder()
        encoder.add(38.5, -120.2)
        encoder.add(40.7, -120.95)
        encoder.add(43.252, -126.453)

        assertEquals("_p~iF~ps|U_ulLnnqC_mqNvxq`@", encoder.encoded())
    }

    @Test
    fun `leaves out points that are the same after rounding`() {
        val encoder = PolylineEncoder()
        encoder.add(38.5, -120.2)
        encoder.add(38.500001, -120.200001)

        assertEquals("_p~iF~ps|U", encoder.encoded())
    }
}
