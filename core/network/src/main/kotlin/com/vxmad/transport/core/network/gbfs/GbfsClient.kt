package com.vxmad.transport.core.network.gbfs

import com.vxmad.transport.core.network.TextFetcher
import com.vxmad.transport.core.network.decode
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.IOException
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private const val PREFERRED_LANGUAGE = "es"

/**
 * Reads bike systems in GBFS 2, the format of every operator of the app. Start with [discover].
 *
 * Every function blocks, and throws an [IOException] if there is no connection or the content is
 * not the expected one.
 */
class GbfsClient(private val fetcher: TextFetcher) {
    /** Reads which files the system has. [url] is that of its `gbfs.json`. */
    @Throws(IOException::class)
    fun discover(url: String): GbfsFeeds {
        val languages = fetch(url, DiscoveryJson.serializer()).data
        val language = languages[PREFERRED_LANGUAGE] ?: languages.values.firstOrNull()
            ?: throw IOException("GBFS without files: $url")
        return GbfsFeeds(language.feeds.associate { it.name to it.url })
    }

    @Throws(IOException::class)
    fun stations(feeds: GbfsFeeds): List<BikeStation> =
        fetch(feeds.require("station_information"), StationsJson.serializer(StationJson.serializer()))
            .data.stations.map { it.toStation() }

    @Throws(IOException::class)
    fun stationStatus(feeds: GbfsFeeds): LiveValue<List<BikeStationStatus>> =
        fetch(feeds.require("station_status"), StationsJson.serializer(StatusJson.serializer()))
            .toLiveValue { data -> data.stations.map { it.toStatus() } }

    /**
     * Counts the bikes that can be taken outside the stations. Returns null if the system does not
     * publish them, as BiciMAD.
     */
    @Throws(IOException::class)
    fun freeBikeCount(feeds: GbfsFeeds): LiveValue<Int>? =
        feeds.urls["free_bike_status"]?.let { url ->
            fetch(url, BikesJson.serializer()).toLiveValue { data -> data.bikes.count { it.isFree } }
        }

    private fun GbfsFeeds.require(name: String) = urls[name] ?: throw IOException("GBFS without $name")

    private fun <T> fetch(url: String, type: KSerializer<T>): DocumentJson<T> =
        fetcher.decode(url, DocumentJson.serializer(type))
}

@Serializable
private class DocumentJson<T>(
    @SerialName("last_updated") val lastUpdated: Long,
    @SerialName("ttl") val secondsToLive: Int = 0,
    val data: T,
) {
    fun <R> toLiveValue(transform: (T) -> R) =
        LiveValue(transform(data), Instant.fromEpochSeconds(lastUpdated), secondsToLive.seconds)
}

/** The files by language. */
private object DiscoveryJson {
    fun serializer() = kotlinx.serialization.serializer<Map<String, FeedsJson>>()
}

@Serializable
private class FeedsJson(val feeds: List<FeedJson>)

@Serializable
private class FeedJson(val name: String, val url: String)

@Serializable
private class StationsJson<T>(val stations: List<T>)

@Serializable
private class StationJson(
    @SerialName("station_id") val id: String,
    val name: String,
    val address: String? = null,
    val lat: Double,
    val lon: Double,
    val capacity: Int? = null,
    @SerialName("is_virtual_station") val isVirtual: Boolean = false,
) {
    fun toStation() = BikeStation(
        id = id,
        name = name.trim(),
        address = address?.trim()?.ifEmpty { null },
        latitude = lat,
        longitude = lon,
        capacity = capacity,
        isVirtual = isVirtual,
    )
}

@Serializable
private class StatusJson(
    @SerialName("station_id") val id: String,
    @SerialName("num_bikes_available") val bikesAvailable: Int,
    @SerialName("num_docks_available") val docksAvailable: Int? = null,
    @SerialName("is_installed") val isInstalled: Boolean,
    @SerialName("is_renting") val isRenting: Boolean,
    @SerialName("is_returning") val isReturning: Boolean,
    @SerialName("last_reported") val lastReported: Long? = null,
) {
    fun toStatus() = BikeStationStatus(
        stationId = id,
        bikesAvailable = bikesAvailable,
        docksAvailable = docksAvailable,
        isInstalled = isInstalled,
        isRenting = isRenting,
        isReturning = isReturning,
        reportedAt = lastReported?.takeIf { it > 0 }?.let(Instant::fromEpochSeconds),
    )
}

@Serializable
private class BikesJson(val bikes: List<BikeJson>)

@Serializable
private class BikeJson(
    @SerialName("is_reserved") val isReserved: Boolean,
    @SerialName("is_disabled") val isDisabled: Boolean,
    @SerialName("station_id") val stationId: String? = null,
) {
    /** The file also has the bikes of the stations, which are already in their status. */
    val isFree get() = !isReserved && !isDisabled && stationId == null
}
