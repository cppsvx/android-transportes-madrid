package com.vxmad.transport.core.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CountDownLatch
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

class AnswerInTimeTest {
    @Test
    fun `it gives the answer`() = runBlocking {
        assertEquals("answer", answerInTime(Dispatchers.IO, 1.minutes) { "answer" })
    }

    @Test
    fun `a failure arrives as it is`() {
        val error = assertThrows(IOException::class.java) {
            runBlocking { answerInTime<String>(Dispatchers.IO, 1.minutes) { throw IOException("No connection") } }
        }

        assertEquals("No connection", error.message)
    }

    /** It blocks the thread, as a connection does, so it cannot be cancelled. */
    @Test(timeout = 10_000)
    fun `a server that does not answer is not waited for`() {
        val server = CountDownLatch(1)

        assertThrows(IOException::class.java) {
            runBlocking { answerInTime(Dispatchers.IO, 50.milliseconds) { server.await() } }
        }

        server.countDown()
    }
}
