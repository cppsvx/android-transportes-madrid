package com.vxmad.transport.core.network.parking

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.Money
import com.vxmad.transport.core.common.parking.FreeSpaces
import com.vxmad.transport.core.common.parking.ParkingRate
import com.vxmad.transport.core.common.parking.RateUnit
import com.vxmad.transport.core.network.SoapSender
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.format
import kotlinx.datetime.format.char
import org.w3c.dom.Element
import java.io.IOException
import kotlin.time.Instant

private const val SERVICE = "https://servpub.madrid.es/MTPAR_WSINFO/InfoParking"
private const val ACTIONS = "http://tempuri.org/iInfoParking"

/** The service often marks the maximum of a day as a price per minute. No minute costs a euro. */
private val maxPricePerMinute = Money.ofCents(99)

private val dateFormat = LocalDateTime.Format {
    date(kotlinx.datetime.LocalDate.Formats.ISO)
    char('T')
    hour()
    char(':')
    minute()
    char(':')
    second()
}

/** A car park in the list of the service, which does not have the rates. */
data class ListedCarPark(
    val id: String,
    val name: String,
    val address: String?,
    val place: GeoPoint,
    /** Null if the car park does not send them. */
    val freeSpaces: FreeSpaces?,
)

/**
 * The service of the city council with its public car parks.
 *
 * It refuses who asks for many things, so the app must not ask for the rates of all of them: see F18 in
 * docs/DATA_SOURCES.md.
 */
class ParkingClient(private val sender: SoapSender) {
    /** It blocks. */
    @Throws(IOException::class)
    fun list(): List<ListedCarPark> {
        val answer = ask("GetListParking", "<t:language>ES</t:language>")
        return answer.all("lstParking").mapNotNull { it.toCarPark() }.ifEmpty { throw IOException("No car parks") }
    }

    /** Those of the car park [id] at the moment [at], in order. Empty if it does not say them. It blocks. */
    @Throws(IOException::class)
    fun rates(id: String, at: LocalDateTime): List<ParkingRate> {
        val answer = ask(
            operation = "GetDetailParking",
            body = "<t:parametersDetailParking><d:date>${at.format(dateFormat)}</d:date><d:family>001</d:family>" +
                "<d:id>$id</d:id><d:language>ES</d:language><d:publicData>true</d:publicData>" +
                "</t:parametersDetailParking>",
        )
        val details = answer.all("parkingDetails").firstOrNull() ?: throw IOException("No car park $id")
        return details.all("rates").mapNotNull { it.toRate() }.sortedBy { it.fromMinute }
    }

    private fun ask(operation: String, body: String): Element {
        val envelope = """<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" """ +
            """xmlns:t="http://tempuri.org/" xmlns:d="http://schemas.datacontract.org/2004/07/InfoParking">""" +
            "<s:Body><t:$operation>$body</t:$operation></s:Body></s:Envelope>"
        return sender.send(SERVICE, "$ACTIONS/$operation", envelope).toXml()
    }
}

private fun Element.toCarPark(): ListedCarPark? {
    val id = text("id")
    val name = text("name")
    val place = toPlace()
    if (id == null || name == null || place == null) return null
    return ListedCarPark(id, name, text("address"), place, all("occupation").firstOrNull()?.toFreeSpaces())
}

private fun Element.toPlace(): GeoPoint? {
    val latitude = text("latitude")?.toDoubleOrNull()
    val longitude = text("longitude")?.toDoubleOrNull()
    return if (latitude == null || longitude == null) null else GeoPoint(latitude, longitude)
}

private fun Element.toFreeSpaces(): FreeSpaces? {
    val count = text("free")?.toIntOrNull()
    val at = text("moment")?.let(Instant::parseOrNull)
    if (count == null || at == null) return null
    // When more cars come in than fit, the counter can go below zero.
    return FreeSpaces(count.coerceAtLeast(0), at)
}

private fun Element.toRate(): ParkingRate? {
    val from = text("minutesStayInitation")?.toIntOrNull()
    val to = text("minutesStayEnd")?.toIntOrNull()
    // With a price of zero, nobody has filled it in: it is not free.
    val price = text("rate")?.let(Money::parse)?.takeIf { it > Money.ZERO }
    if (from == null || to == null || price == null) return null
    val isPerMinute = text("periodPricing").equals("Minutos", ignoreCase = true) && price <= maxPricePerMinute
    return ParkingRate(from, to, price, if (isPerMinute) RateUnit.PER_MINUTE else RateUnit.TOTAL)
}
