package com.vxmad.transport.core.feeds

import com.vxmad.transport.core.common.TransportMode
import kotlinx.datetime.TimeZone
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days

/** The time zone of every feed: their times are local times of Madrid. */
val madridTimeZone = TimeZone.of("Europe/Madrid")

/** A Renfe route in Madrid. The feed has the whole country. */
private const val RENFE_MADRID_PREFIX = "10"

/**
 * The data of each mode, and where its operator publishes it. Each one is a row of
 * docs/DATA_SOURCES.md, where its licence and its problems are.
 */
enum class TransitFeed(
    val mode: TransportMode,
    val url: String,
    /** How often to look for a new version. No operator says how often it publishes one. */
    val refreshInterval: Duration,
    val keepRoute: (routeId: String) -> Boolean = { true },
    /**
     * False if the feed already has a trip for each departure, and its `frequencies.txt` only
     * repeats them. Expanding it would then multiply the departures.
     */
    val expandsFrequencies: Boolean = true,
    /** False if there are only lines and stations. Then it is not GTFS, and it has no published snapshot. */
    val hasTimetable: Boolean = true,
) {
    /** The map service of CRTM (F10b), because nobody publishes a current timetable (F10). */
    METRO(
        mode = TransportMode.METRO,
        url = "https://services5.arcgis.com/UxADft6QPcvFyDU1/arcgis/rest/services/M4_Red/FeatureServer",
        refreshInterval = 1.days,
        hasTimetable = false,
    ),

    /** The file changes about once a day, and covers only about 30 days. */
    CERCANIAS(
        mode = TransportMode.CERCANIAS,
        url = "https://ssl.renfe.com/ftransit/Fichero_CER_FOMENTO/fomento_transit.zip",
        refreshInterval = 1.days,
        keepRoute = { it.startsWith(RENFE_MADRID_PREFIX) },
    ),
    EMT_BUS(
        mode = TransportMode.EMT_BUS,
        url = "https://datos.emtmadrid.es/dataset/9b23259a-4491-494b-9695-36a7709b2c12" +
            "/resource/3cba2058-9833-422c-a704-bf992d31d2ee/download/gtfs_emt.zip",
        refreshInterval = 1.days,
        expandsFrequencies = false,
    ),

    /** The file is large (74 MB), and the one of 2026-12-25 was 20 days old. */
    INTERURBAN_BUS(
        mode = TransportMode.INTERURBAN_BUS,
        url = "https://www.arcgis.com/sharing/rest/content/items/885399f83408473c8d815e40c5e702b7/data",
        refreshInterval = 7.days,
    ),
}
