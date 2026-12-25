package com.vxmad.transport.tools.feeds

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Path
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class GtfsSummaryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val tables = mapOf(
        "agency.txt" to lines("agency_id", "1"),
        "stops.txt" to lines("stop_id,stop_name", """1,"Sol, Madrid"""", "2,Atocha"),
        "routes.txt" to lines("route_id", "C1"),
        "trips.txt" to lines("\uFEFFroute_id,trip_id", "C1,T1", "C1,T2"),
        "stop_times.txt" to lines("trip_id", "T1", "T1", "T2", ""),
        "calendar.txt" to lines("service_id,start_date,end_date", "A,20261201,20261231"),
    )

    @Test
    fun `counts the rows, without the header and blank lines`() {
        val summary = GtfsSummary.read(zip(tables))

        assertEquals(2, summary.rows["stops"])
        assertEquals(3, summary.rows["stop_times"])
        assertEquals(setOf("T1", "T2"), summary.tripIds)
    }

    @Test
    fun `the days come from calendar and from calendar_dates`() {
        val dates = lines("service_id,date,exception_type", "A,20270106,1")
        val summary = GtfsSummary.read(zip(tables + ("calendar_dates.txt" to dates)))

        assertEquals(LocalDate.of(2026, 12, 1), summary.firstDay)
        assertEquals(LocalDate.of(2027, 1, 6), summary.lastDay)
    }

    @Test
    fun `a file without a required table is rejected`() {
        val error = assertThrows(FeedException::class.java) { GtfsSummary.read(zip(tables - "stop_times.txt")) }

        assertEquals("GTFS without stop_times", error.message)
    }

    @Test
    fun `commas inside quotes do not split a value`() {
        assertEquals(listOf("1", "Sol, Madrid", ""), splitCsvLine("""1,"Sol, Madrid","""))
    }

    private fun lines(vararg lines: String) = lines.joinToString("") { "$it\n" }

    private fun zip(files: Map<String, String>): Path {
        val file = folder.newFile()
        ZipOutputStream(file.outputStream()).use { zip ->
            files.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray())
            }
        }
        return file.toPath()
    }
}
