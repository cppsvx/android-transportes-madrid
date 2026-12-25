package com.vxmad.transport.tools.feeds

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class LicencesTest {
    @Test
    fun `keeps the visible text of a page, one line per paragraph`() {
        val html = """
            <head><title>No</title></head>
            <script>var no = "<p>";</script>
            <h1>Condiciones</h1>
            <p>Se permite la <b>reutilizaci&oacute;n</b>
               con&nbsp;fines comerciales &#40;s&#xed;&#41;.</p>
        """.trimIndent()

        assertEquals(
            listOf("Condiciones", "Se permite la reutilización con fines comerciales (sí)."),
            htmlToText(html).lines(),
        )
    }

    @Test
    fun `cuts the licence out of the page`() {
        assertEquals("Licencia: texto", cutText("Menú Licencia: texto Pie", start = "Licencia", end = "Pie"))
        assertEquals("Licencia: texto", cutText("Menú Licencia: texto", start = "Licencia", end = null))
    }

    @Test
    fun `a page without the expected text is not taken as the licence`() {
        assertThrows(FeedException::class.java) { cutText("En mantenimiento", start = "Licencia", end = null) }
        assertThrows(FeedException::class.java) { cutText("Licencia", start = "Licencia", end = "Pie") }
    }
}
