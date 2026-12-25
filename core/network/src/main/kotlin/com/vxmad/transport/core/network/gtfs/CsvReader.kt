package com.vxmad.transport.core.network.gtfs

import java.io.InputStream

private const val BUFFER_SIZE = 64 * 1024
private const val INITIAL_ROW_SIZE = 512
private const val INITIAL_CELLS = 32
private const val END_OF_FILE = -1
private const val LINE_BREAK = '\n'.code
private const val COMMA = ','.code
private const val QUOTE = '"'.code
private const val SPACE = ' '.code
private const val BYTE_MASK = 0xFF
private val byteOrderMark = listOf(0xEF, 0xBB, 0xBF)

/**
 * Reads a UTF-8 CSV file row by row. It keeps only the current row, as bytes, and creates a String
 * only for the cells that are asked for: the largest table has 272 MB, and most of it is not used.
 */
internal class CsvReader(input: InputStream) {
    private val bytes = ByteReader(input)

    /** The cells of the row one after another, without commas or the quotes around them. */
    private var row = ByteArray(INITIAL_ROW_SIZE)
    private var rowSize = 0
    private var cellEnds = IntArray(INITIAL_CELLS)

    var cellCount = 0
        private set

    /** The line of the current row, from 1. */
    var line = 0
        private set

    /** True if the current row ended inside a quoted value. */
    var isQuoteOpen = false
        private set

    init {
        byteOrderMark.forEach { if (bytes.peek() == it) bytes.next() }
    }

    /** Moves to the next row that is not blank. Returns false at the end of the file. */
    fun next(): Boolean {
        while (bytes.peek() != END_OF_FILE) {
            readRow()
            if (cellCount > 1 || !isBlank(0)) return true
        }
        return false
    }

    fun isBlank(cell: Int): Boolean = isBlank(cellStart(cell), cellEnds[cell])

    /** The value of a cell, without the spaces around it. */
    fun text(cell: Int): String {
        var start = cellStart(cell)
        var end = cellEnds[cell]
        while (start < end && isSpace(start)) start++
        while (end > start && isSpace(end - 1)) end--
        return String(row, start, end - start, Charsets.UTF_8)
    }

    private fun isBlank(start: Int, end: Int): Boolean {
        for (index in start until end) if (!isSpace(index)) return false
        return true
    }

    private fun cellStart(cell: Int) = if (cell == 0) 0 else cellEnds[cell - 1]

    /** The bytes of letters with accents are negative. */
    private fun isSpace(index: Int) = row[index] in 0..SPACE

    private fun readRow() {
        rowSize = 0
        cellCount = 0
        isQuoteOpen = false
        line++
        while (true) {
            val byte = bytes.next()
            // The most common case goes first.
            when {
                byte > COMMA -> append(byte)
                byte == END_OF_FILE || byte == LINE_BREAK -> break
                byte == QUOTE -> readQuote()
                byte == COMMA && !isQuoteOpen -> endCell()
                else -> append(byte)
            }
        }
        endCell()
    }

    private fun readQuote() {
        when {
            !isQuoteOpen && isBlank(cellStart(cellCount), rowSize) -> isQuoteOpen = true

            // Not at the start of the value, so it is part of the text.
            !isQuoteOpen -> append(QUOTE)

            bytes.peek() == QUOTE -> append(bytes.next())

            else -> isQuoteOpen = false
        }
    }

    private fun append(byte: Int) {
        if (rowSize == row.size) row = row.copyOf(rowSize * 2)
        row[rowSize++] = byte.toByte()
    }

    private fun endCell() {
        if (cellCount == cellEnds.size) cellEnds = cellEnds.copyOf(cellCount * 2)
        cellEnds[cellCount++] = rowSize
    }
}

/** Reads bytes one by one, as numbers from 0 to 255 or [END_OF_FILE]. */
private class ByteReader(private val input: InputStream) {
    private val buffer = ByteArray(BUFFER_SIZE)
    private var position = 0
    private var limit = 0

    fun peek(): Int {
        if (position >= limit) {
            position = 0
            limit = input.read(buffer)
        }
        return if (limit <= 0) END_OF_FILE else buffer[position].toInt() and BYTE_MASK
    }

    fun next(): Int {
        // Almost always there is a byte ready, and this runs for each byte of the file.
        if (position < limit) return buffer[position++].toInt() and BYTE_MASK
        return peek().also { position++ }
    }
}
