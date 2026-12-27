package com.vxmad.transport.feature.planner

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.planner.JourneyPreference
import com.vxmad.transport.core.common.planner.JourneyQuery
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Instant

class PlannerFormTest {
    private val now = Instant.parse("2026-12-28T09:12:34Z")
    private val sol = GeoPoint(40.417, -3.703)
    private val airport = GeoPoint(40.49, -3.59)
    private val form = PlannerForm(PlaceChoice.OnMap(sol), PlaceChoice.OnMap(airport))

    @Test
    fun `it needs two different places`() {
        assertFalse(PlannerForm().isComplete)
        assertFalse(PlannerForm(origin = PlaceChoice.MyLocation).isComplete)
        assertFalse(PlannerForm(PlaceChoice.MyLocation, PlaceChoice.MyLocation).isComplete)
        assertTrue(form.isComplete)
        assertNull(PlannerForm().toQuery(myPlace = sol, now))
    }

    @Test
    fun `leaving now uses the current time, even after choosing another`() {
        val other = form.with(TimeChoice.ARRIVE_BY, now).with(TimeChoice.LEAVE_NOW, now)

        assertEquals(JourneyQuery(sol, airport, now), other.toQuery(myPlace = null, now))
    }

    @Test
    fun `the query has the option of accessible stops`() {
        assertEquals(false, form.toQuery(myPlace = null, now)?.isStepFree)
        assertEquals(true, form.copy(isStepFree = true).toQuery(myPlace = null, now)?.isStepFree)
    }

    @Test
    fun `the time is in Madrid`() {
        val query = form.with(TimeChoice.ARRIVE_BY, now)
            .with(LocalDate(2027, 7, 1))
            .with(LocalTime(18, 30))
            .copy(preference = JourneyPreference.LESS_WALKING)
            .toQuery(myPlace = null, now)

        val time = Instant.parse("2027-07-01T16:30:00Z")
        assertEquals(JourneyQuery(sol, airport, time, isArrival = true, JourneyPreference.LESS_WALKING), query)
    }

    @Test
    fun `a chosen time starts at the current minute, and stays`() {
        val chosen = form.with(TimeChoice.LEAVE_AT, now)
        assertEquals(LocalDateTime(2026, 12, 28, 10, 12), chosen.dateTime)

        val later = Instant.parse("2026-12-28T11:00:00Z")
        assertEquals(chosen.dateTime, chosen.with(TimeChoice.ARRIVE_BY, later).dateTime)
    }

    @Test
    fun `it needs to know where the user is only if a place is that one`() {
        val fromHere = form.with(JourneyEnd.ORIGIN, PlaceChoice.MyLocation)

        assertFalse(form.usesMyLocation)
        assertTrue(fromHere.usesMyLocation)
        assertNull(fromHere.toQuery(myPlace = null, now))
        assertEquals(sol, fromHere.toQuery(myPlace = sol, now)?.origin)
    }

    @Test
    fun `the places can be swapped`() {
        assertEquals(PlannerForm(form.destination, form.origin), form.swapped())
    }

    @Test
    fun `it can be saved, without where the user is`() {
        val saved = Json.encodeToString(previewForm())

        assertEquals(previewForm(), Json.decodeFromString<PlannerForm>(saved))
    }
}
