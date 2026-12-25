package com.vxmad.transport.tools.feeds

import java.io.BufferedReader
import java.nio.file.Path
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.zip.ZipFile

/** The size of a GTFS file and the days it covers. It is not a parser: that is F02-T2. */
class GtfsSummary(
    /** Data rows of each table, by file name without `.txt`. */
    val rows: Map<String, Int>,
    val firstDay: LocalDate,
    val lastDay: LocalDate,
    val tripIds: Set<String>,
) {
    fun describe(): String =
        reportedTables.filter { it in rows }.joinToString { "${rows[it]} $it" } + "; calendar $firstDay to $lastDay"

    companion object {
        private val requiredTables = listOf("agency", "stops", "routes", "trips", "stop_times")
        private val reportedTables = listOf("routes", "stops", "trips", "stop_times", "shapes", "frequencies")

        fun read(zip: Path): GtfsSummary = ZipFile(zip.toFile()).use { file ->
            val rows = mutableMapOf<String, Int>()
            val days = mutableListOf<LocalDate>()
            var tripIds = emptySet<String>()
            file.entries().asSequence().filter { it.name.endsWith(".txt") }.forEach { entry ->
                val table = entry.name.removeSuffix(".txt")
                file.getInputStream(entry).bufferedReader().use { reader ->
                    when (table) {
                        "calendar" -> rows[table] = reader.readColumns("start_date", "end_date") { days += it.toDay() }
                        "calendar_dates" -> rows[table] = reader.readColumns("date") { days += it.toDay() }
                        "trips" -> tripIds = buildSet { rows[table] = reader.readColumns("trip_id") { add(it) } }
                        else -> rows[table] = reader.readColumns { }
                    }
                }
            }
            val missing = requiredTables.filter { rows.getOrDefault(it, 0) == 0 }
            if (missing.isNotEmpty()) throw FeedException("GTFS without ${missing.joinToString()}")
            if (days.isEmpty()) throw FeedException("GTFS without calendar")
            GtfsSummary(rows, days.min(), days.max(), tripIds)
        }

        private fun String.toDay(): LocalDate = LocalDate.parse(this, DateTimeFormatter.BASIC_ISO_DATE)
    }
}

/** Passes every value of the [names] columns to [onValue] and returns the number of data rows. */
private fun BufferedReader.readColumns(vararg names: String, onValue: (String) -> Unit): Int {
    val header = splitCsvLine(readLine().orEmpty().removePrefix("\uFEFF"))
    val indexes = names.map { name ->
        header.indexOf(name).also { if (it < 0) throw FeedException("GTFS without column $name") }
    }
    var count = 0
    lineSequence().filter { it.isNotBlank() }.forEach { line ->
        count++
        if (indexes.isNotEmpty()) {
            val values = splitCsvLine(line)
            indexes.forEach { onValue(values[it]) }
        }
    }
    return count
}

internal fun splitCsvLine(line: String): List<String> {
    val values = mutableListOf<String>()
    val value = StringBuilder()
    var isQuoted = false
    line.forEach { char ->
        when {
            char == '"' -> isQuoted = !isQuoted

            char == ',' && !isQuoted -> {
                values += value.trim().toString()
                value.clear()
            }

            else -> value.append(char)
        }
    }
    values += value.trim().toString()
    return values
}
