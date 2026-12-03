package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        LessonProgressEntity::class,
        QuizMasteryEntity::class,
        TaskAnswerEntity::class,
        NoticeEntity::class,
        ReadNotificationEntity::class,
        ProfilePhotoEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class PortalDatabase : RoomDatabase() {
    abstract fun portalDao(): PortalDao

    companion object {
        @Volatile
        private var INSTANCE: PortalDatabase? = null

        fun getInstance(context: Context): PortalDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PortalDatabase::class.java,
                    "portal_6d.db"
                ).build().also { INSTANCE = it }
            }
    }
}
