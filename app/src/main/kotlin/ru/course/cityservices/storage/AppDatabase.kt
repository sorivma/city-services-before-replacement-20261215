package ru.course.cityservices.storage

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [RequestEntity::class, OperationEntity::class, NotificationEntity::class],
    version = 2,
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun requestDao(): RequestDao

    companion object {
        fun open(context: Context, name: String = "city-services.db"): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, name)
                .addMigrations(MIGRATION_1_2)
                .build()

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE requests RENAME TO old_requests")
                db.execSQL(
                    """CREATE TABLE requests (
                        ownerId INTEGER NOT NULL, id INTEGER NOT NULL, source TEXT NOT NULL,
                        serverRun TEXT NOT NULL, operationId TEXT,
                        serviceId INTEGER NOT NULL, status TEXT NOT NULL,
                        comment TEXT NOT NULL, address TEXT NOT NULL,
                        createdSeconds INTEGER NOT NULL, createdNanos INTEGER NOT NULL,
                        PRIMARY KEY (ownerId, id, source)
                    )"""
                )
                // В версии 1 клиент и сервер выдавали номера независимо.
                // Знак остатка важен для дат до начала эпохи Unix.
                db.execSQL(
                    """INSERT INTO requests (
                        ownerId, id, source, serverRun, operationId, serviceId, status,
                        comment, address, createdSeconds, createdNanos
                    )
                    SELECT userId, id, 'LEGACY', '', NULL, serviceId, status, comment, address,
                        createdAt / 1000 - (createdAt % 1000 < 0),
                        ((createdAt % 1000 + 1000) % 1000) * 1000000
                    FROM old_requests"""
                )
                db.execSQL("DROP TABLE old_requests")
                db.execSQL(
                    """CREATE TABLE operations (
                        operationId TEXT NOT NULL PRIMARY KEY, ownerId INTEGER NOT NULL,
                        serviceId INTEGER NOT NULL, comment TEXT NOT NULL, address TEXT NOT NULL,
                        createdSeconds INTEGER NOT NULL, createdNanos INTEGER NOT NULL,
                        state TEXT NOT NULL, serverId INTEGER, sessionGeneration INTEGER NOT NULL
                    )"""
                )
                db.execSQL("CREATE INDEX index_operations_ownerId ON operations(ownerId)")
                db.execSQL(
                    """CREATE TABLE notifications (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, ownerId INTEGER NOT NULL,
                        requestId INTEGER NOT NULL, text TEXT NOT NULL,
                        createdSeconds INTEGER NOT NULL, createdNanos INTEGER NOT NULL,
                        isRead INTEGER NOT NULL
                    )"""
                )
                db.execSQL("CREATE INDEX index_notifications_ownerId ON notifications(ownerId)")
            }
        }
    }
}
