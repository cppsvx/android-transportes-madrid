package com.vxmad.transport.core.network.gbfs

import kotlin.time.Duration
import kotlin.time.Instant

/** The address of each file of a bike system, by name, such as `station_status`. */
data class GbfsFeeds(val urls: Map<String, String>)

/** A place to take and leave bikes. It changes rarely. */
data class BikeStation(
    val id: String,
    val name: String,
    val address: String?,
    val latitude: Double,
    val longitude: Double,
    /** Null if the operator does not say. */
    val capacity: Int?,
    /** An area without docks, such as a painted rectangle. */
    val isVirtual: Boolean,
)

/** What there is in a station now. */
data class BikeStationStatus(
    val stationId: String,
    /** The bikes that can be taken. Those that are broken do not count. */
    val bikesAvailable: Int,
    /** The free docks. Null if the operator does not say; 0 can mean that the station has no docks. */
    val docksAvailable: Int?,
    /** False if the station is not in the street now. */
    val isInstalled: Boolean,
    val isRenting: Boolean,
    val isReturning: Boolean,
    /** When the station last sent its data. Null if the operator does not say. */
    val reportedAt: Instant?,
)

/** Something that changes often: when it was written, and how long to wait before asking for it again. */
data class LiveValue<out T>(val value: T, val updatedAt: Instant, val timeToLive: Duration)
