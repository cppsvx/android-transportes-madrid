package com.vxmad.transport.core.data.planner

import androidx.room.withTransaction
import com.vxmad.transport.core.common.planner.FoundJourney
import com.vxmad.transport.core.common.planner.JourneyAnswer
import com.vxmad.transport.core.common.planner.JourneyPlanner
import com.vxmad.transport.core.common.planner.JourneyPreference
import com.vxmad.transport.core.common.planner.JourneyQuery
import com.vxmad.transport.core.common.planner.JourneySearch
import com.vxmad.transport.core.common.planner.SearchLimits
import com.vxmad.transport.core.common.planner.SearchRequest
import com.vxmad.transport.core.data.NightLines
import com.vxmad.transport.core.data.cache.TransitDatabase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** How long after leaving, or before arriving, it looks for trips. At night there can be none for hours. */
private val searchPeriod = 10.hours

/** Looks for journeys on the phone, in the timetables that are saved (docs/DECISIONS.md, D17). */
internal class TimetableJourneyPlanner(
    private val database: TransitDatabase,
    private val nightLines: NightLines,
    private val dispatcher: CoroutineDispatcher,
) : JourneyPlanner {
    private val loader = PlannerTimetableLoader(database)

    override suspend fun plan(query: JourneyQuery): JourneyAnswer = withContext(dispatcher) {
        var answer: JourneyAnswer? = null
        while (answer == null) {
            val timetable = loader.load()
            answer = if (timetable == null) JourneyAnswer.NoTimetables else timetable.plan(query)
        }
        answer
    }

    /** Null if a new timetable took the place of this one meanwhile. */
    private suspend fun PlannerTimetable.plan(query: JourneyQuery): JourneyAnswer? {
        // The search counts in whole seconds.
        val origin = Instant.fromEpochSeconds(query.time.epochSeconds)
        val from = if (query.isArrival) origin - searchPeriod else origin
        val runs = runsBetween(from, from + searchPeriod, origin)
        val search = JourneySearch(network, runs.runs, openingHours(from, from + searchPeriod, origin))
        val journeys = search.find(query)
        val rows = database.withTransaction {
            val dao = database.plannerDao()
            if (dao.findFeeds().snapshots() == snapshots) dao.readRows(this@plan, runs, journeys) else null
        } ?: return null
        val nightRoutes = rows.routes.values.groupBy { modeOf(it.key) }
            .flatMapTo(HashSet()) { (mode, routes) -> nightLines.among(mode, routes) }
        val builder = ItineraryBuilder(this, runs, rows, nightRoutes, origin)
        return JourneyAnswer.Found(journeys.map(builder::build))
    }

    private suspend fun JourneySearch.find(query: JourneyQuery): List<FoundJourney> {
        val context = currentCoroutineContext()
        fun find(limits: SearchLimits) = find(
            SearchRequest(query.origin, query.destination, time = 0, query.isArrival, limits),
            onStep = { context.ensureActive() },
        )
        val preferred = find(query.limits)
        // A journey that is not as they like is better than none.
        return if (preferred.isEmpty() && query.preference != JourneyPreference.FASTEST) {
            find(query.copy(preference = JourneyPreference.FASTEST).limits)
        } else {
            preferred
        }
    }
}

private val JourneyQuery.limits: SearchLimits
    get() = when (preference) {
        JourneyPreference.FASTEST -> SearchLimits(isStepFree = isStepFree)

        JourneyPreference.FEWER_CHANGES -> SearchLimits(secondsPerChange = 900, isStepFree = isStepFree)

        JourneyPreference.LESS_WALKING ->
            SearchLimits(accessMetres = 400, changeMetres = 200, directMetres = 400, isStepFree = isStepFree)
    }
