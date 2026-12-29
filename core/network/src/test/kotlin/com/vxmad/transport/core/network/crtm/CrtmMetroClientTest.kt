package com.vxmad.transport.core.network.crtm

import com.vxmad.transport.core.common.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

private const val LIGHT_METRO = "https://example.org/light/FeatureServer"

/** The answers have the form of the real ones of 2026-12-26. */
class CrtmMetroClientTest {
    private val stations = """
        {"attributes":{"IDESTACION":"4_12","CODIGOCTMESTACIONREDMETRO":"12","DENOMINACION":"SOL","TIPOVIA":"Plaza",
            "PARTICULA":"de la","NOMBREVIA":"Puerta del Sol","NUMEROPORTAL":"6","GRADOACCESIBILIDAD":"T"},
            "geometry":{"x":-3.703,"y":40.417}},
        {"attributes":{"IDESTACION":"4_13","CODIGOCTMESTACIONREDMETRO":"13","DENOMINACION":"GRAN VIA","TIPOVIA":"Calle",
            "PARTICULA":" ","NOMBREVIA":"Gran Vía","NUMEROPORTAL":null,"GRADOACCESIBILIDAD":"P"},
            "geometry":{"x":-3.702,"y":40.42}},
        {"attributes":{"IDESTACION":"4_347","CODIGOCTMESTACIONREDMETRO":null,"DENOMINACION":null},
            "geometry":{"x":-3.7,"y":40.4}}
    """

    /** What the fake service has in each layer. */
    private val layers = mutableMapOf(
        "0" to stations,
        "4" to segment(order = 2, "[[-3.703,40.417],[-3.7025,40.418]]") + "," +
            segment(order = 3, "[[-3.7025,40.418],[-3.702,40.42]]"),
        "5" to listOf(call(order = 3, "4_13"), call(order = 1, "4_12"), call(order = 2, "4_14")).joinToString(),
    )

    /** The same for the service of light metro. */
    private val lightLayers = mutableMapOf("0" to "", "4" to "", "5" to "")
    private val client = CrtmMetroClient { url ->
        val service = if (url.startsWith(LIGHT_METRO)) lightLayers else layers
        """{"objectIdFieldName":"OBJECTID","features":[${service[url.substringBefore("/query").takeLast(1)]}]}"""
    }

    @Test
    fun `reads the stations, without the empty rows`() {
        assertEquals(
            listOf(
                MetroStation(
                    "4_12",
                    "12",
                    "Sol",
                    "Plaza de la Puerta del Sol, 6",
                    GeoPoint(40.417, -3.703),
                    isWheelchairAccessible = true,
                ),
                MetroStation(
                    "4_13",
                    "13",
                    "Gran Via",
                    "Calle Gran Vía",
                    GeoPoint(40.42, -3.702),
                    isWheelchairAccessible = null,
                ),
            ),
            network().stations,
        )
    }

    @Test
    fun `puts the stations and the path of an itinerary in order`() {
        val itinerary = network().itineraries.single()

        assertEquals(listOf("4_12", "4_14", "4_13"), itinerary.stationIds)
        assertEquals(
            listOf(GeoPoint(40.417, -3.703), GeoPoint(40.418, -3.7025), GeoPoint(40.42, -3.702)),
            itinerary.path,
        )
    }

    @Test
    fun `there is no path if a part of it is missing`() {
        layers["4"] = segment(order = 2, "[[-3.703,40.417],[-3.7025,40.418]]")

        assertNull(network().itineraries.single().path)
    }

    @Test
    fun `gives the name of the line for passengers, and its direction`() {
        fun lineAndDirection(code: String, direction: String): Pair<String, Int> {
            layers["5"] = call(order = 1, "4_12", code, direction)
            return network().itineraries.single().let { it.line to it.direction }
        }

        assertEquals("1" to 0, lineAndDirection("1", "1"))
        assertEquals("10" to 1, lineAndDirection("10b", "2"))
        assertEquals("9" to 0, lineAndDirection("9A", "1"))
        assertEquals("R" to 1, lineAndDirection("R", "2"))
        // CRTM gives the same direction to both ways of a circular line.
        assertEquals("6" to 0, lineAndDirection("6-1", "1"))
        assertEquals("12" to 1, lineAndDirection("12-2", "1"))
    }

    @Test
    fun `the version changes only with the content`() {
        val version = network().version

        assertEquals(version, network().version)
        layers["0"] = stations.replace("SOL", "VODAFONE SOL")
        assertNotEquals(version, network().version)
    }

    @Test
    fun `an error of the service is a failure of the connection`() {
        listOf(
            """{"error":{"code":400,"message":"Invalid URL"}}""",
            """{"exceededTransferLimit":true,"features":[]}""",
            "<html></html>",
        ).forEach { answer ->
            assertThrows(answer, IOException::class.java) { CrtmMetroClient { answer }.network("", "") }
        }
    }

    @Test
    fun `the lines of light metro go with those of Metro, without the tram of Parla`() {
        lightLayers["5"] = listOf("1", "2", "3", "4-1")
            .mapIndexed { id, line -> call(order = 1, "10_1", line).replace("""RIO":1""", """RIO":${id + 2}""") }
            .joinToString()

        assertEquals(listOf("1", "ML1", "ML2", "ML3"), network().itineraries.map { it.line })
    }

    @Test
    fun `a station of light metro is in the complex of Metro only if it has the same name`() {
        // The complexes of both services have the same numbers, but they are other places.
        lightLayers["0"] = lightStation("10_9", "13", "SOL") + "," + lightStation("10_12", "12", "PRADO DEL REY")

        assertEquals(
            listOf("10_9" to "12", "10_12" to "ML12"),
            network().stations.filter { it.isLightMetro }.map { it.id to it.complexId },
        )
    }

    @Test
    fun `the version also changes with the light metro`() {
        val version = network().version
        lightLayers["0"] = lightStation("10_9", "9", "LAS TABLAS")

        assertNotEquals(version, network().version)
    }

    private fun network() = client.network("https://example.org/FeatureServer", LIGHT_METRO)

    private fun lightStation(id: String, complexId: String, name: String) =
        """{"attributes":{"IDESTACION":"$id","CODIGOCTMESTACIONREDMETRO":"$complexId","DENOMINACION":"$name"},
            "geometry":{"x":-3.7,"y":40.4}}"""

    private fun segment(order: Int, path: String) =
        """{"attributes":{"CODIGOITINERARIO":1,"NUMEROORDEN":$order},"geometry":{"paths":[$path]}}"""

    private fun call(order: Int, station: String, line: String = "1", direction: String = "1") =
        """{"attributes":{"CODIGOITINERARIO":1,"NUMEROLINEAUSUARIO":"$line","SENTIDO":"$direction",
            "NUMEROORDEN":$order,"IDFESTACION":"$station"}}"""
}
