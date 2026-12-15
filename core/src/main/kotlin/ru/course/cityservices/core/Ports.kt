package ru.course.cityservices.core

import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

sealed interface AuthResult {
    data class Success(val user: User) : AuthResult
    data class Rejected(val message: String) : AuthResult
}

fun interface AuthApi {
    suspend fun login(username: String, password: String): AuthResult
}

interface SessionStore {
    suspend fun load(): User?
    suspend fun save(user: User)
    suspend fun clear()
}

fun interface CatalogRepository {
    suspend fun loadServices(): List<Service>
}

interface RequestsApi {
    suspend fun create(ownerId: Long, draft: RequestDraft): Request
    suspend fun fetch(ownerId: Long): List<Request>
}

interface RequestsRepository {
    fun observeRequests(ownerId: Long): Flow<List<Request>>
    fun observeOperations(ownerId: Long): Flow<List<LocalOperation>>
    fun observeNotifications(ownerId: Long): Flow<List<Notification>>

    suspend fun markRead(ownerId: Long, notificationId: Long)
    suspend fun recoverOperations(ownerId: Long)
    suspend fun recordAttempt(operation: LocalOperation)
    suspend fun markUnknown(ownerId: Long, operationId: String)

    /** Сохранить заявку и подтверждение операции в одной транзакции. */
    suspend fun confirm(operationId: String, request: Request)

    /** Обновить данные и записать уведомления о переходах в одной транзакции. */
    suspend fun reconcile(ownerId: Long, requests: List<Request>, now: Instant)
}

fun interface Analytics {
    fun track(event: String)
}
