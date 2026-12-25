package com.vxmad.transport.core.network.gtfs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.InputStream

class CsvReaderTest {
    @Test
    fun `reads quotes, commas, accents and spaces`() {
        assertEquals(
            listOf(listOf("a", "Sol, Madrid", "", """dice "sí" y no""", """calle 6" ñ""")),
            rows("""a , "Sol, Madrid" ,,"dice ""sí"" y no",calle 6" ñ"""),
        )
    }

    @Test
    fun `skips the byte order mark and blank lines, and accepts Windows line breaks`() {
        val byteOrderMark = '\uFEFF'
        val file = listOf("${byteOrderMark}a,b", "", "1,", "").joinToString("\r\n")

        assertEquals(listOf(listOf("a", "b"), listOf("1", "")), rows(file))
    }

    @Test
    fun `an empty file has no rows`() {
        assertEquals(emptyList<List<String>>(), rows(""))
    }

    @Test
    fun `an open quote ends with its line`() {
        val csv = CsvReader("\"a,b\nc,d".byteInputStream())

        assertTrue(csv.next())
        assertTrue(csv.isQuoteOpen)
        assertTrue(csv.next())
        assertFalse(csv.isQuoteOpen)
        assertEquals(2, csv.line)
        assertEquals("d", csv.text(1))
    }

    @Test
    fun `rows longer than the buffers are read whole, even if the data comes in small pieces`() {
        val expected = List(20_000) { row -> List(40) { "ñ$row-$it" } }
        val bytes = expected.joinToString("\n") { it.joinToString(",") }.toByteArray()
        val slowInput = object : InputStream() {
            private val input = ByteArrayInputStream(bytes)

            override fun read() = input.read()

            override fun read(b: ByteArray, off: Int, len: Int) = input.read(b, off, minOf(len, 1000))
        }

        assertEquals(expected, rows(slowInput))
    }

    private fun rows(text: String) = rows(text.byteInputStream())

    private fun rows(input: InputStream): List<List<String>> {
        val csv = CsvReader(input)
        return buildList { while (csv.next()) add(List(csv.cellCount, csv::text)) }
    }
}
