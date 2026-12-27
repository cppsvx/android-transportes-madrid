package com.vxmad.transport.tools.feeds

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.w3c.dom.Document
import org.xml.sax.InputSource
import java.io.StringReader
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit
import javax.xml.parsers.DocumentBuilderFactory

/** What a working feed answered. */
class Evidence(val contentType: String, val findings: String, val cadence: String)

/** Checks that a feed works, or throws a [FeedException] that says why it does not. */
fun interface Probe {
    fun check(client: FeedClient, now: Instant): Evidence
}

/** A static GTFS file, with the real-time feeds in GTFS-RT JSON that belong to it. */
class GtfsProbe(
    private val url: String,
    private val tripUpdates: String? = null,
    private val otherRealTime: List<String> = emptyList(),
) : Probe {
    override fun check(client: FeedClient, now: Instant): Evidence {
        val download = client.get(url)
        val summary = GtfsSummary.read(download.body)
        val today = LocalDate.ofInstant(now, madrid)
        if (today !in summary.firstDay..summary.lastDay) {
            throw FeedException("does not cover today: ${summary.describe()}")
        }
        val realTime = listOfNotNull(tripUpdates?.let { matchTrips(it, client, now, summary.tripIds) }) +
            otherRealTime.map { describeRealTime(it, realTimeEntities(it, client, now).size) }
        return Evidence(
            contentType = download.contentType,
            findings = (listOf(summary.describe()) + realTime).joinToString(". "),
            cadence = download.lastModified?.let { "not stated; file dated $it" } ?: "not stated",
        )
    }

    private fun matchTrips(url: String, client: FeedClient, now: Instant, tripIds: Set<String>): String {
        val liveIds = realTimeEntities(url, client, now).mapNotNull { entity ->
            entity.jsonObject["tripUpdate"]?.jsonObject?.get("trip")?.jsonObject?.get("tripId")?.jsonPrimitive?.content
        }
        val matched = liveIds.count { it in tripIds }
        return "${describeRealTime(url, liveIds.size)}, $matched with a static `trip_id`"
    }

    private fun describeRealTime(url: String, count: Int) = "`${url.substringAfterLast('/')}`: $count live entries"

    private fun realTimeEntities(url: String, client: FeedClient, now: Instant): List<JsonElement> {
        val feed = client.get(url).json()
        val timestamp = feed.getValue("header").jsonObject.getValue("timestamp").jsonPrimitive.long
        requireRecent(url, Instant.ofEpochSecond(timestamp), now)
        return feed["entity"]?.jsonArray.orEmpty()
    }
}

/** A GBFS 2.x system, from its discovery file. */
class GbfsProbe(private val url: String) : Probe {
    override fun check(client: FeedClient, now: Instant): Evidence {
        val discovery = client.get(url)
        val feeds = discovery.json().getValue("data").jsonObject.values.first().jsonObject.getValue("feeds").jsonArray
            .associate { it.jsonObject.text("name") to it.jsonObject.text("url") }
        val stations = client.get(feeds.require("station_information")).json().stations()
        val statusFile = client.get(feeds.require("station_status")).json()
        val status = statusFile.stations()
        if (stations.isEmpty() || status.isEmpty()) throw FeedException("GBFS without stations")
        requireRecent("station_status", Instant.ofEpochSecond(statusFile.number("last_updated")), now)
        val bikes = status.sumOf { it.jsonObject.number("num_bikes_available") }
        return Evidence(
            contentType = discovery.contentType,
            findings = "${stations.size} stations, ${status.size} with status, $bikes bikes available",
            cadence = "new data in ${statusFile.number("ttl")} s (`ttl`)",
        )
    }

    private fun Map<String, String>.require(name: String) = this[name] ?: throw FeedException("GBFS without $name")

    private fun JsonObject.stations() = getValue("data").jsonObject.getValue("stations").jsonArray
}

/** The layers of an ArcGIS feature service, with the name to show for each one. */
class ArcGisProbe(private val url: String, private val layers: Map<Int, String>) : Probe {
    override fun check(client: FeedClient, now: Instant): Evidence {
        val contentType = client.get("$url?f=json").contentType
        val counts = layers.map { (layer, name) ->
            val answer = client.get("$url/$layer/query?where=1%3D1&returnCountOnly=true&f=json").json()
            // ArcGIS reports its errors with HTTP 200.
            val count = answer["count"]?.jsonPrimitive?.long ?: throw FeedException("layer $layer: $answer")
            if (count == 0L) throw FeedException("layer $layer is empty")
            "$count $name"
        }
        return Evidence(contentType, counts.joinToString(), "not stated")
    }
}

/** A JSON document that must have a non-empty list at [listPath]. */
class JsonListProbe(
    private val url: String,
    private val listPath: List<String>,
    private val unit: String,
    private val cadence: String,
) : Probe {
    override fun check(client: FeedClient, now: Instant): Evidence {
        val download = client.get(url)
        val parent = listPath.dropLast(1).fold(download.json()) { json, key -> json.getValue(key).jsonObject }
        val size = parent.getValue(listPath.last()).jsonArray.size
        if (size == 0) throw FeedException("no $unit")
        return Evidence(download.contentType, "$size $unit", cadence)
    }
}

/**
 * The SOAP service of the city council with the free spaces and the rates of the car parks.
 *
 * It refuses clients that send many requests, so this asks for the rates of only a few car parks, and slowly.
 */
class ParkingProbe(private val url: String) : Probe {
    override fun check(client: FeedClient, now: Instant): Evidence {
        val answer = call(client, "GetListParking", "<t:language>ES</t:language>")
        val list = answer.text().toXml()
        val details = list.texts("id").take(SAMPLE).map { id ->
            Thread.sleep(PAUSE_MILLIS)
            call(client, "GetDetailParking", detailRequest(id, now)).text().toXml()
        }
        return Evidence(answer.contentType, parkingSummary(list, details, now), cadence = "not stated")
    }

    private fun detailRequest(id: String, now: Instant): String {
        val date = LocalDateTime.ofInstant(now, madrid).truncatedTo(ChronoUnit.SECONDS)
        return "<t:parametersDetailParking><d:date>$date</d:date><d:family>001</d:family><d:id>$id</d:id>" +
            "<d:language>ES</d:language><d:publicData>true</d:publicData></t:parametersDetailParking>"
    }

    private fun call(client: FeedClient, operation: String, body: String): Download {
        val envelope = """
            <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/"
                xmlns:t="http://tempuri.org/" xmlns:d="http://schemas.datacontract.org/2004/07/InfoParking">
                <s:Body><t:$operation>$body</t:$operation></s:Body>
            </s:Envelope>
        """.trimIndent()
        return client.postSoap(url, "http://tempuri.org/iInfoParking/$operation", envelope)
    }

    private companion object {
        const val SAMPLE = 4
        const val PAUSE_MILLIS = 2_000L
    }
}

/** What the [list] of car parks and the [details] of some of them have inside. */
internal fun parkingSummary(list: Document, details: List<Document>, now: Instant): String {
    val count = list.texts("id").size
    val moments = list.texts("moment")
    val live = moments.count { isRecent(OffsetDateTime.parse(it).toInstant(), now) }
    if (live == 0) throw FeedException("$count car parks, none with recent occupancy")
    // A rate of 0 is one that nobody has filled in.
    val withRates = details.count { detail -> detail.texts("rate").any { it.toBigDecimal().signum() > 0 } }
    if (withRates == 0) throw FeedException("none of the ${details.size} car parks asked gives rates")
    return "$count car parks, ${moments.size} give free spaces, $live of them from the last hour; " +
        "$withRates of the ${details.size} asked give rates"
}

internal fun String.toXml(): Document {
    val factory = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
    }
    return factory.newDocumentBuilder().parse(InputSource(StringReader(this)))
}

private fun Document.texts(name: String): List<String> {
    val nodes = getElementsByTagNameNS("*", name)
    return List(nodes.length) { nodes.item(it).textContent.trim() }
}

internal fun Download.json(): JsonObject = Json.parseToJsonElement(text()).jsonObject

private fun JsonObject.text(key: String) = getValue(key).jsonPrimitive.content

private fun JsonObject.number(key: String) = getValue(key).jsonPrimitive.long

private val maxAge = Duration.ofHours(1)

private fun isRecent(time: Instant, now: Instant) = Duration.between(time, now).abs() <= maxAge

private fun requireRecent(name: String, time: Instant, now: Instant) {
    if (!isRecent(time, now)) throw FeedException("$name is old: $time")
}
