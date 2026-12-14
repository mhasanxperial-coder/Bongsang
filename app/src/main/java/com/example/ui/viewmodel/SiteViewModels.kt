package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.BillingStatus
import com.example.data.model.BillingSubmission
import com.example.data.model.DrawingStroke
import com.example.data.model.DrawingTextAnnotation
import com.example.data.model.GuestComment
import com.example.data.model.MonthlyRecap
import com.example.data.model.OknamItem
import com.example.data.model.Project
import com.example.data.model.ProjectStatus
import com.example.data.model.ProjectWorker
import com.example.data.model.SessionRole
import com.example.data.model.Shopdrawing
import com.example.data.model.ShopdrawingFileType
import com.example.data.model.SpkDocument
import com.example.data.model.SpkStatus
import com.example.data.model.WeeklyRecap
import com.example.data.model.WorkerActiveStatus
import com.example.data.model.WorkerRole
import com.example.data.model.WorkerStatus
import com.example.data.repository.SiteRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

private fun <T> Flow<T>.toUiStateFlow(
    tag: String,
    scope: kotlinx.coroutines.CoroutineScope,
    fallbackMessage: String
): StateFlow<UiState<T>> = this
    .map<T, UiState<T>> { UiState.Success(it) }
    .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(tag, fallbackMessage, rootError)
        emit(UiState.Error(rootError.localizedMessage ?: fallbackMessage))
    }
    .stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading
    )

class ProjectListViewModel(
    private val repository: SiteRepository,
    val currentUserId: String,
    val currentUserName: String,
    initialRole: SessionRole
) : ViewModel() {

    private val _sessionRole = MutableStateFlow(initialRole)
    val sessionRole: StateFlow<SessionRole> = _sessionRole.asStateFlow()

    private val _isVerifiedAdmin = MutableStateFlow(repository.isCurrentUserBootstrapAdmin())
    val isVerifiedAdmin: StateFlow<Boolean> = _isVerifiedAdmin.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _dismissedBubbleIds = MutableStateFlow<Set<String>>(emptySet())
    val dismissedBubbleIds: StateFlow<Set<String>> = _dismissedBubbleIds.asStateFlow()

    val publicProjects: StateFlow<UiState<List<Project>>> =
        repository.observePublicProjects()
            .toUiStateFlow("ProjectListVM", viewModelScope, "Gagal memuat daftar proyek publik")

    val myProjects: StateFlow<UiState<List<Project>>> =
        repository.observeOwnedProjects(currentUserId)
            .toUiStateFlow("ProjectListVM", viewModelScope, "Gagal memuat proyek Anda")

    val adminProjects: StateFlow<UiState<List<Project>>> =
        if (repository.isCurrentUserBootstrapAdmin()) {
            repository.observeAllProjectsAdmin()
                .toUiStateFlow("ProjectListVM", viewModelScope, "Gagal memuat seluruh proyek admin")
        } else {
            MutableStateFlow<UiState<List<Project>>>(UiState.Success(emptyList())).asStateFlow()
        }

    val unreadOwnerComments: StateFlow<UiState<List<GuestComment>>> =
        repository.observeUnreadCommentsForOwner(currentUserId)
            .toUiStateFlow("ProjectListVM", viewModelScope, "Gagal memuat notifikasi komentar")

    init {
        viewModelScope.launch {
            val admin = repository.checkIsAdmin()
            _isVerifiedAdmin.value = admin
            if (_sessionRole.value == SessionRole.ADMIN && !admin) {
                _sessionRole.value = SessionRole.USER
                _actionMessage.value = "Akun Google ini bukan Admin terdaftar; masuk sebagai User."
            }
            repository.upsertUserProfile(currentUserName, _sessionRole.value)
        }
    }

    fun switchRole(role: SessionRole) {
        if (role == SessionRole.ADMIN && !_isVerifiedAdmin.value) {
            _actionMessage.value = "Akses Admin khusus akun administrator terdaftar (${SiteRepository.ADMIN_EMAIL})."
            return
        }
        _sessionRole.value = role
        viewModelScope.launch {
            repository.upsertUserProfile(currentUserName, role)
        }
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun dismissBubbleComment(commentId: String) {
        _dismissedBubbleIds.value = _dismissedBubbleIds.value + commentId
    }

    fun markCommentAsRead(commentId: String) {
        viewModelScope.launch {
            repository.markCommentRead(commentId).onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Gagal menandai komentar terbaca."
            }
        }
    }

    fun createProject(
        name: String,
        location: String,
        clientName: String,
        picName: String,
        description: String,
        publicProject: Boolean,
        onCreated: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.createProject(name, location, clientName, picName, description, publicProject)
                .onSuccess { newId ->
                    _actionMessage.value = "Proyek '$name' berhasil dibuat."
                    onCreated(newId)
                }
                .onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Gagal membuat proyek."
                }
        }
    }

    fun updateProject(
        projectId: String,
        name: String,
        location: String,
        clientName: String,
        picName: String,
        description: String,
        publicProject: Boolean,
        status: ProjectStatus
    ) {
        viewModelScope.launch {
            repository.updateProject(projectId, name, location, clientName, picName, description, publicProject, status)
                .onSuccess { _actionMessage.value = "Data proyek diperbarui." }
                .onFailure { err -> _actionMessage.value = err.localizedMessage ?: "Gagal memperbarui proyek." }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(projectId)
                .onSuccess { _actionMessage.value = "Proyek dihapus." }
                .onFailure { err -> _actionMessage.value = err.localizedMessage ?: "Gagal menghapus proyek." }
        }
    }

    fun postGuestComment(project: Project, authorName: String, message: String) {
        val roleTag = when (_sessionRole.value) {
            SessionRole.GUEST -> "TAMU"
            SessionRole.ADMIN -> "ADMIN"
            SessionRole.USER -> "USER"
        }
        viewModelScope.launch {
            repository.postGuestComment(project, authorName, roleTag, message)
                .onSuccess { _actionMessage.value = "Komentar terkirim ke pelaksana proyek." }
                .onFailure { err -> _actionMessage.value = err.localizedMessage ?: "Gagal mengirim komentar." }
        }
    }
}

class ProjectDetailViewModel(
    private val repository: SiteRepository,
    val projectId: String,
    val projectOwnerId: String,
    val currentUserId: String,
    val currentUserName: String,
    val isAdminMode: Boolean
) : ViewModel() {

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    val projectState: StateFlow<UiState<Project?>> =
        repository.observeProject(projectId)
            .toUiStateFlow("ProjectDetailVM", viewModelScope, "Gagal memuat proyek")

    val spksState: StateFlow<UiState<List<SpkDocument>>> =
        repository.observeSpks(projectId, projectOwnerId, isAdminMode)
            .toUiStateFlow("ProjectDetailVM", viewModelScope, "Gagal memuat daftar SPK")

    val workersState: StateFlow<UiState<List<ProjectWorker>>> =
        repository.observeWorkers(projectId, projectOwnerId, isAdminMode)
            .toUiStateFlow("ProjectDetailVM", viewModelScope, "Gagal memuat tim & pekerja")

    val oknamState: StateFlow<UiState<List<OknamItem>>> =
        repository.observeOknamItems(projectId, projectOwnerId, isAdminMode)
            .toUiStateFlow("ProjectDetailVM", viewModelScope, "Gagal memuat item oknam")

    val weeklyRecapsState: StateFlow<UiState<List<WeeklyRecap>>> =
        repository.observeWeeklyRecaps(projectId, projectOwnerId, isAdminMode)
            .toUiStateFlow("ProjectDetailVM", viewModelScope, "Gagal memuat rekap mingguan")

    val monthlyRecapsState: StateFlow<UiState<List<MonthlyRecap>>> =
        repository.observeMonthlyRecaps(projectId, projectOwnerId, isAdminMode)
            .toUiStateFlow("ProjectDetailVM", viewModelScope, "Gagal memuat rekap bulanan")

    val billingsState: StateFlow<UiState<List<BillingSubmission>>> =
        repository.observeBillings(projectId, projectOwnerId, isAdminMode)
            .toUiStateFlow("ProjectDetailVM", viewModelScope, "Gagal memuat pengajuan tagihan")

    val shopdrawingsState: StateFlow<UiState<List<Shopdrawing>>> =
        repository.observeShopdrawings(projectId, projectOwnerId, isAdminMode)
            .toUiStateFlow("ProjectDetailVM", viewModelScope, "Gagal memuat shopdrawing")

    val commentsState: StateFlow<UiState<List<GuestComment>>> =
        repository.observeProjectComments(projectId, projectOwnerId, isAdminMode)
            .toUiStateFlow("ProjectDetailVM", viewModelScope, "Gagal memuat komentar")

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun saveSpk(
        project: Project,
        existingId: String?,
        spkNumber: String,
        title: String,
        contractorName: String,
        scopeOfWork: String,
        contractValue: Long,
        startDate: String,
        endDate: String,
        status: SpkStatus,
        notes: String
    ) {
        viewModelScope.launch {
            repository.saveSpk(project, existingId, spkNumber, title, contractorName, scopeOfWork, contractValue, startDate, endDate, status, notes)
                .onSuccess { _actionMessage.value = if (existingId == null) "SPK ditambahkan." else "SPK diperbarui." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Gagal menyimpan SPK." }
        }
    }

    fun deleteSpk(spkId: String) {
        viewModelScope.launch {
            repository.deleteSpk(projectId, spkId)
                .onSuccess { _actionMessage.value = "SPK dihapus." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Gagal menghapus SPK." }
        }
    }

    fun saveWorker(
        project: Project,
        existingId: String?,
        name: String,
        role: WorkerRole,
        workerStatus: WorkerStatus,
        workArea: String,
        activeStatus: WorkerActiveStatus,
        notes: String
    ) {
        viewModelScope.launch {
            repository.saveWorker(project, existingId, name, role, workerStatus, workArea, activeStatus, notes)
                .onSuccess { _actionMessage.value = if (existingId == null) "Personil ditambahkan." else "Data personil diperbarui." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Gagal menyimpan data personil." }
        }
    }

    fun deleteWorker(workerId: String) {
        viewModelScope.launch {
            repository.deleteWorker(projectId, workerId)
                .onSuccess { _actionMessage.value = "Personil dihapus." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Gagal menghapus personil." }
        }
    }

    fun saveOknamItem(
        project: Project,
        existingId: String?,
        groupName: String,
        itemName: String,
        unit: String,
        targetVolume: Double,
        previousWeekVolume: Double,
        currentWeekVolume: Double,
        unitPrice: Long,
        weightPercent: Double
    ) {
        viewModelScope.launch {
            repository.saveOknamItemAndSyncRecaps(
                project, existingId, groupName, itemName, unit,
                targetVolume, previousWeekVolume, currentWeekVolume, unitPrice, weightPercent
            )
                .onSuccess { _actionMessage.value = "Oknam disimpan & rekap mingguan/bulanan terupdate otomatis." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Gagal menyimpan item oknam." }
        }
    }

    fun deleteOknamItem(project: Project, itemId: String) {
        viewModelScope.launch {
            repository.deleteOknamItemAndSyncRecaps(project, itemId)
                .onSuccess { _actionMessage.value = "Item oknam dihapus & rekap diperbarui." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Gagal menghapus item oknam." }
        }
    }

    fun closeThursdayBook(project: Project) {
        viewModelScope.launch {
            repository.closeThursdayBookAndAdvanceWeek(project)
                .onSuccess { _actionMessage.value = "Tutup buku hari Kamis berhasil & periode minggu baru dibuka." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Gagal tutup buku Kamis." }
        }
    }

    fun saveBilling(
        project: Project,
        existingId: String?,
        billingNumber: String,
        termName: String,
        progressPercent: Double,
        amount: Long,
        submittedDate: String,
        status: BillingStatus,
        notes: String
    ) {
        viewModelScope.launch {
            repository.saveBilling(project, existingId, billingNumber, termName, progressPercent, amount, submittedDate, status, notes)
                .onSuccess { _actionMessage.value = if (existingId == null) "Pengajuan tagihan ditambahkan." else "Tagihan diperbarui." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Gagal menyimpan pengajuan tagihan." }
        }
    }

    fun quickUpdateBillingStatus(project: Project, billingId: String, newStatus: BillingStatus) {
        viewModelScope.launch {
            repository.updateBillingStatusQuick(project, billingId, newStatus)
                .onSuccess { _actionMessage.value = "Status tagihan diubah ke ${newStatus.label}." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Gagal mengubah status tagihan." }
        }
    }

    fun deleteBilling(billingId: String) {
        viewModelScope.launch {
            repository.deleteBilling(projectId, billingId)
                .onSuccess { _actionMessage.value = "Pengajuan tagihan dihapus." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Gagal menghapus tagihan." }
        }
    }

    fun createShopdrawing(
        project: Project,
        title: String,
        fileName: String,
        fileType: ShopdrawingFileType,
        localFileUri: String,
        pageCount: Int,
        onCreated: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.createShopdrawing(project, title, fileName, fileType, localFileUri, pageCount)
                .onSuccess { id ->
                    _actionMessage.value = "Shopdrawing '$title' berhasil diunggah."
                    onCreated(id)
                }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Gagal mengunggah shopdrawing." }
        }
    }

    fun saveShopdrawingAnnotations(
        drawingId: String,
        strokes: List<DrawingStroke>,
        textAnnotations: List<DrawingTextAnnotation>
    ) {
        viewModelScope.launch {
            repository.saveShopdrawingAnnotations(projectId, drawingId, strokes, textAnnotations)
                .onSuccess { _actionMessage.value = "Coretan stabilo & teks shopdrawing tersimpan." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Gagal menyimpan anotasi." }
        }
    }

    fun deleteShopdrawing(drawingId: String) {
        viewModelScope.launch {
            repository.deleteShopdrawing(projectId, drawingId)
                .onSuccess { _actionMessage.value = "Shopdrawing dihapus." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Gagal menghapus shopdrawing." }
        }
    }

    fun postComment(project: Project, authorName: String, sessionRole: SessionRole, message: String) {
        val roleTag = when (sessionRole) {
            SessionRole.GUEST -> "TAMU"
            SessionRole.ADMIN -> "ADMIN"
            SessionRole.USER -> "USER"
        }
        viewModelScope.launch {
            repository.postGuestComment(project, authorName, roleTag, message)
                .onSuccess { _actionMessage.value = "Komentar berhasil dikirim." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Gagal mengirim komentar." }
        }
    }

    fun markProjectCommentsRead(comments: List<GuestComment>) {
        viewModelScope.launch {
            repository.markAllProjectCommentsRead(comments)
        }
    }
}
