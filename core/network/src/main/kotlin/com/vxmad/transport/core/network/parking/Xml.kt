package com.vxmad.transport.core.network.parking

import org.w3c.dom.Element
import org.w3c.dom.NodeList
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import java.io.IOException
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory

/** The root of an XML document. One with unexpected content is an [IOException]. */
@Throws(IOException::class)
internal fun String.toXml(): Element {
    // A document type can ask for files and addresses. Android has no option to refuse it.
    if ("<!DOCTYPE" in this) throw IOException("Unexpected document type")
    val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
    val builder = factory.newDocumentBuilder().apply { setErrorHandler(null) }
    return try {
        builder.parse(InputSource(StringReader(this))).documentElement
    } catch (e: SAXException) {
        throw IOException("Unexpected content", e)
    }
}

/** All the elements inside this one with that [name], at any depth and without their prefix. */
internal fun Element.all(name: String): List<Element> = getElementsByTagNameNS("*", name).elements()

/** The text of the child with that [name], with its spaces in order. Null if there is none, or it is empty. */
internal fun Element.text(name: String): String? = childNodes.elements()
    .find { it.localName == name }
    ?.textContent
    ?.trim()
    ?.replace(spaces, " ")
    ?.ifEmpty { null }

private val spaces = Regex("""\s+""")

private fun NodeList.elements() = List(length) { item(it) }.filterIsInstance<Element>()
