package com.vxmad.transport.core.network.gbfs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.FileNotFoundException
import java.io.IOException
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** The files in `src/test/resources/gbfs/bicimad` are parts of the real ones of 2026-12-26. */
class GbfsClientTest {
    private val bicimad = GbfsClient { url ->
        javaClass.getResource("/gbfs/$url")?.readText() ?: throw FileNotFoundException(url)
    }

    @Test
    fun `finds the files, in Spanish if it can`() {
        val feeds = bicimad.discover("bicimad/gbfs.json")

        assertEquals("bicimad/station_status.json", feeds.urls["station_status"])
        val inEnglish = document("""{"en":{"feeds":[{"name":"station_status","url":"english"}]}}""")
        assertEquals("english", client(inEnglish).discover("").urls["station_status"])
    }

    @Test
    fun `reads the stations of BiciMAD`() {
        val stations = bicimad.stations(bicimad.discover("bicimad/gbfs.json"))

        assertEquals(listOf("1406", "1407"), stations.map { it.id })
        assertEquals(
            BikeStation(
                id = "1407",
                name = "3 - Plaza Conde Suchil",
                address = "Plaza Conde Surchill, 4",
                latitude = 40.4303223,
                longitude = -3.7072537000000003,
                capacity = 39,
                isVirtual = false,
            ),
            stations.last(),
        )
    }

    @Test
    fun `reads the status, also of a station out of service`() {
        val status = bicimad.stationStatus(bicimad.discover("bicimad/gbfs.json"))

        assertEquals(Instant.fromEpochSeconds(1798241077), status.updatedAt)
        assertEquals(11.seconds, status.timeToLive)
        assertEquals(
            listOf(
                BikeStationStatus("1406", 17, 8, true, true, true, Instant.fromEpochSeconds(1798241013)),
                BikeStationStatus("1428", 0, 24, true, false, false, Instant.fromEpochSeconds(1795159791)),
            ),
            status.value,
        )
    }

    @Test
    fun `reads a station with only the required values, as those of Bibo`() {
        val feeds = GbfsFeeds(mapOf("station_information" to "", "station_status" to ""))
        val station = """{"station_id":"5","name":"NUEVO MUNDO","lat":40.4,"lon":-3.8,"is_virtual_station":true}"""
        val status = """{"station_id":"5","num_bikes_available":2,"is_installed":true,"is_renting":true,
            "is_returning":true,"last_reported":0}"""

        assertEquals(
            BikeStation("5", "NUEVO MUNDO", null, 40.4, -3.8, capacity = null, isVirtual = true),
            client(document("""{"stations":[$station]}""")).stations(feeds).single(),
        )
        assertEquals(
            BikeStationStatus("5", 2, docksAvailable = null, true, true, true, reportedAt = null),
            client(document("""{"stations":[$status]}""")).stationStatus(feeds).value.single(),
        )
    }

    @Test
    fun `counts the free bikes, without those that are in a station or cannot be taken`() {
        val bikes = listOf(
            """{"bike_id":"a","is_reserved":false,"is_disabled":false,"lat":40.4,"lon":-3.8}""",
            """{"bike_id":"b","is_reserved":true,"is_disabled":false}""",
            """{"bike_id":"c","is_reserved":false,"is_disabled":true}""",
            """{"bike_id":"d","is_reserved":false,"is_disabled":false,"station_id":"5"}""",
        )
        val client = client(document("""{"bikes":$bikes}"""))

        assertEquals(1, client.freeBikeCount(GbfsFeeds(mapOf("free_bike_status" to "")))?.value)
        // Not zero: BiciMAD does not say it.
        assertNull(bicimad.freeBikeCount(bicimad.discover("bicimad/gbfs.json")))
    }

    @Test
    fun `other content is a failure of the connection`() {
        listOf("", "<html></html>", "{}", document("{}")).forEach {
            assertThrows(it, IOException::class.java) { client(it).discover("") }
        }
        val error = assertThrows(IOException::class.java) { bicimad.stations(GbfsFeeds(emptyMap())) }
        assertEquals("GBFS without station_information", error.message)
    }

    private fun client(content: String) = GbfsClient { content }

    private fun document(data: String) = """{"last_updated":1798241047,"ttl":60,"data":$data}"""
}
