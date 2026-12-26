package com.vxmad.transport.core.common.search

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.metresTo
import java.text.Collator
import java.util.Locale

/** The signs of some stops have zeros in front of the number, and people do not type them. */
private fun plainCode(code: String) = code.trim().trimStart('0').uppercase(Locale.ROOT)

/**
 * Finds stops by the words of their name, or of their description, which is often the address, and by
 * the number on their sign.
 *
 * Accents, capital letters and the order of the words do not matter, and the start of a word is
 * enough. Creating it takes much longer than a search, so do it once, in the background.
 */
class StopSearchIndex(stops: Collection<Stop>) {
    private class Entry(val stop: Stop) {
        val name = searchWords(stop.name)
        val aliases = stop.description?.let(::searchWords).orEmpty()
        val code = stop.code?.let(::plainCode)
    }

    private class Match(val stop: Stop, val rank: Rank, val hasWholeWords: Boolean)

    /** How well a stop matches, from best to worst. */
    private enum class Rank { SAME_CODE, SAME_NAME, START_OF_NAME, NAME, ALIAS }

    /** In alphabetical order, so that a search does not have to compare names. */
    private val entries: List<Entry> = run {
        // In Spanish, "ñ" goes after "n", and accents do not change the order.
        val collator = Collator.getInstance(Locale.forLanguageTag("es"))
        stops.map { it to collator.getCollationKey(it.name) }
            .sortedWith(compareBy({ (_, key) -> key }, { (stop, _) -> stop.id }))
            .map { (stop, _) -> Entry(stop) }
    }

    val isEmpty get() = entries.isEmpty()

    /**
     * The best [limitPerMode] stops of each mode for [query], the best ones first. A mode without
     * results is not in the map. A query without letters or numbers finds nothing.
     *
     * With [near], the stops of a street go from near to far. Those that only have a longer word, such
     * as "Solano" for "sol", go after them.
     */
    fun search(query: String, limitPerMode: Int, near: GeoPoint? = null): Map<TransportMode, List<Stop>> {
        val typed = searchWords(query)
        if (typed.isEmpty()) return emptyMap()
        val required = typed.filterNot { it.isFiller }.ifEmpty { typed }
        val code = plainCode(query)
        return entries
            .mapNotNull { entry ->
                val rank = if (entry.code == code) Rank.SAME_CODE else entry.rank(typed, required)
                rank?.let { Match(entry.stop, it, required.all { word -> entry.hasWhole(word) }) }
            }
            .run { if (near == null) sortedBy { it.rank } else sortedFrom(near) }
            .groupBy({ it.stop.mode }, { it.stop })
            .mapValues { (_, stops) -> stops.take(limitPerMode) }
            .toSortedMap()
    }

    private fun List<Match>.sortedFrom(place: GeoPoint): List<Match> =
        map { it to place.metresTo(it.stop.place) }
            .sortedWith(
                compareBy({ (it, _) -> it.rank != Rank.SAME_CODE }, { (it, _) -> !it.hasWholeWords }, { it.second }),
            )
            .map { (match, _) -> match }

    private fun Entry.rank(typed: List<SearchWord>, required: List<SearchWord>): Rank? = when {
        required.all { word -> name.any { it.matches(word) } } -> when {
            !name.startsWith(typed) -> Rank.NAME
            name.size == typed.size && name.last().isSameAs(typed.last()) -> Rank.SAME_NAME
            else -> Rank.START_OF_NAME
        }

        required.all { word -> name.any { it.matches(word) } || aliases.any { it.matches(word) } } -> Rank.ALIAS

        else -> null
    }

    private fun Entry.hasWhole(word: SearchWord) = (name + aliases).any { it.isSameAs(word) }

    private fun List<SearchWord>.startsWith(typed: List<SearchWord>) =
        size >= typed.size && typed.indices.all { this[it].matches(typed[it]) }
}
