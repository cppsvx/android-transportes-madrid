package com.vxmad.transport.core.data.di

import com.vxmad.transport.core.data.DepartureRepository
import com.vxmad.transport.core.data.FeedStatusRepository
import com.vxmad.transport.core.data.RouteRepository
import com.vxmad.transport.core.data.StopRepository
import com.vxmad.transport.core.data.TransportModeRepository
import com.vxmad.transport.core.data.cache.TransitDatabase
import com.vxmad.transport.core.data.feed.FeedImporter
import com.vxmad.transport.core.data.feed.FeedUpdater
import com.vxmad.transport.core.data.refresh.FeedRefresher
import com.vxmad.transport.core.data.refresh.FeedWorkerFactory
import com.vxmad.transport.core.network.FileDownloader
import com.vxmad.transport.core.network.HttpFileDownloader
import kotlinx.coroutines.Dispatchers
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module
import java.io.File
import kotlin.time.Clock

val dataModule = module {
    singleOf(::TransportModeRepository)

    single<Clock> { Clock.System }
    single { TransitDatabase.open(androidContext()) }
    single { get<TransitDatabase>().feedDao() }
    single { get<TransitDatabase>().timetableDao() }

    singleOf(::FeedStatusRepository)
    singleOf(::StopRepository)
    singleOf(::RouteRepository)
    singleOf(::DepartureRepository)

    single<FileDownloader> { HttpFileDownloader() }
    single { FeedImporter(database = get(), clock = get(), dispatcher = Dispatchers.IO) }
    single {
        FeedUpdater(
            downloader = get(),
            importer = get(),
            feedDao = get(),
            directory = File(androidContext().cacheDir, "feeds"),
            clock = get(),
            dispatcher = Dispatchers.IO,
        )
    }
    single { FeedRefresher(androidContext()) }
    singleOf(::FeedWorkerFactory)
}
