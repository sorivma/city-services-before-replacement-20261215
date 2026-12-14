package ru.course.cityservices.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.course.cityservices.core.Request
import ru.course.cityservices.core.RequestOrigin
import ru.course.cityservices.core.RequestStatus
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class HistoryTest {
    private val now = Instant.fromEpochMilliseconds(0)
    private val row = Request(1, 1, 1, RequestStatus.Known.CREATED, "Убрать снег", "Мира, 1", now)

    @Test
    fun distinguishArchivedRequestsWithTheSameNumberAndTime() {
        val old = row.copy(origin = RequestOrigin.ARCHIVED)
        val rows = listOf(old, old, row)
        val cards = requestCards(rows, now)
        assertEquals(3, cards.map { it.key }.distinct().size)
        assertEquals(2, cards.count { it.archived })
        assertEquals(cards.map { it.key }, requestCards(rows, now + 1.minutes).map { it.key })
    }

    @Test
    fun updateTheTimeForUnchangedRows() {
        assertEquals("только что", requestCards(listOf(row), now).single().time)
        assertEquals("2 мин назад", requestCards(listOf(row), now + 2.minutes).single().time)
    }
}
