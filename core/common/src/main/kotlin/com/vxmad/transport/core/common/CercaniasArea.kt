package com.vxmad.transport.core.common

/**
 * The networks of Cercanías, with Madrid first and then by name. Each one has its own lines, so there is a C1 in
 * most of them. [label] is a name, which is the same in every language.
 */
enum class CercaniasArea(internal val code: String, val label: String) {
    MADRID("10", "Madrid"),
    ASTURIAS("20", "Asturias"),
    BILBAO("60", "Bilbao"),
    CADIZ("31", "Cádiz"),
    CARTAGENA("45", "Cartagena"),
    FERROL("46", "Ferrol"),
    LEON("47", "León"),
    MALAGA("32", "Málaga"),
    MURCIA_ALICANTE("41", "Murcia/Alicante"),
    CATALONIA("51", "Rodalies de Catalunya"),
    SAN_SEBASTIAN("61", "San Sebastián"),
    SANTANDER("62", "Santander"),
    SEVILLE("30", "Sevilla"),
    VALENCIA("40", "Valencia"),
    ZARAGOZA("70", "Zaragoza"),
}

/** `10T0001C1` is a route of the area 10. */
private val renfeRouteId = Regex("""\d{2}T\d.*""")

/**
 * What Renfe calls the area of a line, or null in the other modes. Two lines with the same name are the same one
 * only if they have the same code. It is also there for an area that is not in [CercaniasArea].
 */
val RouteRef.areaCode: String?
    get() = if (mode == TransportMode.CERCANIAS && renfeRouteId.matches(id)) id.take(2) else null

val RouteRef.area: CercaniasArea?
    get() = areaCode?.let { code -> CercaniasArea.entries.find { it.code == code } }

/** False only for the lines of the other networks of Cercanías, also if their area is not in [CercaniasArea]. */
val RouteRef.isOfMadrid: Boolean
    get() = areaCode == null || area == CercaniasArea.MADRID
