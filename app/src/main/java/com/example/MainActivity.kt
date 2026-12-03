package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.NoticeEntity
import com.example.data.remote.CloudSyncRepository
import com.example.data.remote.GoogleAuthHelper
import com.example.data.repository.MessagingRepository
import com.example.model.AppDestination
import com.example.model.CloudSyncUiState
import com.example.model.LoggedUser
import com.example.model.MessagingUiState
import com.example.ui.CloudSyncViewModel
import com.example.ui.MessagingViewModel
import com.example.ui.PortalUiState
import com.example.ui.PortalViewModel
import com.example.ui.components.PortalBottomNavigation
import com.example.ui.components.PortalSideNavigationRail
import com.example.ui.components.PortalTopBar
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.GoogleLinkMessagingScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.NotificationsDialog
import com.example.ui.screens.ProfilePhotoDialog
import com.example.ui.screens.StudiesHubScreen
import com.example.ui.screens.StudySheetDialog
import com.example.ui.theme.Portal6DTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Portal6DApp()
        }
    }
}

@Composable
fun Portal6DApp(
    portalViewModel: PortalViewModel = viewModel()
) {
    val state by portalViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    var firebaseUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            firebaseUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        portalViewModel.toastMessages.collect { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(Unit) {
        portalViewModel.csvExportEvents.collect { csvFile ->
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                csvFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, csvFile.name)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Exportar Relatório CSV"))
        }
    }

    Portal6DTheme(darkTheme = state.isDarkTheme) {
        if (state.isCheckingSession) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
            return@Portal6DTheme
        }

        // Portal 6º D always uses the standard Student / Admin login first.
        // Google account linking is strictly reserved as the messaging communication channel.
        val currentUser = state.loggedUser
        if (currentUser == null) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = MaterialTheme.colorScheme.background
            ) { innerPadding ->
                Box(modifier = Modifier.padding(innerPadding)) {
                    LoginScreen(
                        isBusy = state.isAuthBusy,
                        onLoginStudent = { name, pass -> portalViewModel.loginStudent(name, pass) },
                        onLoginAdmin = { pass -> portalViewModel.loginAdmin(pass) }
                    )
                }
            }
            return@Portal6DTheme
        }

        // Silently restore a previously linked Google messaging channel in the background if available
        LaunchedEffect(currentUser.nome) {
            if (Firebase.auth.currentUser == null) {
                GoogleAuthHelper.attemptAutoSignIn(
                    context = context,
                    credentialManager = credentialManager,
                    onAuthSuccess = { firebaseUser = Firebase.auth.currentUser },
                    onUnauthenticated = { /* Stay unlinked until user clicks Mensagens */ },
                    scope = scope
                )
            }
        }

        val activeFirebaseUser = firebaseUser
        if (activeFirebaseUser == null) {
            PortalShell(
                currentUser = currentUser,
                state = state,
                portalViewModel = portalViewModel,
                snackbarHostState = snackbarHostState,
                linkedGoogleEmail = null,
                messagingState = null,
                cloudSyncState = null,
                onOpenConversation = { _, _ -> },
                onCloseConversation = {},
                onSendMessage = { _, _ -> },
                onMarkConversationRead = {},
                onCloudPublishNotice = {},
                onCloudDeleteNotice = {},
                onRefreshClassSync = {},
                onGoogleLinked = { firebaseUser = Firebase.auth.currentUser },
                onUnlinkGoogle = {},
                onShowMessage = { msg ->
                    scope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar(msg)
                    }
                },
                onPortalLogout = {
                    scope.launch {
                        portalViewModel.clearLocalPortalSession()
                    }
                }
            )
        } else {
            val uid = activeFirebaseUser.uid
            key(uid) {
                LinkedMessagingPortalHost(
                    uid = uid,
                    activeFirebaseUser = activeFirebaseUser,
                    currentUser = currentUser,
                    state = state,
                    portalViewModel = portalViewModel,
                    snackbarHostState = snackbarHostState,
                    onUnlinkGoogle = {
                        scope.launch {
                            GoogleAuthHelper.signOutSafely(credentialManager)
                            firebaseUser = null
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar("Conta Google desvinculada das mensagens.")
                        }
                    },
                    onShowMessage = { msg ->
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(msg)
                        }
                    },
                    onPortalLogout = {
                        scope.launch {
                            portalViewModel.clearLocalPortalSession()
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun LinkedMessagingPortalHost(
    uid: String,
    activeFirebaseUser: FirebaseUser,
    currentUser: LoggedUser,
    state: PortalUiState,
    portalViewModel: PortalViewModel,
    snackbarHostState: SnackbarHostState,
    onUnlinkGoogle: () -> Unit,
    onShowMessage: (String) -> Unit,
    onPortalLogout: () -> Unit
) {
    val context = LocalContext.current
    val db = remember(uid) {
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    }
    val messagingRepository = remember(uid, db) {
        MessagingRepository(db)
    }
    val cloudSyncRepository = remember(uid, db) {
        CloudSyncRepository(db)
    }

    val messagingViewModel: MessagingViewModel = viewModel(
        key = "msg_$uid",
        factory = viewModelFactory {
            initializer {
                MessagingViewModel(
                    currentUid = uid,
                    repository = messagingRepository
                )
            }
        }
    )

    val cloudSyncViewModel: CloudSyncViewModel = viewModel(
        key = "sync_$uid",
        factory = viewModelFactory {
            initializer {
                CloudSyncViewModel(
                    currentUid = uid,
                    currentUser = currentUser,
                    repository = cloudSyncRepository
                )
            }
        }
    )

    val messagingState by messagingViewModel.uiState.collectAsStateWithLifecycle()
    val cloudSyncState by cloudSyncViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(messagingViewModel) {
        messagingViewModel.toastMessages.collect { message ->
            onShowMessage(message)
        }
    }

    LaunchedEffect(cloudSyncViewModel) {
        cloudSyncViewModel.toastMessages.collect { message ->
            onShowMessage(message)
        }
    }

    LaunchedEffect(uid, currentUser.nome, currentUser.isAdmin) {
        messagingViewModel.syncDirectoryProfile(currentUser)
    }

    // Pull cloud progress & task answers into local Room storage
    val ownSync = cloudSyncState.ownCloudSync
    LaunchedEffect(ownSync?.updatedAt, ownSync?.completedUnitKeys, ownSync?.taskAnswers) {
        if (ownSync != null) {
            portalViewModel.applyCloudStudentSync(
                completedUnitKeys = ownSync.completedUnitKeys,
                taskAnswers = ownSync.taskAnswers
            )
        }
    }

    // Push local progress & task answers to Firestore with debounce when changed
    val localCompletedKeys = remember(state.completedUnits) {
        state.completedUnits.flatMap { (pair, units) ->
            val (slug, bim) = pair
            units.map { unitId -> "$slug|$bim|$unitId" }
        }.sorted()
    }
    val localTaskAnswers = remember(state.taskDrafts) {
        state.taskDrafts.filterValues { it.isNotBlank() }
    }
    LaunchedEffect(uid, currentUser.nome, localCompletedKeys, localTaskAnswers, ownSync?.uid) {
        val cloudKeys = ownSync?.completedUnitKeys.orEmpty().sorted()
        val cloudAnswers = ownSync?.taskAnswers.orEmpty()
        val needsPush = ownSync == null ||
            localCompletedKeys != cloudKeys ||
            localTaskAnswers != cloudAnswers
        if (needsPush && (ownSync != null || localCompletedKeys.isNotEmpty() || localTaskAnswers.isNotEmpty())) {
            kotlinx.coroutines.delay(900)
            cloudSyncViewModel.pushStudentSync(localCompletedKeys, localTaskAnswers)
        }
    }

    // Refresh class-wide student overview when Admin/Tester has directory loaded
    LaunchedEffect(uid, currentUser.isAdmin, messagingState.directory, messagingState.isLoadingDirectory) {
        if (currentUser.isAdmin && !messagingState.isLoadingDirectory) {
            cloudSyncViewModel.refreshClassOverview(messagingState.directory)
        }
    }

    PortalShell(
        currentUser = currentUser,
        state = state,
        portalViewModel = portalViewModel,
        snackbarHostState = snackbarHostState,
        linkedGoogleEmail = activeFirebaseUser.email,
        messagingState = messagingState,
        cloudSyncState = cloudSyncState,
        onOpenConversation = { peerUid, peerName ->
            messagingViewModel.openConversation(peerUid, peerName)
        },
        onCloseConversation = { messagingViewModel.closeConversation() },
        onSendMessage = { text, onSent ->
            messagingViewModel.sendMessage(currentUser.nome, text, onSent)
        },
        onMarkConversationRead = { convId ->
            messagingViewModel.markConversationRead(convId)
        },
        onCloudPublishNotice = { entity ->
            cloudSyncViewModel.publishCloudNotice(entity, messagingState.directory)
        },
        onCloudDeleteNotice = { noticeId ->
            cloudSyncViewModel.deleteCloudNotice(noticeId)
        },
        onRefreshClassSync = {
            cloudSyncViewModel.refreshClassOverview(messagingState.directory)
        },
        onGoogleLinked = {},
        onUnlinkGoogle = onUnlinkGoogle,
        onShowMessage = onShowMessage,
        onPortalLogout = onPortalLogout
    )
}

@Composable
private fun PortalShell(
    currentUser: LoggedUser,
    state: PortalUiState,
    portalViewModel: PortalViewModel,
    snackbarHostState: SnackbarHostState,
    linkedGoogleEmail: String?,
    messagingState: MessagingUiState?,
    cloudSyncState: CloudSyncUiState?,
    onOpenConversation: (String, String) -> Unit,
    onCloseConversation: () -> Unit,
    onSendMessage: (String, () -> Unit) -> Unit,
    onMarkConversationRead: (String) -> Unit,
    onCloudPublishNotice: (NoticeEntity) -> Unit,
    onCloudDeleteNotice: (String) -> Unit,
    onRefreshClassSync: () -> Unit,
    onGoogleLinked: () -> Unit,
    onUnlinkGoogle: () -> Unit,
    onShowMessage: (String) -> Unit,
    onPortalLogout: () -> Unit
) {
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }

    val hasActiveInnerChat = state.currentDestination == AppDestination.MENSAGENS &&
        messagingState?.selectedPeerUid != null
    if (state.currentDestination != AppDestination.INICIO &&
        state.activeStudySubject == null &&
        !hasActiveInnerChat
    ) {
        BackHandler {
            portalViewModel.navigateTo(AppDestination.INICIO)
        }
    }

    val mergedNotices = remember(
        state.visibleNotices,
        cloudSyncState?.cloudNotices,
        currentUser.nome,
        currentUser.isAdmin
    ) {
        val byId = linkedMapOf<String, com.example.model.NoticeItem>()
        state.visibleNotices.forEach { byId[it.id] = it }
        cloudSyncState?.cloudNotices.orEmpty().forEach { cloud ->
            val local = byId[cloud.id]
            byId[cloud.id] = if (local != null && !local.imagemPath.isNullOrBlank()) {
                cloud.copy(imagemPath = local.imagemPath)
            } else {
                cloud
            }
        }
        byId.values
            .filter { n ->
                n.destino.isBlank() || n.destino == "todos" ||
                    n.destino.equals(currentUser.nome, ignoreCase = true) ||
                    n.autor.equals(currentUser.nome, ignoreCase = true) ||
                    currentUser.isAdmin
            }
            .sortedByDescending { it.createdAt }
    }
    val mergedUnreadNoticesCount = remember(mergedNotices, state.readNoticeIds) {
        mergedNotices.count { it.id !in state.readNoticeIds }
    }

    val cloudClassRecords = cloudSyncState?.classCloudRecords.orEmpty()
    val mergedStudentsOverview = remember(state.studentsOverview, cloudClassRecords) {
        state.studentsOverview.map { student ->
            val cloud = cloudClassRecords[student.nome]
            if (cloud == null) {
                student
            } else {
                val mergedBimesters = (1..4).map { bim ->
                    val localStarted = student.bimestersStarted.getOrElse(bim - 1) { false }
                    val cloudStarted = cloud.completedUnitKeys.any { key ->
                        key.split("|").getOrNull(1)?.toIntOrNull() == bim
                    }
                    localStarted || cloudStarted
                }
                student.copy(bimestersStarted = mergedBimesters)
            }
        }
    }

    if (showNotificationsDialog) {
        NotificationsDialog(
            notices = mergedNotices,
            readNoticeIds = state.readNoticeIds,
            onMarkRead = { portalViewModel.markNoticeAsRead(it) },
            onMarkAllRead = {
                portalViewModel.markAllVisibleNoticesAsRead(mergedNotices.map { it.id })
            },
            onDismiss = { showNotificationsDialog = false }
        )
    }

    if (showProfileDialog) {
        ProfilePhotoDialog(
            userName = currentUser.nome,
            googleEmail = linkedGoogleEmail,
            photoPath = state.profilePhotoPath,
            onPhotoSelected = { uri -> portalViewModel.updateProfilePhoto(uri) },
            onRemovePhoto = { portalViewModel.removeProfilePhoto() },
            onUnlinkGoogle = onUnlinkGoogle,
            onDismiss = { showProfileDialog = false }
        )
    }

    val studySubject = state.activeStudySubject
    if (studySubject != null) {
        StudySheetDialog(
            subject = studySubject,
            completedUnitIds = state.completedUnits[studySubject.slug to studySubject.bimestre].orEmpty(),
            quizMasteryKeys = state.quizMasteryKeys,
            taskDrafts = state.taskDrafts,
            taskSaveStatus = state.taskSaveStatus,
            readingFontOffset = state.readingFontOffset,
            isSpeaking = state.isSpeaking,
            isTtsAvailable = state.isTtsAvailable,
            onDismiss = { portalViewModel.closeStudySubject() },
            onIncreaseFont = { portalViewModel.increaseFontSize() },
            onDecreaseFont = { portalViewModel.decreaseFontSize() },
            onResetFont = { portalViewModel.resetFontSize() },
            onToggleSpeech = { portalViewModel.toggleSpeechForCurrentSubject() },
            onAnswerQuiz = { unitId, qIdx, chosen, correct ->
                portalViewModel.answerQuizQuestion(studySubject.slug, unitId, qIdx, chosen, correct)
            },
            onUpdateTaskDraft = { unitId, text ->
                portalViewModel.updateTaskDraft(studySubject.slug, unitId, text)
            },
            onToggleUnitComplete = { unitId, completed ->
                portalViewModel.toggleUnitCompletion(studySubject.slug, studySubject.bimestre, unitId, completed)
            }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useSideRail = maxWidth >= 600.dp
        val isExpandedWidth = maxWidth >= 840.dp
        val unreadDms = messagingState?.unreadConversationsCount ?: 0

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                PortalTopBar(
                    user = currentUser,
                    profilePhotoPath = state.profilePhotoPath,
                    unreadCount = mergedUnreadNoticesCount,
                    isDarkTheme = state.isDarkTheme,
                    onBrandClick = { portalViewModel.navigateTo(AppDestination.INICIO) },
                    onNotificationsClick = { showNotificationsDialog = true },
                    onThemeToggleClick = { portalViewModel.toggleDarkTheme() },
                    onProfileClick = { showProfileDialog = true },
                    onLogoutClick = onPortalLogout
                )
            },
            bottomBar = {
                if (!useSideRail) {
                    PortalBottomNavigation(
                        currentDestination = state.currentDestination,
                        unreadDirectMessagesCount = unreadDms,
                        isAdmin = currentUser.isAdmin,
                        onNavigate = { portalViewModel.navigateTo(it) }
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useSideRail) {
                    PortalSideNavigationRail(
                        currentDestination = state.currentDestination,
                        unreadDirectMessagesCount = unreadDms,
                        isAdmin = currentUser.isAdmin,
                        onNavigate = { portalViewModel.navigateTo(it) }
                    )
                }

                Crossfade(
                    targetState = state.currentDestination,
                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                    label = "destinationCrossfade",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                ) { destination ->
                    when (destination) {
                        AppDestination.INICIO -> {
                            HomeDashboardScreen(
                                user = currentUser,
                                notices = mergedNotices,
                                holidays = state.holidays,
                                isExpandedWidth = isExpandedWidth,
                                isPublishingNotice = state.isPublishingNotice,
                                isCloudSyncActive = cloudSyncState?.isSyncActive == true,
                                onOpenCloudLink = { portalViewModel.navigateTo(AppDestination.MENSAGENS) },
                                onPublishNotice = { title, cat, recipient, msg, uri, onOk ->
                                    portalViewModel.publishNotice(
                                        titulo = title,
                                        tipo = cat,
                                        destino = recipient,
                                        texto = msg,
                                        attachmentUri = uri,
                                        onCloudSync = onCloudPublishNotice,
                                        onSuccess = onOk
                                    )
                                },
                                onDeleteNotice = { noticeId ->
                                    portalViewModel.deleteNotice(noticeId)
                                    onCloudDeleteNotice(noticeId)
                                }
                            )
                        }
                        AppDestination.ESTUDOS -> {
                            StudiesHubScreen(
                                selectedBimester = state.selectedBimester,
                                unlockedBimesters = state.unlockedBimesters,
                                bimesterContents = state.bimesterContents,
                                completedUnits = state.completedUnits,
                                isLoading = state.isLoadingBimesters,
                                onSelectBimester = { portalViewModel.selectBimester(it) },
                                onSubjectClick = { slug, bim -> portalViewModel.openStudySubject(slug, bim) }
                            )
                        }
                        AppDestination.MENSAGENS -> {
                            if (messagingState == null) {
                                GoogleLinkMessagingScreen(
                                    portalUserName = currentUser.nome,
                                    onLinkSuccess = onGoogleLinked,
                                    onLinkError = onShowMessage
                                )
                            } else {
                                MessagesScreen(
                                    currentUser = currentUser,
                                    linkedGoogleEmail = linkedGoogleEmail,
                                    state = messagingState,
                                    onOpenConversation = onOpenConversation,
                                    onCloseConversation = onCloseConversation,
                                    onSendMessage = onSendMessage,
                                    onMarkConversationRead = onMarkConversationRead,
                                    onUnlinkGoogle = onUnlinkGoogle
                                )
                            }
                        }
                        AppDestination.ADMIN -> {
                            AdminPanelScreen(
                                students = mergedStudentsOverview,
                                syncedStudentNames = cloudClassRecords.keys,
                                isCloudSyncActive = cloudSyncState?.isSyncActive == true,
                                isSyncingClass = cloudSyncState?.isSyncingClassOverview == true,
                                lastSyncedAtLabel = cloudSyncState?.lastSyncedAtLabel,
                                searchQuery = state.adminSearchQuery,
                                selectedStudentName = state.selectedAdminStudent,
                                selectedStudentTasks = state.selectedAdminStudentTasks,
                                onSearchChange = { portalViewModel.updateAdminSearchQuery(it) },
                                onRefreshCloudSync = onRefreshClassSync,
                                onExportCsv = { portalViewModel.exportCsvReport(cloudClassRecords) },
                                onViewStudentTasks = { studentName ->
                                    val cloudAnswers = cloudClassRecords[studentName]?.taskAnswers.orEmpty()
                                    portalViewModel.openStudentTasksModal(studentName, cloudAnswers)
                                },
                                onDismissStudentTasks = { portalViewModel.closeStudentTasksModal() }
                            )
                        }
                    }
                }
            }
        }
    }
}
