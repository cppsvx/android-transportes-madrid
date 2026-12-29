package com.vxmad.transport.core.feeds

import com.vxmad.transport.core.common.TransportMode
import kotlinx.datetime.TimeZone
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days

/** The time zone of every feed: their times are local times of Madrid. */
val madridTimeZone = TimeZone.of("Europe/Madrid")

/** The map service of the light metro (F10c), whose lines go with those of [TransitFeed.METRO]. */
const val LIGHT_METRO_URL =
    "https://services5.arcgis.com/UxADft6QPcvFyDU1/arcgis/rest/services/M10_Red/FeatureServer"

/**
 * The data of each mode, and where its operator publishes it. Each one is a row of
 * docs/DATA_SOURCES.md, where its licence and its problems are.
 */
enum class TransitFeed(
    val mode: TransportMode,
    val url: String,
    /** How often to look for a new version. No operator says how often it publishes one. */
    val refreshInterval: Duration,
    /**
     * False if the feed already has a trip for each departure, and its `frequencies.txt` only
     * repeats them. Expanding it would then multiply the departures.
     */
    val expandsFrequencies: Boolean = true,
    /** False if there are only lines and stations. Then it is not GTFS, and it has no published snapshot. */
    val hasTimetable: Boolean = true,
    /**
     * True if a service that is added on a day runs instead of all the others, also if the feed
     * forgets to remove some of them.
     */
    val addedServicesReplaceOthers: Boolean = false,
    /**
     * Increase it when the app starts to read this feed in another way, such as with more lines. Then the phones
     * that already have its data update it soon after they get the new app, and not in their next period.
     * Never decrease it.
     */
    val readerVersion: Int = 1,
) {
    /** The map service of CRTM (F10b), because nobody publishes a current timetable (F10). */
    METRO(
        mode = TransportMode.METRO,
        url = "https://services5.arcgis.com/UxADft6QPcvFyDU1/arcgis/rest/services/M4_Red/FeatureServer",
        refreshInterval = 1.days,
        hasTimetable = false,
        // 2: with the light metro.
        readerVersion = 2,
    ),

    /** The networks of the whole country. The file changes about once a day, and covers only about 30 days. */
    CERCANIAS(
        mode = TransportMode.CERCANIAS,
        url = "https://ssl.renfe.com/ftransit/Fichero_CER_FOMENTO/fomento_transit.zip",
        refreshInterval = 1.days,
    ),
    EMT_BUS(
        mode = TransportMode.EMT_BUS,
        url = "https://datos.emtmadrid.es/dataset/9b23259a-4491-494b-9695-36a7709b2c12" +
            "/resource/3cba2058-9833-422c-a704-bf992d31d2ee/download/gtfs_emt.zip",
        refreshInterval = 1.days,
        expandsFrequencies = false,
        // On holidays it adds the service of Sundays, but does not remove those of the night buses.
        addedServicesReplaceOthers = true,
    ),

    /** The file is large (74 MB), and the one of 2026-12-25 was 20 days old. */
    INTERURBAN_BUS(
        mode = TransportMode.INTERURBAN_BUS,
        url = "https://www.arcgis.com/sharing/rest/content/items/885399f83408473c8d815e40c5e702b7/data",
        refreshInterval = 7.days,
    ),
}
