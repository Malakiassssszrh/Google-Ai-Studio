package com.example.ui

import android.app.Application
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.LessonProgressEntity
import com.example.data.local.NoticeEntity
import com.example.data.local.PortalDatabase
import com.example.data.local.SessionPreferences
import com.example.data.repository.AuthResult
import com.example.data.repository.CurriculumRepository
import com.example.data.repository.PortalRepository
import com.example.model.AppDestination
import com.example.model.CloudStudentRecord
import com.example.model.HolidayDisplayItem
import com.example.model.LoggedUser
import com.example.model.NoticeItem
import com.example.model.PortalConstants
import com.example.model.StudentBimesterOverview
import com.example.model.StudentTaskSubmission
import com.example.model.SubjectContent
import com.example.util.PortalUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@Immutable
data class PortalUiState(
    val isCheckingSession: Boolean = true,
    val loggedUser: LoggedUser? = null,
    val isDarkTheme: Boolean = false,
    val currentDestination: AppDestination = AppDestination.INICIO,
    val selectedBimester: Int = 1,
    val bimesterContents: Map<Int, Map<String, SubjectContent>> = emptyMap(),
    val isLoadingBimesters: Boolean = false,
    val completedUnits: Map<Pair<String, Int>, Set<String>> = emptyMap(),
    val unlockedBimesters: Set<Int> = setOf(1),
    val quizMasteryKeys: Set<String> = emptySet(),
    val taskDrafts: Map<String, String> = emptyMap(),
    val taskSaveStatus: Map<String, String> = emptyMap(),
    val visibleNotices: List<NoticeItem> = emptyList(),
    val readNoticeIds: Set<String> = emptySet(),
    val unreadNotificationsCount: Int = 0,
    val holidays: List<HolidayDisplayItem> = emptyList(),
    val profilePhotoPath: String? = null,
    val activeStudySubject: SubjectContent? = null,
    val readingFontOffset: Int = 0,
    val isSpeaking: Boolean = false,
    val isTtsAvailable: Boolean = false,
    val isAuthBusy: Boolean = false,
    val isPublishingNotice: Boolean = false,
    val studentsOverview: List<StudentBimesterOverview> = emptyList(),
    val adminSearchQuery: String = "",
    val selectedAdminStudent: String? = null,
    val selectedAdminStudentTasks: List<StudentTaskSubmission> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class PortalViewModel(application: Application) : AndroidViewModel(application) {

    private val database = PortalDatabase.getInstance(application)
    private val prefs = SessionPreferences(application)
    private val repository = PortalRepository(
        context = application,
        dao = database.portalDao(),
        prefs = prefs,
        curriculum = CurriculumRepository(application)
    )

    // Precompute holiday schedule once instead of parsing 15 LocalDates per state combine emission
    private val cachedHolidays: List<HolidayDisplayItem> = PortalUtils.evaluateHolidays()

    private val _loggedUser = MutableStateFlow<LoggedUser?>(null)
    private val _currentDestination = MutableStateFlow(AppDestination.INICIO)
    private val _selectedBimester = MutableStateFlow(1)
    private val _bimesterContents = MutableStateFlow<Map<Int, Map<String, SubjectContent>>>(emptyMap())
    private val _isLoadingBimesters = MutableStateFlow(false)
    private val _isCheckingSession = MutableStateFlow(true)
    private val _isAuthBusy = MutableStateFlow(false)
    private val _isPublishingNotice = MutableStateFlow(false)
    private val _taskSaveStatus = MutableStateFlow<Map<String, String>>(emptyMap())
    private val _activeStudyKey = MutableStateFlow<Pair<Int, String>?>(null)
    private val _readingFontOffset = MutableStateFlow(0)
    private val _isSpeaking = MutableStateFlow(false)
    private val _isTtsAvailable = MutableStateFlow(false)
    private val _adminSearchQuery = MutableStateFlow("")
    private val _selectedAdminStudent = MutableStateFlow<String?>(null)
    private val _selectedAdminStudentTasks = MutableStateFlow<List<StudentTaskSubmission>>(emptyList())

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

    private val _csvExportEvents = MutableSharedFlow<File>(extraBufferCapacity = 2)
    val csvExportEvents: SharedFlow<File> = _csvExportEvents.asSharedFlow()

    private val taskDebounceJobs = mutableMapOf<String, Job>()
    private var textToSpeech: TextToSpeech? = null

    private val darkThemeFlow = repository.isDarkTheme
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val userProgressFlow = _loggedUser.flatMapLatest { user ->
        if (user == null) flowOf(emptyList()) else repository.observeCompletedUnits(user.nome)
    }

    private val userQuizFlow = _loggedUser.flatMapLatest { user ->
        if (user == null) flowOf(emptySet())
        else repository.observeQuizMastery(user.nome).map { list ->
            list.filter { it.answeredCorrectly }
                .mapTo(HashSet()) { "${it.subjectSlug}|${it.unitId}|${it.questionIndex}" }
        }
    }

    private val userTasksFlow = _loggedUser.flatMapLatest { user ->
        if (user == null) flowOf(emptyMap())
        else repository.observeTaskAnswers(user.nome).map { list ->
            list.associate { "${it.subjectSlug}|${it.unitId}" to it.answerText }
        }
    }

    private val userReadNoticesFlow = _loggedUser.flatMapLatest { user ->
        if (user == null) flowOf(emptySet()) else repository.observeReadNoticeIds(user.nome)
    }

    private val userProfilePhotoFlow = _loggedUser.flatMapLatest { user ->
        if (user == null) flowOf(null) else repository.observeProfilePhoto(user.nome)
    }

    private val adminOverviewFlow = _loggedUser.flatMapLatest { user ->
        if (user?.isAdmin == true) repository.observeAllStudentsOverview() else flowOf(emptyList())
    }

    val uiState: StateFlow<PortalUiState> = combine(
        _isCheckingSession,
        _loggedUser,
        darkThemeFlow,
        _currentDestination,
        _selectedBimester,
        _bimesterContents,
        _isLoadingBimesters,
        userProgressFlow,
        userQuizFlow,
        userTasksFlow,
        _taskSaveStatus,
        repository.observeNotices(),
        userReadNoticesFlow,
        userProfilePhotoFlow,
        _activeStudyKey,
        _readingFontOffset,
        _isSpeaking,
        _isTtsAvailable,
        _isAuthBusy,
        _isPublishingNotice,
        adminOverviewFlow,
        _adminSearchQuery,
        _selectedAdminStudent,
        _selectedAdminStudentTasks
    ) { args ->
        @Suppress("UNCHECKED_CAST")
        val isChecking = args[0] as Boolean
        val user = args[1] as LoggedUser?
        val darkPref = args[2] as Boolean?
        val destination = args[3] as AppDestination
        val selectedBim = args[4] as Int
        val bimesters = args[5] as Map<Int, Map<String, SubjectContent>>
        val loadingBims = args[6] as Boolean
        val progressList = args[7] as List<LessonProgressEntity>
        val quizSet = args[8] as Set<String>
        val taskMap = args[9] as Map<String, String>
        val saveStatus = args[10] as Map<String, String>
        val allNotices = args[11] as List<NoticeItem>
        val readIds = args[12] as Set<String>
        val photoPath = args[13] as String?
        val activeStudyKey = args[14] as Pair<Int, String>?
        val fontOffset = args[15] as Int
        val speaking = args[16] as Boolean
        val ttsAvailable = args[17] as Boolean
        val authBusy = args[18] as Boolean
        val publishing = args[19] as Boolean
        val overview = args[20] as List<StudentBimesterOverview>
        val searchQuery = args[21] as String
        val selectedStudent = args[22] as String?
        val selectedTasks = args[23] as List<StudentTaskSubmission>

        val completedMap = progressList
            .filter { it.completed }
            .groupBy { it.subjectSlug to it.bimester }
            .mapValues { (_, items) -> items.map { it.unitId }.toSet() }

        val unlocked = computeUnlockedBimesters(user, bimesters, completedMap)

        val visibleNotices = if (user == null) {
            emptyList()
        } else {
            allNotices.filter { n ->
                n.destino.isBlank() || n.destino == "todos" ||
                    n.destino == user.nome || n.autor == user.nome || user.isAdmin
            }
        }
        val unreadCount = visibleNotices.count { it.id !in readIds }

        val activeStudySubject = activeStudyKey?.let { (bim, slug) ->
            bimesters[bim]?.get(slug)
        }

        PortalUiState(
            isCheckingSession = isChecking,
            loggedUser = user,
            isDarkTheme = darkPref ?: false,
            currentDestination = destination,
            selectedBimester = selectedBim,
            bimesterContents = bimesters,
            isLoadingBimesters = loadingBims,
            completedUnits = completedMap,
            unlockedBimesters = unlocked,
            quizMasteryKeys = quizSet,
            taskDrafts = taskMap,
            taskSaveStatus = saveStatus,
            visibleNotices = visibleNotices,
            readNoticeIds = readIds,
            unreadNotificationsCount = unreadCount,
            holidays = cachedHolidays,
            profilePhotoPath = photoPath,
            activeStudySubject = activeStudySubject,
            readingFontOffset = fontOffset,
            isSpeaking = speaking,
            isTtsAvailable = ttsAvailable,
            isAuthBusy = authBusy,
            isPublishingNotice = publishing,
            studentsOverview = overview,
            adminSearchQuery = searchQuery,
            selectedAdminStudent = selectedStudent,
            selectedAdminStudentTasks = selectedTasks
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PortalUiState(holidays = cachedHolidays)
    )

    init {
        initTextToSpeech()
        restoreSessionAndLoadCurriculum()
    }

    private fun initTextToSpeech() {
        textToSpeech = TextToSpeech(getApplication()) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val ptBr = Locale.forLanguageTag("pt-BR")
                val result = textToSpeech?.setLanguage(ptBr)
                _isTtsAvailable.value = result != TextToSpeech.LANG_MISSING_DATA &&
                    result != TextToSpeech.LANG_NOT_SUPPORTED
                textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                    }
                })
            }
        }
    }

    private fun restoreSessionAndLoadCurriculum() {
        viewModelScope.launch {
            _isLoadingBimesters.value = true
            val savedUser = withContext(Dispatchers.IO) { repository.restoreSession() }
            _loggedUser.value = savedUser
            _currentDestination.value = AppDestination.INICIO
            _isCheckingSession.value = false

            val loadedBims = withContext(Dispatchers.IO) {
                val map = mutableMapOf<Int, Map<String, SubjectContent>>()
                for (bim in 1..4) {
                    map[bim] = repository.curriculum.loadBimesterSubjects(bim)
                }
                map
            }
            _bimesterContents.value = loadedBims
            _isLoadingBimesters.value = false
        }
    }

    private fun computeUnlockedBimesters(
        user: LoggedUser?,
        bimesters: Map<Int, Map<String, SubjectContent>>,
        completedMap: Map<Pair<String, Int>, Set<String>>
    ): Set<Int> {
        if (user?.isAdmin == true) return setOf(1, 2, 3, 4)
        val unlocked = mutableSetOf(1)
        for (b in 2..4) {
            if (isBimester100PercentComplete(b - 1, bimesters, completedMap)) {
                unlocked.add(b)
            } else {
                break
            }
        }
        return unlocked
    }

    private fun isBimester100PercentComplete(
        bimester: Int,
        bimesters: Map<Int, Map<String, SubjectContent>>,
        completedMap: Map<Pair<String, Int>, Set<String>>
    ): Boolean {
        val subjects = bimesters[bimester] ?: return false
        var hasUnits = false
        for (disc in PortalConstants.DISCIPLINAS) {
            val content = subjects[disc.slug] ?: return false
            if (content.unidades.isEmpty()) return false
            hasUnits = true
            val doneIds = completedMap[disc.slug to bimester].orEmpty()
            if (content.unidades.any { it.id !in doneIds }) return false
        }
        return hasUnits
    }

    fun loginStudent(name: String, password: String) {
        if (_isAuthBusy.value) return
        viewModelScope.launch {
            _isAuthBusy.value = true
            when (val res = repository.loginStudent(name, password)) {
                is AuthResult.Success -> {
                    _loggedUser.value = res.user
                    _currentDestination.value = AppDestination.INICIO
                    emitToast("Boas-vindas, ${res.user.nome}!")
                }
                is AuthResult.Error -> emitToast(res.message)
            }
            _isAuthBusy.value = false
        }
    }

    fun loginAdmin(password: String) {
        if (_isAuthBusy.value) return
        viewModelScope.launch {
            _isAuthBusy.value = true
            when (val res = repository.loginAdmin(password)) {
                is AuthResult.Success -> {
                    _loggedUser.value = res.user
                    _currentDestination.value = AppDestination.INICIO
                    emitToast("Acesso de Administrador concedido!")
                }
                is AuthResult.Error -> emitToast(res.message)
            }
            _isAuthBusy.value = false
        }
    }

    suspend fun clearLocalPortalSession() {
        stopSpeech()
        _activeStudyKey.value = null
        _selectedAdminStudent.value = null
        repository.logout()
        _loggedUser.value = null
        _currentDestination.value = AppDestination.INICIO
        _selectedBimester.value = 1
    }

    fun switchPortalProfile() {
        viewModelScope.launch {
            clearLocalPortalSession()
            emitToast("Escolha outro perfil do 6º D para entrar.")
        }
    }

    fun toggleDarkTheme() {
        val current = uiState.value.isDarkTheme
        viewModelScope.launch {
            repository.setDarkTheme(!current)
        }
    }

    fun navigateTo(destination: AppDestination) {
        if (destination == AppDestination.ADMIN && uiState.value.loggedUser?.isAdmin != true) {
            return
        }
        _currentDestination.value = destination
    }

    fun selectBimester(bimester: Int) {
        if (bimester !in uiState.value.unlockedBimesters) {
            emitToast("Complete todas as lições do bimestre anterior primeiro!")
            return
        }
        _selectedBimester.value = bimester
    }

    fun openStudySubject(subjectSlug: String, bimester: Int) {
        _activeStudyKey.value = bimester to subjectSlug
    }

    fun closeStudySubject() {
        stopSpeech()
        _activeStudyKey.value = null
    }

    fun increaseFontSize() {
        _readingFontOffset.update { (it + 2).coerceAtMost(6) }
    }

    fun decreaseFontSize() {
        _readingFontOffset.update { (it - 2).coerceAtLeast(-4) }
    }

    fun resetFontSize() {
        _readingFontOffset.value = 0
    }

    fun toggleSpeechForCurrentSubject() {
        val subject = uiState.value.activeStudySubject ?: return
        if (_isSpeaking.value) {
            stopSpeech()
        } else {
            val cleanText = subject.unidades.joinToString("\n\n") { unit ->
                "${unit.titulo}. ${unit.conteudo}"
            }.replace(Regex("[*#_`]"), "")
            textToSpeech?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "study_lesson_tts")
            _isSpeaking.value = true
        }
    }

    private fun stopSpeech() {
        textToSpeech?.stop()
        _isSpeaking.value = false
    }

    fun answerQuizQuestion(
        subjectSlug: String,
        unitId: String,
        questionIndex: Int,
        chosenIndex: Int,
        correctIndex: Int
    ): Boolean {
        val user = _loggedUser.value ?: return false
        val key = "$subjectSlug|$unitId|$questionIndex"
        if (key in uiState.value.quizMasteryKeys) return true

        return if (chosenIndex == correctIndex) {
            viewModelScope.launch {
                repository.markQuizQuestionCorrect(user.nome, subjectSlug, unitId, questionIndex)
            }
            true
        } else {
            false
        }
    }

    fun updateTaskDraft(subjectSlug: String, unitId: String, value: String) {
        val user = _loggedUser.value ?: return
        val key = "$subjectSlug|$unitId"
        _taskSaveStatus.update { it + (key to "Salvando...") }

        taskDebounceJobs[key]?.cancel()
        taskDebounceJobs[key] = viewModelScope.launch {
            repository.saveTaskAnswer(user.nome, subjectSlug, unitId, value)
            delay(450)
            _taskSaveStatus.update {
                it + (key to if (value.trim().isNotEmpty()) "Rascunho salvo" else "Aguardando sua resposta")
            }
        }
    }

    fun toggleUnitCompletion(subjectSlug: String, bimester: Int, unitId: String, completed: Boolean) {
        val user = _loggedUser.value ?: return
        viewModelScope.launch {
            repository.setLessonCompleted(user.nome, subjectSlug, bimester, unitId, completed)
            if (completed) {
                PortalUtils.playSuccessTone()
                emitToast("Parabéns! Unidade finalizada com sucesso!")
            }
        }
    }

    fun publishNotice(
        titulo: String,
        tipo: String,
        destino: String,
        texto: String,
        attachmentUri: Uri?,
        onCloudSync: (NoticeEntity) -> Unit = {},
        onSuccess: () -> Unit
    ) {
        val user = _loggedUser.value ?: return
        if (titulo.isBlank() || texto.isBlank()) {
            emitToast("Preencha ao menos o título e a mensagem.")
            return
        }
        if (_isPublishingNotice.value) return
        viewModelScope.launch {
            _isPublishingNotice.value = true
            val res = repository.publishNotice(titulo, tipo, destino, texto, user.nome, attachmentUri)
            _isPublishingNotice.value = false
            res.onSuccess { entity ->
                onCloudSync(entity)
                onSuccess()
                emitToast("Comunicado publicado com sucesso!")
            }.onFailure { err ->
                emitToast(err.message ?: "Não foi possível publicar o comunicado.")
            }
        }
    }

    fun applyCloudStudentSync(completedUnitKeys: List<String>, taskAnswers: Map<String, String>) {
        val user = _loggedUser.value ?: return
        if (completedUnitKeys.isEmpty() && taskAnswers.isEmpty()) return
        viewModelScope.launch {
            repository.mergeCloudProgressAndTasks(user.nome, completedUnitKeys, taskAnswers)
        }
    }

    fun deleteNotice(noticeId: String) {
        if (_loggedUser.value?.isAdmin != true) {
            emitToast("Somente administradores podem remover comunicados.")
            return
        }
        viewModelScope.launch {
            repository.deleteNotice(noticeId)
            emitToast("Comunicado removido.")
        }
    }

    fun markNoticeAsRead(noticeId: String) {
        val user = _loggedUser.value ?: return
        if (noticeId in uiState.value.readNoticeIds) return
        viewModelScope.launch {
            repository.markNoticeRead(user.nome, noticeId)
        }
    }

    fun markAllVisibleNoticesAsRead(noticeIds: List<String> = uiState.value.visibleNotices.map { it.id }) {
        val user = _loggedUser.value ?: return
        if (noticeIds.isEmpty()) return
        viewModelScope.launch {
            repository.markAllNoticesRead(user.nome, noticeIds)
            emitToast("Todas as notificações foram marcadas como lidas!")
        }
    }

    fun updateProfilePhoto(uri: Uri) {
        val user = _loggedUser.value ?: return
        viewModelScope.launch {
            val res = repository.saveProfilePhoto(user.nome, uri)
            res.onSuccess {
                emitToast("Foto de perfil atualizada com sucesso!")
            }.onFailure { err ->
                emitToast(err.message ?: "Erro ao processar foto.")
            }
        }
    }

    fun removeProfilePhoto() {
        val user = _loggedUser.value ?: return
        viewModelScope.launch {
            repository.removeProfilePhoto(user.nome)
            emitToast("Foto de perfil removida.")
        }
    }

    fun updateAdminSearchQuery(query: String) {
        _adminSearchQuery.value = query
    }

    fun openStudentTasksModal(
        studentName: String,
        cloudAnswers: Map<String, String> = emptyMap()
    ) {
        viewModelScope.launch {
            _selectedAdminStudent.value = studentName
            _selectedAdminStudentTasks.value =
                repository.getStudentTaskSubmissions(studentName, cloudAnswers)
        }
    }

    fun closeStudentTasksModal() {
        _selectedAdminStudent.value = null
        _selectedAdminStudentTasks.value = emptyList()
    }

    fun exportCsvReport(cloudRecords: Map<String, CloudStudentRecord> = emptyMap()) {
        viewModelScope.launch {
            val res = repository.exportCsvReportFile(cloudRecords)
            res.onSuccess { file ->
                _csvExportEvents.tryEmit(file)
                emitToast("Relatório CSV gerado com sucesso!")
            }.onFailure {
                emitToast("Não foi possível gerar o relatório CSV.")
            }
        }
    }

    private fun emitToast(msg: String) {
        _toastMessages.tryEmit(msg)
    }

    override fun onCleared() {
        super.onCleared()
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        textToSpeech = null
    }
}

@Suppress("UNCHECKED_CAST")
private fun <R> combine(
    vararg flows: kotlinx.coroutines.flow.Flow<Any?>,
    transform: (Array<Any?>) -> R
): kotlinx.coroutines.flow.Flow<R> =
    kotlinx.coroutines.flow.combine(flows.toList(), transform)
