package com.vxmad.transport.core.network.gtfs

import kotlinx.datetime.LocalDate
import java.io.InputStream

private const val DATE_LENGTH = 8
private const val COLOUR_LENGTH = 6
private const val HEXADECIMAL = 16
private const val MAX_LATITUDE = 90.0
private const val MAX_LONGITUDE = 180.0

/** What the bytes that are not UTF-8 turn into. */
private const val REPLACEMENT_CHARACTER = '\uFFFD'

/** How to read a value from its text. [parse] returns null if the text is not valid. */
internal class GtfsType<T : Any>(
    val problem: (column: String, value: String) -> GtfsProblem,
    val parse: (String) -> T?,
)

internal object GtfsTypes {
    val text = GtfsType(GtfsProblem::InvalidText) { text -> text.takeIf { REPLACEMENT_CHARACTER !in it } }
    val int = GtfsType(GtfsProblem::InvalidNumber, String::toIntOrNull)
    val latitude = degrees(MAX_LATITUDE)
    val longitude = degrees(MAX_LONGITUDE)
    val time = GtfsType(GtfsProblem::InvalidTime, GtfsTime::parse)
    val date = GtfsType(GtfsProblem::InvalidDate) { text ->
        text.takeIf { it.length == DATE_LENGTH }?.let { LocalDate.Formats.ISO_BASIC.parseOrNull(it) }
    }

    /** `RRGGBB`. */
    val colour = GtfsType(GtfsProblem::InvalidColour) { text ->
        text.takeIf { it.length == COLOUR_LENGTH && it.all(Char::isLetterOrDigit) }?.toIntOrNull(HEXADECIMAL)
    }

    private fun degrees(limit: Double) = GtfsType(GtfsProblem::InvalidNumber) { text ->
        parseDouble(text)?.takeIf { it >= -limit && it <= limit }
    }

    /** Faster than `toDoubleOrNull`, which checks the text first. The largest table has millions of numbers. */
    private fun parseDouble(text: String): Double? = try {
        text.toDouble()
    } catch (_: NumberFormatException) {
        null
    }
}

/** A column of a table. [index] is negative if the table does not have it. */
internal class GtfsColumn<T : Any>(val name: String, val index: Int, val type: GtfsType<T>)

/** Stops the parsing of the current row only, so it has no stack trace: it can happen many times. */
internal class RejectedRowException(val problem: GtfsProblem) : Exception(null, null, false, false)

/** One table of a feed. [get] and [orNull] read the current row, or throw [RejectedRowException]. */
internal class GtfsTable(private val name: String, input: InputStream) {
    private val csv = CsvReader(input)
    private val header = if (csv.next()) List(csv.cellCount, csv::text) else emptyList()

    fun <T : Any> required(column: String, type: GtfsType<T>): GtfsColumn<T> =
        optional(column, type).also { if (it.index < 0) throw GtfsException.MissingColumn(name, column) }

    fun <T : Any> optional(column: String, type: GtfsType<T>) = GtfsColumn(column, header.indexOf(column), type)

    /** Calls [onRow] for each row. The rows that it cannot parse go to [onRejected]. */
    fun forEachRow(onRejected: (GtfsRowError) -> Unit, onRow: () -> Unit) {
        while (csv.next()) {
            try {
                checkCells()
                onRow()
            } catch (e: RejectedRowException) {
                onRejected(GtfsRowError(name, csv.line, e.problem))
            }
        }
    }

    private fun checkCells() {
        if (csv.isQuoteOpen) reject(GtfsProblem.UnclosedQuote)
        if (csv.cellCount != header.size) reject(GtfsProblem.WrongCellCount(header.size, csv.cellCount))
    }

    operator fun <T : Any> get(column: GtfsColumn<T>): T =
        orNull(column) ?: reject(GtfsProblem.MissingValue(column.name))

    /** Null if the value is blank or the table does not have the column. */
    fun <T : Any> orNull(column: GtfsColumn<T>): T? {
        if (column.index < 0 || csv.isBlank(column.index)) return null
        val text = csv.text(column.index)
        return column.type.parse(text) ?: reject(column.type.problem(column.name, text))
    }

    fun reject(problem: GtfsProblem): Nothing = throw RejectedRowException(problem)
}
