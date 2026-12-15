package ru.course.cityservices.storage

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface RequestDao {
    @Query(
        """SELECT * FROM requests WHERE ownerId = :ownerId
           ORDER BY createdSeconds DESC, createdNanos DESC, id DESC, source"""
    )
    fun observeRequests(ownerId: Long): Flow<List<RequestEntity>>

    @Query("SELECT * FROM requests WHERE ownerId = :ownerId AND source = 'SERVER'")
    suspend fun serverRequests(ownerId: Long): List<RequestEntity>

    @Query("SELECT * FROM requests WHERE ownerId = :ownerId AND id = :id AND source = 'SERVER'")
    suspend fun findServerRequest(ownerId: Long, id: Long): RequestEntity?

    @Upsert
    suspend fun saveRequest(request: RequestEntity)

    @Query(
        """SELECT * FROM operations WHERE ownerId = :ownerId
           ORDER BY createdSeconds DESC, createdNanos DESC, operationId"""
    )
    fun observeOperations(ownerId: Long): Flow<List<OperationEntity>>

    @Insert
    suspend fun insertOperation(operation: OperationEntity)

    @Query(
        """UPDATE operations SET state = 'OUTCOME_UNKNOWN'
           WHERE ownerId = :ownerId AND state = 'IN_FLIGHT'
           AND (:operationId IS NULL OR operationId = :operationId)"""
    )
    suspend fun markUnknown(ownerId: Long, operationId: String?)

    @Query(
        """UPDATE operations SET state = 'CONFIRMED', serverId = :serverId
           WHERE operationId = :operationId AND ownerId = :ownerId AND state = 'IN_FLIGHT'"""
    )
    suspend fun confirm(ownerId: Long, operationId: String, serverId: Long): Int

    @Query("SELECT * FROM notifications WHERE ownerId = :ownerId ORDER BY id DESC")
    fun observeNotifications(ownerId: Long): Flow<List<NotificationEntity>>

    @Insert
    suspend fun insertNotification(notification: NotificationEntity)

    @Query("UPDATE notifications SET isRead = 1 WHERE ownerId = :ownerId AND id = :notificationId")
    suspend fun markRead(ownerId: Long, notificationId: Long)
}
