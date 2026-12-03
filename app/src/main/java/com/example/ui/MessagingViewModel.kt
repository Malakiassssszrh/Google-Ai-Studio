package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.MessagingRepository
import com.example.model.ClassmateDirectoryItem
import com.example.model.DirectConversationUi
import com.example.model.DirectMessageUi
import com.example.model.LoggedUser
import com.example.model.MessagingUiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private sealed interface StreamState<out T> {
    data object Loading : StreamState<Nothing>
    data class Success<T>(val data: T) : StreamState<T>
    data class Error(val message: String) : StreamState<Nothing>
}

@OptIn(ExperimentalCoroutinesApi::class)
class MessagingViewModel(
    private val currentUid: String,
    private val repository: MessagingRepository
) : ViewModel() {

    private val _selectedPeer = MutableStateFlow<Pair<String, String>?>(null)
    private val _isSending = MutableStateFlow(false)

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

    private val directoryFlow: StateFlow<StreamState<List<ClassmateDirectoryItem>>> =
        if (currentUid.isBlank()) {
            MutableStateFlow(StreamState.Success(emptyList()))
        } else {
            repository.observeDirectory(currentUid)
                .map<List<ClassmateDirectoryItem>, StreamState<List<ClassmateDirectoryItem>>> {
                    StreamState.Success(it)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    emit(StreamState.Error(rootError.localizedMessage ?: "Erro ao carregar lista da turma."))
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(5000L),
                    initialValue = StreamState.Loading
                )
        }

    private val conversationsFlow: StateFlow<StreamState<List<DirectConversationUi>>> =
        if (currentUid.isBlank()) {
            MutableStateFlow(StreamState.Success(emptyList()))
        } else {
            repository.observeConversations(currentUid)
                .map<List<DirectConversationUi>, StreamState<List<DirectConversationUi>>> {
                    StreamState.Success(it)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    emit(StreamState.Error(rootError.localizedMessage ?: "Erro ao carregar conversas."))
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(5000L),
                    initialValue = StreamState.Loading
                )
        }

    private val messagesFlow: StateFlow<StreamState<List<DirectMessageUi>>> =
        _selectedPeer.flatMapLatest { peer ->
            if (peer == null || currentUid.isBlank()) {
                flowOf(StreamState.Success(emptyList()))
            } else {
                val convId = repository.deterministicConversationId(currentUid, peer.first)
                repository.observeMessages(convId, currentUid)
                    .map<List<DirectMessageUi>, StreamState<List<DirectMessageUi>>> {
                        StreamState.Success(it)
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        emit(StreamState.Error(rootError.localizedMessage ?: "Erro ao carregar mensagens."))
                    }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = StreamState.Success(emptyList())
        )

    val uiState: StateFlow<MessagingUiState> = combine(
        directoryFlow,
        conversationsFlow,
        _selectedPeer,
        messagesFlow,
        _isSending
    ) { dirState, convState, peer, msgState, sending ->
        val dirList = (dirState as? StreamState.Success)?.data.orEmpty()
        val convList = (convState as? StreamState.Success)?.data.orEmpty()
        val msgList = (msgState as? StreamState.Success)?.data.orEmpty()
        val activeConvId = peer?.first?.let { repository.deterministicConversationId(currentUid, it) }

        MessagingUiState(
            currentUid = currentUid,
            directory = dirList,
            isLoadingDirectory = dirState is StreamState.Loading,
            directoryError = (dirState as? StreamState.Error)?.message,
            conversations = convList,
            isLoadingConversations = convState is StreamState.Loading,
            conversationsError = (convState as? StreamState.Error)?.message,
            selectedPeerUid = peer?.first,
            selectedPeerName = peer?.second,
            activeConversationId = activeConvId,
            messages = msgList,
            isLoadingMessages = peer != null && msgState is StreamState.Loading,
            messagesError = (msgState as? StreamState.Error)?.message,
            isSending = sending,
            unreadConversationsCount = convList.count { it.unread }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = MessagingUiState(currentUid = currentUid)
    )

    fun syncDirectoryProfile(user: LoggedUser) {
        if (currentUid.isBlank()) return
        viewModelScope.launch {
            repository.upsertDirectoryProfile(user)
        }
    }

    fun openConversation(peerUid: String, peerName: String) {
        if (peerUid.isBlank() || peerUid == currentUid) return
        _selectedPeer.value = peerUid to peerName
        val convId = repository.deterministicConversationId(currentUid, peerUid)
        val hasUnread = uiState.value.conversations.any { it.conversationId == convId && it.unread }
        if (hasUnread) {
            markConversationRead(convId)
        }
    }

    fun closeConversation() {
        _selectedPeer.value = null
    }

    fun markConversationRead(conversationId: String) {
        if (conversationId.isBlank() || currentUid.isBlank()) return
        viewModelScope.launch {
            repository.markConversationRead(conversationId)
        }
    }

    fun sendMessage(senderName: String, rawText: String, onSent: () -> Unit = {}) {
        val peer = _selectedPeer.value ?: return
        val clean = rawText.trim()
        if (clean.isEmpty()) {
            _toastMessages.tryEmit("Digite uma mensagem antes de enviar.")
            return
        }
        if (clean.length > 2000) {
            _toastMessages.tryEmit("Mensagem muito longa (máximo de 2000 caracteres).")
            return
        }
        if (_isSending.value) return

        viewModelScope.launch {
            _isSending.value = true
            val res = repository.sendMessage(
                senderName = senderName,
                peerUid = peer.first,
                peerName = peer.second,
                text = clean
            )
            _isSending.value = false
            res.onSuccess {
                onSent()
            }.onFailure { err ->
                _toastMessages.tryEmit(err.localizedMessage ?: "Não foi possível enviar a mensagem.")
            }
        }
    }
}
