package ru.course.cityservices.core

import kotlin.time.Instant

data class User(val id: Long, val username: String, val displayName: String)

data class Session(val user: User, val generation: Long)

data class Service(val id: Long, val title: String, val description: String, val category: String)

sealed interface RequestStatus {
    val raw: String

    enum class Known(override val raw: String) : RequestStatus {
        CREATED("Создана"),
        ACCEPTED("Принята"),
        IN_PROGRESS("В работе"),
        DONE("Выполнена")
    }

    data class Unknown(override val raw: String) : RequestStatus

    companion object {
        fun parse(raw: String): RequestStatus = Known.entries.find { it.raw == raw } ?: Unknown(raw)
    }
}

enum class RequestOrigin { SERVER, LEGACY, ARCHIVED }

data class Request(
    val id: Long,
    val ownerId: Long,
    val serviceId: Long,
    val status: RequestStatus,
    val comment: String,
    val address: String,
    val createdAt: Instant,
    val origin: RequestOrigin = RequestOrigin.SERVER
)

data class RequestDraft(val serviceId: Long, val comment: String, val address: String)

enum class OperationState { IN_FLIGHT, OUTCOME_UNKNOWN, CONFIRMED }

data class LocalOperation(
    val operationId: String,
    val ownerId: Long,
    val draft: RequestDraft,
    val createdAt: Instant,
    val state: OperationState,
    val serverId: Long? = null,
    val sessionGeneration: Long = 0
)

data class Notification(
    val id: Long,
    val ownerId: Long,
    val requestId: Long,
    val text: String,
    val createdAt: Instant,
    val isRead: Boolean
)
