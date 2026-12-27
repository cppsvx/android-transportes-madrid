package com.vxmad.transport.feature.planner.di

import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.FavouriteRepository
import com.vxmad.transport.core.data.FeedStatusRepository
import com.vxmad.transport.core.data.LineRepository
import com.vxmad.transport.core.data.StopRepository
import com.vxmad.transport.core.data.planner.LiveJourneys
import com.vxmad.transport.core.data.refresh.FeedRefresher
import com.vxmad.transport.feature.planner.PlannerStops
import com.vxmad.transport.feature.planner.PlannerTimetables
import com.vxmad.transport.feature.planner.PlannerViewModel
import com.vxmad.transport.feature.planner.journey.JourneyDetails
import com.vxmad.transport.feature.planner.journey.JourneyViewModel
import com.vxmad.transport.feature.planner.journey.RideMapViewModel
import com.vxmad.transport.transit.kit.downloadAll
import com.vxmad.transport.transit.kit.isDownloading
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** The journey planner. What finds the journeys is in :core:data. */
val plannerModule = module {
    factory { plannerStops(favourites = get(), stops = get()) }
    factory { plannerTimetables(feeds = get(), refresher = get()) }
    factory { journeyDetails(live = get(), lines = get()) }
    viewModelOf(::PlannerViewModel)
    viewModelOf(::JourneyViewModel)
    viewModelOf(::RideMapViewModel)
}

@OptIn(ExperimentalCoroutinesApi::class)
private fun plannerStops(favourites: FavouriteRepository, stops: StopRepository): PlannerStops {
    fun stop(ref: StopRef) = stops.stop(ref.mode, ref.id).map { it.value }
    return PlannerStops(
        favourites = favourites.favourites.flatMapLatest { all ->
            val refs = all.mapNotNull { it.toStopRef() }
            // Without flows, combine does not give anything.
            if (refs.isEmpty()) flowOf(emptyList<Stop>()) else combine(refs.map(::stop)) { it.filterNotNull() }
        },
        accessibleModes = stops.accessibleModes(),
        find = { stop(it).first() },
    )
}

private fun journeyDetails(live: LiveJourneys, lines: LineRepository) =
    JourneyDetails(follow = live::follow, path = { lines.path(it) })

private fun plannerTimetables(feeds: FeedStatusRepository, refresher: FeedRefresher) = PlannerTimetables(
    statuses = combine(TransportMode.entries.map(feeds::status)) { it.toList() },
    isDownloading = refresher.isDownloading(),
    download = refresher::downloadAll,
)
