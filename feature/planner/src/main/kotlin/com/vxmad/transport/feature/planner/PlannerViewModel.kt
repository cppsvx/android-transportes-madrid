package com.vxmad.transport.feature.planner

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.planner.Itinerary
import com.vxmad.transport.core.common.planner.JourneyAnswer
import com.vxmad.transport.core.common.planner.JourneyPlanner
import com.vxmad.transport.core.data.refresh.RefreshState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlin.time.Clock

private const val STOP_TIMEOUT_MILLIS = 5_000L
private const val FORM_KEY = "form"

sealed interface JourneysUiState {
    /** Nobody has asked for the journeys of this form yet. */
    data object NotPlanned : JourneysUiState

    data object Searching : JourneysUiState

    /** No timetable was downloaded yet. */
    data object NoTimetables : JourneysUiState

    /** The best one first. Empty if there is no way to go. */
    data class Found(val itineraries: List<Itinerary>) : JourneysUiState
}

/** The stops that the user can choose. */
class PlannerStops(
    /** Those that they starred. */
    val favourites: Flow<List<Stop>>,
    /** The modes that say which of their stops are accessible in a wheelchair. */
    val accessibleModes: Flow<List<TransportMode>>,
    val find: suspend (StopRef) -> Stop?,
)

/** The state of the data of every mode, and how to get it. */
class PlannerTimetables(
    val statuses: Flow<List<FeedStatus>>,
    val downloadState: Flow<RefreshState>,
    val download: () -> Unit,
)

/** What the user asks for, and the journeys. All the screens of the planner share it. */
class PlannerViewModel(
    private val savedState: SavedStateHandle,
    private val planner: JourneyPlanner,
    private val stops: PlannerStops,
    private val timetables: PlannerTimetables,
    private val clock: Clock,
) : ViewModel() {
    private val currentForm = MutableStateFlow(
        savedState.get<String>(FORM_KEY)?.let { Json.decodeFromString<PlannerForm>(it) } ?: PlannerForm(),
    )
    val form: StateFlow<PlannerForm> = currentForm.asStateFlow()

    private val currentJourneys = MutableStateFlow<JourneysUiState>(JourneysUiState.NotPlanned)
    val journeys: StateFlow<JourneysUiState> = currentJourneys.asStateFlow()
    private var search: Job? = null

    val favourites: StateFlow<List<Stop>> = stops.favourites.whileVisible(emptyList())

    /** Empty if no mode can offer journeys without steps. */
    val accessibleModes: StateFlow<List<TransportMode>> = stops.accessibleModes.whileVisible(emptyList())

    /** Empty while it is not known. */
    val statuses: StateFlow<List<FeedStatus>> = timetables.statuses.whileVisible(emptyList())
    val downloadState: StateFlow<RefreshState> = timetables.downloadState.whileVisible(RefreshState.IDLE)

    fun choose(end: JourneyEnd, place: PlaceChoice) = change { with(end, place) }

    /** [onChosen] is not called if the stop is no longer in the timetable. */
    fun choose(end: JourneyEnd, stop: StopRef, onChosen: () -> Unit) {
        viewModelScope.launch {
            val found = stops.find(stop) ?: return@launch
            choose(end, PlaceChoice.AtStop(found))
            onChosen()
        }
    }

    fun choose(time: TimeChoice) = change { with(time, clock.now()) }

    fun change(transform: PlannerForm.() -> PlannerForm) {
        currentForm.update(transform)
        savedState[FORM_KEY] = Json.encodeToString(currentForm.value)
        forgetJourneys()
    }

    /** The next [plan] looks for them again. */
    fun forgetJourneys() {
        search?.cancel()
        currentJourneys.value = JourneysUiState.NotPlanned
    }

    /** Looks for the journeys of the form, if they are not here yet. [myPlace] is not saved anywhere. */
    fun plan(myPlace: GeoPoint?) {
        if (currentJourneys.value != JourneysUiState.NotPlanned) return
        val query = currentForm.value.toQuery(myPlace, clock.now()) ?: return
        currentJourneys.value = JourneysUiState.Searching
        search = viewModelScope.launch {
            when (val answer = planner.plan(query)) {
                is JourneyAnswer.Found -> currentJourneys.value = JourneysUiState.Found(answer.itineraries)

                JourneyAnswer.NoTimetables -> {
                    currentJourneys.value = JourneysUiState.NoTimetables
                    timetables.statuses.first { statuses -> statuses.any { it.updatedAt != null } }
                    currentJourneys.value = JourneysUiState.NotPlanned
                }
            }
        }
    }

    fun download() = timetables.download()

    private fun <T> Flow<T>.whileVisible(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), initial)
}
