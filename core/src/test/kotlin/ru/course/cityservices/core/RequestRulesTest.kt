package ru.course.cityservices.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RequestRulesTest {
    @Test
    fun `пустой комментарий отклоняется`() {
        assertEquals("Комментарий не заполнен", RequestValidator.validateComment("   "))
    }

    @Test
    fun `короткий комментарий отклоняется`() {
        assertNotNull(RequestValidator.validateComment("яма"))
    }

    @Test
    fun `комментарий из десяти символов принимается`() {
        assertNull(RequestValidator.validateComment("0123456789"))
    }

    @Test
    fun `пустой адрес отклоняется`() {
        assertEquals("Адрес не заполнен", RequestValidator.validateAddress(" "))
    }

    @Test
    fun `полная проверка возвращает обе ошибки`() {
        assertEquals(
            listOf("Комментарий не заполнен", "Адрес не заполнен"),
            RequestValidator.validate("", "")
        )
    }

    @Test
    fun `известные статусы распознаются в исходном порядке`() {
        val titles = listOf("Создана", "Принята", "В работе", "Выполнена")
        assertEquals(RequestStatus.Known.entries, titles.map(RequestStatus::parse))
    }

    @Test
    fun `неизвестный статус сохраняется без потери исходной строки`() {
        assertEquals(RequestStatus.Unknown("Закрыта"), RequestStatus.parse("Закрыта"))
    }
}
