package com.vxmad.transport.tools.feeds

import kotlinx.serialization.SerializationException
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeoutException
import kotlin.system.exitProcess

/**
 * Checks every feed and writes the result in docs/DATA_SOURCES.md and docs/licenses.
 *
 * It fails when a feed that should work does not. The documents are written in any case.
 */
fun main(args: Array<String>) {
    val docs = File(args.single(), "docs")
    val now = Instant.now()
    val results = FeedClient().use { client ->
        val licences = saveLicences(client, docs.resolve("licenses"))
        feeds.map { feed ->
            checkFeed(feed, client, now, licences).also { println("${feed.id}: ${it.status} ${it.problem.orEmpty()}") }
        }
    }

    val document = docs.resolve("DATA_SOURCES.md")
    document.writeText(
        document.readText()
            .replaceSection("feeds", feedTable(results, LocalDate.ofInstant(now, madrid)))
            .replaceSection("findings", findingsTable(results)),
    )

    val unexpected = results.filter { it.isUnexpected }
    if (unexpected.isNotEmpty()) {
        System.err.println("Feeds with new problems: ${unexpected.joinToString { it.feed.id }}")
        exitProcess(1)
    }
}

/** Downloads every licence and returns the problem of those that cannot be read. */
private fun saveLicences(client: FeedClient, directory: File): Map<LicenceText, String> {
    directory.mkdirs()
    return LicenceText.entries.mapNotNull { licence ->
        attempt { licence.download(client) }.fold(
            onSuccess = { text ->
                val file = directory.resolve(licence.fileName)
                val content = listOf("Source: ${licence.url}", "", text, "").joinToString("\n")
                if (file.exists() && file.readText().replace("\r\n", "\n") != content) {
                    println("${licence.fileName}: THE LICENCE HAS CHANGED, read it again")
                }
                file.writeText(content)
                null
            },
            onFailure = { licence to "${licence.fileName}: ${it.message}" },
        )
    }.toMap()
}

private fun checkFeed(
    feed: Feed,
    client: FeedClient,
    now: Instant,
    licenceProblems: Map<LicenceText, String>,
): FeedResult {
    val evidence = attempt { feed.probe.check(client, now) }
        .getOrElse { return FeedResult(feed, Status.BROKEN, null, describeProblem(feed, it.message)) }
    val licenceProblem = feed.licenceTexts.firstNotNullOfOrNull { licenceProblems[it] }
        ?: attempt { feed.declarations.forEach { it.check(client) } }.exceptionOrNull()?.message
    return when {
        feed.licenceTexts.isEmpty() ->
            FeedResult(feed, Status.UNLICENSED, evidence, describeProblem(feed, "no licence"))

        licenceProblem != null -> FeedResult(feed, Status.UNVERIFIED, evidence, licenceProblem)

        else -> FeedResult(feed, Status.VERIFIED, evidence, problem = null)
    }
}

private fun describeProblem(feed: Feed, problem: String?) = listOfNotNull(problem, feed.knownProblem).joinToString(": ")

/** Runs [block], which uses the network, and turns what a bad answer can cause into a failed result. */
private fun <T> attempt(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: FeedException) {
        Result.failure(e)
    } catch (e: IOException) {
        Result.failure(e)
    } catch (e: ExecutionException) {
        Result.failure(e)
    } catch (e: TimeoutException) {
        Result.failure(FeedException("no answer in time: $e"))
    } catch (e: SerializationException) {
        Result.failure(FeedException("not JSON: ${e.message?.lineSequence()?.first()}"))
    } catch (e: NoSuchElementException) {
        Result.failure(FeedException("unexpected content: ${e.message}"))
    }
