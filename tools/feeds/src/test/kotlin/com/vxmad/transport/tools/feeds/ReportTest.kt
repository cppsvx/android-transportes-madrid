package com.vxmad.transport.tools.feeds

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ReportTest {
    private val document = documentWith("old")

    @Test
    fun `replaces only the text between the comments`() {
        assertEquals(documentWith("new"), document.replaceSection("feeds", "new"))
    }

    @Test
    fun `keeps the line breaks of the document`() {
        val windowsDocument = document.replace("\n", "\r\n")

        assertEquals(
            documentWith("a", "b").replace("\n", "\r\n"),
            windowsDocument.replaceSection("feeds", "a\nb"),
        )
    }

    @Test
    fun `a document without the comments is not touched`() {
        assertThrows(IllegalArgumentException::class.java) { "Text".replaceSection("feeds", "new") }
    }

    @Test
    fun `the status has the date, and a broken feed shows its problem`() {
        val result = FeedResult(feed(), Status.BROKEN, evidence = null, problem = "HTTP 403")

        val row = feedTable(listOf(result), LocalDate.of(2026, 12, 25)).lines().last()
        assertEquals("| F99 | Mode | Source | GTFS | no | Licence | BROKEN 2026-12-25 |", row)
        assertEquals("| F99 | — | — | **Problem:** HTTP 403 |", findingsTable(listOf(result)).lines().last())
    }

    @Test
    fun `only new problems are unexpected`() {
        assertTrue(FeedResult(feed(), Status.BROKEN, null, "HTTP 500").isUnexpected)
        assertFalse(FeedResult(feed(knownProblem = "closed"), Status.BROKEN, null, "HTTP 403").isUnexpected)
    }

    @Test
    fun `the feeds have different identifiers`() {
        assertEquals(feeds.size, feeds.map { it.id }.toSet().size)
    }

    private fun documentWith(vararg section: String) =
        (listOf("Before", "<!-- feeds:start -->") + section + listOf("<!-- feeds:end -->", "After")).joinToString("\n")

    private fun feed(knownProblem: String? = null) = Feed(
        id = "F99",
        mode = "Mode",
        source = "Source",
        format = "GTFS",
        realTime = "no",
        licence = "Licence",
        probe = { _, _ -> Evidence("text/plain", "nothing", "never") },
        licenceTexts = emptyList(),
        knownProblem = knownProblem,
    )
}
