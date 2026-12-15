package ru.course.cityservices.storage

import androidx.room.Entity
import ru.course.cityservices.core.Request
import ru.course.cityservices.core.RequestOrigin
import ru.course.cityservices.core.RequestStatus
import kotlin.time.Instant

@Entity(tableName = "requests", primaryKeys = ["ownerId", "id", "source"])
data class RequestEntity(
    val ownerId: Long,
    val id: Long,
    val source: String,
    val serverRun: String,
    val operationId: String?,
    val serviceId: Long,
    val status: String,
    val comment: String,
    val address: String,
    val createdSeconds: Long,
    val createdNanos: Int,
) {
    fun toRequest() = Request(
        id = id,
        ownerId = ownerId,
        serviceId = serviceId,
        status = RequestStatus.parse(status),
        comment = comment,
        address = address,
        createdAt = Instant.fromEpochSeconds(createdSeconds, createdNanos),
        origin = when {
            source.startsWith("ARCHIVED:") -> RequestOrigin.ARCHIVED
            else -> RequestOrigin.valueOf(source)
        },
    )
}

internal fun Request.toEntity(serverRun: String, operationId: String?) = RequestEntity(
    ownerId = ownerId,
    id = id,
    source = origin.name,
    serverRun = serverRun,
    operationId = operationId,
    serviceId = serviceId,
    status = status.raw,
    comment = comment,
    address = address,
    createdSeconds = createdAt.epochSeconds,
    createdNanos = createdAt.nanosecondsOfSecond,
)
