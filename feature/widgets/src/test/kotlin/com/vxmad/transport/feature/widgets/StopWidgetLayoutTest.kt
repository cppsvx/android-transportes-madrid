package com.vxmad.transport.feature.widgets

import android.content.Context
import android.content.Intent
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.testing.unit.GlanceAppWidgetUnitTest
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasContentDescription
import androidx.glance.testing.unit.hasText
import androidx.test.core.app.ApplicationProvider
import com.vxmad.transport.core.common.TransportMode
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

private val small = DpSize(110.dp, 64.dp)
private val wide = DpSize(250.dp, 64.dp)
private val tall = DpSize(250.dp, 150.dp)

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es")
class StopWidgetLayoutTest {
    private val lines = listOf(
        testLine("C1", "Aeropuerto T4", 3, 33),
        testLine("C5", "Móstoles", 5, 20, 35, 50),
        testLine("C3", "Aranjuez", 8),
        testLine("C8", "Cercedilla", 9),
    )

    @Test
    fun `the tall one has three lines, with their times`() = widget(tall, testContent(lines = lines)) {
        listOf("Atocha", "Aeropuerto T4", "12:40", "13:10", "Móstoles", "13:12", "Aranjuez").forEach { assertText(it) }
        assertNoText("13:27")
        assertNoText("Cercedilla")
        assertText("Tiempo real de las 12:37")
        assertText("Origen de los datos: Renfe")
        onNode(hasContentDescription("Línea C1")).assertExists()
        onNode(hasContentDescription("Actualizar el widget")).assertExists()
    }

    @Test
    fun `with more height there are more lines`() =
        widget(DpSize(250.dp, 230.dp), testContent(lines = lines)) { assertText("Cercedilla") }

    @Test
    fun `with bigger text there are fewer lines`() {
        RuntimeEnvironment.setFontScale(2f)
        widget(tall, testContent(lines = lines)) {
            assertText("Aeropuerto T4")
            assertNoText("Móstoles")
        }
    }

    @Test
    fun `the wide one has only the first line`() = widget(wide, testContent(lines = lines)) {
        assertText("Aeropuerto T4")
        assertNoText("Móstoles")
        onNode(hasContentDescription("Actualizar el widget")).assertExists()
    }

    @Test
    fun `the small one has the first line without its destination`() = widget(small, testContent(lines = lines)) {
        listOf("Atocha", "C1", "12:40", "Origen de los datos: Renfe").forEach { assertText(it) }
        assertNoText("Aeropuerto T4")
    }

    @Test
    fun `it says why there are no departures`() {
        val messages = mapOf(
            null to "Buscando las salidas",
            WidgetSource.NOT_DOWNLOADED to "Todavía no se han descargado los horarios",
            WidgetSource.STOP_NOT_FOUND to "Esta parada ya no está",
            WidgetSource.TIMETABLE to "No hay salidas en las próximas 6 horas",
        )
        messages.forEach { (source, message) ->
            widget(tall, source?.let { testContent(it, lines = emptyList()) }) { assertText(message) }
        }
    }

    @Test
    fun `without a stop it asks for one`() = listOf(small, wide, tall).forEach { size ->
        widget(size, content = null, hasStop = false) {
            assertText("Toca para elegir una parada")
            assertNoText("Buscando las salidas")
            onNode(hasContentDescription("Actualizar el widget")).assertDoesNotExist()
        }
    }

    @Test
    fun `if all the saved ones have left, it does not say that nothing leaves`() =
        widget(tall, testContent(), now = testNow + 2.hours) {
            assertText("Las salidas guardadas ya han pasado")
            assertNoText("No hay salidas")
        }

    @Test
    fun `times that are not real are not called real`() {
        widget(wide, testContent(WidgetSource.TIMETABLE)) { assertText("Horario, consultado a las 12:37") }
        widget(wide, testContent(WidgetSource.STALE_TIMETABLE)) { assertText("puede estar desactualizado") }
        widget(wide, testContent(WidgetSource.TIMETABLE), TransportMode.INTERURBAN_BUS) {
            assertText("Horario sin confirmar")
            assertText("Powered by CRTM")
        }
    }

    @Test
    fun `Metro has the signs of its lines, and says that it has no times`() {
        val signs = listOf("1", "2", "3").map { WidgetLine(it) }
        listOf(wide, tall).forEach { size ->
            widget(size, testContent(WidgetSource.UNPUBLISHED, signs), TransportMode.METRO) {
                listOf("Línea 1", "Línea 2", "Línea 3").forEach {
                    onNode(hasContentDescription(it)).assertExists()
                }
                assertText("Sin horarios publicados")
                assertNoText("Tiempo real")
                assertNoText("Horario, consultado")
            }
        }
    }

    @Test
    fun `EMT has the badges of its lines, also those of the night`() {
        val lines = listOf(testLine("51", "Pza. Perú", 3), testLine("N16", "Moncloa", 9).copy(isNight = true))
        widget(tall, testContent(WidgetSource.TIMETABLE, lines), TransportMode.EMT_BUS) {
            listOf("Autobús EMT", "Línea 51", "Línea N16, nocturna").forEach {
                onNode(hasContentDescription(it)).assertExists()
            }
            assertText("Horario, consultado a las 12:37")
        }
    }

    @Test
    fun `TalkBack says that a departure is cancelled`() {
        val line = testLine("C1", "Aeropuerto T4", 3)
        val withCancelled = line.copy(times = listOf(WidgetTime(testNow, isCancelled = true)) + line.times)
        widget(tall, testContent(lines = listOf(withCancelled))) {
            onNode(hasContentDescription("12:37 cancelado")).assertExists()
            // Every time has its description, because the launcher keeps the old one if there is no new one.
            onNode(hasContentDescription("12:40")).assertExists()
        }
    }

    private fun widget(
        size: DpSize,
        content: WidgetContent?,
        mode: TransportMode = TransportMode.CERCANIAS,
        now: Instant = testNow,
        hasStop: Boolean = true,
        test: GlanceAppWidgetUnitTest.() -> Unit,
    ) = runGlanceAppWidgetUnitTest {
        setContext(ApplicationProvider.getApplicationContext<Context>())
        setAppWidgetSize(size)
        provideComposable {
            GlanceTheme(widgetColours) {
                StopWidgetLayout(mode, hasStop, content, now, onClick = actionStartActivity(Intent()))
            }
        }
        test()
    }

    private fun GlanceAppWidgetUnitTest.assertText(text: String) {
        onNode(hasText(text)).assertExists()
    }

    private fun GlanceAppWidgetUnitTest.assertNoText(text: String) {
        onNode(hasText(text)).assertDoesNotExist()
    }
}
