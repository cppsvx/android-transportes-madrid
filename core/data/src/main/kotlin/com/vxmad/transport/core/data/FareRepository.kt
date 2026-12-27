package com.vxmad.transport.core.data

import com.vxmad.transport.core.common.fares.FareBook
import com.vxmad.transport.core.feeds.madridTimeZone
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/** The fares, and the day in Madrid to know which prices are the ones of now. */
data class FaresToday(val book: FareBook, val day: LocalDate)

/** The app has the fares inside: [read] blocks, but it does not need a connection. */
class FareRepository(read: () -> FareBook, private val clock: Clock, private val dispatcher: CoroutineDispatcher) {
    private val book by lazy(read)

    suspend fun today(): FaresToday = withContext(dispatcher) { FaresToday(book, clock.todayIn(madridTimeZone)) }
}
