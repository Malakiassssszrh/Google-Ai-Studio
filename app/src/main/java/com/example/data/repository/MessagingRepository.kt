package com.example.data.repository

import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.model.ClassmateDirectoryItem
import com.example.model.ConversationDto
import com.example.model.DirectConversationUi
import com.example.model.DirectMessageDto
import com.example.model.DirectMessageUi
import com.example.model.DirectoryEntryDto
import com.example.model.LoggedUser
import com.example.util.PortalUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class MessagingRepository(
    private val db: FirebaseFirestore
) {
    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Usuário precisa estar conectado com o Google.")
    }

    fun deterministicConversationId(uidA: String, uidB: String): String {
        return if (uidA < uidB) "${uidA}_${uidB}" else "${uidB}_${uidA}"
    }

    suspend fun upsertDirectoryProfile(user: LoggedUser): Result<Unit> {
        var docPath = "directory/unauthenticated"
        return try {
            val uid = requireUserId()
            val safeName = user.nome.trim().take(40)
            require(safeName.length >= 2) { "Nome do perfil deve ter ao menos 2 caracteres." }
            val role = if (user.isAdmin) "admin" else "student"
            val docRef = db.collection("directory").document(uid)
            docPath = docRef.path

            val existing = docRef.get().await()
            if (!existing.exists()) {
                val createPayload = mapOf(
                    "uid" to uid,
                    "portalName" to safeName,
                    "portalRole" to role,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            } else {
                val updatePayload = mapOf(
                    "portalName" to safeName,
                    "portalRole" to role,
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

    fun observeDirectory(currentUid: String): Flow<List<ClassmateDirectoryItem>> = flow {
        if (currentUid.isBlank() || auth.currentUser?.uid != currentUid) {
            emit(emptyList())
            return@flow
        }
        val path = "directory"
        emitAll(
            db.collection(path)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DirectoryEntryDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                        .filter { it.uid.isNotBlank() && it.uid != currentUid && it.portalName.isNotBlank() }
                        .map { dto ->
                            ClassmateDirectoryItem(
                                uid = dto.uid,
                                portalName = dto.portalName,
                                portalRole = dto.portalRole
                            )
                        }
                        .sortedWith(
                            compareByDescending<ClassmateDirectoryItem> { it.portalRole == "admin" }
                                .thenBy { it.portalName.lowercase() }
                        )
                }
                .catch { error ->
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

    fun observeConversations(currentUid: String): Flow<List<DirectConversationUi>> = flow {
        if (currentUid.isBlank() || auth.currentUser?.uid != currentUid) {
            emit(emptyList())
            return@flow
        }
        val path = "conversations"
        emitAll(
            db.collection(path)
                .whereArrayContains("participantUids", currentUid)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ConversationDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                        .mapNotNull { dto ->
                            val peerUid = dto.participantUids.firstOrNull { it != currentUid }
                                ?: return@mapNotNull null
                            val peerName = dto.participantNames[peerUid].orEmpty().ifBlank { "Colega 6º D" }
                            val millis = dto.updatedAt?.toDate()?.time ?: 0L
                            DirectConversationUi(
                                conversationId = dto.id.ifBlank {
                                    deterministicConversationId(currentUid, peerUid)
                                },
                                peerUid = peerUid,
                                peerName = peerName,
                                lastMessageText = dto.lastMessageText,
                                lastSenderId = dto.lastSenderId,
                                unread = currentUid in dto.unreadUids,
                                updatedAtMillis = millis,
                                updatedAtLabel = if (millis > 0L) {
                                    PortalUtils.formatBrasiliaShortTime(millis)
                                } else {
                                    ""
                                }
                            )
                        }
                        .sortedByDescending { it.updatedAtMillis }
                }
                .catch { error ->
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

    fun observeMessages(conversationId: String, currentUid: String): Flow<List<DirectMessageUi>> = flow {
        if (conversationId.isBlank() || currentUid.isBlank() || auth.currentUser?.uid != currentUid) {
            emit(emptyList())
            return@flow
        }
        val path = "conversations/$conversationId/messages"
        emitAll(
            db.collection("conversations")
                .document(conversationId)
                .collection("messages")
                .whereArrayContains("participantUids", currentUid)
                .limit(200)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DirectMessageDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                        .map { dto ->
                            val millis = dto.createdAt?.toDate()?.time ?: 0L
                            DirectMessageUi(
                                id = dto.id,
                                senderId = dto.senderId,
                                senderName = dto.senderName,
                                text = dto.text,
                                fromSelf = dto.senderId == currentUid,
                                timeLabel = if (millis > 0L) {
                                    PortalUtils.formatBrasiliaTimeOnly(millis)
                                } else {
                                    "enviando..."
                                },
                                createdAtMillis = millis
                            )
                        }
                        .sortedWith(
                            compareBy<DirectMessageUi> { it.createdAtMillis }
                                .thenBy { it.id }
                        )
                }
                .catch { error ->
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

    suspend fun sendMessage(
        senderName: String,
        peerUid: String,
        peerName: String,
        text: String
    ): Result<String> {
        var docPath = "conversations"
        return try {
            val uid = requireUserId()
            require(peerUid.isNotBlank() && peerUid != uid) {
                "Destinatário inválido."
            }
            val cleanText = text.trim()
            require(cleanText.isNotEmpty() && cleanText.length <= 2000) {
                "A mensagem deve ter entre 1 e 2000 caracteres."
            }

            val safeSenderName = senderName.trim().take(40).ifBlank { "Estudante" }
            val safePeerName = peerName.trim().take(40).ifBlank { "Colega" }
            val sortedUids = if (uid < peerUid) listOf(uid, peerUid) else listOf(peerUid, uid)
            val conversationId = "${sortedUids[0]}_${sortedUids[1]}"
            val preview = cleanText.replace('\n', ' ').trim().take(280).ifBlank { "..." }

            val convRef = db.collection("conversations").document(conversationId)
            docPath = convRef.path
            val existingConv = convRef.get().await()
            val msgRef = convRef.collection("messages").document()

            val batch = db.batch()
            if (!existingConv.exists()) {
                val createConvPayload = mapOf(
                    "participantUids" to sortedUids,
                    "participantNames" to mapOf(
                        uid to safeSenderName,
                        peerUid to safePeerName
                    ),
                    "lastMessageText" to preview,
                    "lastSenderId" to uid,
                    "unreadUids" to listOf(peerUid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(convRef, createConvPayload)
            } else {
                val updateConvPayload = mapOf(
                    "lastMessageText" to preview,
                    "lastSenderId" to uid,
                    "unreadUids" to listOf(peerUid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.update(convRef, updateConvPayload)
            }

            val messagePayload = mapOf(
                "senderId" to uid,
                "senderName" to safeSenderName,
                "text" to cleanText,
                "participantUids" to sortedUids,
                "createdAt" to FieldValue.serverTimestamp()
            )
            batch.set(msgRef, messagePayload)
            batch.commit().await()

            Result.success(conversationId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markConversationRead(conversationId: String): Result<Unit> {
        var docPath = "conversations/$conversationId"
        return try {
            val uid = requireUserId()
            if (conversationId.isBlank()) return Result.success(Unit)
            val convRef = db.collection("conversations").document(conversationId)
            docPath = convRef.path
            convRef.update(
                mapOf("unreadUids" to FieldValue.arrayRemove(uid))
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}
