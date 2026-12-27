package com.vxmad.transport.tools.detekt

import dev.detekt.api.Config
import dev.detekt.test.lint
import org.junit.Assert.assertEquals
import org.junit.Test

class HardcodedTextTest {
    @Test
    fun `finds the texts of a screen`() {
        assertEquals(1, findings("""Text("Atocha")"""))
        assertEquals(1, findings("""Text(style = style, text = "Atocha")"""))
        assertEquals(1, findings("""Icon(painter, contentDescription = "Volver")"""))
        assertEquals(1, findings("""ListCell(title = name, subtitle = "Sin horarios")"""))
        assertEquals(1, findings("""Modifier.semantics { contentDescription = "Volver" }"""))
    }

    @Test
    fun `finds the words around a value`() = assertEquals(1, findings("""Text("${'$'}minutes min")"""))

    @Test
    fun `accepts resources, values and signs`() {
        assertEquals(0, findings("Text(stringResource(R.string.back))"))
        assertEquals(0, findings("""Text("${'$'}first · ${'$'}{second.name}")"""))
        assertEquals(0, findings("""Text(text = "–")"""))
        assertEquals(0, findings("Icon(painter, contentDescription = null)"))
    }

    @Test
    fun `accepts texts that are not for the user`() {
        assertEquals(0, findings("""Log.w("Feeds", "No connection")"""))
        assertEquals(0, findings("""val key = "recent""""))
    }

    @Test
    fun `accepts the previews`() {
        assertEquals(0, findingsInFile("""@ThemePreviews fun Sample() { Text("Atocha") }"""))
        assertEquals(0, findingsInFile("""@Preview fun Sample() { Text("Atocha") }"""))
    }

    private fun findings(code: String) = findingsInFile("fun screen() { $code }")

    /** The code uses functions that are not there, so it does not compile. */
    private fun findingsInFile(code: String) = HardcodedText(Config.empty).lint(code, compile = false).size
}
