package ru.course.cityservices.analytic

import org.junit.Assert.assertEquals
import org.junit.Test

class AnalyticsTrackerTest {
    @Test
    fun `приёмник получает каждое событие один раз и в исходном порядке`() {
        val events = mutableListOf<String>()
        val tracker = AnalyticsTracker { events.add(it) }
        tracker.track("login_success")
        tracker.track("logout")
        assertEquals(listOf("login_success", "logout"), events)
    }
}
