package ru.course.cityservices.storage

import androidx.room.withTransaction
import kotlinx.coroutines.flow.map
import ru.course.cityservices.core.LocalOperation
import ru.course.cityservices.core.OperationState
import ru.course.cityservices.core.Request
import ru.course.cityservices.core.RequestOrigin
import ru.course.cityservices.core.RequestsRepository
import java.util.UUID
import kotlin.time.Instant

class RoomRequestsRepository(private val database: AppDatabase) : RequestsRepository {
    private val dao = database.requestDao()

    // Репозиторий и FakeApi живут в одном процессе. Новый FakeApi начинает нумерацию заново.
    private val serverRun = UUID.randomUUID().toString()

    override fun observeRequests(ownerId: Long) =
        dao.observeRequests(ownerId).map { rows -> rows.map(RequestEntity::toRequest) }

    override fun observeOperations(ownerId: Long) =
        dao.observeOperations(ownerId).map { rows -> rows.map(OperationEntity::toOperation) }

    override fun observeNotifications(ownerId: Long) =
        dao.observeNotifications(ownerId).map { rows -> rows.map(NotificationEntity::toNotification) }

    override suspend fun markRead(ownerId: Long, notificationId: Long) =
        dao.markRead(ownerId, notificationId)

    override suspend fun recoverOperations(ownerId: Long) =
        dao.markUnknown(ownerId, operationId = null)

    override suspend fun recordAttempt(operation: LocalOperation) {
        require(operation.state == OperationState.IN_FLIGHT && operation.serverId == null)
        dao.insertOperation(operation.toEntity())
    }

    override suspend fun markUnknown(ownerId: Long, operationId: String) =
        dao.markUnknown(ownerId, operationId)

    override suspend fun confirm(operationId: String, request: Request) {
        require(request.origin == RequestOrigin.SERVER)
        database.withTransaction {
            check(dao.confirm(request.ownerId, operationId, request.id) == 1) {
                "Активная попытка отправки не найдена."
            }
            val previous = dao.findServerRequest(request.ownerId, request.id)
            if (previous != null) archiveConfirmed(previous)
            dao.saveRequest(request.toEntity(serverRun, operationId))
        }
    }

    override suspend fun reconcile(ownerId: Long, requests: List<Request>, now: Instant) {
        require(requests.all { it.ownerId == ownerId && it.origin == RequestOrigin.SERVER })
        require(requests.map { it.id }.toSet().size == requests.size)
        database.withTransaction {
            val current = dao.serverRequests(ownerId).associateBy { it.id }
            for (request in requests) {
                val previous = current[request.id]
                val next = request.toEntity(serverRun, previous?.operationId)
                when {
                    previous == next -> continue
                    previous == null -> dao.saveRequest(next)
                    previous.serverRun != serverRun && !previous.hasSameTime(next) -> {
                        archiveConfirmed(previous)
                        dao.saveRequest(next.copy(operationId = null))
                    }
                    else -> {
                        dao.saveRequest(next)
                        if (previous.status != next.status) {
                            notifyStatusChange(previous, next, now)
                        }
                    }
                }
            }
        }
    }

    private fun RequestEntity.hasSameTime(other: RequestEntity) =
        createdSeconds == other.createdSeconds && createdNanos == other.createdNanos

    // Сохраняем подтверждённую заявку под ключом её попытки.
    // Данные демонстрационного каталога не создают новую копию при каждом запуске.
    private suspend fun archiveConfirmed(previous: RequestEntity) {
        val operationId = previous.operationId ?: return
        dao.saveRequest(previous.copy(source = "ARCHIVED:$operationId"))
    }

    private suspend fun notifyStatusChange(old: RequestEntity, next: RequestEntity, now: Instant) {
        dao.insertNotification(
            NotificationEntity(
                ownerId = next.ownerId,
                requestId = next.id,
                text = "Заявка №${next.id}. Статус изменился с «${old.status}» на «${next.status}».",
                createdSeconds = now.epochSeconds,
                createdNanos = now.nanosecondsOfSecond,
            )
        )
    }
}
