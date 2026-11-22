package ru.course.cityservices.data

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ru.course.cityservices.core.AuthApi
import ru.course.cityservices.core.AuthResult
import ru.course.cityservices.core.CatalogRepository
import ru.course.cityservices.core.Request
import ru.course.cityservices.core.RequestDraft
import ru.course.cityservices.core.RequestStatus
import ru.course.cityservices.core.RequestsApi
import ru.course.cityservices.core.Service
import ru.course.cityservices.core.User
import ru.course.cityservices.model.RequestResponse
import ru.course.cityservices.network.CityApi

class CityApiAdapter(private val api: CityApi) : AuthApi, RequestsApi, CatalogRepository {
    // Все методы FakeApi используют общий счётчик. Вызываем их по очереди.
    private val calls = Mutex()

    override suspend fun login(username: String, password: String): AuthResult {
        val name = username.trim()
        val response = calls.withLock { api.login(name, password) }
        return if (response.success) {
            AuthResult.Success(User(response.userId, name, response.displayName))
        } else {
            AuthResult.Rejected(response.error ?: "Не удалось выполнить вход.")
        }
    }

    override suspend fun loadServices(): List<Service> =
        calls.withLock { api.getServices() }
            .map { Service(it.id, it.title, it.description, it.category) }

    override suspend fun create(ownerId: Long, draft: RequestDraft): Request =
        calls.withLock {
            api.createRequest(ownerId, draft.serviceId, draft.comment, draft.address)
        }.toRequest(ownerId)

    override suspend fun fetch(ownerId: Long): List<Request> =
        calls.withLock { api.getRequests(ownerId) }.map { it.toRequest(ownerId) }

    private fun RequestResponse.toRequest(ownerId: Long): Request {
        check(userId == ownerId) { "Сервер вернул заявку другого пользователя." }
        return Request(id, ownerId, serviceId, RequestStatus.parse(status), comment, address, createdAt)
    }
}
