package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.LessonProgressEntity
import com.example.data.local.LoginLockoutState
import com.example.data.local.NoticeEntity
import com.example.data.local.PortalDao
import com.example.data.local.ProfilePhotoEntity
import com.example.data.local.QuizMasteryEntity
import com.example.data.local.ReadNotificationEntity
import com.example.data.local.SessionPreferences
import com.example.data.local.TaskAnswerEntity
import com.example.model.LoggedUser
import com.example.model.NoticeItem
import com.example.model.PortalConstants
import com.example.model.StudentBimesterOverview
import com.example.model.StudentTaskSubmission
import com.example.util.PortalUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.util.UUID
import kotlin.math.min
import kotlin.math.pow

sealed interface AuthResult {
    data class Success(val user: LoggedUser) : AuthResult
    data class Error(val message: String) : AuthResult
}

class PortalRepository(
    private val context: Context,
    private val dao: PortalDao,
    private val prefs: SessionPreferences,
    val curriculum: CurriculumRepository
) {
    val isDarkTheme: Flow<Boolean?> = prefs.isDarkTheme

    suspend fun setDarkTheme(enabled: Boolean) = prefs.setDarkTheme(enabled)

    suspend fun restoreSession(): LoggedUser? = prefs.loadValidSession()

    suspend fun logout() {
        prefs.clearSession()
    }

    suspend fun loginStudent(nameInput: String, passwordInput: String): AuthResult {
        val now = System.currentTimeMillis()
        val lockout = prefs.getLockoutState()
        if (lockout.blockedUntilMillis > now) {
            val secs = ((lockout.blockedUntilMillis - now) + 999) / 1000
            return AuthResult.Error("Muitas tentativas. Aguarde $secs segundos.")
        }

        val trimmedName = nameInput.trim()
        val trimmedPass = passwordInput.trim()
        if (trimmedName.isEmpty() || trimmedPass.isEmpty()) {
            return AuthResult.Error("Por favor, informe seu nome e senha.")
        }

        if (trimmedName.equals(PortalConstants.TESTER_NAME, ignoreCase = true)) {
            val computedHash = PortalUtils.sha256Hex(trimmedPass)
            if (computedHash != PortalConstants.TESTER_HASH_SHA256) {
                registerFailedAttempt(lockout)
                return AuthResult.Error("Senha incorreta! Verifique sua senha e tente de novo.")
            }
            prefs.saveLockoutState(LoginLockoutState(0, 0L))
            val user = LoggedUser(
                nome = PortalConstants.TESTER_NAME,
                turma = "Acesso Total · 6º D",
                email = "tester",
                isAdmin = true
            )
            prefs.saveSession(user)
            return AuthResult.Success(user)
        }

        val matchedName = PortalConstants.ALUNOS.find { it.equals(trimmedName, ignoreCase = true) }
        if (matchedName == null) {
            registerFailedAttempt(lockout)
            return AuthResult.Error("Aluno não encontrado na turma 6º D.")
        }

        val profile = curriculum.loadStudentProfile(matchedName)
            ?: return AuthResult.Error("Não foi possível carregar o cadastro do aluno.")

        val computedHash = PortalUtils.sha256Hex(trimmedPass)
        if (profile.senhaHash.isBlank() || computedHash != profile.senhaHash) {
            registerFailedAttempt(lockout)
            return AuthResult.Error("Senha incorreta! Verifique sua senha e tente de novo.")
        }

        prefs.saveLockoutState(LoginLockoutState(0, 0L))
        // Seed any initial progress from student JSON if local DB has none yet
        profile.progresso.forEach { (subjectSlug, bimMap) ->
            bimMap.forEach { (bimKey, unitIds) ->
                val bimester = bimKey.toIntOrNull()
                if (bimester != null) {
                    unitIds.forEach { unitId ->
                        dao.upsertLessonProgress(
                            LessonProgressEntity(
                                studentName = matchedName,
                                subjectSlug = subjectSlug,
                                bimester = bimester,
                                unitId = unitId,
                                completed = true
                            )
                        )
                    }
                }
            }
        }

        val user = LoggedUser(
            nome = matchedName,
            turma = profile.turma.ifBlank { "6º D" },
            email = profile.email.ifBlank { matchedName.lowercase() },
            isAdmin = false
        )
        prefs.saveSession(user)
        return AuthResult.Success(user)
    }

    suspend fun loginAdmin(passwordInput: String): AuthResult {
        val now = System.currentTimeMillis()
        val lockout = prefs.getLockoutState()
        if (lockout.blockedUntilMillis > now) {
            val secs = ((lockout.blockedUntilMillis - now) + 999) / 1000
            return AuthResult.Error("Aguarde $secs segundos para tentar novamente.")
        }

        val trimmed = passwordInput.trim()
        if (trimmed.isEmpty()) {
            return AuthResult.Error("Informe a senha do administrador.")
        }

        val computedHash = PortalUtils.sha256Hex(trimmed)
        if (computedHash == PortalConstants.ADMIN_HASH_SHA256) {
            prefs.saveLockoutState(LoginLockoutState(0, 0L))
            val user = LoggedUser(
                nome = "Administrador",
                turma = "Coordenação Pedagógica",
                isAdmin = true
            )
            prefs.saveSession(user)
            return AuthResult.Success(user)
        }

        registerFailedAttempt(lockout)
        return AuthResult.Error("Chave de administrador incorreta.")
    }

    private suspend fun registerFailedAttempt(current: LoginLockoutState) {
        val nextAttempts = current.failedAttempts + 1
        val blockedUntil = if (nextAttempts >= 5) {
            val penaltySeconds = min(60.0, 2.0.pow((nextAttempts - 4).toDouble()) * 5.0).toLong()
            System.currentTimeMillis() + (penaltySeconds * 1000L)
        } else {
            0L
        }
        prefs.saveLockoutState(LoginLockoutState(nextAttempts, blockedUntil))
    }

    fun observeCompletedUnits(studentName: String): Flow<List<LessonProgressEntity>> =
        dao.observeLessonProgress(studentName)

    fun observeQuizMastery(studentName: String): Flow<List<QuizMasteryEntity>> =
        dao.observeQuizMastery(studentName)

    fun observeTaskAnswers(studentName: String): Flow<List<TaskAnswerEntity>> =
        dao.observeTaskAnswers(studentName)

    suspend fun setLessonCompleted(
        studentName: String,
        subjectSlug: String,
        bimester: Int,
        unitId: String,
        completed: Boolean
    ) {
        if (completed) {
            dao.upsertLessonProgress(
                LessonProgressEntity(studentName, subjectSlug, bimester, unitId, true)
            )
        } else {
            dao.deleteLessonProgress(studentName, subjectSlug, bimester, unitId)
        }
    }

    suspend fun markQuizQuestionCorrect(
        studentName: String,
        subjectSlug: String,
        unitId: String,
        questionIndex: Int
    ) {
        dao.upsertQuizMastery(
            QuizMasteryEntity(studentName, subjectSlug, unitId, questionIndex, true)
        )
    }

    suspend fun saveTaskAnswer(
        studentName: String,
        subjectSlug: String,
        unitId: String,
        text: String
    ) {
        dao.upsertTaskAnswer(
            TaskAnswerEntity(
                studentName = studentName,
                subjectSlug = subjectSlug,
                unitId = unitId,
                answerText = text,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    fun observeNotices(): Flow<List<NoticeItem>> = dao.observeNotices().map { list ->
        list.map {
            NoticeItem(
                id = it.id,
                titulo = it.titulo,
                texto = it.texto,
                tipo = it.tipo,
                data = it.data,
                autor = it.autor,
                destino = it.destino,
                imagemPath = it.imagemPath,
                createdAt = it.createdAt
            )
        }
    }

    fun observeReadNoticeIds(userName: String): Flow<Set<String>> =
        dao.observeReadNoticeIds(userName).map { it.toSet() }

    suspend fun publishNotice(
        titulo: String,
        tipo: String,
        destino: String,
        texto: String,
        autor: String,
        attachmentUri: Uri?
    ): Result<NoticeEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val id = "${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
            var imagePath: String? = null
            if (attachmentUri != null) {
                val dest = File(context.filesDir, "notices/notice_$id.jpg")
                imagePath = PortalUtils.compressAndSaveImage(context, attachmentUri, 640, 72, dest).getOrThrow()
            }
            val entity = NoticeEntity(
                id = id,
                titulo = titulo.trim(),
                texto = texto.trim(),
                tipo = tipo,
                data = PortalUtils.formatBrasiliaNow(),
                autor = autor,
                destino = destino,
                imagemPath = imagePath,
                createdAt = System.currentTimeMillis()
            )
            dao.insertNotice(entity)
            entity
        }
    }

    suspend fun mergeCloudProgressAndTasks(
        studentName: String,
        completedUnitKeys: List<String>,
        taskAnswers: Map<String, String>
    ) = withContext(Dispatchers.IO) {
        completedUnitKeys.forEach { rawKey ->
            val parts = rawKey.split("|")
            if (parts.size == 3) {
                val slug = parts[0]
                val bimester = parts[1].toIntOrNull()
                val unitId = parts[2]
                if (slug.isNotBlank() && bimester != null && unitId.isNotBlank()) {
                    dao.upsertLessonProgress(
                        LessonProgressEntity(
                            studentName = studentName,
                            subjectSlug = slug,
                            bimester = bimester,
                            unitId = unitId,
                            completed = true
                        )
                    )
                }
            }
        }
        val localExisting = dao.getTaskAnswersSnapshot(studentName)
            .associateBy { "${it.subjectSlug}|${it.unitId}" }
        taskAnswers.forEach { (key, text) ->
            val parts = key.split("|")
            if (parts.size == 2 && text.isNotBlank()) {
                val slug = parts[0]
                val unitId = parts[1]
                val existing = localExisting[key]
                if (existing == null || existing.answerText.isBlank()) {
                    dao.upsertTaskAnswer(
                        TaskAnswerEntity(
                            studentName = studentName,
                            subjectSlug = slug,
                            unitId = unitId,
                            answerText = text,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
            }
        }
    }

    suspend fun deleteNotice(id: String) {
        dao.deleteNoticeById(id)
    }

    suspend fun markNoticeRead(userName: String, noticeId: String) {
        dao.markNoticeRead(ReadNotificationEntity(userName, noticeId))
    }

    suspend fun markAllNoticesRead(userName: String, noticeIds: List<String>) {
        dao.markNoticesRead(noticeIds.map { ReadNotificationEntity(userName, it) })
    }

    fun observeProfilePhoto(userName: String): Flow<String?> = dao.observeProfilePhoto(userName)

    suspend fun saveProfilePhoto(userName: String, sourceUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        val slug = PortalUtils.studentSlug(userName)
        val dest = File(context.filesDir, "profiles/avatar_${slug}_${System.currentTimeMillis()}.jpg")
        PortalUtils.compressAndSaveImage(context, sourceUri, 400, 85, dest).onSuccess { path ->
            dao.upsertProfilePhoto(ProfilePhotoEntity(userName, path))
        }
    }

    suspend fun removeProfilePhoto(userName: String) {
        dao.deleteProfilePhoto(userName)
    }

    fun observeAllStudentsOverview(): Flow<List<StudentBimesterOverview>> =
        dao.observeAllLessonProgress().map { allProgress ->
            val byStudent = allProgress.groupBy { it.studentName }
            PortalConstants.ALUNOS.map { studentName ->
                val entries = byStudent[studentName].orEmpty()
                val startedList = (1..4).map { bim ->
                    entries.any { it.bimester == bim && it.completed }
                }
                StudentBimesterOverview(
                    nome = studentName,
                    turma = "6º D",
                    bimestersStarted = startedList
                )
            }
        }

    suspend fun getStudentTaskSubmissions(
        studentName: String,
        cloudAnswers: Map<String, String> = emptyMap()
    ): List<StudentTaskSubmission> {
        val localAnswers = dao.getTaskAnswersSnapshot(studentName)
            .filter { it.answerText.isNotBlank() }
            .associate { "${it.subjectSlug}|${it.unitId}" to it.answerText }
        val merged = cloudAnswers.filterValues { it.isNotBlank() } + localAnswers
        return merged.entries
            .map { (key, text) ->
                val parts = key.split("|")
                val slug = parts.getOrElse(0) { "" }
                val unitId = parts.getOrElse(1) { "" }
                val discName = PortalConstants.DISCIPLINAS
                    .find { it.slug == slug }?.nome ?: slug
                StudentTaskSubmission(
                    disciplinaNome = discName,
                    unitId = unitId,
                    resposta = text
                )
            }
    }

    suspend fun exportCsvReportFile(
        cloudRecords: Map<String, com.example.model.CloudStudentRecord> = emptyMap()
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val allProgress = dao.getAllLessonProgressSnapshot().groupBy { it.studentName }
            val sb = StringBuilder()
            sb.appendLine("Aluno,1_Bimestre,2_Bimestre,3_Bimestre,4_Bimestre")
            for (name in PortalConstants.ALUNOS) {
                val entries = allProgress[name].orEmpty()
                val cloudKeys = cloudRecords[name]?.completedUnitKeys.orEmpty()
                val started = (1..4).map { bim ->
                    entries.any { it.bimester == bim && it.completed } ||
                        cloudKeys.any { key -> key.split("|").getOrNull(1)?.toIntOrNull() == bim }
                }
                val b1 = if (started[0]) "Iniciou" else "Nao"
                val b2 = if (started[1]) "Iniciou" else "Nao"
                val b3 = if (started[2]) "Iniciou" else "Nao"
                val b4 = if (started[3]) "Iniciou" else "Nao"
                sb.appendLine("\"$name\",\"$b1\",\"$b2\",\"$b3\",\"$b4\"")
            }
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val dateStr = LocalDate.now().toString()
            val csvFile = File(exportsDir, "Relatorio_Turma_6D_$dateStr.csv")
            csvFile.writeText(sb.toString(), Charsets.UTF_8)
            csvFile
        }
    }
}
