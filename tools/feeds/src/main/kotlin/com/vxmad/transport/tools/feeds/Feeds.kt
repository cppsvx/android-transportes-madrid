package com.vxmad.transport.tools.feeds

import java.time.ZoneId

internal val madrid: ZoneId = ZoneId.of("Europe/Madrid")

/** A row of docs/DATA_SOURCES.md. The texts are Markdown. */
class Feed(
    val id: String,
    val mode: String,
    val source: String,
    val format: String,
    val realTime: String,
    val licence: String,
    val probe: Probe,
    /** Empty when the publisher gives no licence for the data. */
    val licenceTexts: List<LicenceText>,
    val declarations: List<LicenceDeclaration> = emptyList(),
    /** Why this feed is not expected to be verified. Without it, a failure makes the program fail. */
    val knownProblem: String? = null,
)

private const val CRTM_ITEMS = "https://www.arcgis.com/sharing/rest/content/items"
private const val CRTM_LICENCE = "crtm.es/licencia-de-uso"
private const val CRTM_METRO = "https://services5.arcgis.com/UxADft6QPcvFyDU1/arcgis/rest/services/M4_Red/FeatureServer"
private const val CRTM_LIGHT_METRO =
    "https://services5.arcgis.com/UxADft6QPcvFyDU1/arcgis/rest/services/M10_Red/FeatureServer"
private const val RENFE_DATASET = "https://data.renfe.com/api/3/action/package_show?id="
private const val RENFE_LIVE = "https://gtfsrt.renfe.com"
private const val EMT_DATASET = "https://datos.emtmadrid.es/api/3/action/package_show?id="
private const val EMT_GTFS = "https://datos.emtmadrid.es/dataset/9b23259a-4491-494b-9695-36a7709b2c12" +
    "/resource/3cba2058-9833-422c-a704-bf992d31d2ee/download/gtfs_emt.zip"
private const val CITY_DATASET = "https://datos.madrid.es/api/3/action/package_show?id="
private const val CITY_PARKING = "https://datos.madrid.es/dataset/202625-0-aparcamientos-publicos" +
    "/resource/202625-5-aparcamientos-publicos-json/download/202625-0-aparcamientos-publicos.json"
private const val PARKING_SERVICE = "https://servpub.madrid.es/MTPAR_WSINFO/InfoParking"
private const val BICIMAD = "https://madrid.publicbikesystem.net/customer/gbfs/v2/gbfs.json"
private const val BIBO = "https://gbfs.nextbike.net/maps/gbfs/v2/nextbike_by"
private const val RIVAS = "https://rivas.publicbikesystem.net/customer/gbfs/v2/gbfs.json"
private const val WEATHER = "https://api.open-meteo.com/v1/forecast" +
    "?latitude=40.4168&longitude=-3.7038&hourly=temperature_2m&forecast_days=1"

private val metro = listOf(
    crtmGtfs(
        id = "F10",
        mode = "Metro de Madrid, timetables",
        item = "5c7f2951962540d69ffe8f640d94c246",
        knownProblem = "the file is not in CRTM's public catalogue",
    ),
    Feed(
        id = "F10b",
        mode = "Metro de Madrid, network only",
        source = "[CRTM feature service]($CRTM_METRO)",
        format = "ArcGIS JSON",
        realTime = "none found",
        licence = "[CRTM licence](licenses/crtm.txt)",
        probe = ArcGisProbe(CRTM_METRO, mapOf(0 to "station records", 1 to "entrances", 5 to "stops in line order")),
        licenceTexts = listOf(LicenceText.CRTM),
        declarations = listOf(crtmDeclaration("0a6c45e7bdd94679b67a2ae662c8838b")),
    ),
    Feed(
        id = "F10c",
        mode = "Light metro, network only",
        source = "[CRTM feature service]($CRTM_LIGHT_METRO)",
        format = "ArcGIS JSON",
        realTime = "none found",
        licence = "[CRTM licence](licenses/crtm.txt)",
        probe = ArcGisProbe(CRTM_LIGHT_METRO, mapOf(0 to "station records", 5 to "stops in line order")),
        licenceTexts = listOf(LicenceText.CRTM),
        declarations = listOf(crtmDeclaration("53c45916691a4256bf0f6f69fb0e182c")),
    ),
)

private val trainsAndBuses = listOf(
    Feed(
        id = "F11",
        mode = "Cercanías / Renfe",
        source = "Static: [GTFS zip](https://ssl.renfe.com/ftransit/Fichero_CER_FOMENTO/fomento_transit.zip). " +
            "Real time: `$RENFE_LIVE/` + `trip_updates`, `vehicle_positions`, `alerts`",
        format = "GTFS, GTFS-RT (`.json` / `.pb`)",
        realTime = "**yes, no key**; every 20 s",
        licence = "[CC BY 4.0](licenses/cc-by-4.0.txt) and [Renfe terms](licenses/renfe.txt)",
        probe = GtfsProbe(
            url = "https://ssl.renfe.com/ftransit/Fichero_CER_FOMENTO/fomento_transit.zip",
            tripUpdates = "$RENFE_LIVE/trip_updates.json",
            otherRealTime = listOf("$RENFE_LIVE/vehicle_positions.json", "$RENFE_LIVE/alerts.json"),
        ),
        licenceTexts = listOf(LicenceText.CC_BY_4, LicenceText.RENFE),
        declarations = listOf(
            "horarios-cercanias",
            "horarios-viaje-cercanias",
            "ubicacion-vehiculos",
            "incidencias-avisos",
        ).map { licenceId(RENFE_DATASET + it, "CC-BY-4.0") },
    ),
    Feed(
        id = "F12",
        mode = "EMT Madrid bus",
        source = "[GTFS zip]($EMT_GTFS)",
        format = "GTFS",
        realTime = "only through our proxy: the EMT API needs a personal key ([D14](DECISIONS.md))",
        licence = "[ODC-BY 1.0](licenses/odc-by-1.0.txt) and [EMT terms](licenses/emt.txt)",
        probe = GtfsProbe(EMT_GTFS),
        licenceTexts = listOf(LicenceText.ODC_BY, LicenceText.EMT),
        declarations = listOf(licenceId(EMT_DATASET + "gtfs-de-emtmadrid", "odc-by")),
    ),
    crtmGtfs(id = "F13", mode = "CRTM interurban buses", item = "885399f83408473c8d815e40c5e702b7"),
)

private val bikes = listOf(
    Feed(
        id = "F17a",
        mode = "BiciMAD bikes",
        source = "[GBFS]($BICIMAD)",
        format = "GBFS 2.3",
        realTime = "yes, no key",
        licence = "Contradictory: [CC BY-NC](licenses/cc-by-nc-2.0.txt) in EMT's portal, " +
            "[EMT terms](licenses/emt.txt) in the city's. Treat it as non-commercial",
        probe = GbfsProbe(BICIMAD),
        licenceTexts = listOf(LicenceText.CC_BY_NC_2, LicenceText.EMT),
        declarations = listOf(
            licenceId(EMT_DATASET + "gbfs-general-bikeshare-feed-specification-de-bicimad", "cc-nc"),
            licenceId(CITY_DATASET + "900021-0-bicimad-gbfs", "emt-madrid"),
        ),
    ),
    Feed(
        id = "F17b",
        mode = "Bibo bikes (Boadilla del Monte)",
        source = "[GBFS]($BIBO/gbfs.json)",
        format = "GBFS 2.3",
        realTime = "yes, no key",
        licence = "[CC0 1.0](licenses/cc0-1.0.txt)",
        probe = GbfsProbe("$BIBO/gbfs.json"),
        licenceTexts = listOf(LicenceText.CC0),
        declarations = listOf(licenceId("$BIBO/es/system_information.json", "CC0-1.0")),
    ),
    Feed(
        id = "F17c",
        mode = "BiciBinRivas",
        source = "[GBFS]($RIVAS)",
        format = "GBFS 2.3",
        realTime = "yes, no key",
        licence = "**none published**",
        probe = GbfsProbe(RIVAS),
        licenceTexts = emptyList(),
        knownProblem = "neither the feed nor the operator's website gives a licence",
    ),
)

private val city = listOf(
    Feed(
        id = "F18",
        mode = "Parking, free spaces and rates",
        source = "[SOAP service]($PARKING_SERVICE?wsdl) of the city council",
        format = "SOAP / XML",
        realTime = "yes, no key; only some car parks",
        licence = "[CC BY 4.0](licenses/cc-by-4.0.txt)",
        probe = ParkingProbe(PARKING_SERVICE),
        licenceTexts = listOf(LicenceText.CC_BY_4),
        declarations = listOf(licenceId(CITY_DATASET + "50027-0-aparcamientosocupacionyservicios", "cc-by")),
    ),
    Feed(
        id = "F18b",
        mode = "Parking, list of public car parks",
        source = "[JSON]($CITY_PARKING)",
        format = "JSON-LD",
        realTime = "no",
        licence = "[CC BY 4.0](licenses/cc-by-4.0.txt)",
        probe = JsonListProbe(CITY_PARKING, listOf("@graph"), "car parks", "not stated"),
        licenceTexts = listOf(LicenceText.CC_BY_4),
        declarations = listOf(licenceId(CITY_DATASET + "202625-0-aparcamientos-publicos", "cc-by")),
    ),
    Feed(
        id = "F20",
        mode = "Weather",
        source = "[Open-Meteo]($WEATHER)",
        format = "JSON",
        realTime = "hourly forecast, no key",
        licence = "[Open-Meteo terms](licenses/open-meteo.txt): **non-commercial use only**; " +
            "data under [CC BY 4.0](licenses/cc-by-4.0.txt)",
        probe = JsonListProbe(WEATHER, listOf("hourly", "time"), "hourly values", "not stated"),
        licenceTexts = listOf(LicenceText.OPEN_METEO, LicenceText.CC_BY_4),
    ),
)

/** Every feed of docs/DATA_SOURCES.md, in the order of the document. */
val feeds: List<Feed> = metro + trainsAndBuses + bikes + city

private fun crtmGtfs(id: String, mode: String, item: String, knownProblem: String? = null) = Feed(
    id = id,
    mode = mode,
    source = "[CRTM GTFS]($CRTM_ITEMS/$item/data)",
    format = "GTFS",
    realTime = "none found",
    licence = "[CRTM licence](licenses/crtm.txt)",
    probe = GtfsProbe("$CRTM_ITEMS/$item/data"),
    licenceTexts = listOf(LicenceText.CRTM),
    declarations = listOf(crtmDeclaration(item)),
    knownProblem = knownProblem,
)

/** Open-data portals and GBFS give the licence in the same field. */
private fun licenceId(url: String, id: String) = LicenceDeclaration(url, """"license_id":"$id"""")

private fun crtmDeclaration(item: String) = LicenceDeclaration("$CRTM_ITEMS/$item?f=json", CRTM_LICENCE)
