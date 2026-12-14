package ru.course.cityservices.core

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class SessionTest {
    private val env = TestEnvironment()
    private val sessions = env.sessions
    private val service = env.service

    @Test
    fun `при отказе хранилища вход не завершается`() = runTest {
        env.savedUser = null
        env.onSave = { throw IOException() }
        assertNotNull(sessions.login("test", "test"))
        assertNull(env.savedUser)
        assertNull(sessions.session.value)
    }

    @Test
    fun `вход публикуется только после сохранения сессии`() = runTest {
        env.savedUser = null
        val saved = CompletableDeferred<Unit>()
        env.onSave = { saved.await() }
        val login = async { sessions.login("test", "test") }
        runCurrent()
        assertNull(sessions.session.value)
        saved.complete(Unit)
        assertNull(login.await())
        assertEquals(user, sessions.session.value?.user)
        assertEquals(user, env.savedUser)
    }

    @Test
    fun `запоздалый ответ входа не открывает сессию после выхода`() = runTest {
        env.savedUser = null
        val answer = CompletableDeferred<AuthResult>()
        env.authenticate = { answer.await() }
        val login = async { sessions.login("test", "test") }
        runCurrent()
        assertNull(sessions.logout())
        answer.complete(AuthResult.Success(user))
        assertNotNull(login.await())
        assertNull(sessions.session.value)
        assertNull(env.savedUser)
    }

    @Test
    fun `отказ очистки блокирует сессию и сообщает об ошибке`() = runTest {
        env.open()
        env.onClear = { throw IOException() }
        assertNotNull(sessions.logout())
        assertNull(sessions.session.value)
        sessions.restore()
        assertNull(sessions.session.value)
    }

    @Test
    fun `после повторного входа того же пользователя старый ответ сверки отклоняется`() = runTest {
        val old = env.open()
        val answer = CompletableDeferred<List<Request>>()
        env.onFetch = { answer.await() }
        val refresh = async { service.refresh(old) }
        runCurrent()
        assertEquals(1, env.fetches)
        assertNull(sessions.logout())
        assertNull(sessions.login("test", "test"))
        assertNotEquals(old.generation, sessions.session.value?.generation)
        answer.complete(listOf(request))
        assertNotNull(refresh.await())
        assertEquals(0, env.writes)
    }

    @Test
    fun `позднее подтверждение старой отправки не меняет журнал после выхода`() = runTest {
        val old = env.open()
        val answer = CompletableDeferred<Request>()
        env.onCreate = { answer.await() }
        val submission = async { service.submit(old, draft) }
        runCurrent()
        assertEquals(1, env.submissions)
        sessions.logout()
        sessions.login("test", "test")
        answer.complete(request)
        assertEquals(SubmitResult.SessionExpired, submission.await())
        assertEquals(0, env.confirmations)
        assertEquals(OperationState.OUTCOME_UNKNOWN, env.operations.value.single().state)
    }

    @Test
    fun `выход ожидает завершения уже начатой локальной записи`() = runTest {
        val session = env.open()
        val saved = CompletableDeferred<Unit>()
        env.onReconcile = { saved.await() }
        val refresh = async { service.refresh(session) }
        runCurrent()
        val logout = async { sessions.logout() }
        runCurrent()
        assertFalse(logout.isCompleted)
        assertEquals(session, sessions.session.value)
        saved.complete(Unit)
        assertNull(refresh.await())
        assertNull(logout.await())
        assertEquals(1, env.writes)
        assertNull(sessions.session.value)
    }

    @Test
    fun `старая сессия не получает уведомления и не меняет их`() = runTest {
        val session = env.open()
        val notice = Notification(1, user.id, request.id, "Статус изменился", time, false)
        env.notices.value = listOf(notice)
        assertEquals(listOf(notice), service.observeNotifications(session).first())
        sessions.logout()
        assertNotNull(service.markRead(session, notice.id))
        assertTrue(service.observeNotifications(session).first().isEmpty())
        assertEquals(listOf(notice), env.notices.value)
    }
}
