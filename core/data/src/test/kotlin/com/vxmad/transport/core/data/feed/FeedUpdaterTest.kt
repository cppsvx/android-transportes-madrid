package com.vxmad.transport.core.data.feed

import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.FeedStatusRepository
import com.vxmad.transport.core.data.TestClock
import com.vxmad.transport.core.data.gtfsZip
import com.vxmad.transport.core.data.inMemoryDatabase
import com.vxmad.transport.core.data.publishedSnapshots
import com.vxmad.transport.core.data.testTables
import com.vxmad.transport.core.feeds.TransitFeed
import com.vxmad.transport.core.network.FileDownloader
import com.vxmad.transport.core.network.FileVersion
import com.vxmad.transport.core.network.crtm.CrtmMetroClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import kotlin.time.Duration.Companion.days

@RunWith(RobolectricTestRunner::class)
class FeedUpdaterTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val database = inMemoryDatabase()
    private val clock = TestClock()
    private val statuses = FeedStatusRepository(database.feedDao(), clock)

    /** What the fake server has. Null if there is no connection. */
    private var content: ByteArray? = gtfsZip(testTables)
    private val version = FileVersion("v1", null)
    private val downloader = FileDownloader { _, target, known, _ ->
        val bytes = content ?: throw IOException("No connection")
        version.takeIf { it != known }?.also { target.writeBytes(bytes) }
    }

    /** The same station for the three layers of the service: each one reads its own fields. */
    private var station: String? = "SOL"
    private val metro = CrtmMetroClient {
        val name = station ?: throw IOException("No connection")
        """{"features":[{"attributes":{"IDESTACION":"4_12","CODIGOCTMESTACIONREDMETRO":"12","DENOMINACION":"$name",
            "CODIGOITINERARIO":1,"NUMEROORDEN":1,"NUMEROLINEAUSUARIO":"1","SENTIDO":"1","IDFESTACION":"4_12"},
            "geometry":{"x":-3.7,"y":40.4}}]}"""
    }

    /** Lazy because the folder does not exist until the test starts. */
    private val updater by lazy {
        FeedUpdater(
            snapshots = database.publishedSnapshots(folder.root, clock),
            downloader = downloader,
            metro = metro,
            importer = FeedImporter(database, clock, Dispatchers.IO),
            feedDao = database.feedDao(),
            directory = folder.root,
            clock = clock,
            dispatcher = Dispatchers.IO,
        )
    }

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `downloads and imports the feed, and deletes the file`() = runBlocking {
        updater.update(TransitFeed.CERCANIAS)

        assertEquals(3, stopCount())
        assertEquals(clock.now, status().updatedAt)
        assertFalse(status().isStale)
        assertEquals(emptyList<String>(), folder.root.list()?.toList())
    }

    @Test
    fun `without a new version it only updates the date`() = runBlocking {
        updater.update(TransitFeed.CERCANIAS)
        val snapshotId = database.feedDao().find(TransportMode.CERCANIAS)?.snapshotId
        clock.now += 10.days
        assertTrue(status().isStale)

        updater.update(TransitFeed.CERCANIAS)

        assertEquals(clock.now, status().updatedAt)
        assertFalse(status().isStale)
        assertEquals(snapshotId, database.feedDao().find(TransportMode.CERCANIAS)?.snapshotId)
    }

    @Test
    fun `without a connection the data is still there, but stale`() = runBlocking {
        updater.update(TransitFeed.CERCANIAS)
        val updatedAt = status().updatedAt
        content = null

        assertTrue(updateFails())

        assertEquals(3, stopCount())
        assertTrue(status().isStale)
        assertTrue(status().hasLastUpdateFailed)
        assertEquals(updatedAt, status().updatedAt)
    }

    @Test
    fun `a first download that fails is retried from the start`() = runBlocking {
        content = "not a zip".toByteArray()
        assertTrue(updateFails())
        assertTrue(status().hasLastUpdateFailed)
        assertNull(status().updatedAt)

        content = gtfsZip(testTables)
        updater.update(TransitFeed.CERCANIAS)

        assertFalse(status().hasLastUpdateFailed)
        assertEquals(3, stopCount())
    }

    @Test
    fun `the network of Metro is imported again only if it changes`() = runBlocking {
        suspend fun feed() = checkNotNull(database.feedDao().find(TransportMode.METRO))
        updater.update(TransitFeed.METRO)
        val first = feed()
        clock.now += 1.days

        updater.update(TransitFeed.METRO)
        assertEquals(first.snapshotId, feed().snapshotId)
        assertEquals(clock.now.toEpochMilliseconds(), feed().updatedAt)

        station = "VODAFONE SOL"
        updater.update(TransitFeed.METRO)
        assertEquals(
            listOf("Vodafone Sol"),
            database.timetableDao().observeStops(TransportMode.METRO).first().map { it.name },
        )

        station = null
        assertTrue(runCatching { updater.update(TransitFeed.METRO) }.exceptionOrNull() is IOException)
        assertTrue(statuses.status(TransportMode.METRO).first().hasLastUpdateFailed)
    }

    @Test
    fun `what another reader imported is imported again, although the source has not changed`() = runBlocking {
        listOf(TransitFeed.METRO, TransitFeed.CERCANIAS).forEach { feed ->
            suspend fun saved() = checkNotNull(database.feedDao().find(feed.mode))
            updater.update(feed)
            val old = saved().copy(readerVersion = feed.readerVersion - 1)
            database.feedDao().save(old)

            updater.update(feed)

            assertTrue(saved().snapshotId > old.snapshotId)
            assertEquals(feed.readerVersion, saved().readerVersion)
        }
    }

    @Test
    fun `after clearing there is no data, and the next update downloads it with a new number`() = runBlocking {
        updater.update(TransitFeed.CERCANIAS)
        val before = checkNotNull(database.feedDao().find(TransportMode.CERCANIAS)).snapshotId

        updater.clear()
        assertEquals(0, stopCount())
        assertNull(status().updatedAt)
        assertFalse(status().hasLastUpdateFailed)

        updater.update(TransitFeed.CERCANIAS)
        assertEquals(3, stopCount())
        assertTrue(checkNotNull(database.feedDao().find(TransportMode.CERCANIAS)).snapshotId > before)
    }

    private suspend fun updateFails() =
        runCatching { updater.update(TransitFeed.CERCANIAS) }.exceptionOrNull() is IOException

    private suspend fun status() = statuses.status(TransportMode.CERCANIAS).first()

    private suspend fun stopCount() = database.timetableDao().observeStops(TransportMode.CERCANIAS).first().size
}
