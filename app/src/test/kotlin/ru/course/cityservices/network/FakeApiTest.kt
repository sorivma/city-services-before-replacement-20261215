package ru.course.cityservices.network

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.course.cityservices.core.AuthResult
import ru.course.cityservices.core.RequestDraft
import ru.course.cityservices.core.RequestStatus
import ru.course.cityservices.core.User
import ru.course.cityservices.data.CityApiAdapter
import java.io.IOException

class FakeApiTest {
    private val api = CityApiAdapter(FakeApi())
    private val draft = RequestDraft(1, "Просим убрать снег.", "ул. Ленина, 12")

    @Test
    fun `четыре заявки подряд получают разные номера`() = runTest {
        val requests = List(4) { api.create(1, draft) }
        assertEquals(4, requests.distinctBy { it.id }.size)
        assertTrue(requests.all { it.status == RequestStatus.Known.CREATED })
    }

    @Test
    fun `при потере пятого ответа сервер сохраняет заявку ровно один раз`() = runTest {
        repeat(4) { api.create(1, draft) }
        val fifth = draft.copy(comment = "Пятая заявка")
        val error = runCatching { api.create(1, fifth) }.exceptionOrNull()
        assertTrue(error is IOException)
        assertEquals(1, api.fetch(1).count { it.comment == fifth.comment })
    }

    @Test
    fun `каталог содержит восемь услуг`() = runTest {
        assertEquals(8, api.loadServices().size)
    }

    @Test
    fun `адаптер сохраняет имя без пробелов по краям`() = runTest {
        assertEquals(AuthResult.Success(User(1, "RUT", "RUT MIIT")), api.login(" RUT ", "RUT"))
        assertTrue(api.login("RUT", "rut") is AuthResult.Rejected)
    }
}
