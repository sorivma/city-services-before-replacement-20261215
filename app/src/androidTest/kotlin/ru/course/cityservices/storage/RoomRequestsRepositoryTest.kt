package ru.course.cityservices.storage

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import ru.course.cityservices.core.LocalOperation
import ru.course.cityservices.core.OperationState
import ru.course.cityservices.core.Request
import ru.course.cityservices.core.RequestDraft
import ru.course.cityservices.core.RequestOrigin
import ru.course.cityservices.core.RequestStatus
import java.util.UUID
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@RunWith(AndroidJUnit4::class)
class RoomRequestsRepositoryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val name = "requests-${UUID.randomUUID()}.db"
    private lateinit var database: AppDatabase
    private lateinit var repository: RoomRequestsRepository
    private val now = Instant.parse("2026-10-12T08:30:45.123456789Z")
    private val request = Request(
        id = 100_001L,
        ownerId = 1L,
        serviceId = 2L,
        status = RequestStatus.Known.CREATED,
        comment = "Фонарь не горит",
        address = "ул. Мира, 12",
        createdAt = now
    )
    private val attempt = LocalOperation(
        operationId = "first",
        ownerId = request.ownerId,
        draft = RequestDraft(request.serviceId, request.comment, request.address),
        createdAt = now,
        state = OperationState.IN_FLIGHT,
        sessionGeneration = 3L
    )

    private fun openDatabase() {
        if (::database.isInitialized) database.close()
        database = AppDatabase.open(context, name)
        repository = RoomRequestsRepository(database, demoServer = true)
    }

    @After
    fun removeDatabase() {
        if (::database.isInitialized) database.close()
        context.deleteDatabase(name)
    }

    @Test
    fun migrateRowsWithoutAssumingThatOldIdsCameFromTheServer() = runBlocking {
        createVersionOne()
        openDatabase()
        val legacy = request.copy(
            origin = RequestOrigin.LEGACY,
            status = RequestStatus.Unknown("Уточняется"),
            createdAt = Instant.fromEpochMilliseconds(-1)
        )
        assertEquals(listOf(legacy), repository.observeRequests(1).first())
        val other = repository.observeRequests(2).first().single()
        assertEquals(RequestOrigin.LEGACY, other.origin)
        assertEquals(1_730_000_000_123L, other.id)
        assertEquals(Instant.fromEpochMilliseconds(1_730_000_000_123L), other.createdAt)

        repository.reconcile(1, listOf(request), now)
        assertEquals(setOf(legacy, request), repository.observeRequests(1).first().toSet())
        assertTrue(repository.observeNotifications(1).first().isEmpty())
    }

    @Test
    fun isolateRequestsWithTheSameIdAndRejectMixedOwners() = runBlocking {
        openDatabase()
        val other = request.copy(ownerId = 2, address = "ул. Мира, 1")
        repository.reconcile(1, listOf(request), now)
        repository.reconcile(2, listOf(other), now)
        val changed = request.copy(status = RequestStatus.Known.DONE)
        val failure = runCatching { repository.reconcile(1, listOf(changed, other), now) }.exceptionOrNull()

        assertTrue(failure is IllegalArgumentException)
        assertEquals(listOf(request), repository.observeRequests(1).first())
        assertEquals(listOf(other), repository.observeRequests(2).first())
        assertTrue(repository.observeNotifications(1).first().isEmpty())
    }

    @Test
    fun publishEditsWithoutChangingTheStatusOrRemovingMissingRows() = runBlocking {
        openDatabase()
        val first = request.copy(status = RequestStatus.Unknown("На проверке"))
        val edited = first.copy(
            serviceId = 7,
            comment = "Машина перекрыла проезд",
            address = "ул. Мира, 10",
            createdAt = Instant.parse("2026-10-12T08:30:45.123456790Z")
        )
        repository.reconcile(1, listOf(first), now)
        // Та же подписка должна получить изменения без повторного открытия экрана.
        var initial = true
        val updated = withTimeout(10.seconds) {
            repository.observeRequests(1).first { rows ->
                if (initial) {
                    assertEquals(listOf(first), rows)
                    initial = false
                    repository.reconcile(1, listOf(edited), now)
                    false
                } else {
                    rows == listOf(edited)
                }
            }
        }
        repository.reconcile(1, emptyList(), now)
        assertEquals(updated, repository.observeRequests(1).first())
        assertTrue(repository.observeNotifications(1).first().isEmpty())
    }

    @Test
    fun notifyOncePerTransitionAndPersistReadStateForTheOwner() = runBlocking {
        openDatabase()
        val changed = request.copy(status = RequestStatus.Known.IN_PROGRESS)
        repository.reconcile(1, listOf(request), now)
        repeat(2) { repository.reconcile(1, listOf(changed), now) }

        val message = repository.observeNotifications(1).first().single()
        assertEquals(request.id, message.requestId)
        assertEquals(now, message.createdAt)
        assertFalse(message.isRead)
        assertTrue(repository.observeNotifications(2).first().isEmpty())
        repository.markRead(2, message.id)
        assertEquals(message, repository.observeNotifications(1).first().single())
        repository.markRead(1, message.id)
        openDatabase()
        assertEquals(message.copy(isRead = true), repository.observeNotifications(1).first().single())
    }

    @Test
    fun rollBackStatusWhenNotificationInsertFails() = runBlocking {
        openDatabase()
        repository.reconcile(1, listOf(request), now)
        database.openHelper.writableDatabase.execSQL(
            """CREATE TRIGGER reject_notification BEFORE INSERT ON notifications
                BEGIN SELECT RAISE(ABORT, 'notification rejected'); END"""
        )
        val changed = request.copy(status = RequestStatus.Known.ACCEPTED)
        val failure = runCatching { repository.reconcile(1, listOf(changed), now) }.exceptionOrNull()

        assertTrue(failure is SQLiteException)
        assertEquals(listOf(request), repository.observeRequests(1).first())
        assertTrue(repository.observeNotifications(1).first().isEmpty())
    }

    @Test
    fun recoverOnlyTheOwnersPendingAttemptsWithoutCreatingRequests() = runBlocking {
        openDatabase()
        val other = attempt.copy(operationId = "second", ownerId = 2)
        repository.recordAttempt(attempt)
        repository.recordAttempt(other)
        openDatabase()
        repository.recoverOperations(1)
        val unknown = attempt.copy(state = OperationState.OUTCOME_UNKNOWN)
        assertEquals(listOf(unknown), repository.observeOperations(1).first())
        assertEquals(listOf(other), repository.observeOperations(2).first())
        assertTrue(repository.observeRequests(1).first().isEmpty())
        repository.reconcile(1, listOf(request), now)
        assertEquals(listOf(unknown), repository.observeOperations(1).first())
        assertEquals(listOf(request), repository.observeRequests(1).first())
    }

    @Test
    fun rollBackConfirmationWhenRequestInsertFails() = runBlocking {
        openDatabase()
        repository.recordAttempt(attempt)
        database.openHelper.writableDatabase.execSQL(
            """CREATE TRIGGER reject_request BEFORE INSERT ON requests
                BEGIN SELECT RAISE(ABORT, 'request rejected'); END"""
        )
        val failure = runCatching { repository.confirm(attempt.operationId, request) }.exceptionOrNull()

        assertTrue(failure is SQLiteException)
        assertEquals(listOf(attempt), repository.observeOperations(1).first())
        assertTrue(repository.observeRequests(1).first().isEmpty())
    }

    @Test
    fun archiveThePriorRequestWhenTheServerReusesAnId() = runBlocking {
        openDatabase()
        repository.recordAttempt(attempt)
        repository.confirm(attempt.operationId, request)
        openDatabase()
        val later = request.copy(comment = "Снова нет света", createdAt = now + 60.seconds)
        val next = attempt.copy(
            operationId = "next",
            createdAt = later.createdAt,
            draft = attempt.draft.copy(comment = later.comment)
        )
        repository.recordAttempt(next)
        repository.confirm(next.operationId, later)
        repository.recoverOperations(1)

        val archived = request.copy(origin = RequestOrigin.ARCHIVED)
        assertEquals(listOf(later, archived), repository.observeRequests(1).first())
        assertTrue(repository.observeNotifications(1).first().isEmpty())
        val expected = listOf(next, attempt).map {
            it.copy(state = OperationState.CONFIRMED, serverId = request.id)
        }
        assertEquals(expected.toSet(), repository.observeOperations(1).first().toSet())
    }

    @Test
    fun preserveBothRequestsAfterTwoLostResponses() = runBlocking {
        openDatabase()
        repository.recordAttempt(attempt)
        repository.markUnknown(1, attempt.operationId)
        repository.reconcile(1, listOf(request), now)

        openDatabase()
        val second = attempt.copy(operationId = "second")
        repository.recordAttempt(second)
        repository.markUnknown(1, second.operationId)
        // Номер, время и текст совпадают. Новый процесс вернул другой статус.
        val next = request.copy(status = RequestStatus.Known.ACCEPTED)
        repository.reconcile(1, listOf(next), now)

        val archived = request.copy(origin = RequestOrigin.ARCHIVED)
        val rows = repository.observeRequests(1).first()
        assertEquals(2, rows.size)
        assertEquals(setOf(archived, next), rows.toSet())
        assertTrue(repository.observeNotifications(1).first().isEmpty())
        val unknown = listOf(attempt, second).map { it.copy(state = OperationState.OUTCOME_UNKNOWN) }
        assertEquals(unknown.toSet(), repository.observeOperations(1).first().toSet())
    }

    @Test
    fun replaceDemoExamplesWithoutSendingNotifications() = runBlocking {
        openDatabase()
        repository.reconcile(1, listOf(request), now)
        openDatabase()
        val sample = request.copy(status = RequestStatus.Known.DONE, createdAt = now + 60.seconds)
        repository.reconcile(1, listOf(sample), now + 60.seconds)

        assertEquals(listOf(sample), repository.observeRequests(1).first())
        assertTrue(repository.observeNotifications(1).first().isEmpty())
        assertTrue(repository.observeOperations(1).first().isEmpty())
    }

    private fun createVersionOne() {
        // Схема из AppDatabase_Impl исходной версии 6412dc2.
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
            db.execSQL(
                """CREATE TABLE requests (
                    id INTEGER NOT NULL, userId INTEGER NOT NULL, serviceId INTEGER NOT NULL,
                    status TEXT NOT NULL, comment TEXT NOT NULL, address TEXT NOT NULL,
                    createdAt INTEGER NOT NULL, PRIMARY KEY(id))"""
            )
            db.execSQL(
                """INSERT INTO requests VALUES
                    (100001, 1, 2, 'Уточняется', 'Фонарь не горит', 'ул. Мира, 12', -1),
                    (1730000000123, 2, 1, 'Создана', 'Снег на дороге', 'ул. Мира, 1', 1730000000123)"""
            )
            db.version = 1
        }
    }
}
