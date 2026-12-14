package ru.course.cityservices.storage

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import ru.course.cityservices.core.LocalOperation
import ru.course.cityservices.core.OperationState
import ru.course.cityservices.core.RequestDraft
import kotlin.time.Instant

@Entity(tableName = "operations", indices = [Index("ownerId")])
data class OperationEntity(
    @PrimaryKey val operationId: String,
    val ownerId: Long,
    val serviceId: Long,
    val comment: String,
    val address: String,
    val createdSeconds: Long,
    val createdNanos: Int,
    val state: String,
    val serverId: Long?,
    val sessionGeneration: Long,
) {
    fun toOperation() = LocalOperation(
        operationId = operationId,
        ownerId = ownerId,
        draft = RequestDraft(serviceId, comment, address),
        createdAt = Instant.fromEpochSeconds(createdSeconds, createdNanos),
        state = OperationState.valueOf(state),
        serverId = serverId,
        sessionGeneration = sessionGeneration,
    )
}

internal fun LocalOperation.toEntity() = OperationEntity(
    operationId = operationId,
    ownerId = ownerId,
    serviceId = draft.serviceId,
    comment = draft.comment,
    address = draft.address,
    createdSeconds = createdAt.epochSeconds,
    createdNanos = createdAt.nanosecondsOfSecond,
    state = state.name,
    serverId = serverId,
    sessionGeneration = sessionGeneration,
)
