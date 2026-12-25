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
