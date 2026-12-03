package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PortalDao {
    // Lesson Progress
    @Query("SELECT * FROM lesson_progress WHERE studentName = :studentName")
    fun observeLessonProgress(studentName: String): Flow<List<LessonProgressEntity>>

    @Query("SELECT * FROM lesson_progress")
    fun observeAllLessonProgress(): Flow<List<LessonProgressEntity>>

    @Query("SELECT * FROM lesson_progress")
    suspend fun getAllLessonProgressSnapshot(): List<LessonProgressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLessonProgress(entity: LessonProgressEntity)

    @Query(
        "DELETE FROM lesson_progress WHERE studentName = :studentName AND subjectSlug = :subjectSlug AND bimester = :bimester AND unitId = :unitId"
    )
    suspend fun deleteLessonProgress(
        studentName: String,
        subjectSlug: String,
        bimester: Int,
        unitId: String
    )

    // Quiz Mastery
    @Query("SELECT * FROM quiz_mastery WHERE studentName = :studentName")
    fun observeQuizMastery(studentName: String): Flow<List<QuizMasteryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQuizMastery(entity: QuizMasteryEntity)

    // Task Answers
    @Query("SELECT * FROM task_answers WHERE studentName = :studentName")
    fun observeTaskAnswers(studentName: String): Flow<List<TaskAnswerEntity>>

    @Query("SELECT * FROM task_answers WHERE studentName = :studentName")
    suspend fun getTaskAnswersSnapshot(studentName: String): List<TaskAnswerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTaskAnswer(entity: TaskAnswerEntity)

    // Notices
    @Query("SELECT * FROM notices ORDER BY createdAt DESC")
    fun observeNotices(): Flow<List<NoticeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotice(entity: NoticeEntity)

    @Query("DELETE FROM notices WHERE id = :id")
    suspend fun deleteNoticeById(id: String)

    // Read Notifications
    @Query("SELECT noticeId FROM read_notifications WHERE userName = :userName")
    fun observeReadNoticeIds(userName: String): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun markNoticeRead(entity: ReadNotificationEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun markNoticesRead(entities: List<ReadNotificationEntity>)

    // Profile Photos
    @Query("SELECT filePath FROM profile_photos WHERE userName = :userName LIMIT 1")
    fun observeProfilePhoto(userName: String): Flow<String?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfilePhoto(entity: ProfilePhotoEntity)

    @Query("DELETE FROM profile_photos WHERE userName = :userName")
    suspend fun deleteProfilePhoto(userName: String)
}
