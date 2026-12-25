package com.vxmad.transport.tools.feeds

/**
 * The text of a licence, kept in `docs/licenses`.
 *
 * On a web page, the text goes from [start] to just before [end]. Without them, it is the whole document.
 */
enum class LicenceText(val fileName: String, val url: String, val start: String? = null, val end: String? = null) {
    CRTM("crtm.txt", "https://www.crtm.es/licencia-de-uso/", "Licencia de datos estáticos del Consorcio", "© CRTM"),
    EMT("emt.txt", "https://mobilitylabs.emtmadrid.es/sip/terms-of-use", "CONDICIONES GENERALES DE USO", "© 2"),
    RENFE("renfe.txt", "https://data.renfe.com/legal", "Condiciones legales", "Renfe. Todos los derechos"),
    OPEN_METEO("open-meteo.txt", "https://open-meteo.com/en/terms", "Terms of Use", "Open-Meteo\nFeatures"),
    CC_BY_4("cc-by-4.0.txt", "https://creativecommons.org/licenses/by/4.0/legalcode.txt"),
    CC0("cc0-1.0.txt", "https://creativecommons.org/publicdomain/zero/1.0/legalcode.txt"),
    CC_BY_NC_2(
        "cc-by-nc-2.0.txt",
        "https://creativecommons.org/licenses/by-nc/2.0/legalcode",
        "Attribution-NonCommercial 2.0 Generic",
        "About Creative Commons",
    ),
    ODC_BY("odc-by-1.0.txt", "https://opendatacommons.org/licenses/by/odc_by_1.0_public_text.txt"),
    ;

    fun download(client: FeedClient): String {
        val body = client.get(url).text()
        return if (start == null) body.replace("\r\n", "\n").trim() else cutText(htmlToText(body), start, end)
    }
}

/** The place where the publisher says which licence a feed has: [text] must be in the answer of [url]. */
class LicenceDeclaration(private val url: String, private val text: String) {
    fun check(client: FeedClient) {
        if (text !in client.get(url).text().filterNot { it.isWhitespace() }) {
            throw FeedException("the licence is no longer declared as $text in $url")
        }
    }
}

internal fun cutText(text: String, start: String, end: String?): String {
    val from = text.indexOf(start)
    if (from < 0) throw FeedException("the licence page does not have the text \"$start\"")
    if (end == null) return text.substring(from).trim()
    val to = text.indexOf(end, from)
    if (to < 0) throw FeedException("the licence page does not have the text \"$end\"")
    return text.substring(from, to).trim()
}

private val hiddenHtml = Regex("(?is)<!--.*?-->|<(script|style|head|svg)\\b.*?</\\1>")
private val blockTag =
    Regex("(?i)</?(p|div|br|li|ul|ol|h[1-6]|tr|table|section|article|header|footer|main|nav)\\b[^>]*>")
private val anyTag = Regex("<[^>]+>")
private val spaces = Regex("[\\s\\u00A0]+")
private val entity = Regex("&(#[xX][0-9a-fA-F]+|#[0-9]+|[a-zA-Z]+);")
private val namedEntities = mapOf(
    "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ",
    "aacute" to "á", "eacute" to "é", "iacute" to "í", "oacute" to "ó", "uacute" to "ú", "ntilde" to "ñ", "uuml" to "ü",
    "Aacute" to "Á", "Eacute" to "É", "Iacute" to "Í", "Oacute" to "Ó", "Uacute" to "Ú", "Ntilde" to "Ñ", "Uuml" to "Ü",
    "iquest" to "¿", "iexcl" to "¡", "ordf" to "ª", "ordm" to "º", "laquo" to "«", "raquo" to "»", "copy" to "©",
    "ldquo" to "“", "rdquo" to "”", "lsquo" to "‘", "rsquo" to "’", "ndash" to "–", "mdash" to "—", "hellip" to "…",
    "euro" to "€", "middot" to "·", "bull" to "•", "sect" to "§",
)

/** The visible text of a page, with one line per paragraph. */
internal fun htmlToText(html: String): String =
    // A line break in the source is only a space; those of the text come from the tags.
    html.replace(hiddenHtml, " ")
        .replace(spaces, " ")
        .replace(blockTag, "\n")
        .replace(anyTag, "")
        .replace(entity) { decodeEntity(it.groupValues[1]) ?: it.value }
        .lineSequence()
        .map { it.replace(spaces, " ").trim() }
        .filter { it.isNotEmpty() }
        .joinToString("\n")

private fun decodeEntity(name: String): String? {
    val code = when {
        name.startsWith("#x", ignoreCase = true) -> name.drop(2).toInt(radix = 16)
        name.startsWith("#") -> name.drop(1).toInt()
        else -> return namedEntities[name]
    }
    return Character.toString(code)
}
