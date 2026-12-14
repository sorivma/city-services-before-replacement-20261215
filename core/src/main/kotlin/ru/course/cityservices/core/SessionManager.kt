package ru.course.cityservices.core

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

interface SessionRepository {
    val session: StateFlow<Session?>
    suspend fun restore(): String?
    suspend fun login(username: String, password: String): String?
    suspend fun logout(): String?
}

class SessionManager(
    private val auth: AuthApi,
    private val store: SessionStore,
    private val requests: RequestsRepository,
    private val analytics: Analytics
) : SessionRepository {
    private val gate = Mutex()
    private var generation = 0L
    private var confirmations = Confirmations()
    private val current = MutableStateFlow<Session?>(null)
    override val session = current.asStateFlow()

    override suspend fun restore(): String? = gate.withLock {
        // После выхода нельзя повторно открыть старую сессию из повреждённого хранилища.
        if (generation != 0L) return null
        val user = attempt { store.load() }.getOrElse {
            return "Не удалось прочитать данные входа. Войдите снова."
        } ?: return null
        activate(user, save = false)
    }

    override suspend fun login(username: String, password: String): String? {
        val attemptId = gate.withLock {
            if (current.value != null) return "Сначала выйдите из текущей учётной записи."
            ++generation
        }
        val response = attempt { auth.login(username.trim(), password) }.getOrElse {
            return "Не удалось выполнить вход. Проверьте соединение."
        }
        return gate.withLock {
            if (generation != attemptId) return "Попытка входа отменена."
            when (response) {
                is AuthResult.Rejected -> {
                    analytics.record("login_failed")
                    response.message
                }
                is AuthResult.Success -> activate(response.user, save = true)
            }
        }
    }

    private suspend fun activate(user: User, save: Boolean): String? {
        attempt { requests.recoverOperations(user.id) }.getOrElse {
            return "Не удалось восстановить журнал отправок. Повторите вход."
        }
        currentCoroutineContext().ensureActive()
        // Завершаем запись и публикацию вместе даже при закрытии экрана входа.
        withContext(NonCancellable) {
            if (save && attempt { store.save(user) }.isFailure) return@withContext
            current.value = Session(user, ++generation)
        }
        currentCoroutineContext().ensureActive()
        if (current.value == null) return "Не удалось сохранить данные входа. Повторите вход."
        analytics.record(if (save) "login_success" else "session_restored")
        return null
    }

    override suspend fun logout(): String? = gate.withLock {
        generation++
        current.value = null
        confirmations = Confirmations()
        val cleared = withContext(NonCancellable) { attempt { store.clear() }.isSuccess }
        currentCoroutineContext().ensureActive()
        analytics.record("logout")
        if (cleared) null else "Не удалось удалить данные входа. При перезапуске возможен повторный вход."
    }

    /** Проверка поколения и запись используют ту же блокировку, что и выход. */
    internal suspend fun applyIfCurrent(expected: Session, write: suspend Confirmations.() -> Unit): Boolean =
        gate.withLock {
            if (current.value != expected) return false
            confirmations.write()
            true
        }
}
