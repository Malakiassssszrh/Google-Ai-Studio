package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.model.ClassmateDirectoryItem
import com.example.model.DirectConversationUi
import com.example.model.DirectMessageUi
import com.example.model.LoggedUser
import com.example.model.MessagingUiState
import com.example.ui.components.BadgeTone
import com.example.ui.components.PortalBadge
import com.example.ui.components.UserAvatarView
import com.example.ui.theme.LocalPortalColors

@Composable
fun MessagesScreen(
    currentUser: LoggedUser,
    linkedGoogleEmail: String?,
    state: MessagingUiState,
    onOpenConversation: (peerUid: String, peerName: String) -> Unit,
    onCloseConversation: () -> Unit,
    onSendMessage: (text: String, onSent: () -> Unit) -> Unit,
    onMarkConversationRead: (conversationId: String) -> Unit,
    onUnlinkGoogle: () -> Unit
) {
    var showNewChatDialog by remember { mutableStateOf(false) }
    var showUnlinkConfirm by remember { mutableStateOf(false) }

    if (showUnlinkConfirm) {
        AlertDialog(
            onDismissRequest = { showUnlinkConfirm = false },
            title = { Text("Desvincular conta Google") },
            text = {
                Text("Você continuará conectado normalmente no Portal 6º D, mas precisará vincular uma conta Google novamente para enviar ou ler mensagens diretas.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showUnlinkConfirm = false
                        onUnlinkGoogle()
                    }
                ) {
                    Text("Desvincular", color = LocalPortalColors.current.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showUnlinkConfirm = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showNewChatDialog) {
        NewChatPickerDialog(
            directory = state.directory,
            isLoading = state.isLoadingDirectory,
            error = state.directoryError,
            onSelectPeer = { item ->
                showNewChatDialog = false
                onOpenConversation(item.uid, item.portalName)
            },
            onDismiss = { showNewChatDialog = false }
        )
    }

    // Automatically clear unread dot when an open conversation receives a new incoming message
    val activeConv = state.conversations.firstOrNull { it.conversationId == state.activeConversationId }
    LaunchedEffect(activeConv?.conversationId, activeConv?.unread, state.messages.size) {
        if (activeConv != null && activeConv.unread) {
            onMarkConversationRead(activeConv.conversationId)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isSplitPane = maxWidth >= 720.dp
        val isCompactNarrow = maxWidth < 360.dp

        if (isSplitPane) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight()
                ) {
                    ConversationsInboxPane(
                        state = state,
                        linkedGoogleEmail = linkedGoogleEmail,
                        isNarrow = false,
                        onNewChatClick = { showNewChatDialog = true },
                        onOpenConversation = onOpenConversation,
                        onUnlinkClick = { showUnlinkConfirm = true }
                    )
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight()
                ) {
                    val peerUid = state.selectedPeerUid
                    val peerName = state.selectedPeerName
                    if (peerUid != null && peerName != null) {
                        ChatThreadPane(
                            peerName = peerName,
                            messages = state.messages,
                            isLoading = state.isLoadingMessages,
                            error = state.messagesError,
                            isSending = state.isSending,
                            showBackButton = false,
                            onBackClick = onCloseConversation,
                            onSendMessage = onSendMessage
                        )
                    } else {
                        SelectChatPlaceholder()
                    }
                }
            }
        } else {
            val hasOpenChat = state.selectedPeerUid != null && state.selectedPeerName != null
            if (hasOpenChat) {
                BackHandler {
                    onCloseConversation()
                }
            }

            AnimatedContent(
                targetState = hasOpenChat,
                transitionSpec = {
                    fadeIn(tween(170, easing = FastOutSlowInEasing)) togetherWith
                        fadeOut(tween(130, easing = FastOutSlowInEasing))
                },
                label = "messagesPaneTransition",
                modifier = Modifier.fillMaxSize()
            ) { chatOpen ->
                if (chatOpen && state.selectedPeerName != null) {
                    ChatThreadPane(
                        peerName = state.selectedPeerName,
                        messages = state.messages,
                        isLoading = state.isLoadingMessages,
                        error = state.messagesError,
                        isSending = state.isSending,
                        showBackButton = true,
                        onBackClick = onCloseConversation,
                        onSendMessage = onSendMessage
                    )
                } else {
                    ConversationsInboxPane(
                        state = state,
                        linkedGoogleEmail = linkedGoogleEmail,
                        isNarrow = isCompactNarrow,
                        onNewChatClick = { showNewChatDialog = true },
                        onOpenConversation = onOpenConversation,
                        onUnlinkClick = { showUnlinkConfirm = true }
                    )
                }
            }
        }
    }
}

@Composable
private fun ConversationsInboxPane(
    state: MessagingUiState,
    linkedGoogleEmail: String?,
    isNarrow: Boolean,
    onNewChatClick: () -> Unit,
    onOpenConversation: (String, String) -> Unit,
    onUnlinkClick: () -> Unit
) {
    val extended = LocalPortalColors.current

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.messages_title),
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!linkedGoogleEmail.isNullOrBlank()) {
                    Text(
                        text = "Vinculada: $linkedGoogleEmail",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (!isNarrow) {
                    Text(
                        text = stringResource(R.string.messages_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.textMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            IconButton(
                onClick = onUnlinkClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("unlink_google_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.LinkOff,
                    contentDescription = "Desvincular conta Google",
                    tint = extended.textMuted
                )
            }
            Button(
                onClick = onNewChatClick,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(
                    horizontal = if (isNarrow) 12.dp else 14.dp,
                    vertical = 8.dp
                ),
                modifier = Modifier.testTag("messages_new_chat_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.AddComment,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                if (!isNarrow) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.messages_new_chat))
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        if (state.conversationsError != null) {
            Surface(
                color = extended.dangerContainer,
                border = BorderStroke(1.dp, extended.dangerBorder),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    text = state.conversationsError,
                    color = extended.danger,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (state.isLoadingConversations && state.conversations.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else if (state.conversations.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Forum,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.messages_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.messages_empty_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.textMuted,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onNewChatClick,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.AddComment, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.messages_new_chat))
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = state.conversations,
                    key = { it.conversationId },
                    contentType = { "conversation_row" }
                ) { conv ->
                    val isSelected = conv.peerUid == state.selectedPeerUid
                    ConversationRowCard(
                        conversation = conv,
                        isSelected = isSelected,
                        onClick = { onOpenConversation(conv.peerUid, conv.peerName) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ConversationRowCard(
    conversation: DirectConversationUi,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val extended = LocalPortalColors.current
    val bgColor = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer
        conversation.unread -> extended.surfaceElevated
        else -> MaterialTheme.colorScheme.surface
    }
    val borderColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        conversation.unread -> extended.primaryBorder
        else -> MaterialTheme.colorScheme.outline
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(if (conversation.unread || isSelected) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("conversation_row_${conversation.peerUid}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            UserAvatarView(
                name = conversation.peerName,
                photoPath = null,
                size = 44.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = conversation.peerName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    if (conversation.updatedAtLabel.isNotBlank()) {
                        Text(
                            text = conversation.updatedAtLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (conversation.unread) MaterialTheme.colorScheme.primary else extended.textMuted
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = conversation.lastMessageText.ifBlank { "Toque para conversar" },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (conversation.unread) MaterialTheme.colorScheme.onSurface else extended.textMuted,
                        fontWeight = if (conversation.unread) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (conversation.unread) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatThreadPane(
    peerName: String,
    messages: List<DirectMessageUi>,
    isLoading: Boolean,
    error: String?,
    isSending: Boolean,
    showBackButton: Boolean,
    onBackClick: () -> Unit,
    onSendMessage: (String, () -> Unit) -> Unit
) {
    val extended = LocalPortalColors.current
    var draft by rememberSaveable(peerName) { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        // Thread header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (showBackButton) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar para conversas"
                        )
                    }
                }
                UserAvatarView(name = peerName, photoPath = null, size = 38.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = peerName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Conversa privada 1 a 1",
                        style = MaterialTheme.typography.labelSmall,
                        color = extended.success
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        if (error != null) {
            Surface(
                color = extended.dangerContainer,
                border = BorderStroke(1.dp, extended.dangerBorder),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                Text(
                    text = error,
                    color = extended.danger,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        // Messages list
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (isLoading && messages.isEmpty()) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = MaterialTheme.colorScheme.primary
                )
            } else if (messages.isEmpty()) {
                Text(
                    text = "Envie a primeira mensagem privada para $peerName.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = extended.textMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp)
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = messages,
                        key = { it.id.ifBlank { "${it.senderId}_${it.createdAtMillis}_${it.text.hashCode()}" } },
                        contentType = { if (it.fromSelf) "sent_bubble" else "received_bubble" }
                    ) { msg ->
                        ChatMessageBubble(message = msg)
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        // Composer
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { next -> if (next.length <= 2000) draft = next },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.messages_input_hint),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    maxLines = 4,
                    shape = RoundedCornerShape(18.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (draft.isNotBlank() && !isSending) {
                                onSendMessage(draft) { draft = "" }
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )

                Surface(
                    onClick = {
                        if (draft.isNotBlank() && !isSending) {
                            onSendMessage(draft) { draft = "" }
                        }
                    },
                    enabled = draft.isNotBlank() && !isSending,
                    shape = CircleShape,
                    color = if (draft.isNotBlank()) MaterialTheme.colorScheme.primary else extended.inputBackground,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_send_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isSending) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Enviar mensagem",
                                tint = if (draft.isNotBlank()) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    extended.textMuted
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(message: DirectMessageUi) {
    val extended = LocalPortalColors.current
    val bgColor = if (message.fromSelf) extended.chatSentContainer else extended.chatReceivedContainer
    val textColor = if (message.fromSelf) extended.chatSentContent else extended.chatReceivedContent
    val timeColor = if (message.fromSelf) Color.White.copy(alpha = 0.78f) else extended.textMuted

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.fromSelf) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (message.fromSelf) 16.dp else 4.dp,
                bottomEnd = if (message.fromSelf) 4.dp else 16.dp
            ),
            color = bgColor,
            border = if (message.fromSelf) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = textColor
                )
                Text(
                    text = message.timeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = timeColor,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}

@Composable
private fun SelectChatPlaceholder() {
    val extended = LocalPortalColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Forum,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(44.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Selecione uma conversa ao lado",
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Ou toque em Nova conversa para enviar um recado privado.",
            style = MaterialTheme.typography.bodySmall,
            color = extended.textMuted,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun NewChatPickerDialog(
    directory: List<ClassmateDirectoryItem>,
    isLoading: Boolean,
    error: String?,
    onSelectPeer: (ClassmateDirectoryItem) -> Unit,
    onDismiss: () -> Unit
) {
    val extended = LocalPortalColors.current
    var search by remember { mutableStateOf("") }
    val filtered = remember(directory, search) {
        val term = search.trim().lowercase()
        if (term.isEmpty()) directory else directory.filter { it.portalName.lowercase().contains(term) }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.messages_new_chat),
                        style = MaterialTheme.typography.titleLarge
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Fechar lista")
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Buscar colega ou administrador...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("directory_search_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (error != null) {
                    Text(
                        text = error,
                        color = extended.danger,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else if (isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else if (filtered.isEmpty()) {
                    Text(
                        text = stringResource(R.string.messages_directory_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = extended.textMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 340.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = filtered,
                            key = { it.uid },
                            contentType = { "directory_item" }
                        ) { classmate ->
                            Surface(
                                onClick = { onSelectPeer(classmate) },
                                shape = RoundedCornerShape(12.dp),
                                color = extended.inputBackground,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("directory_item_${classmate.uid}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    UserAvatarView(
                                        name = classmate.portalName,
                                        photoPath = null,
                                        size = 38.dp
                                    )
                                    Text(
                                        text = classmate.portalName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    PortalBadge(
                                        text = if (classmate.portalRole == "admin") "Admin" else "Aluno",
                                        tone = if (classmate.portalRole == "admin") BadgeTone.WARNING else BadgeTone.PRIMARY
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
