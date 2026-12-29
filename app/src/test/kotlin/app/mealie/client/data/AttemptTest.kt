package app.mealie.client.data

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AttemptTest {
    @Test
    fun `turns errors into a result`() {
        val error = IOException()
        assertEquals(error, attempt { throw error }.exceptionOrNull())
        assertEquals(1, attempt { 1 }.getOrNull())
    }

    @Test
    fun `lets cancellation through`() {
        assertThrows(CancellationException::class.java) {
            attempt { throw CancellationException() }
        }
        var reached = false
        runBlocking {
            val job = launch {
                attempt { awaitCancellation() }
                reached = true
            }
            yield()
            job.cancelAndJoin()
            assertTrue(job.isCancelled)
        }
        assertFalse(reached)
    }
}
