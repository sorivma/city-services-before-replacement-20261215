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





}
