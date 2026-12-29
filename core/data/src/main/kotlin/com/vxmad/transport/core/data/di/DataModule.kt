package com.vxmad.transport.core.data.di

import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.bikes.BikeSystem
import com.vxmad.transport.core.common.planner.JourneyPlanner
import com.vxmad.transport.core.data.AlertRepository
import com.vxmad.transport.core.data.BikeRepository
import com.vxmad.transport.core.data.DepartureRepository
import com.vxmad.transport.core.data.FareRepository
import com.vxmad.transport.core.data.FavouriteRepository
import com.vxmad.transport.core.data.FeedStatusRepository
import com.vxmad.transport.core.data.LineRepository
import com.vxmad.transport.core.data.LinesAndStops
import com.vxmad.transport.core.data.LiveDepartureRepository
import com.vxmad.transport.core.data.NightLines
import com.vxmad.transport.core.data.ParkingRepository
import com.vxmad.transport.core.data.RecentSearches
import com.vxmad.transport.core.data.RouteRepository
import com.vxmad.transport.core.data.StopDirections
import com.vxmad.transport.core.data.StopRepository
import com.vxmad.transport.core.data.StopSearchRepository
import com.vxmad.transport.core.data.TransportModeRepository
import com.vxmad.transport.core.data.WeatherRepository
import com.vxmad.transport.core.data.cache.TransitDatabase
import com.vxmad.transport.core.data.feed.FeedImporter
import com.vxmad.transport.core.data.feed.FeedUpdater
import com.vxmad.transport.core.data.feed.PublishedSnapshots
import com.vxmad.transport.core.data.feed.SNAPSHOTS_URL
import com.vxmad.transport.core.data.location.LocationRepository
import com.vxmad.transport.core.data.planner.LiveJourneys
import com.vxmad.transport.core.data.planner.TimetableJourneyPlanner
import com.vxmad.transport.core.data.realtime.EmtRealTimeSource
import com.vxmad.transport.core.data.realtime.GtfsRealTimeSource
import com.vxmad.transport.core.data.realtime.RealTimeSource
import com.vxmad.transport.core.data.refresh.FeedRefresher
import com.vxmad.transport.core.data.refresh.FeedWorkerFactory
import com.vxmad.transport.core.data.settings.SettingsRepository
import com.vxmad.transport.core.data.user.UserDatabase
import com.vxmad.transport.core.network.FileDownloader
import com.vxmad.transport.core.network.HttpFileDownloader
import com.vxmad.transport.core.network.HttpSoapSender
import com.vxmad.transport.core.network.HttpTextFetcher
import com.vxmad.transport.core.network.TextFetcher
import com.vxmad.transport.core.network.crtm.CrtmMetroClient
import com.vxmad.transport.core.network.emt.EmtProxyClient
import com.vxmad.transport.core.network.fares.faresOfTheApp
import com.vxmad.transport.core.network.gbfs.BikeSource
import com.vxmad.transport.core.network.gbfs.GbfsBikeSource
import com.vxmad.transport.core.network.gbfs.GbfsClient
import com.vxmad.transport.core.network.gtfsrt.GtfsRtClient
import com.vxmad.transport.core.network.gtfsrt.RenfeAlerts
import com.vxmad.transport.core.network.gtfsrt.RenfeTripUpdates
import com.vxmad.transport.core.network.parking.CarParkCopy
import com.vxmad.transport.core.network.parking.ParkingClient
import com.vxmad.transport.core.network.snapshot.SnapshotClient
import com.vxmad.transport.core.network.weather.OpenMeteoClient
import com.vxmad.transport.core.network.weather.townsOfTheApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.singleOf
import org.koin.core.scope.Scope
import org.koin.dsl.module
import java.io.File
import kotlin.time.Clock

/** The Koin property with the address of :server:emt-proxy. Without it, EMT has only its timetable. */
const val EMT_PROXY_URL_PROPERTY = "emtProxyUrl"

val dataModule = module {
    singleOf(::TransportModeRepository)

    single<Clock> { Clock.System }
    single { TransitDatabase.open(androidContext()) }
    single { get<TransitDatabase>().feedDao() }
    single { get<TransitDatabase>().timetableDao() }
    single { get<TransitDatabase>().lineDao() }

    singleOf(::FeedStatusRepository)
    singleOf(::StopRepository)
    singleOf(::NightLines)
    single { RouteRepository(dao = get(), feeds = get(), nightLines = get()) }
    single { DepartureRepository(dao = get(), feeds = get(), nightLines = get()) }
    single {
        LineRepository(
            dao = get(),
            feeds = get(),
            clock = get(),
            dispatcher = Dispatchers.Default,
            nightLines = get(),
        )
    }

    single<JourneyPlanner> {
        TimetableJourneyPlanner(database = get(), nightLines = get(), dispatcher = Dispatchers.Default)
    }

    single { StopSearchRepository(modes = get(), stops = get(), dispatcher = Dispatchers.Default) }
    single { RecentSearches(androidContext(), Dispatchers.IO) }
    single { StopDirections(androidContext(), Dispatchers.IO) }
    single { LocationRepository(androidContext()) }

    single { SettingsRepository(androidContext(), Dispatchers.IO) }
    single { UserDatabase.open(androidContext()) }
    single { get<UserDatabase>().favouriteDao() }
    singleOf(::FavouriteRepository)

    single<FileDownloader> { HttpFileDownloader() }
    single { FeedImporter(database = get(), clock = get(), dispatcher = Dispatchers.IO) }
    single {
        PublishedSnapshots(
            client = SnapshotClient(fetcher = get(), downloader = get(), baseUrl = SNAPSHOTS_URL),
            importer = get(),
            feedDao = get(),
            directory = File(androidContext().cacheDir, "feeds"),
            clock = get(),
            dispatcher = Dispatchers.IO,
        )
    }
    single {
        FeedUpdater(
            snapshots = get(),
            downloader = get(),
            metro = CrtmMetroClient(fetcher = get()),
            importer = get(),
            feedDao = get(),
            directory = File(androidContext().cacheDir, "feeds"),
            clock = get(),
            dispatcher = Dispatchers.IO,
        )
    }
    single { FeedRefresher(androidContext()) }
    singleOf(::FeedWorkerFactory)

    single<TextFetcher> { HttpTextFetcher() }
    single { GtfsRtClient(fetcher = get()) }
    single<RealTimeSource> {
        GtfsRealTimeSource(
            mode = TransportMode.CERCANIAS,
            updates = RenfeTripUpdates(client = get()),
            dao = get(),
            clock = get(),
            dispatcher = Dispatchers.IO,
        )
    }
    single {
        LiveDepartureRepository(timetable = get(), sources = listOfNotNull(get(), emtSource()), clock = get())
    }
    single { LiveJourneys(departures = get(), clock = get()) }
    single {
        val routes: RouteRepository = get()
        val stops: StopRepository = get()
        AlertRepository(
            sources = mapOf(TransportMode.CERCANIAS to RenfeAlerts(client = get())),
            timetable = { mode ->
                combine(routes.routes(mode), stops.stops(mode)) { lines, all -> LinesAndStops(lines.value, all.value) }
            },
            clock = get(),
            dispatcher = Dispatchers.IO,
        )
    }

    single { GbfsClient(fetcher = get()) }
    single {
        BikeRepository(
            sources = BikeSystem.entries.associateWith { bikeSource(it) },
            clock = get(),
            dispatcher = Dispatchers.IO,
        )
    }

    single {
        val client = ParkingClient(HttpSoapSender())
        ParkingRepository(
            copy = CarParkCopy::ofTheApp,
            freeSpaces = {
                client.list().mapNotNull { carPark -> carPark.freeSpaces?.let { carPark.id to it } }.toMap()
            },
            details = client::details,
            clock = get(),
            dispatcher = Dispatchers.IO,
        )
    }

    single { FareRepository(read = ::faresOfTheApp, clock = get(), dispatcher = Dispatchers.IO) }

    single {
        val client = OpenMeteoClient(fetcher = get())
        val towns by lazy(::townsOfTheApp)
        WeatherRepository(
            fetch = client::forecast,
            townAt = { towns.nearestTo(it) },
            clock = get(),
            dispatcher = Dispatchers.IO,
        )
    }
}

private fun Scope.bikeSource(system: BikeSystem): BikeSource {
    val url = when (system) {
        BikeSystem.BICIMAD -> "https://madrid.publicbikesystem.net/customer/gbfs/v2/gbfs.json"
        BikeSystem.BIBO -> "https://gbfs.nextbike.net/maps/gbfs/v2/nextbike_by/gbfs.json"
        BikeSystem.RIVAS -> "https://rivas.publicbikesystem.net/customer/gbfs/v2/gbfs.json"
    }
    return GbfsBikeSource(system, url, client = get(), clock = get())
}

private fun Scope.emtSource(): RealTimeSource? {
    val url = getProperty(EMT_PROXY_URL_PROPERTY, "").ifEmpty { return null }
    return EmtRealTimeSource(
        client = EmtProxyClient(fetcher = get(), baseUrl = url),
        dao = get(),
        dispatcher = Dispatchers.IO,
        nightLines = get(),
    )
}
