package com.vxmad.transport.core.network.crtm

private val word = Regex("[\\p{L}\\d]+")
private val romanNumber = Regex("[IVX]{2,}")
private val smallWords = setOf("de", "del", "el", "la", "las", "los", "y")

/**
 * CRTM writes the names in capitals: `PLAZA DE ESPAÑA` is `Plaza de España`. Most of them have no
 * accents, and they are left like that.
 */
internal fun stationName(capitals: String): String = word.replace(capitals.trim()) { match ->
    val lowercase = match.value.lowercase()
    when {
        romanNumber.matches(match.value) -> match.value
        match.range.first > 0 && lowercase in smallWords -> lowercase
        else -> lowercase.replaceFirstChar { it.uppercase() }
    }
}
