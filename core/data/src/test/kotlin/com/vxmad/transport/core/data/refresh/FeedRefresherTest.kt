package com.vxmad.transport.core.data.refresh

import android.content.Context
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.FeedStatusRepository
import com.vxmad.transport.core.data.TestClock
import com.vxmad.transport.core.data.feed.FeedImporter
import com.vxmad.transport.core.data.feed.FeedUpdater
import com.vxmad.transport.core.data.gtfsZip
import com.vxmad.transport.core.data.inMemoryDatabase
import com.vxmad.transport.core.data.noMetro
import com.vxmad.transport.core.data.publishedSnapshots
import com.vxmad.transport.core.data.testTables
import com.vxmad.transport.core.feeds.TransitFeed
import com.vxmad.transport.core.network.FileDownloader
import com.vxmad.transport.core.network.FileVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
class FeedRefresherTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = inMemoryDatabase()
    private val clock = TestClock()
    private val statuses = FeedStatusRepository(database.feedDao(), clock)

    /** What the fake server has. Null if there is no connection. */
    private var content: ByteArray? = gtfsZip(testTables)
    private val workerFactory by lazy {
        val downloader = FileDownloader { _, target, _, _ ->
            target.writeBytes(content ?: throw IOException("No connection"))
            FileVersion(null, null)
        }
        val importer = FeedImporter(database, clock, Dispatchers.IO)
        val snapshots = database.publishedSnapshots(folder.root, clock)
        val dao = database.feedDao()
        FeedWorkerFactory(
            FeedUpdater(snapshots, downloader, noMetro, importer, dao, folder.root, clock, Dispatchers.IO),
        )
    }
    private val workManager by lazy { WorkManager.getInstance(context) }
    private val refresher = FeedRefresher(context)

    @Before
    fun startWorkManager() {
        val configuration = Configuration.Builder()
            .setMinimumLoggingLevel(Log.ERROR)
            .setExecutor(SynchronousExecutor())
            .setWorkerFactory(workerFactory)
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, configuration)
    }

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `each feed has its own interval, and waits for Wi-Fi`() {
        refresher.schedule(usesMobileData = false)

        TransitFeed.entries.forEach { feed ->
            val work = periodicWork(feed)
            assertEquals(WorkInfo.State.ENQUEUED, work.state)
            assertEquals(feed.refreshInterval.inWholeMilliseconds, work.periodicityInfo?.repeatIntervalMillis)
            assertEquals(NetworkType.UNMETERED, work.constraints.requiredNetworkType)
            assertTrue(work.constraints.requiresBatteryNotLow())
        }
    }

    @Test
    fun `starting the app again keeps the schedule`() {
        refresher.schedule(usesMobileData = false)
        val before = TransitFeed.entries.map { periodicWork(it) }

        FeedRefresher(context).schedule(usesMobileData = false)

        val after = TransitFeed.entries.map { periodicWork(it) }
        assertEquals(before.map { it.id }, after.map { it.id })
        assertEquals(before.map { it.nextScheduleTimeMillis }, after.map { it.nextScheduleTimeMillis })
    }

    @Test
    fun `the choice of the network applies to the updates that are waiting`() {
        refresher.schedule(usesMobileData = false)
        val before = periodicWork(TransitFeed.EMT_BUS)

        refresher.schedule(usesMobileData = true)

        val after = periodicWork(TransitFeed.EMT_BUS)
        assertEquals(NetworkType.CONNECTED, after.constraints.requiredNetworkType)
        assertEquals(before.id, after.id)
        assertEquals(before.nextScheduleTimeMillis, after.nextScheduleTimeMillis)
    }

    @Test
    fun `restarting replaces the updates, so that they run as soon as possible`() {
        refresher.schedule(usesMobileData = false)
        val before = TransitFeed.entries.map { periodicWork(it).id }

        refresher.restart(usesMobileData = true)

        TransitFeed.entries.forEach { feed ->
            val work = periodicWork(feed)
            assertFalse(work.id in before)
            assertEquals(NetworkType.CONNECTED, work.constraints.requiredNetworkType)
        }
    }

    @Test
    fun `a feed with a new reader starts again, without the update of the old one`() {
        val old = PeriodicWorkRequestBuilder<FeedRefreshWorker>(1, TimeUnit.DAYS).build()
        val oldName = TransitFeed.METRO.periodicWork(version = 1)
        workManager.enqueueUniquePeriodicWork(oldName, ExistingPeriodicWorkPolicy.KEEP, old)

        refresher.schedule(usesMobileData = false)

        val oldState = workManager.getWorkInfosForUniqueWork(oldName).get().single().state
        assertEquals(WorkInfo.State.CANCELLED, oldState)
        assertEquals(WorkInfo.State.ENQUEUED, periodicWork(TransitFeed.METRO).state)
    }

    @Test
    fun `an update that fails is retried later, and shows the data as stale`() = runBlocking {
        assertEquals(ListenableWorker.Result.success(), run(maxAttempts = 3))
        assertFalse(status().isStale)
        content = null

        assertEquals(ListenableWorker.Result.retry(), run(maxAttempts = 3))
        assertTrue(status().isStale)
        assertEquals(ListenableWorker.Result.retry(), run(maxAttempts = 3, previousAttempts = 1))
        assertEquals(ListenableWorker.Result.failure(), run(maxAttempts = 3, previousAttempts = 2))

        content = gtfsZip(testTables)
        assertEquals(ListenableWorker.Result.success(), run(maxAttempts = 3, previousAttempts = 2))
        assertFalse(status().isStale)
    }

    @Test
    fun `a bad feed is not downloaded again until the next period`() = runBlocking {
        content = gtfsZip(testTables - "stops.txt")

        assertEquals(ListenableWorker.Result.failure(), run(maxAttempts = 3))
        assertTrue(status().hasLastUpdateFailed)
    }

    @Test
    fun `an update of the user waits for a connection, and then runs`() = runBlocking {
        refresher.schedule(usesMobileData = false)
        assertEquals(RefreshState.IDLE, refresher.state(TransportMode.CERCANIAS).first())

        refresher.refreshNow(TransportMode.CERCANIAS)

        assertEquals(RefreshState.WAITING, refresher.state(TransportMode.CERCANIAS).first())
        val work = workManager.getWorkInfosForUniqueWork(TransitFeed.CERCANIAS.manualWork).get().single()
        assertEquals(NetworkType.CONNECTED, work.constraints.requiredNetworkType)
        assertEquals(RefreshState.IDLE, refresher.state(TransportMode.EMT_BUS).first())
    }

    private fun periodicWork(feed: TransitFeed): WorkInfo =
        workManager.getWorkInfosForUniqueWork(feed.periodicWork()).get().single()

    private suspend fun run(maxAttempts: Int, previousAttempts: Int = 0): ListenableWorker.Result =
        TestListenableWorkerBuilder<FeedRefreshWorker>(
            context = context,
            inputData = FeedRefreshWorker.inputFor(TransitFeed.CERCANIAS, maxAttempts),
            runAttemptCount = previousAttempts,
        ).setWorkerFactory(workerFactory).build().doWork()

    private suspend fun status() = statuses.status(TransportMode.CERCANIAS).first()
}
