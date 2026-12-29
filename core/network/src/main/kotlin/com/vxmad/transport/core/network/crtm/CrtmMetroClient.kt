package com.vxmad.transport.core.network.crtm

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.network.TextFetcher
import com.vxmad.transport.core.network.decode
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.IOException
import java.security.MessageDigest

// The layers of the service.
private const val STATIONS = 0
private const val SEGMENTS = 4
private const val CALLS = 5

/** About a metre, in degrees. The original paths have thousands of points that nobody can see. */
private const val PATH_TOLERANCE = "0.00001"

/**
 * The parts of a line where passengers change trains have a letter (`10a`, `10b`), and the two
 * directions of a circular line have a number (`6-1`, `6-2`).
 */
private val lineCode = Regex("(.+?)(?:[aAbB]|-([12]))?")

/** The lines of light metro that go with Metro: ML1, ML2 and ML3. The 4 is the tram of Parla. */
private val lightMetroLines = setOf("1", "2", "3")
private const val LIGHT_METRO_PREFIX = "ML"

/** Reads the networks of Metro and light metro from the map services of CRTM (docs/DATA_SOURCES.md, F10b and F10c). */
class CrtmMetroClient(private val fetcher: TextFetcher) {
    /**
     * It blocks. The addresses are those of each `FeatureServer`. Throws an [IOException] if there is no
     * connection or the content is not the expected one.
     */
    @Throws(IOException::class)
    fun network(metroUrl: String, lightMetroUrl: String): MetroNetwork {
        val digest = MessageDigest.getInstance("SHA-256")
        val hashingFetcher = TextFetcher { url -> fetcher.fetch(url).also { digest.update(it.toByteArray()) } }
        val metro = Service(metroUrl, hashingFetcher).network()
        val lightMetro = Service(lightMetroUrl, hashingFetcher).network()
        return MetroNetwork(
            stations = metro.stations + lightMetro.stations.asLightMetro(metro.stations),
            itineraries = metro.itineraries + lightMetro.itineraries
                .filter { it.line in lightMetroLines }
                .map { it.copy(line = LIGHT_METRO_PREFIX + it.line) },
            version = digest.digest().joinToString("") { "%02x".format(it) },
        )
    }
}

/**
 * Each service numbers its complexes from 1, so the same number is another place. The stations that light
 * metro shares with Metro have the same name in both, and get the complex of Metro.
 */
private fun List<MetroStation>.asLightMetro(ofMetro: List<MetroStation>): List<MetroStation> {
    val complexOf = ofMetro.associate { it.name to it.complexId }
    return map { it.copy(complexId = complexOf[it.name] ?: (LIGHT_METRO_PREFIX + it.complexId), isLightMetro = true) }
}

private class ServiceNetwork(val stations: List<MetroStation>, val itineraries: List<MetroItinerary>)

private class Service(private val url: String, private val fetcher: TextFetcher) {
    fun network(): ServiceNetwork {
        val stations = read(STATIONS, StationJson.FIELDS, StationJson.serializer())
        val segments = read(SEGMENTS, SegmentJson.FIELDS, SegmentJson.serializer())
        val calls = read(CALLS, CallJson.FIELDS, CallJson.serializer())
        return ServiceNetwork(
            stations = stations.mapNotNull { it.toStation() },
            itineraries = itineraries(calls.map { it.attributes }, segments),
        )
    }

    fun <T> read(layer: Int, fields: String, type: KSerializer<T>): List<FeatureJson<T>> {
        val query = "where=1%3D1&outFields=$fields&orderByFields=OBJECTID&outSR=4326&geometryPrecision=6" +
            "&maxAllowableOffset=$PATH_TOLERANCE&f=json"
        val answer = fetcher.decode("$url/$layer/query?$query", LayerJson.serializer(type))
        if (answer.isCut) throw IOException("Layer $layer of $url does not fit in one answer")
        return answer.features
    }
}

private fun itineraries(calls: List<CallJson>, segments: List<FeatureJson<SegmentJson>>): List<MetroItinerary> {
    val paths = segments.associate { it.attributes to it.geometry?.toPath().orEmpty() }
    return calls.groupBy { it.itinerary }.map { (id, unordered) ->
        val ordered = unordered.sortedBy { it.order }
        val (line, circularDirection) = checkNotNull(lineCode.matchEntire(ordered.first().line)).destructured
        // The first station has no segment before it.
        val parts = ordered.drop(1).map { paths[SegmentJson(id, it.order)].orEmpty() }
        MetroItinerary(
            id = id,
            line = line,
            direction = if (circularDirection.ifEmpty { ordered.first().direction } == "1") 0 else 1,
            stationIds = ordered.map { it.stationId },
            path = if (parts.any { it.isEmpty() }) null else parts.flatten().withoutRepeated(),
        )
    }
}

/** Each segment starts where the previous one ends. */
private fun List<GeoPoint>.withoutRepeated() = filterIndexed { index, point -> index == 0 || point != this[index - 1] }

@Serializable
private class LayerJson<T>(
    val features: List<FeatureJson<T>>,
    @SerialName("exceededTransferLimit") val isCut: Boolean = false,
)

@Serializable
private class FeatureJson<T>(val attributes: T, val geometry: GeometryJson? = null)

/** A point or a line, in degrees. */
@Serializable
private class GeometryJson(
    val x: Double? = null,
    val y: Double? = null,
    val paths: List<List<List<Double>>> = emptyList(),
) {
    fun toPoint(): GeoPoint? = if (x == null || y == null) null else GeoPoint(latitude = y, longitude = x)

    fun toPath(): List<GeoPoint> = paths.flatten().map { (x, y) -> GeoPoint(latitude = y, longitude = x) }
}

@Serializable
private class StationJson(
    @SerialName("IDESTACION") val id: String,
    @SerialName("CODIGOCTMESTACIONREDMETRO") val complexId: String? = null,
    @SerialName("DENOMINACION") val name: String? = null,
    @SerialName("TIPOVIA") val streetType: String? = null,
    @SerialName("PARTICULA") val particle: String? = null,
    @SerialName("NOMBREVIA") val street: String? = null,
    @SerialName("NUMEROPORTAL") val number: String? = null,
    /** `T` is the whole station, `P` a part of it and `N` nothing. */
    @SerialName("GRADOACCESIBILIDAD") val accessibility: String? = null,
) {
    fun address(): String? = street?.let {
        // The particle can be a space.
        listOfNotNull(streetType, particle, it).filter(String::isNotBlank).joinToString(" ") +
            number?.let { number -> ", $number" }.orEmpty()
    }

    companion object {
        const val FIELDS = "IDESTACION,CODIGOCTMESTACIONREDMETRO,DENOMINACION,TIPOVIA,PARTICULA,NOMBREVIA," +
            "NUMEROPORTAL,GRADOACCESIBILIDAD"
    }
}

/** Null for the rows that CRTM has left almost empty. */
private fun FeatureJson<StationJson>.toStation(): MetroStation? = with(attributes) {
    MetroStation(
        id = id,
        complexId = complexId ?: return null,
        name = stationName(name ?: return null),
        address = address(),
        location = geometry?.toPoint() ?: return null,
        isWheelchairAccessible = when (accessibility) {
            "T" -> true
            "N" -> false
            else -> null
        },
    )
}

/** The piece of track that arrives at a station. */
@Serializable
private data class SegmentJson(
    @SerialName("CODIGOITINERARIO") val itinerary: Int,
    @SerialName("NUMEROORDEN") val order: Int,
) {
    companion object {
        const val FIELDS = "CODIGOITINERARIO,NUMEROORDEN"
    }
}

/** A station of an itinerary. */
@Serializable
private class CallJson(
    @SerialName("CODIGOITINERARIO") val itinerary: Int,
    @SerialName("NUMEROLINEAUSUARIO") val line: String,
    @SerialName("SENTIDO") val direction: String,
    @SerialName("NUMEROORDEN") val order: Int,
    @SerialName("IDFESTACION") val stationId: String,
) {
    companion object {
        const val FIELDS = "CODIGOITINERARIO,NUMEROLINEAUSUARIO,SENTIDO,NUMEROORDEN,IDFESTACION"
    }
}
