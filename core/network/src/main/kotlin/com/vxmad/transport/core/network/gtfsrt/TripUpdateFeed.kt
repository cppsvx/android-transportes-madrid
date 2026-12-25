package com.vxmad.transport.core.network.gtfsrt

import java.io.IOException
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

private const val RENFE_TRIP_UPDATES = "https://gtfsrt.renfe.com/trip_updates.json"

/** The trip updates of an operator, with the corrections that its feed needs. */
interface TripUpdateFeed {
    /** It blocks. */
    @Throws(IOException::class)
    fun load(): RealTimeFeed

    /** Trips with the same key are the same one, or its run on another day. */
    fun tripKey(tripId: String): String = tripId
}

/**
 * Real time of Cercanías, for the whole country. It has a new version every 20 seconds.
 *
 * The dates of the feed are not reliable around midnight (seen on 2026-12-26 at 00:31):
 *
 * - All the trips have the service of the new day, also those that started the day before: the
 *   train `1058V75644C2` of Friday was called `1059S75644C2`, which is the one of Saturday.
 * - Some times were of the next day: 00:36 on the 27th.
 *
 * So the service is left out of the key, and the time says which day the trip belongs to.
 */
class RenfeTripUpdates(private val client: GtfsRtClient) : TripUpdateFeed {
    override fun load(): RealTimeFeed = client.tripUpdates(RENFE_TRIP_UPDATES).withNearestDays()

    /** `1058V75644C2` is the area, the service of one day, the number of the train and the line. */
    override fun tripKey(tripId: String): String = service.replaceFirst(tripId, "$1")

    private companion object {
        val service = Regex("""^(\d\d)\d\d[A-Z]""")
    }
}

/** Moves each time by whole days, to the one that is nearest to the time of the feed. */
internal fun RealTimeFeed.withNearestDays(): RealTimeFeed {
    fun Instant.nearest() = this - 1.days * ((this - timestamp) / 1.days).roundToInt()
    fun TimeUpdate.nearest() = copy(time = time?.nearest())
    return copy(
        trips = trips.map { trip ->
            trip.copy(
                stops = trip.stops.map {
                    it.copy(arrival = it.arrival?.nearest(), departure = it.departure?.nearest())
                },
            )
        },
    )
}
