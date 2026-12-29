package com.vxmad.transport.core.network.gbfs

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.bikes.BikeAvailability
import com.vxmad.transport.core.common.bikes.BikeStationRef
import com.vxmad.transport.core.common.bikes.BikeSystem
import com.vxmad.transport.core.common.bikes.GenericBikeStation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.FileNotFoundException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class GbfsBikeSourceTest {
    private var now = Instant.parse("2026-12-26T12:00:00Z")
    private val requests = mutableListOf<String>()

    @Test
    fun `joins the stations with their bikes, also if the operator says nothing about one`() {
        val feed = bicimad().load()

        assertEquals(Instant.fromEpochSeconds(1798241077), feed.updatedAt)
        assertEquals(
            GenericBikeStation(
                ref = BikeStationRef(BikeSystem.BICIMAD, "1406"),
                name = "2 - Metro Callao",
                address = "Calle Miguel Moya, 1",
                place = GeoPoint(40.4204, -3.7056899999999997),
                availability = BikeAvailability(bikes = 17, docks = 8, canTake = true, canLeave = true),
            ),
            feed.stations.first(),
        )
        assertNull(feed.stations.single { it.ref.id == "1407" }.availability)
    }

    @Test
    fun `asks each time for the bikes, but only once a day for the stations`() {
        val source = bicimad()

        source.load()
        assertEquals(listOf("gbfs", "station_information", "station_status"), requests)

        source.load()
        assertEquals(listOf("station_status"), requests.drop(3))

        now += 24.hours
        source.load()
        assertEquals(listOf("gbfs", "station_information", "station_status"), requests.drop(4))
    }

    @Test
    fun `an area without docks is not a full station, and one that is not in the street has no service`() {
        val files = listOf("station_information", "station_status").map { """{"name":"$it","url":"$it"}""" }
        val stations = listOf(station("area", isVirtual = true), station("docks", isVirtual = false))
        val status = listOf(status("area", isInstalled = true), status("docks", isInstalled = false))
        val source = source {
            val data = when (it) {
                "gbfs" -> """{"es":{"feeds":$files}}"""
                "station_information" -> """{"stations":$stations}"""
                else -> """{"stations":$status}"""
            }
            """{"last_updated":1798241047,"ttl":60,"data":$data}"""
        }

        assertEquals(
            listOf(
                BikeAvailability(bikes = 2, docks = null, canTake = true, canLeave = true),
                BikeAvailability(bikes = 2, docks = 0, canTake = false, canLeave = false),
            ),
            source.load().stations.map { it.availability },
        )
        assertEquals(listOf("area", "docks"), source.load().stations.map { it.name })
    }

    /** One of its stations, as it was on 2026-12-29. */
    @Test
    fun `reads the stations of BicinRivas, which have no address`() {
        val files = listOf("station_information", "station_status").map { """{"name":"$it","url":"$it"}""" }
        val source = source(system = BikeSystem.RIVAS) {
            val data = when (it) {
                "gbfs" -> """{"en":{"feeds":[]},"es":{"feeds":$files}}"""

                "station_information" ->
                    """{"stations":[{"station_id":"1","name":"METRO RIVAS VACIAMADRID",
                        "physical_configuration":"ELECTRICBIKESTATION","lat":40.32833741053124,
                        "lon":-3.5197736897664056,"altitude":0.0,"capacity":25,"is_virtual_station":false,
                        "rental_uris":{}}]}"""

                else ->
                    """{"stations":[{"station_id":"1","num_bikes_available":3,"num_bikes_disabled":0,
                        "status":"IN_SERVICE","traffic":null,"num_docks_available":22,"num_docks_disabled":0,
                        "last_reported":1798546049,"is_installed":true,"is_renting":true,"is_returning":true}]}"""
            }
            """{"last_updated":1798546095,"ttl":18,"data":$data,"version":"2.3"}"""
        }

        assertEquals(
            GenericBikeStation(
                ref = BikeStationRef(BikeSystem.RIVAS, "1"),
                name = "METRO RIVAS VACIAMADRID",
                address = null,
                place = GeoPoint(40.32833741053124, -3.5197736897664056),
                availability = BikeAvailability(bikes = 3, docks = 22, canTake = true, canLeave = true),
            ),
            source.load().stations.single(),
        )
    }

    private fun station(id: String, isVirtual: Boolean) =
        """{"station_id":"$id","name":"$id ","lat":40.4,"lon":-3.8,"is_virtual_station":$isVirtual}"""

    private fun status(id: String, isInstalled: Boolean) =
        """{"station_id":"$id","num_bikes_available":2,"num_docks_available":0,"is_installed":$isInstalled,
            "is_renting":true,"is_returning":true}"""

    /** Its files are those of [GbfsClientTest]. */
    private fun bicimad() = source("bicimad/gbfs.json") { url ->
        requests += url.substringAfter('/').substringBefore('.')
        javaClass.getResource("/gbfs/$url")?.readText() ?: throw FileNotFoundException(url)
    }

    private fun source(
        url: String = "gbfs",
        system: BikeSystem = BikeSystem.BICIMAD,
        answer: (String) -> String,
    ) = GbfsBikeSource(
        system = system,
        url = url,
        client = GbfsClient { answer(it) },
        clock = object : Clock {
            override fun now() = now
        },
    )
}
