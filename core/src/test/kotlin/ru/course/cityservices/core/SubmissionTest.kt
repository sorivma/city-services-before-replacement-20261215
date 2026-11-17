package ru.course.cityservices.core

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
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









}
