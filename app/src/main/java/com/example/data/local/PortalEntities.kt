package com.example.data.local

import androidx.room.Entity

@Entity(
    tableName = "lesson_progress",
    primaryKeys = ["studentName", "subjectSlug", "bimester", "unitId"]
)
data class LessonProgressEntity(
    val studentName: String,
    val subjectSlug: String,
    val bimester: Int,
    val unitId: String,
    val completed: Boolean = true
)

@Entity(
    tableName = "quiz_mastery",
    primaryKeys = ["studentName", "subjectSlug", "unitId", "questionIndex"]
)
data class QuizMasteryEntity(
    val studentName: String,
    val subjectSlug: String,
    val unitId: String,
    val questionIndex: Int,
    val answeredCorrectly: Boolean = true
)

@Entity(
    tableName = "task_answers",
    primaryKeys = ["studentName", "subjectSlug", "unitId"]
)
data class TaskAnswerEntity(
    val studentName: String,
    val subjectSlug: String,
    val unitId: String,
    val answerText: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "notices",
    primaryKeys = ["id"]
)
data class NoticeEntity(
    val id: String,
    val titulo: String,
    val texto: String,
    val tipo: String,
    val data: String,
    val autor: String,
    val destino: String,
    val imagemPath: String?,
    val createdAt: Long
)

@Entity(
    tableName = "read_notifications",
    primaryKeys = ["userName", "noticeId"]
)
data class ReadNotificationEntity(
    val userName: String,
    val noticeId: String,
    val readAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "profile_photos",
    primaryKeys = ["userName"]
)
data class ProfilePhotoEntity(
    val userName: String,
    val filePath: String
)
