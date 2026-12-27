package com.vxmad.transport.core.network.gbfs

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.bikes.BikeAvailability
import com.vxmad.transport.core.common.bikes.BikeStationRef
import com.vxmad.transport.core.common.bikes.BikeSystem
import com.vxmad.transport.core.common.bikes.GenericBikeStation
import java.io.IOException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** The stations are the same for days, and their file is big. */
private val stationsLifetime = 24.hours

data class BikeFeed(
    /** When the operator wrote it. */
    val updatedAt: Instant,
    val stations: List<GenericBikeStation>,
)

/** The bike stations of an operator. */
fun interface BikeSource {
    /** It blocks. */
    @Throws(IOException::class)
    fun load(): BikeFeed
}

/** The bike stations of an operator with GBFS. [url] is that of its `gbfs.json`. */
class GbfsBikeSource(
    private val system: BikeSystem,
    private val url: String,
    private val client: GbfsClient,
    private val clock: Clock,
) : BikeSource {
    private var saved: SavedStations? = null

    /** Each time it asks for the bikes, but only once a day for the stations. */
    @Synchronized
    @Throws(IOException::class)
    override fun load(): BikeFeed {
        val (feeds, stations) = savedStations()
        val status = client.stationStatus(feeds)
        val byId = status.value.associateBy { it.stationId }
        return BikeFeed(status.updatedAt, stations.map { it.toGeneric(byId[it.id]) })
    }

    private fun savedStations(): SavedStations {
        val now = clock.now()
        saved?.takeIf { (now - it.savedAt).absoluteValue < stationsLifetime }?.let { return it }
        val feeds = client.discover(url)
        return SavedStations(feeds, client.stations(feeds), now).also { saved = it }
    }

    private fun BikeStation.toGeneric(status: BikeStationStatus?) = GenericBikeStation(
        ref = BikeStationRef(system, id),
        // Some names of Bibo end with spaces.
        name = name.trim(),
        address = address,
        place = GeoPoint(latitude, longitude),
        availability = status?.let {
            BikeAvailability(
                bikes = it.bikesAvailable,
                // An area without docks says that it has none free, which would look like a full station.
                docks = it.docksAvailable.takeUnless { isVirtual },
                canTake = it.isInstalled && it.isRenting,
                canLeave = it.isInstalled && it.isReturning,
            )
        },
    )

    private data class SavedStations(val feeds: GbfsFeeds, val stations: List<BikeStation>, val savedAt: Instant)
}
