package com.vxmad.transport.transit.kit.favourites

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.collectLatest

/** The part of what is past the edge that the list scrolls in each frame. */
private const val SCROLL_FRACTION = 0.1f

/**
 * The order of some items of a lazy list while the user drags one of them. They must be together,
 * and [keys] are their keys in the list.
 *
 * All the positions are in pixels from the top of the list.
 */
@Stable
internal class ReorderState(private val list: LazyListState, keys: List<String>) {
    var order by mutableStateOf(keys)
        private set

    var draggedKey by mutableStateOf<String?>(null)
        private set

    /** Where the finger has the top of the dragged item. Scrolling the list does not change it. */
    private var draggedTop by mutableFloatStateOf(0f)

    fun startDrag(key: String) {
        val item = itemOf(key) ?: return
        draggedTop = item.offset.toFloat()
        draggedKey = key
    }

    fun dragBy(distance: Float) {
        draggedTop += distance
        makeRoom()
    }

    fun endDrag() {
        draggedKey = null
    }

    /** How far the item is drawn from its place in the list. */
    fun offsetOf(key: String): Float {
        val item = if (key == draggedKey) itemOf(key) else null
        return if (item == null) 0f else draggedTop - item.offset
    }

    /** The order with [key] moved by [places], or null if it would leave the list. */
    fun orderAfterMoving(key: String, places: Int): List<String>? {
        val index = order.indexOf(key) + places
        return if (index in order.indices) order.moved(key, index) else null
    }

    /** Scrolls while an item is dragged past an edge of the list, if it can still move that way. */
    suspend fun scrollAtEdges() {
        snapshotFlow { distancePastEdge() != 0f }.collectLatest { isPastEdge ->
            while (isPastEdge) {
                withFrameNanos {}
                list.scrollBy(distancePastEdge() * SCROLL_FRACTION)
                makeRoom()
            }
        }
    }

    private fun distancePastEdge(): Float {
        val dragged = draggedKey?.let(::itemOf) ?: return 0f
        val above = draggedTop - list.layoutInfo.viewportStartOffset
        val below = draggedTop + dragged.size - list.layoutInfo.viewportEndOffset
        return when {
            above < 0 && dragged.key != order.first() -> above
            below > 0 && dragged.key != order.last() -> below
            else -> 0f
        }
    }

    /** The dragged item takes the place of another one when its centre passes the centre of the other. */
    private fun makeRoom() {
        val dragged = draggedKey?.let(::itemOf) ?: return
        val passed = lastPassedBy(dragged) ?: return
        // The list may not have been measured since the last change. Saying on which side of the other
        // one it goes, and not at which index, gives the same result if it is done twice.
        val key = dragged.key as String
        val place = (order - key).indexOf(passed.key) + if (passed.index > dragged.index) 1 else 0
        val newOrder = order.moved(key, place)
        val movesFirstVisible = list.firstVisibleItemIndex in setOf(dragged.index, passed.index)
        if (newOrder != order && movesFirstVisible) {
            // The list follows its first item, so moving that one would scroll it.
            list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
        }
        order = newOrder
    }

    /** The farthest item whose centre is between the place of [dragged] and where the finger has it. */
    private fun lastPassedBy(dragged: LazyListItemInfo): LazyListItemInfo? {
        val centre = draggedTop + dragged.size / 2f
        val others = list.layoutInfo.visibleItemsInfo.filter { it.key != dragged.key && it.key in order }
        return others.lastOrNull { it.index > dragged.index && centre > it.centre }
            ?: others.firstOrNull { it.index < dragged.index && centre < it.centre }
    }

    private fun itemOf(key: String): LazyListItemInfo? = list.layoutInfo.visibleItemsInfo.find { it.key == key }
}

private val LazyListItemInfo.centre get() = offset + size / 2f

private fun List<String>.moved(key: String, index: Int): List<String> =
    (this - key).toMutableList().apply { add(index, key) }

/** When [keys] change it starts again with them, also in the middle of a drag. */
@Composable
internal fun rememberReorderState(list: LazyListState, keys: List<String>): ReorderState {
    val state = remember(list, keys) { ReorderState(list, keys) }
    LaunchedEffect(state) { state.scrollAtEdges() }
    return state
}
