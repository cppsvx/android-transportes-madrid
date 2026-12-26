package com.vxmad.transport.core.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.feeds.TransitFeed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SearchTest {
    private val database = inMemoryDatabase()
    private val stops = StopRepository(database.timetableDao(), FeedStatusRepository(database.feedDao(), TestClock()))
    private val search = StopSearchRepository(TransportModeRepository(), stops, Dispatchers.Default)
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val recents = RecentSearches(context, Dispatchers.IO)

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `the index is empty until there are timetables, and then has every mode`() = runBlocking {
        assertTrue(search.index.first().isEmpty)

        database.import(feed = TransitFeed.CERCANIAS)
        database.import(feed = TransitFeed.EMT_BUS)

        val results = search.index.first().search("atocha", limitPerMode = 5)
        assertEquals(setOf(TransportMode.CERCANIAS, TransportMode.EMT_BUS), results.keys)
    }

    @Test
    fun `the last search goes first, without repeating it`() = runBlocking {
        assertEquals(emptyList<String>(), recents.texts.first())

        listOf("Sol", " Atocha ", "Moncloa", "sol", "  ").forEach { recents.add(it) }

        assertEquals(listOf("sol", "Moncloa", "Atocha"), recents.texts.first())
        assertEquals(listOf("sol", "Moncloa", "Atocha"), RecentSearches(context, Dispatchers.IO).texts.first())
    }

    @Test
    fun `old searches are forgotten`() = runBlocking {
        (1..20).forEach { recents.add("Search $it") }

        assertEquals((20 downTo 13).map { "Search $it" }, recents.texts.first())
    }
}
