package com.vxmad.transport.core.data

import com.vxmad.transport.core.common.Favourite
import com.vxmad.transport.core.data.user.FavouriteDao
import com.vxmad.transport.core.data.user.toFavourite
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** What the user starred. Every screen that collects it sees the changes of the others. */
class FavouriteRepository(private val dao: FavouriteDao) {
    /** In the order of the user. */
    val favourites: Flow<List<Favourite>> =
        dao.observeAll()
            .map { rows -> rows.map { it.toFavourite() } }
            .distinctUntilChanged()

    fun isFavourite(favourite: Favourite): Flow<Boolean> =
        favourites.map { favourite in it }.distinctUntilChanged()

    /** Stars it, after the others, or removes the star. */
    suspend fun toggle(favourite: Favourite) = dao.toggle(favourite.type, favourite.source, favourite.id)

    /** Saves a new order. [order] can be only some of the favourites: the others stay in their places. */
    suspend fun reorder(order: List<Favourite>) = dao.reorder(order)
}
