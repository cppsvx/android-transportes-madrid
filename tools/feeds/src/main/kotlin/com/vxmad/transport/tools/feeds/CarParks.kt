package com.vxmad.transport.tools.feeds

import com.vxmad.transport.core.network.HttpSoapSender
import com.vxmad.transport.core.network.SoapSender
import com.vxmad.transport.core.network.parking.CarParkCopy
import com.vxmad.transport.core.network.parking.ParkingClient
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import java.io.File
import java.time.Instant
import java.time.temporal.ChronoUnit

/** Slow enough for the service, which refuses who asks for many things. */
private const val PAUSE_MILLIS = 5_000L

private val carParkId = Regex("<d:id>(.+?)</d:id>")

/**
 * Writes the copy of the car parks that the app has inside, in the file of the first argument. The answers of the
 * service stay in the directory of the second one: if the service refuses the program, run it again later and it
 * goes on where it was. Delete that directory to ask for everything again.
 */
fun main(args: Array<String>) {
    val (copy, answers) = args.map(::File)
    val client = ParkingClient(SavedAnswers(answers))
    val listed = client.list()
    // The day of the oldest answer.
    val checkedAt = Instant.ofEpochMilli(File(answers, "list.xml").lastModified()).atZone(madrid)
    val now = LocalDateTime.parse(checkedAt.toLocalDateTime().truncatedTo(ChronoUnit.SECONDS).toString())
    val carParks = correctedCarParks(listed) { client.details(it, now) }

    copy.parentFile.mkdirs()
    copy.writeText(CarParkCopy(LocalDate.parse(checkedAt.toLocalDate().toString()), carParks).toJson() + "\n")
    println("${carParks.size} car parks, ${carParks.count { it.rates.isNotEmpty() }} with rates, in $copy")
}

/** Asks the service only for what is not in [directory] yet. */
private class SavedAnswers(private val directory: File) : SoapSender {
    private val service = HttpSoapSender()

    override fun send(url: String, action: String, envelope: String): String {
        val name = carParkId.find(envelope)?.groupValues?.get(1) ?: "list"
        val file = File(directory, "$name.xml")
        if (!file.exists()) {
            Thread.sleep(PAUSE_MILLIS)
            val answer = service.send(url, action, envelope)
            directory.mkdirs()
            file.writeText(answer)
        }
        return file.readText()
    }
}
