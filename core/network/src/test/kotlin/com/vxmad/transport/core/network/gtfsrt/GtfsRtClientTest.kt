package com.vxmad.transport.core.network.gtfsrt

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class GtfsRtClientTest {
    @Test
    fun `reads the updates of Renfe, a cancellation and an added trip`() {
        val fixture = checkNotNull(javaClass.getResource("/gtfsrt/trip_updates.json")).readText()

        val feed = read(fixture)

        assertEquals(Instant.parse("2026-12-24T11:10:00Z"), feed.timestamp)
        assertEquals(
            listOf(
                update(
                    "1059S75037C8a",
                    TripStatus.SCHEDULED,
                    stops = listOf(
                        StopUpdate(
                            stopId = "10200",
                            sequence = null,
                            arrival = TimeUpdate(Instant.parse("2026-12-24T11:12:00Z"), delay = null),
                            departure = null,
                            status = StopStatus.SCHEDULED,
                        ),
                    ),
                ),
                update("1059S27822C5", TripStatus.CANCELLED).copy(startDate = LocalDate(2026, 12, 24)),
                update(
                    "TUUPDATE_ADDED",
                    TripStatus.ADDED,
                    stops = listOf(
                        StopUpdate(
                            stopId = "18000",
                            sequence = 1,
                            arrival = null,
                            departure = TimeUpdate(Instant.parse("2026-12-24T11:15:00Z"), 60.seconds),
                            status = StopStatus.SCHEDULED,
                        ),
                        StopUpdate("18001", 2, arrival = null, departure = null, StopStatus.SKIPPED),
                        StopUpdate(
                            stopId = "17000",
                            sequence = 3,
                            arrival = TimeUpdate(time = null, delay = (-30).seconds),
                            departure = null,
                            status = StopStatus.SCHEDULED,
                        ),
                    ),
                ).copy(routeId = "10T0001C1", directionId = 1),
            ),
            feed.trips,
        )
    }

    @Test
    fun `a feed without trains is not an error`() {
        assertEquals(emptyList<TripUpdate>(), read("""{"header":{"timestamp":"1798110600"}}""").trips)
    }

    @Test
    fun `other content is a failure of the connection`() {
        listOf("", "<html>En mantenimiento</html>", "{}", """{"header":{"timestamp":"now"}}""").forEach {
            assertThrows(it, IOException::class.java) { read(it) }
        }
    }

    private fun read(text: String) = GtfsRtClient { text }.tripUpdates("https://example.com")

    private fun update(tripId: String, status: TripStatus, stops: List<StopUpdate> = emptyList()) = TripUpdate(
        tripId = tripId,
        routeId = null,
        directionId = null,
        startDate = null,
        status = status,
        delay = null,
        stops = stops,
    )
}
