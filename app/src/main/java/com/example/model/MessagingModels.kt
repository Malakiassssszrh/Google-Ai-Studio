package com.example.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class DirectoryEntryDto(
    @DocumentId val id: String = "",
    val uid: String = "",
    val portalName: String = "",
    val portalRole: String = "student",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ConversationDto(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val lastMessageText: String = "",
    val lastSenderId: String = "",
    val unreadUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectMessageDto(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val participantUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Immutable
data class ClassmateDirectoryItem(
    val uid: String,
    val portalName: String,
    val portalRole: String
)

@Immutable
data class DirectConversationUi(
    val conversationId: String,
    val peerUid: String,
    val peerName: String,
    val lastMessageText: String,
    val lastSenderId: String,
    val unread: Boolean,
    val updatedAtMillis: Long,
    val updatedAtLabel: String
)

@Immutable
data class DirectMessageUi(
    val id: String,
    val senderId: String,
    val senderName: String,
    val text: String,
    val fromSelf: Boolean,
    val timeLabel: String,
    val createdAtMillis: Long
)

@Immutable
data class MessagingUiState(
    val currentUid: String = "",
    val directory: List<ClassmateDirectoryItem> = emptyList(),
    val isLoadingDirectory: Boolean = true,
    val directoryError: String? = null,
    val conversations: List<DirectConversationUi> = emptyList(),
    val isLoadingConversations: Boolean = true,
    val conversationsError: String? = null,
    val selectedPeerUid: String? = null,
    val selectedPeerName: String? = null,
    val activeConversationId: String? = null,
    val messages: List<DirectMessageUi> = emptyList(),
    val isLoadingMessages: Boolean = false,
    val messagesError: String? = null,
    val isSending: Boolean = false,
    val unreadConversationsCount: Int = 0
)
