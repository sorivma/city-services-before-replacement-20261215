package ru.course.cityservices.data

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.course.cityservices.core.Request
import ru.course.cityservices.core.RequestStatus
import ru.course.cityservices.model.RequestResponse
import ru.course.cityservices.model.ServiceResponse
import ru.course.cityservices.network.CityApi
import ru.course.cityservices.network.FakeApi
import kotlin.time.Instant

class CityApiAdapterTest {
    private val now = Instant.parse("2026-10-12T08:30:45.123456789Z")
    private val response = RequestResponse(42, 1, 3, "Осмотр", "Яма у дома", "ул. Мира, 2", now)

    @Test
    fun `адаптер сохраняет неизвестный статус и наносекунды`() = runTest {
        val api = CityApiAdapter(object : CityApi by FakeApi() {
            override suspend fun getRequests(userId: Long) = listOf(response)
        })
        val expected = Request(42, 1, 3, RequestStatus.Unknown("Осмотр"), "Яма у дома", "ул. Мира, 2", now)
        assertEquals(expected, api.fetch(1).single())
    }

    @Test
    fun `адаптер отклоняет весь ответ с чужой заявкой`() = runTest {
        val api = CityApiAdapter(object : CityApi by FakeApi() {
            override suspend fun getRequests(userId: Long) = listOf(response, response.copy(userId = 2))
        })
        val error = runCatching { api.fetch(1) }.exceptionOrNull()
        assertTrue(error is IllegalStateException)
    }

    @Test
    fun `одновременно выполняется только один вызов API`() = runTest {
        var activeCalls = 0
        var peak = 0
        val api = CityApiAdapter(object : CityApi by FakeApi() {
            override suspend fun getServices(): List<ServiceResponse> {
                activeCalls++
                peak = maxOf(peak, activeCalls)
                delay(1)
                activeCalls--
                return emptyList()
            }
        })
        List(4) { async { api.loadServices() } }.awaitAll()
        assertEquals(1, peak)
    }
}
