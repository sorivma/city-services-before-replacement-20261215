package ru.course.cityservices.core

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class RefreshTest {
    private val env = TestEnvironment()
    private val service = env.service
    private val coordinator = RefreshCoordinator(env.sessions, service)

    @Test
    fun `между завершением сверки и новым запуском проходит 30 секунд`() = runTest {
        val active = MutableStateFlow(false)
        env.onFetch = {
            delay(2_000)
            listOf(request)
        }
        backgroundScope.launch { coordinator.run(active) }
        runCurrent()
        active.value = true
        runCurrent()
        assertEquals(0, env.fetches)
        env.open()
        runCurrent()
        assertEquals(1, env.fetches)
        advanceTimeBy(31_999)
        runCurrent()
        assertEquals(1, env.fetches)
        assertEquals(1, env.writes)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(2, env.fetches)
        active.value = false
        advanceTimeBy(90_000)
        assertEquals(1, env.writes)
        assertEquals(2, env.fetches)
        active.value = true
        runCurrent()
        assertEquals(3, env.fetches)
        env.sessions.logout()
        advanceTimeBy(90_000)
        assertEquals(3, env.fetches)
        assertEquals(1, env.writes)
    }

    @Test
    fun `одновременные сверки применяются по очереди`() = runTest {
        val session = env.open()
        val answer = CompletableDeferred<List<Request>>()
        env.onFetch = { answer.await() }
        repeat(2) { launch { service.refresh(session) } }
        runCurrent()
        assertEquals(1, env.fetches)
        answer.complete(listOf(request))
        runCurrent()
        assertEquals(2, env.fetches)
        assertEquals(2, env.writes)
    }

    @Test
    fun `ошибка API не останавливает следующие сверки`() = runTest {
        val active = MutableStateFlow(true)
        val results = mutableListOf<String?>()
        env.open()
        env.onFetch = { throw IOException() }
        backgroundScope.launch { coordinator.run(active) { _, error -> results.add(error) } }
        runCurrent()
        assertNotNull(results.single())
        assertEquals(0, env.writes)
        env.onFetch = { listOf(request) }
        advanceTimeBy(30_000)
        runCurrent()
        assertEquals(2, results.size)
        assertNull(results.last())
        assertEquals(1, env.writes)
    }

    @Test
    fun `ответ с чужими данными не попадает в хранилище`() = runTest {
        env.onFetch = { listOf(request, request.copy(ownerId = user.id + 1)) }
        assertNotNull(service.refresh(env.open()))
        assertEquals(0, env.writes)
    }
}
