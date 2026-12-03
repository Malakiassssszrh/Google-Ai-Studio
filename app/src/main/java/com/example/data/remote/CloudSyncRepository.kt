package com.example.data.remote

import com.example.model.CloudStudentRecord
import com.example.model.LoggedUser
import com.example.model.NoticeDto
import com.example.model.NoticeItem
import com.example.model.StudentSyncDto
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class CloudSyncRepository(
    private val db: FirebaseFirestore
) {
    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Usuário precisa estar conectado com o Google.")
    }

    fun observeVisibleNotices(currentUid: String): Flow<List<NoticeItem>> = flow {
        if (currentUid.isBlank() || auth.currentUser?.uid != currentUid) {
            emit(emptyList())
            return@flow
        }
        val path = "notices"
        val classWideFlow = db.collection(path)
            .whereEqualTo("destino", "todos")
            .limit(100)
            .snapshots()
        val authoredFlow = db.collection(path)
            .whereEqualTo("autorUid", currentUid)
            .limit(100)
            .snapshots()
        val targetedFlow = db.collection(path)
            .whereEqualTo("recipientUid", currentUid)
            .limit(100)
            .snapshots()

        emitAll(
            combine(classWideFlow, authoredFlow, targetedFlow) { classSnap, authoredSnap, targetSnap ->
                val merged = linkedMapOf<String, NoticeItem>()
                listOf(classSnap, authoredSnap, targetSnap).forEach { snap ->
                    snap.toObjects(
                        NoticeDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).forEach { dto ->
                        if (dto.id.isNotBlank() && dto.titulo.isNotBlank()) {
                            merged[dto.id] = NoticeItem(
                                id = dto.id,
                                titulo = dto.titulo,
                                texto = dto.texto,
                                tipo = dto.tipo,
                                data = dto.data,
                                autor = dto.autor,
                                destino = dto.destino,
                                imagemPath = null,
                                imageUrl = dto.imageUrl,
                                createdAt = dto.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                            )
                        }
                    }
                }
                merged.values.sortedByDescending { it.createdAt }
            }.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == currentUid) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw (firestoreError ?: error)
            }
        )
    }

    suspend fun publishNotice(
        noticeId: String = "notice_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}",
        titulo: String,
        tipo: String,
        destino: String,
        texto: String,
        autor: String,
        data: String,
        recipientUid: String?,
        imageUrl: String?
    ): Result<String> {
        var docPath = "notices/$noticeId"
        return try {
            val uid = requireUserId()
            val safeId = noticeId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
            val safeTitle = titulo.trim().take(120)
            val safeText = texto.trim().take(4000)
            val safeDestino = destino.trim().take(40).ifBlank { "todos" }
            val safeAutor = autor.trim().take(40).ifBlank { "Coordenação" }
            val safeData = data.trim().take(30).ifBlank { "Hoje" }
            val safeTipo = if (tipo in ALLOWED_NOTICE_TYPES) tipo else "Aviso"
            val safeRecipientUid = recipientUid?.trim()?.takeIf {
                it.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))
            }
            val safeImageUrl = imageUrl?.trim()?.takeIf {
                it.startsWith("https://") && it.length in 10..1000
            }

            require(safeTitle.length >= 2) { "O título precisa ter ao menos 2 caracteres." }
            require(safeText.length >= 2) { "A mensagem precisa ter ao menos 2 caracteres." }
            require(safeDestino.length >= 2) { "Destinatário inválido." }
            require(safeAutor.length >= 2) { "Autor inválido." }

            val docRef = db.collection("notices").document(safeId)
            docPath = docRef.path
            val payload = mapOf(
                "titulo" to safeTitle,
                "texto" to safeText,
                "tipo" to safeTipo,
                "destino" to safeDestino,
                "autor" to safeAutor,
                "autorUid" to uid,
                "recipientUid" to safeRecipientUid,
                "data" to safeData,
                "imageUrl" to safeImageUrl,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(safeId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteNotice(noticeId: String): Result<Unit> {
        var docPath = "notices/$noticeId"
        return try {
            requireUserId()
            if (!noticeId.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) {
                return Result.success(Unit)
            }
            val docRef = db.collection("notices").document(noticeId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeOwnStudentSync(currentUid: String): Flow<StudentSyncDto?> = flow {
        if (currentUid.isBlank() || auth.currentUser?.uid != currentUid) {
            emit(null)
            return@flow
        }
        val path = "studentSync/$currentUid"
        emitAll(
            db.collection("studentSync")
                .document(currentUid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        null
                    } else {
                        snapshot.toObject(
                            StudentSyncDto::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == currentUid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw (firestoreError ?: error)
                }
        )
    }

    suspend fun upsertOwnStudentSync(
        user: LoggedUser,
        completedUnitKeys: List<String>,
        taskAnswers: Map<String, String>
    ): Result<Unit> {
        var docPath = "studentSync/unauthenticated"
        return try {
            val uid = requireUserId()
            val safeName = user.nome.trim().take(40)
            require(safeName.length >= 2) { "Nome do perfil inválido." }
            val role = if (user.isAdmin) "admin" else "student"
            val boundedCompleted = completedUnitKeys
                .map { it.trim().take(80) }
                .filter { it.isNotBlank() }
                .distinct()
                .take(500)
            val boundedAnswers = taskAnswers.entries
                .filter { it.key.isNotBlank() && it.value.isNotBlank() }
                .take(300)
                .associate { (k, v) -> k.trim().take(80) to v.trim().take(4000) }

            val docRef = db.collection("studentSync").document(uid)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val createPayload = mapOf(
                    "uid" to uid,
                    "studentName" to safeName,
                    "portalRole" to role,
                    "completedUnitKeys" to boundedCompleted,
                    "taskAnswers" to boundedAnswers,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            } else {
                val updatePayload = mapOf(
                    "studentName" to safeName,
                    "portalRole" to role,
                    "completedUnitKeys" to boundedCompleted,
                    "taskAnswers" to boundedAnswers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun fetchClassSyncSnapshots(uids: List<String>): Result<Map<String, CloudStudentRecord>> {
        return try {
            requireUserId()
            val validUids = uids
                .map { it.trim() }
                .filter { it.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$")) }
                .distinct()
                .take(50)

            val records = coroutineScope {
                validUids.map { targetUid ->
                    async {
                        val docRef = db.collection("studentSync").document(targetUid)
                        val snap = runCatching { docRef.get().await() }.getOrNull()
                        if (snap != null && snap.exists()) {
                            val dto = snap.toObject(
                                StudentSyncDto::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                            if (dto != null && dto.studentName.isNotBlank()) {
                                CloudStudentRecord(
                                    uid = targetUid,
                                    studentName = dto.studentName,
                                    completedUnitKeys = dto.completedUnitKeys.toSet(),
                                    taskAnswers = dto.taskAnswers,
                                    updatedAtMillis = dto.updatedAt?.toDate()?.time ?: 0L
                                )
                            } else {
                                null
                            }
                        } else {
                            null
                        }
                    }
                }.awaitAll().filterNotNull()
            }

            // Aggregate by studentName (keeping most recent or merging union if a student used multiple devices)
            val byName = linkedMapOf<String, CloudStudentRecord>()
            for (rec in records) {
                val prev = byName[rec.studentName]
                byName[rec.studentName] = if (prev == null) {
                    rec
                } else {
                    CloudStudentRecord(
                        uid = if (rec.updatedAtMillis >= prev.updatedAtMillis) rec.uid else prev.uid,
                        studentName = rec.studentName,
                        completedUnitKeys = prev.completedUnitKeys + rec.completedUnitKeys,
                        taskAnswers = if (rec.updatedAtMillis >= prev.updatedAtMillis) {
                            prev.taskAnswers + rec.taskAnswers
                        } else {
                            rec.taskAnswers + prev.taskAnswers
                        },
                        updatedAtMillis = maxOf(prev.updatedAtMillis, rec.updatedAtMillis)
                    )
                }
            }
            Result.success(byName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "studentSync")
            Result.failure(e)
        }
    }

    companion object {
        private val ALLOWED_NOTICE_TYPES = setOf("Aviso", "Tarefa", "Avaliação", "Faltas")
    }
}
