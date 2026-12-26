package com.vxmad.transport.core.common

import kotlin.math.roundToInt

private const val PRECISION = 1e5
private const val BITS_PER_CHARACTER = 5
private const val CHARACTER_MASK = 0x1F
private const val MORE_CHARACTERS = 0x20
private const val FIRST_CHARACTER = 63

/**
 * Writes the points of a path in Google's encoded polyline format, with five decimals (about one
 * metre). It takes about two characters per point in the most detailed shapes of the feeds.
 */
class PolylineEncoder {
    private val text = StringBuilder()
    private var lastLatitude = 0
    private var lastLongitude = 0

    /** Adds a point, unless it is the same as the last one after rounding it. */
    fun add(latitude: Double, longitude: Double) {
        val roundLatitude = (latitude * PRECISION).roundToInt()
        val roundLongitude = (longitude * PRECISION).roundToInt()
        val isRepeated = roundLatitude == lastLatitude && roundLongitude == lastLongitude
        if (isRepeated && text.isNotEmpty()) return
        append(roundLatitude - lastLatitude)
        append(roundLongitude - lastLongitude)
        lastLatitude = roundLatitude
        lastLongitude = roundLongitude
    }

    fun encoded(): String = text.toString()

    private fun append(difference: Int) {
        // The sign goes in the last bit.
        var rest = if (difference < 0) (difference shl 1).inv() else difference shl 1
        while (rest >= MORE_CHARACTERS) {
            text.append(Char((MORE_CHARACTERS or (rest and CHARACTER_MASK)) + FIRST_CHARACTER))
            rest = rest shr BITS_PER_CHARACTER
        }
        text.append(Char(rest + FIRST_CHARACTER))
    }
}

/**
 * Reads the points that [PolylineEncoder] wrote, in the same order.
 *
 * @throws IllegalArgumentException if [encoded] is cut or has characters of something else.
 */
fun decodePolyline(encoded: String): List<GeoPoint> {
    val differences = PolylineDifferences(encoded)
    val points = ArrayList<GeoPoint>()
    var latitude = 0
    var longitude = 0
    while (differences.hasNext()) {
        latitude += differences.next()
        longitude += differences.next()
        points += GeoPoint(latitude / PRECISION, longitude / PRECISION)
    }
    return points
}

/** The numbers of an encoded polyline: a latitude, a longitude, a latitude... */
private class PolylineDifferences(private val encoded: String) {
    private var position = 0

    fun hasNext() = position < encoded.length

    fun next(): Int {
        var value = 0
        var shift = 0
        do {
            val bits = nextBits()
            value = value or ((bits and CHARACTER_MASK) shl shift)
            shift += BITS_PER_CHARACTER
        } while (bits >= MORE_CHARACTERS)
        // The sign is in the last bit.
        return if (value and 1 == 1) (value shr 1).inv() else value shr 1
    }

    private fun nextBits(): Int {
        require(hasNext()) { "The polyline is cut at $position" }
        val bits = encoded[position].code - FIRST_CHARACTER
        require(bits in 0..(MORE_CHARACTERS or CHARACTER_MASK)) { "Not a polyline: wrong character at $position" }
        position++
        return bits
    }
}
