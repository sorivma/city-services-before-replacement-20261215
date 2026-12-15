package ru.course.cityservices.storage

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import ru.course.cityservices.core.Notification
import kotlin.time.Instant

@Entity(tableName = "notifications", indices = [Index("ownerId")])
data class NotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerId: Long,
    val requestId: Long,
    val text: String,
    val createdSeconds: Long,
    val createdNanos: Int,
    val isRead: Boolean = false,
) {
    fun toNotification() = Notification(
        id = id,
        ownerId = ownerId,
        requestId = requestId,
        text = text,
        createdAt = Instant.fromEpochSeconds(createdSeconds, createdNanos),
        isRead = isRead,
    )
}
