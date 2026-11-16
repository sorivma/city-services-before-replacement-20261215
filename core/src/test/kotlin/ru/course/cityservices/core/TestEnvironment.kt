package ru.course.cityservices.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlin.time.Clock
import kotlin.time.Instant

internal val user = User(11, "test", "Житель")
internal val draft = RequestDraft(2, "Не работает фонарь", "ул. Лесная, 1")
internal val time = Instant.parse("2026-03-20T08:18:00.123456789Z")
internal val request = Request(
    127, user.id, draft.serviceId, RequestStatus.Known.CREATED, draft.comment, draft.address, time
)

/** Управляемые ответы API и точки отказа хранилища. Сетевые вызовы и время не зависят от Android. */
internal class TestEnvironment : SessionStore, RequestsApi, RequestsRepository {
    var savedUser: User? = user
    var authenticate: suspend () -> AuthResult = { AuthResult.Success(user) }
    var onSave: suspend () -> Unit = {}
    var onClear: () -> Unit = {}
    var onCreate: suspend () -> Request = { request }
    var onFetch: suspend () -> List<Request> = { listOf(request) }
    var onAttempt: () -> Unit = {}
    var onUnknown: () -> Unit = {}
    var onConfirm: suspend () -> Unit = {}
    var onReconcile: suspend () -> Unit = {}
    var onTrack: (String) -> Unit = {}
    val operations = MutableStateFlow(emptyList<LocalOperation>())
    val history = MutableStateFlow(emptyList<Request>())
    val notices = MutableStateFlow(emptyList<Notification>())
    var submissions = 0
    var fetches = 0
    var writes = 0
    var confirmations = 0

    private val clock = object : Clock {
        override fun now() = time
    }
    private val analytics = Analytics { onTrack(it) }
    val sessions = SessionManager(AuthApi { _, _ -> authenticate() }, this, this, analytics)
    val service = RequestService(sessions, this, this, analytics, clock)

    suspend fun open(): Session {
        check(sessions.restore() == null)
        return checkNotNull(sessions.session.value)
    }

    override suspend fun load(): User? = savedUser

    override suspend fun save(user: User) {
        onSave()
        savedUser = user
    }

    override suspend fun clear() {
        onClear()
        savedUser = null
    }

    override suspend fun create(ownerId: Long, draft: RequestDraft): Request {
        submissions++
        check(operations.value.any {
            it.state == OperationState.IN_FLIGHT && it.ownerId == ownerId && it.draft == draft
        })
        return onCreate()
    }

    override suspend fun fetch(ownerId: Long): List<Request> {
        fetches++
        return onFetch()
    }

    override fun observeRequests(ownerId: Long) =
        history.map { rows -> rows.filter { it.ownerId == ownerId } }

    override fun observeOperations(ownerId: Long) =
        operations.map { rows -> rows.filter { it.ownerId == ownerId } }

    override fun observeNotifications(ownerId: Long) =
        notices.map { rows -> rows.filter { it.ownerId == ownerId } }

    override suspend fun markRead(ownerId: Long, notificationId: Long) {
        notices.update { rows ->
            rows.map {
                if (it.ownerId == ownerId && it.id == notificationId) it.copy(isRead = true) else it
            }
        }
    }

    override suspend fun recoverOperations(ownerId: Long) {
        operations.update { rows ->
            rows.map {
                if (it.ownerId == ownerId && it.state == OperationState.IN_FLIGHT) {
                    it.copy(state = OperationState.OUTCOME_UNKNOWN)
                } else it
            }
        }
    }

    override suspend fun recordAttempt(operation: LocalOperation) {
        onAttempt()
        operations.update { it + operation }
    }

    override suspend fun markUnknown(ownerId: Long, operationId: String) {
        onUnknown()
        operations.update { rows ->
            rows.map {
                if (it.ownerId == ownerId && it.operationId == operationId) {
                    it.copy(state = OperationState.OUTCOME_UNKNOWN)
                } else it
            }
        }
    }

    override suspend fun confirm(operationId: String, request: Request) {
        confirmations++
        onConfirm()
        history.update { it + request }
        operations.update { rows ->
            rows.map {
                if (it.operationId == operationId) {
                    it.copy(state = OperationState.CONFIRMED, serverId = request.id)
                } else it
            }
        }
    }

    override suspend fun reconcile(ownerId: Long, requests: List<Request>, now: Instant) {
        onReconcile()
        writes++
        history.value = requests
    }
}
