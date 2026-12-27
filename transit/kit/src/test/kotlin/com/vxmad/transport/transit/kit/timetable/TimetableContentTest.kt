package com.vxmad.transport.transit.kit.timetable

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vxmad.transport.core.common.Cached
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.lines.DayType
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.departures.previewNow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w400dp-h900dp")
class TimetableContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val clicks = mutableListOf<String>()

    @Test
    fun `the table has a row per hour, in the order of the service day, and marks the short trips`() {
        val table = previewTimetableFound().timetable.days.getValue(DayType.WEEKDAY)

        assertEquals(
            listOf("22: 05 20a 35 50", "23: 05a 20 35 50a", "0: 05 20"),
            table.hours.map { row ->
                "${row.hour}: " + row.departures.joinToString(" ") {
                    it.time.minute.toString().padStart(2, '0') + (it.mark?.letter ?: "")
                }
            },
        )
        assertEquals(listOf(DestinationMark('a', "Fuenlabrada")), table.marks)
        assertEquals("Humanes", table.usualDestination)
    }

    @Test
    fun `it shows the timetable of today, with its day and what the letters mean`() {
        show(previewTimetableFound())

        compose.onNodeWithText("Embajadores").assertIsDisplayed()
        compose.onNodeWithText("Hacia Humanes").assertIsDisplayed()
        compose.onNodeWithText("De lunes a viernes").assertIsSelected()
        compose.onNodeWithText("28 de diciembre", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Sin letra: termina en Humanes").assertIsDisplayed()
        compose.onNodeWithText("a: termina en Fuenlabrada").assertIsDisplayed()
        // What TalkBack reads.
        compose.onNodeWithContentDescription("22:05, 22:20 hasta Fuenlabrada, 22:35, 22:50").assertIsDisplayed()
        compose.onNodeWithContentDescription("00:05, 00:20").assertIsDisplayed()
    }

    @Test
    fun `a day without service says so`() {
        show(previewTimetableFound())

        compose.onNodeWithText("Domingos").performClick()

        compose.onNodeWithText("Domingos").assertIsSelected()
        compose.onNodeWithText("Sin servicio").assertIsDisplayed()
        compose.onNodeWithContentDescription("00:05, 00:20").assertDoesNotExist()
    }

    @Test
    fun `without a timetable it offers to download it, and a stop that the line left is not found`() {
        val status = FeedStatus(TransportMode.CERCANIAS, null, hasLastUpdateFailed = false, isStale = false)
        val missing = Cached(null, status)
        val removed = Cached(null, status.copy(updatedAt = previewNow))

        assertEquals(
            TimetableUiState.NoTimetable(RefreshState.RUNNING),
            timetableState(missing, RefreshState.RUNNING, DayType.WEEKDAY),
        )
        assertEquals(TimetableUiState.NotFound, timetableState(removed, RefreshState.IDLE, DayType.WEEKDAY))

        show(timetableState(missing, RefreshState.IDLE, DayType.WEEKDAY))
        compose.onNodeWithText("Reintentar").performClick()
        assertEquals(listOf("update"), clicks)
    }

    @Test
    fun `only the interurban buses warn that their data mixes the types of day`() {
        var mode by mutableStateOf(TransportMode.INTERURBAN_BUS)
        compose.setContent {
            TransporteMadridTheme {
                TimetableContent(mode, previewTimetableFound(), onBack = {}, onUpdateTimetable = {})
            }
        }
        compose.onNodeWithText("Los datos del CRTM mezclan", substring = true).assertIsDisplayed()

        mode = TransportMode.CERCANIAS

        compose.onNodeWithText("Los datos del CRTM mezclan", substring = true).assertDoesNotExist()
    }

    private fun show(state: TimetableUiState) = compose.setContent {
        TransporteMadridTheme {
            TimetableContent(
                mode = TransportMode.CERCANIAS,
                state = state,
                onBack = { clicks += "back" },
                onUpdateTimetable = { clicks += "update" },
            )
        }
    }
}
