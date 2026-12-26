package com.vxmad.transport.core.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.vxmad.transport.core.common.Favourite
import com.vxmad.transport.core.common.FavouriteType
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.user.UserDatabase
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FavouriteRepositoryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = UserDatabase.open(context)
    private val favourites get() = FavouriteRepository(database.favouriteDao())

    private val atocha = Favourite.of(StopRef(TransportMode.CERCANIAS, "18000"))
    private val busStop = Favourite.of(StopRef(TransportMode.EMT_BUS, "18000"))
    private val route = Favourite(FavouriteType.ROUTE, TransportMode.EMT_BUS.name, "18000")

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `favourites survive a restart, in order`() = runBlocking {
        listOf(route, atocha, busStop).forEach { favourites.toggle(it) }

        database.close()
        database = UserDatabase.open(context)

        assertEquals(listOf(route, atocha, busStop), favourites.favourites.first())
    }

    @Test
    fun `the same id in another mode or type is another favourite`() = runBlocking {
        favourites.toggle(atocha)

        assertTrue(favourites.isFavourite(atocha).first())
        assertFalse(favourites.isFavourite(busStop).first())
        assertFalse(favourites.isFavourite(route).first())
    }

    @Test
    fun `a favourite that comes back goes last`() = runBlocking {
        listOf(atocha, busStop, atocha, atocha).forEach { favourites.toggle(it) }

        assertEquals(listOf(busStop, atocha), favourites.favourites.first())
    }

    @Test
    fun `a new order survives a restart, and a new favourite still goes last`() = runBlocking {
        val metroStop = Favourite.of(StopRef(TransportMode.METRO, "1"))
        listOf(atocha, busStop, metroStop).forEach { favourites.toggle(it) }

        favourites.reorder(listOf(metroStop, atocha, busStop))
        database.close()
        database = UserDatabase.open(context)
        favourites.toggle(route)

        assertEquals(listOf(metroStop, atocha, busStop, route), favourites.favourites.first())
    }

    @Test
    fun `reordering some favourites does not move the others or bring back a removed one`() = runBlocking {
        listOf(atocha, route, busStop).forEach { favourites.toggle(it) }
        val removed = Favourite.of(StopRef(TransportMode.METRO, "1"))

        favourites.reorder(listOf(busStop, removed, atocha))

        assertEquals(listOf(busStop, route, atocha), favourites.favourites.first())
    }

    @Test
    fun `other screens see the change`() = runBlocking {
        val otherScreen = FavouriteRepository(database.favouriteDao()).isFavourite(atocha).produceIn(this)
        assertFalse(otherScreen.receive())

        favourites.toggle(atocha)
        assertTrue(otherScreen.receive())

        favourites.toggle(atocha)
        assertFalse(otherScreen.receive())
        otherScreen.cancel()
    }

    @Test
    fun `several changes at once do not get lost`() = runBlocking {
        (1..20).map { async { favourites.toggle(route.copy(id = "$it")) } }.awaitAll()

        assertEquals(20, favourites.favourites.first().size)
    }
}
