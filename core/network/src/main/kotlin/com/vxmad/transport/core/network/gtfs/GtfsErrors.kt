package com.vxmad.transport.core.network.gtfs

import java.io.IOException

/** Why a row was left out. The rest of the feed is still read. */
sealed interface GtfsProblem {
    data class WrongCellCount(val expected: Int, val actual: Int) : GtfsProblem

    /** A quote that does not close before the end of the line. GTFS does not allow line breaks inside a value. */
    data object UnclosedQuote : GtfsProblem

    data class MissingValue(val column: String) : GtfsProblem

    /** It is not UTF-8. */
    data class InvalidText(val column: String, val value: String) : GtfsProblem

    data class InvalidNumber(val column: String, val value: String) : GtfsProblem

    data class InvalidTime(val column: String, val value: String) : GtfsProblem

    data class InvalidDate(val column: String, val value: String) : GtfsProblem

    data class InvalidColour(val column: String, val value: String) : GtfsProblem

    data class DuplicateId(val id: String) : GtfsProblem

    /** The row belongs to something that the feed does not have. */
    data class UnknownReference(val column: String, val value: String) : GtfsProblem
}

/** A row of [table], such as `stops.txt`, that was left out. [line] counts from 1, header included. */
data class GtfsRowError(val table: String, val line: Int, val problem: GtfsProblem)

/** The feed cannot be used at all. */
sealed class GtfsException(message: String) : IOException(message) {
    class MissingTable(val table: String) : GtfsException("GTFS without $table")

    class MissingColumn(val table: String, val column: String) : GtfsException("$table without the column $column")

    /** Rows that must be together are not. Joining them would mean keeping the whole table in memory. */
    class NotGrouped(val table: String, val id: String) : GtfsException("$table has the rows of $id in several places")
}
