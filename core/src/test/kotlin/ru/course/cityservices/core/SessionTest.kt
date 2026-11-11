package ru.course.cityservices.core

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class SessionTest {
    private val env = TestEnvironment()
    private val sessions = env.sessions
    private val service = env.service

    @Test
    fun `при отказе хранилища вход не завершается`() = runTest {
        env.savedUser = null
        env.onSave = { throw IOException() }
        assertNotNull(sessions.login("test", "test"))
        assertNull(env.savedUser)
        assertNull(sessions.session.value)
    }







}
