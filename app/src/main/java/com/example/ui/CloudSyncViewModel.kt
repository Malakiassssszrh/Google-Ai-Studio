package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.NoticeEntity
import com.example.data.remote.CloudSyncRepository
import com.example.data.remote.VercelBlobUploader
import com.example.model.ClassmateDirectoryItem
import com.example.model.CloudSyncUiState
import com.example.model.LoggedUser
import com.example.util.PortalUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class CloudSyncViewModel(
    private val currentUid: String,
    private val currentUser: LoggedUser,
    private val repository: CloudSyncRepository
) : ViewModel() {

    private val _isSyncingClass = MutableStateFlow(false)
    private val _classRecords = MutableStateFlow<Map<String, com.example.model.CloudStudentRecord>>(emptyMap())
    private val _lastSyncedLabel = MutableStateFlow<String?>(null)
    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

    private var classRefreshJob: Job? = null

    private sealed interface NoticesStreamState {
        data object Loading : NoticesStreamState
        data class Ready(val items: List<com.example.model.NoticeItem>) : NoticesStreamState
        data class Error(val message: String) : NoticesStreamState
    }

    private val noticesStream = repository.observeVisibleNotices(currentUid)
        .map<List<com.example.model.NoticeItem>, NoticesStreamState> { NoticesStreamState.Ready(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(NoticesStreamState.Error(fsError?.localizedMessage ?: error.message ?: "Falha ao sincronizar mural."))
        }

    private val ownSyncStream = repository.observeOwnStudentSync(currentUid)
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(null)
        }

    val uiState: StateFlow<CloudSyncUiState> = combine(
        noticesStream,
        ownSyncStream,
        _classRecords,
        _isSyncingClass,
        _lastSyncedLabel
    ) { noticesState, ownSync, classMap, syncingClass, lastLabel ->
        when (noticesState) {
            NoticesStreamState.Loading -> CloudSyncUiState(
                isSyncActive = true,
                isLoadingNotices = true,
                ownCloudSync = ownSync,
                classCloudRecords = classMap,
                isSyncingClassOverview = syncingClass,
                lastSyncedAtLabel = lastLabel
            )
            is NoticesStreamState.Ready -> CloudSyncUiState(
                isSyncActive = true,
                cloudNotices = noticesState.items,
                isLoadingNotices = false,
                ownCloudSync = ownSync,
                classCloudRecords = classMap,
                isSyncingClassOverview = syncingClass,
                lastSyncedAtLabel = lastLabel
            )
            is NoticesStreamState.Error -> CloudSyncUiState(
                isSyncActive = true,
                isLoadingNotices = false,
                noticesError = noticesState.message,
                ownCloudSync = ownSync,
                classCloudRecords = classMap,
                isSyncingClassOverview = syncingClass,
                lastSyncedAtLabel = lastLabel
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CloudSyncUiState(isSyncActive = true, isLoadingNotices = true)
    )

    fun publishCloudNotice(
        localNotice: NoticeEntity,
        directory: List<ClassmateDirectoryItem>
    ) {
        viewModelScope.launch {
            var uploadedImageUrl: String? = null
            val localPath = localNotice.imagemPath
            if (!localPath.isNullOrBlank() && VercelBlobUploader.isConfigured()) {
                val file = File(localPath)
                if (file.exists()) {
                    val uploadRes = VercelBlobUploader.uploadNoticeImage(file)
                    uploadRes.onSuccess { url ->
                        uploadedImageUrl = url
                    }.onFailure { err ->
                        _toastMessages.tryEmit(err.message ?: "Imagem salva localmente; texto sincronizado.")
                    }
                }
            }

            val recipientUid = if (localNotice.destino != "todos") {
                directory.firstOrNull {
                    it.portalName.equals(localNotice.destino, ignoreCase = true)
                }?.uid
            } else {
                null
            }

            val res = repository.publishNotice(
                noticeId = localNotice.id,
                titulo = localNotice.titulo,
                tipo = localNotice.tipo,
                destino = localNotice.destino,
                texto = localNotice.texto,
                autor = localNotice.autor,
                data = localNotice.data,
                recipientUid = recipientUid,
                imageUrl = uploadedImageUrl
            )
            res.onFailure {
                _toastMessages.tryEmit("Aviso salvo no aparelho; sem conexão com a nuvem.")
            }
        }
    }

    fun deleteCloudNotice(noticeId: String) {
        viewModelScope.launch {
            repository.deleteNotice(noticeId)
        }
    }

    fun pushStudentSync(
        completedUnitKeys: List<String>,
        taskAnswers: Map<String, String>
    ) {
        viewModelScope.launch {
            val res = repository.upsertOwnStudentSync(
                user = currentUser,
                completedUnitKeys = completedUnitKeys,
                taskAnswers = taskAnswers
            )
            res.onSuccess {
                _lastSyncedLabel.value = PortalUtils.formatBrasiliaTimeOnly(System.currentTimeMillis())
            }
        }
    }

    fun refreshClassOverview(directory: List<ClassmateDirectoryItem>) {
        if (!currentUser.isAdmin) return
        classRefreshJob?.cancel()
        classRefreshJob = viewModelScope.launch {
            _isSyncingClass.value = true
            val uids = (directory.map { it.uid } + currentUid).distinct()
            repository.fetchClassSyncSnapshots(uids).onSuccess { map ->
                _classRecords.value = map
                _lastSyncedLabel.value = PortalUtils.formatBrasiliaTimeOnly(System.currentTimeMillis())
            }.onFailure {
                _toastMessages.tryEmit("Não foi possível atualizar os dados da nuvem.")
            }
            _isSyncingClass.value = false
        }
    }
}
