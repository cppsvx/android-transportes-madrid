package com.vxmad.transport.core.common.search

import java.text.Normalizer
import java.util.Locale

private val accents = Regex("\\p{Mn}+")
private val separators = Regex("[^\\p{L}\\p{Nd}]+")

/** How the operators shorten the words of their stops, and how people type them. Without accents. */
private val abbreviations = mapOf(
    "av" to "avenida",
    "avda" to "avenida",
    "c" to "calle",
    "cno" to "camino",
    "ctra" to "carretera",
    "dr" to "doctor",
    "dra" to "doctora",
    "est" to "estacion",
    "fco" to "francisco",
    "gral" to "general",
    "gta" to "glorieta",
    "hosp" to "hospital",
    "ind" to "industrial",
    "ma" to "maria",
    "ntra" to "nuestra",
    "pl" to "plaza",
    "po" to "paseo",
    "pol" to "poligono",
    "polidep" to "polideportivo",
    "pte" to "puente",
    "pza" to "plaza",
    "sra" to "senora",
    "sta" to "santa",
    "sto" to "santo",
    "trva" to "travesia",
    "univ" to "universidad",
    "urb" to "urbanizacion",
)

/** Words that some operators leave out: `EST. ATOCHA` is `Estación de Atocha`, and EMT never writes `calle`. */
private val fillers = setOf("a", "calle", "de", "del", "el", "en", "la", "las", "los", "y")

/** A word in lower case and without accents, with its long form if it is an abbreviation. */
internal class SearchWord(val text: String) {
    private val longForm = abbreviations[text]

    val isFiller get() = (longForm ?: text) in fillers

    /** The user can still be typing [typed], so its start is enough. An abbreviation has to be whole. */
    fun matches(typed: SearchWord): Boolean =
        text.startsWith(typed.text) ||
            longForm?.startsWith(typed.text) == true ||
            (typed.longForm != null && (typed.longForm == text || typed.longForm == longForm))

    fun isSameAs(other: SearchWord) = (longForm ?: text) == (other.longForm ?: other.text)
}

internal fun searchWords(text: String): List<SearchWord> {
    // Without the space, "PºEXTREMADURA" would be one word.
    val spaced = text.replace("º", "o ").replace("ª", "a ")
    return Normalizer.normalize(spaced, Normalizer.Form.NFKD)
        .replace(accents, "")
        .lowercase(Locale.ROOT)
        .split(separators)
        .filter { it.isNotEmpty() }
        .map(::SearchWord)
}
