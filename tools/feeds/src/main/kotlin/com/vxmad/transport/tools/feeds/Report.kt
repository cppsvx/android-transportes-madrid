package com.vxmad.transport.tools.feeds

import java.time.LocalDate

enum class Status { VERIFIED, UNLICENSED, UNVERIFIED, BROKEN }

/** The result of checking one feed. [evidence] is null when the feed did not work. */
class FeedResult(val feed: Feed, val status: Status, val evidence: Evidence?, val problem: String?) {
    val isUnexpected get() = status != Status.VERIFIED && feed.knownProblem == null
}

/** The table of feeds of docs/DATA_SOURCES.md. */
fun feedTable(results: List<FeedResult>, date: LocalDate): String = table(
    listOf("ID", "Mode", "Source", "Format", "Real time", "Licence", "Status"),
    results.map { (it.feed.run { listOf(id, mode, source, format, realTime, licence) }) + "${it.status} $date" },
)

/** The table with what the feeds answered. */
fun findingsTable(results: List<FeedResult>): String = table(
    listOf("ID", "Content type", "Update cadence", "Findings"),
    results.map { result ->
        val problem = result.problem?.let { "**Problem:** $it" }
        listOf(
            result.feed.id,
            result.evidence?.contentType ?: "—",
            result.evidence?.cadence ?: "—",
            listOfNotNull(result.evidence?.findings, problem).joinToString(". "),
        )
    },
)

private fun table(header: List<String>, rows: List<List<String>>): String =
    (listOf(header, header.map { "---" }) + rows).joinToString("\n") { row ->
        row.joinToString(" | ", prefix = "| ", postfix = " |") { it.replace("|", "\\|").replace("\n", " ") }
    }

/** Replaces what is between the comments `<!-- name:start -->` and `<!-- name:end -->` of this document. */
fun String.replaceSection(name: String, content: String): String {
    val start = "<!-- $name:start -->"
    val end = "<!-- $name:end -->"
    val from = indexOf(start)
    val to = indexOf(end)
    require(from in 0 until to) { "The document needs the comments $start and $end, in that order" }
    val lineBreak = if ("\r\n" in this) "\r\n" else "\n"
    val section = "\n$content\n".replace("\n", lineBreak)
    return substring(0, from + start.length) + section + substring(to)
}
