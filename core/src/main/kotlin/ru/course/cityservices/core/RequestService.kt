package ru.course.cityservices.core

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.time.Clock

class RequestService(
    private val sessions: SessionManager,
    private val api: RequestsApi,
    private val requests: RequestsRepository,
    private val analytics: Analytics,
    private val clock: Clock = Clock.System
) {
    // Сверка и отправка не могут применить снимки сервера в обратном порядке.
    private val exchange = Mutex()
    private val submission = Mutex()

    fun observeRequests(session: Session) = observe(session, requests::observeRequests)

    fun observeOperations(session: Session) = observe(session, requests::observeOperations)

    fun observeNotifications(session: Session) = observe(session, requests::observeNotifications)

    private fun <T> observe(session: Session, query: (Long) -> Flow<List<T>>): Flow<List<T>> =
        combine(sessions.session, query(session.user.id)) { current, items ->
            if (session == current) items else emptyList()
        }

    suspend fun markRead(session: Session, notificationId: Long): String? {
        val saved = attempt {
            sessions.applyIfCurrent(session) { requests.markRead(session.user.id, notificationId) }
        }.getOrElse { return "Не удалось отметить уведомление как прочитанное." }
        return if (saved) null else "Сессия завершена."
    }

    suspend fun refresh(session: Session): String? = exchange.withLock {
        if (sessions.session.value != session) return "Сессия завершена."
        val ownerId = session.user.id
        val received = attempt { api.fetch(ownerId) }.getOrElse {
            return "Не удалось получить заявки. Проверьте соединение."
        }
        currentCoroutineContext().ensureActive()
        if (received.any { it.ownerId != ownerId || it.origin != RequestOrigin.SERVER }) {
            return "Сервер вернул неверные данные заявок."
        }
        val saved = attempt {
            sessions.applyIfCurrent(session) {
                savePending(requests)
                requests.reconcile(ownerId, received, clock.now())
            }
        }.getOrElse { return "Не удалось сохранить обновлённые заявки." }
        if (!saved) return "Сессия завершена."
        analytics.record("requests_refreshed")
        null
    }

    suspend fun submit(
        session: Session,
        draft: RequestDraft,
        allowDuplicate: Boolean = false
    ): SubmitResult {
        val errors = RequestValidator.validate(draft.comment, draft.address)
        if (errors.isNotEmpty()) return SubmitResult.Invalid(errors)
        if (!submission.tryLock()) return SubmitResult.Busy
        try {
            val normalized = draft.copy(comment = draft.comment.trim(), address = draft.address.trim())
            return exchange.withLock { send(session, normalized, allowDuplicate) }
        } finally {
            submission.unlock()
        }
    }

    private suspend fun send(session: Session, draft: RequestDraft, allowDuplicate: Boolean): SubmitResult {
        if (sessions.session.value != session) return SubmitResult.SessionExpired
        val ownerId = session.user.id
        if (!allowDuplicate) {
            val attempts = attempt { requests.observeOperations(ownerId).first() }
                .getOrElse { return SubmitResult.NotSent }
            if (attempts.any { it.draft == draft && it.state != OperationState.CONFIRMED }) {
                return SubmitResult.DuplicateWarning
            }
        }
        val operation = LocalOperation(
            operationId = UUID.randomUUID().toString(),
            ownerId = ownerId,
            draft = draft,
            createdAt = clock.now(),
            state = OperationState.IN_FLIGHT,
            sessionGeneration = session.generation
        )
        val saved = attempt {
            sessions.applyIfCurrent(session) { requests.recordAttempt(operation) }
        }.getOrElse { return SubmitResult.NotSent }
        if (!saved) return SubmitResult.SessionExpired

        val response = try {
            currentCoroutineContext().ensureActive()
            api.create(ownerId, draft)
        } catch (cancelled: CancellationException) {
            finish(session, operation, null)
            throw cancelled
        } catch (_: Exception) {
            null
        }
        val result = finish(session, operation, response)
        currentCoroutineContext().ensureActive()
        if (result is SubmitResult.Confirmed) analytics.record("request_created")
        return result
    }

    // Закрытие экрана не должно прерывать запись результата уже начатой отправки.
    private suspend fun finish(
        session: Session,
        operation: LocalOperation,
        response: Request?
    ): SubmitResult = withContext(NonCancellable) {
        var result: SubmitResult = SubmitResult.SessionExpired
        sessions.applyIfCurrent(session) {
            result = if (response?.ownerId == operation.ownerId && response.origin == RequestOrigin.SERVER) {
                confirm(requests, operation.operationId, response)
            } else {
                // При отказе записи в журнале сохранится IN_FLIGHT до следующего входа.
                attempt { requests.markUnknown(operation.ownerId, operation.operationId) }
                SubmitResult.OutcomeUnknown
            }
        }
        result
    }
}
