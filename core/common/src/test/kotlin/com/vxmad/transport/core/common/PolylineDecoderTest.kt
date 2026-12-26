package com.vxmad.transport.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PolylineDecoderTest {
    @Test
    fun `decodes the example of Google's documentation`() {
        val expected = listOf(GeoPoint(38.5, -120.2), GeoPoint(40.7, -120.95), GeoPoint(43.252, -126.453))

        assertEquals(expected, decodePolyline("_p~iF~ps|U_ulLnnqC_mqNvxq`@"))
    }

    @Test
    fun `decodes the path of a real line`() {
        val path = decodePolyline(emtLine27())

        assertEquals(290, path.size)
        assertEquals(GeoPoint(40.40534, -3.70241), path.first())
        assertEquals(GeoPoint(40.46663, -3.68928), path.last())
    }

    @Test
    fun `gives the same text when it is encoded again`() {
        val encoder = PolylineEncoder()
        decodePolyline(emtLine27()).forEach { encoder.add(it.latitude, it.longitude) }

        assertEquals(emtLine27(), encoder.encoded())
    }

    @Test
    fun `an empty text has no points`() {
        assertEquals(emptyList<GeoPoint>(), decodePolyline(""))
    }

    @Test
    fun `rejects a text that is cut`() {
        // In the middle of a number, and after a latitude without its longitude.
        assertThrows(IllegalArgumentException::class.java) { decodePolyline("_p~iF~ps") }
        assertThrows(IllegalArgumentException::class.java) { decodePolyline("_p~iF") }
    }

    @Test
    fun `rejects characters that are not of a polyline`() {
        assertThrows(IllegalArgumentException::class.java) { decodePolyline("40.4,-3.7") }
        assertThrows(IllegalArgumentException::class.java) { decodePolyline("_p~iFñ") }
    }
}
