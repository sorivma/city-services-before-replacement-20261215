package ru.course.cityservices.core

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

class SubmissionTest {
    private val env = TestEnvironment()
    private val service = env.service

    @Test
    fun `пустой адрес и короткий комментарий не попадают в журнал и API`() = runTest {
        val session = env.open()
        val invalid = draft.copy(address = " ", comment = " Яма          ")
        val result = service.submit(session, invalid) as SubmitResult.Invalid
        assertEquals(2, result.errors.size)
        assertTrue(env.operations.value.isEmpty())
        assertEquals(0, env.submissions)
    }

    @Test
    fun `ошибка журнала останавливает отправку до вызова API`() = runTest {
        env.onAttempt = { throw IOException() }
        assertEquals(SubmitResult.NotSent, service.submit(env.open(), draft))
        assertEquals(0, env.submissions)
    }

    @Test
    fun `потеря ответа не создаёт локальную заявку и не вызывает автоматический повтор`() = runTest {
        val session = env.open()
        env.onCreate = { throw IOException() }
        assertEquals(SubmitResult.OutcomeUnknown, service.submit(session, draft))
        val operation = env.operations.value.single()
        assertEquals(OperationState.OUTCOME_UNKNOWN, operation.state)
        assertEquals(session.generation, operation.sessionGeneration)
        assertEquals(time, operation.createdAt)
        assertNull(operation.serverId)
        assertTrue(env.history.value.isEmpty())
        assertNull(service.refresh(session))
        assertEquals(listOf(request), env.history.value)
        assertEquals(operation, env.operations.value.single())
        assertEquals(1, env.submissions)
    }

    @Test
    fun `новая отправка после сбоя требует решения пользователя и получает другой номер попытки`() = runTest {
        val session = env.open()
        env.onCreate = { throw IOException() }
        service.submit(session, draft)
        val repeated = draft.copy(comment = "  ${draft.comment} ")
        assertEquals(SubmitResult.DuplicateWarning, service.submit(session, repeated))
        assertEquals(1, env.submissions)
        env.onCreate = { request }
        val result = service.submit(session, repeated, allowDuplicate = true)
        assertEquals(SubmitResult.Confirmed(request.id), result)
        assertEquals(2, env.submissions)
        val (first, second) = env.operations.value
        assertNotEquals(first.operationId, second.operationId)
        assertEquals(OperationState.OUTCOME_UNKNOWN, first.state)
        assertEquals(OperationState.CONFIRMED, second.state)
    }

    @Test
    fun `ошибка записи исхода оставляет попытку для восстановления при входе`() = runTest {
        val session = env.open()
        env.onCreate = { throw IOException() }
        env.onUnknown = { throw IOException() }
        assertEquals(SubmitResult.OutcomeUnknown, service.submit(session, draft))
        assertEquals(OperationState.IN_FLIGHT, env.operations.value.single().state)
        env.sessions.logout()
        env.sessions.login("test", "test")
        assertEquals(OperationState.OUTCOME_UNKNOWN, env.operations.value.single().state)
        assertEquals(1, env.submissions)
    }

    @Test
    fun `после отказа записи подтверждения сверка повторяет только локальную запись`() = runTest {
        val session = env.open()
        env.onConfirm = { throw IOException() }
        val result = service.submit(session, draft)
        assertEquals(SubmitResult.ConfirmedWithLocalError(request.id), result)
        assertEquals(SubmitResult.DuplicateWarning, service.submit(session, draft))
        env.onConfirm = {}
        assertNull(service.refresh(session))
        assertNull(service.refresh(session))
        assertEquals(1, env.submissions)
        assertEquals(2, env.confirmations)
        assertEquals(request.id, env.operations.value.single().serverId)
    }

    @Test
    fun `ошибка аналитики не меняет подтверждение и не создаёт копию`() = runTest {
        env.onTrack = { error("Журнал аналитики недоступен") }
        val result = service.submit(env.open(), draft)
        assertEquals(SubmitResult.Confirmed(request.id), result)
        assertEquals(listOf(request), env.history.value)
        assertEquals(1, env.submissions)
    }

    @Test
    fun `двойное нажатие при отправке даёт один вызов API`() = runTest {
        val session = env.open()
        val started = CompletableDeferred<Unit>()
        val answer = CompletableDeferred<Request>()
        env.onCreate = {
            started.complete(Unit)
            answer.await()
        }
        val first = async { service.submit(session, draft) }
        started.await()
        assertEquals(SubmitResult.Busy, service.submit(session, draft))
        answer.complete(request)
        assertEquals(SubmitResult.Confirmed(request.id), first.await())
        assertEquals(1, env.submissions)
    }

    @Test
    fun `отмена не превращается в сетевую ошибку и снимает блокировку`() = runTest {
        val session = env.open()
        env.onCreate = { throw CancellationException() }
        try {
            service.submit(session, draft)
            fail("Ожидалась отмена операции")
        } catch (_: CancellationException) {
            assertEquals(OperationState.OUTCOME_UNKNOWN, env.operations.value.single().state)
        }
        assertEquals(SubmitResult.DuplicateWarning, service.submit(session, draft))
    }

    @Test
    fun `отмена корутины во время запроса сохраняет неопределённый исход`() = runTest {
        val session = env.open()
        val started = CompletableDeferred<Unit>()
        env.onCreate = {
            started.complete(Unit)
            awaitCancellation()
        }
        val job = launch { service.submit(session, draft) }
        started.await()
        job.cancelAndJoin()
        assertTrue(job.isCancelled)
        assertEquals(OperationState.OUTCOME_UNKNOWN, env.operations.value.single().state)
        assertEquals(0, env.confirmations)
    }

    @Test
    fun `подтверждение с чужим владельцем не попадает в базу`() = runTest {
        env.onCreate = { request.copy(ownerId = user.id + 1) }
        assertEquals(SubmitResult.OutcomeUnknown, service.submit(env.open(), draft))
        assertTrue(env.history.value.isEmpty())
        assertEquals(0, env.confirmations)
    }

    @Test
    fun `при закрытии экрана во время записи сохраняется уже полученный номер`() = runTest {
        val session = env.open()
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        env.onConfirm = {
            started.complete(Unit)
            release.await()
        }
        val job = launch { service.submit(session, draft) }
        started.await()
        job.cancel()
        release.complete(Unit)
        job.join()
        assertTrue(job.isCancelled)
        val operation = env.operations.value.single()
        assertEquals(OperationState.CONFIRMED, operation.state)
        assertEquals(request.id, operation.serverId)
    }

    @Test
    fun `при одновременной отмене и ошибке сети журнал сохраняет неизвестный исход`() = runTest {
        val session = env.open()
        env.onCreate = {
            currentCoroutineContext().cancel()
            throw IOException()
        }
        val job = launch { service.submit(session, draft) }
        job.join()
        assertTrue(job.isCancelled)
        assertEquals(OperationState.OUTCOME_UNKNOWN, env.operations.value.single().state)
    }
}
