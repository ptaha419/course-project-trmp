package com.example.ecomonitorapp.ui.viewmodels.reports

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ecomonitorapp.data.managers.GeoLoc
import com.example.ecomonitorapp.data.managers.SessionManager
import com.example.ecomonitorapp.data.mappers.toPriority
import com.example.ecomonitorapp.data.repositories.NotificationRepository
import com.example.ecomonitorapp.data.repositories.ReportRepository
import com.example.ecomonitorapp.models.NotificationType
import com.example.ecomonitorapp.models.Report
import com.example.ecomonitorapp.models.ReportFeedback
import com.example.ecomonitorapp.models.ReportPriority
import com.example.ecomonitorapp.models.ReportStatus
import com.example.ecomonitorapp.models.UserRole
import com.example.ecomonitorapp.models.ViolationType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// режим выбора точки
enum class LocationPickerMode { Hidden, Choosing, PickingOnMap }

sealed interface ReportState {
    data object Idle : ReportState
    data object Loading : ReportState
    data object DraftSaved : ReportState
    data object Rejected: ReportState
    data object ViolationCardCreated: ReportState
    data class Success(val report: Report) : ReportState
    data class Error(val message: String) : ReportState
}

data class ReportFormState(
    val violationType: ViolationType = ViolationType.NOT_SELECTED,
    val description: String = "",
    val geoLoc: GeoLoc? = null,
    val city: String = "",
    val photo: String? = null,
    val status: ReportStatus = ReportStatus.DRAFT
) {
    val isDescriptionValid: Boolean
        get() = description.trim().length >= 10

    val canSubmit: Boolean
        get() = violationType != ViolationType.NOT_SELECTED &&
                isDescriptionValid &&
                geoLoc != null
}

class ReportViewModel(
    private val repository: ReportRepository,
    private val notificationRepository: NotificationRepository
) : ViewModel() {
    private val _stateFlow = MutableStateFlow<ReportState>(ReportState.Idle)
    val stateFlow: StateFlow<ReportState> = _stateFlow.asStateFlow()

    private val _formFlow = MutableStateFlow(ReportFormState())
    val formFlow: StateFlow<ReportFormState> = _formFlow.asStateFlow()

    private val _pickerMode = MutableStateFlow(LocationPickerMode.Hidden)
    val pickerMode: StateFlow<LocationPickerMode> = _pickerMode.asStateFlow()

    // флаг для просмотра обращения
    private val _viewOnly = MutableStateFlow(false)
    val viewOnly: StateFlow<Boolean> = _viewOnly.asStateFlow()

    private val editingDraftId = MutableStateFlow<Long?>(null)

    // флаг для сохранения обращения в черновик
    private val _draftSaved = MutableStateFlow(false)
    val draftSaved = _draftSaved.asStateFlow()

    // флаг для изменения черновика
    private val _isEditingDraft = MutableStateFlow(false)
    val isEditingDraft: StateFlow<Boolean> = _isEditingDraft.asStateFlow()

    private val viewingReportId = MutableStateFlow<Long?>(null)
    val loadedReport = MutableStateFlow<Report?>(null)

    private val _existingCardId = MutableStateFlow<Long?>(null)
    val existingCardId = _existingCardId.asStateFlow()

    private val _isModerator = MutableStateFlow(false)
    val isModerator: StateFlow<Boolean> = _isModerator.asStateFlow()

    private val _creatorName = MutableStateFlow<String?>(null)
    val creatorName: StateFlow<String?> = _creatorName.asStateFlow()

    private val _rating = MutableStateFlow(0)
    val rating: StateFlow<Int> = _rating.asStateFlow()

    private val _feedbackText = MutableStateFlow("")
    val feedbackText: StateFlow<String> = _feedbackText.asStateFlow()

    private val _feedbackSaved = MutableStateFlow(false)
    val feedbackSaved: StateFlow<Boolean> = _feedbackSaved.asStateFlow()

    private val _isReportAuthor = MutableStateFlow(false)
    val isReportAuthor: StateFlow<Boolean> = _isReportAuthor.asStateFlow()

    private val _savedFeedback = MutableStateFlow<ReportFeedback?>(null)
    val savedFeedback: StateFlow<ReportFeedback?> = _savedFeedback.asStateFlow()

    fun onViolationTypeChange(raw: String?) {
        _formFlow.update { it.copy(violationType = parseViolationType(raw)) }
    }

    fun onDescriptionChange(value: String) {
        _formFlow.update { it.copy(description = value) }
    }

    fun onGeoLocChange(value: GeoLoc?) {
        _formFlow.update { it.copy(geoLoc = value) }
    }

    fun onCityChange(value: String) {
        _formFlow.update { it.copy(city = value) }
    }

    fun onPhotoChange(uri: String?) {
        _formFlow.update { it.copy(photo = uri) }
    }

    fun onRatingChange(value: Int) {
        if (!_feedbackSaved.value) _rating.value = value
    }

    fun onFeedbackTextChange(value: String) {
        if (!_feedbackSaved.value) _feedbackText.value = value
    }

    fun showLocationPicker() { _pickerMode.value = LocationPickerMode.Choosing }
    fun dismissLocationPicker() { _pickerMode.value = LocationPickerMode.Hidden }
    fun startMapPick() { _pickerMode.value = LocationPickerMode.PickingOnMap }

    fun confirmPickedPoint(point: GeoLoc) {
        _formFlow.update { it.copy(geoLoc = point) }
        _pickerMode.value = LocationPickerMode.Hidden
    }

    fun loadReport(id: Long) = viewModelScope.launch {
        _isModerator.value = repository.getCurrentUserRole() == UserRole.MODERATOR
        val report = repository.getReportById(id) ?: return@launch
        _viewOnly.value = true
        editingDraftId.value = null
        _isEditingDraft.value = false
        viewingReportId.value = id
        loadedReport.value = report
        _creatorName.value = repository.getCreatorName(id)
        _isReportAuthor.value = report.reportedBy == repository.getCurrentUserId()
        onViolationTypeChange(report.violationType.name)
        onDescriptionChange(report.description)
        report.geoLoc?.let { geo -> onGeoLocChange(geo) }
        onPhotoChange(report.photo)
        _existingCardId.value = repository.getCardByReportId(id)?.id
        loadFeedback(id)
    }

    fun reset() {
        _isModerator.value = false
        _viewOnly.value = false
        editingDraftId.value = null
        _isEditingDraft.value = false
        viewingReportId.value = null
        loadedReport.value = null
        _formFlow.value = ReportFormState(city = _formFlow.value.city)
        _stateFlow.value = ReportState.Idle
        _existingCardId.value = null
        _pickerMode.value = LocationPickerMode.Hidden // сбрасываем пикер
        _isReportAuthor.value = false
        _savedFeedback.value = null
    }

    fun rejectReport(onSuccess: () -> Unit = {}) = viewModelScope.launch {
        val id = viewingReportId.value ?: return@launch
        _stateFlow.value = ReportState.Loading
        _stateFlow.value = if (repository.rejectReport(id)) {
            notificationRepository.notifyReportStatusChanged(id, ReportStatus.REJECTED)
            onSuccess()
            ReportState.Rejected
        } else {
            ReportState.Error("Не удалось отклонить обращение")
        }
    }

    fun createViolationCard(onSuccess: () -> Unit = {}) = viewModelScope.launch {
        if (repository.getCurrentUserRole() != UserRole.MODERATOR) {
            _stateFlow.value = ReportState.Error("Создание карточек доступно только модераторам")
            return@launch
        }

        val id = viewingReportId.value ?: return@launch
        val userId = repository.getCurrentUserId()
        if (userId == null) {
            _stateFlow.value = ReportState.Error("Пользователь не авторизован")
            return@launch
        }

        _stateFlow.value = ReportState.Loading
        val createdId = repository.createViolationCard(id, userId)
        _stateFlow.value = if (createdId != null) {
            _existingCardId.value = createdId
            onSuccess()
            ReportState.ViolationCardCreated
        } else {
            ReportState.Error("Не удалось создать карточку нарушения")
        }
    }

    fun saveDraft() = viewModelScope.launch {
        val form = _formFlow.value
        val newId = repository.upsertDraft(
            id = editingDraftId.value,
            violationType = form.violationType,
            description = form.description,
            geoLoc = form.geoLoc,
            photo = form.photo,
            reportPriority = form.violationType.toPriority()
        )
        if (editingDraftId.value == null && newId != null) {
            editingDraftId.value = newId
        }
        _stateFlow.value = ReportState.DraftSaved
        _draftSaved.value = true
    }

    fun loadDraft(id: Long) = viewModelScope.launch {
        val draft = repository.getDraftById(id) ?: return@launch
        editingDraftId.value = draft.id
        _isEditingDraft.value = true
        onViolationTypeChange(draft.violationType)
        onDescriptionChange(draft.description)
        val lat = draft.latitude
        val lng = draft.longitude
        if (lat != null && lng != null) onGeoLocChange(GeoLoc(lat, lng))
        onPhotoChange(draft.photo)
    }

    // удаление черновика
    fun deleteDraft(onDeleted: () -> Unit = {}) = viewModelScope.launch {
        val id = editingDraftId.value ?: return@launch
        _stateFlow.value = ReportState.Loading
        val ok = repository.deleteReportById(id)
        _stateFlow.value = if (ok) {
            editingDraftId.value = null
            _isEditingDraft.value = false
            onDeleted()
            ReportState.Idle
        } else {
            ReportState.Error("Не удалось удалить черновик")
        }
    }

    fun submit(onSuccess: () -> Unit = {}) {
        val form = _formFlow.value
        if (!form.canSubmit) return

        viewModelScope.launch {
            _stateFlow.value = ReportState.Loading
            val geo = form.geoLoc
            if (geo == null) {
                _stateFlow.value = ReportState.Error("Укажите местоположение")
                return@launch
            }

            val created = repository.createReport(
                violationType = form.violationType,
                description = form.description.trim(),
                geoLoc = geo,
                photo = form.photo,
                reportPriority = form.violationType.toPriority()
            )

            _stateFlow.value = if (created != null) {
                editingDraftId.value?.let { repository.deleteReportById(it) }
                editingDraftId.value = null
                notificationRepository.notify(
                    sendTo = created.reportedBy, // тот, кто отправил обращение
                    type = NotificationType.REPORT_CREATED,
                    title = "Обращение отправлено",
                    message = "Ваше обращение «${created.violationType.displayName}» отправлено на рассмотрение.",
                    link = "report?reportId=${created.id}"
                )
                onSuccess()
                ReportState.Success(created)
            } else {
                ReportState.Error("Не удалось создать обращение!")
            }
        }
    }

    fun resetDraftSaved() {
        _draftSaved.value = false
    }

    // подгрузка существующего отзыва при открытии обращения
    private fun loadFeedback(reportId: Long) = viewModelScope.launch {
        _savedFeedback.value = null
        _feedbackSaved.value = false
        _rating.value = 0
        _feedbackText.value = ""
        val fb = repository.getFeedbackByReportId(reportId) ?: return@launch
        _savedFeedback.value = ReportFeedback(
            id = fb.id, reportId = fb.reportId,
            rating = fb.rating, comment = fb.comment, createdAt = fb.createdAt,
        )
        _rating.value = fb.rating
        _feedbackText.value = fb.comment.orEmpty()
        _feedbackSaved.value = true
    }

    fun saveFeedback() = viewModelScope.launch {
        val reportId = viewingReportId.value ?: return@launch
        val ratingValue = _rating.value
        if (ratingValue !in 1..5 || _feedbackSaved.value) return@launch

        val ok = repository.saveFeedback(reportId, ratingValue, _feedbackText.value)
        if (!ok) return@launch

        _feedbackSaved.value = true

        // уведомление ответственным
        val card = repository.getCardByReportId(reportId) ?: return@launch
        val stars = "★".repeat(ratingValue) + "☆".repeat(5 - ratingValue)
        val message = "Получен новый отзыв на обращение № $reportId: оценка $ratingValue/5 ($stars)." +
                if (_feedbackText.value.isNotBlank()) " Комментарий: «${_feedbackText.value}»" else ""

        notificationRepository.notify(
            sendTo = card.verifiedBy,
            type = NotificationType.REPORT_FEEDBACK,
            title = "Новая оценка выполненного обращения",
            message = message,
            link = "report?reportId=$reportId"
        )
        card.inspectedBy?.let { inspectorId ->
            notificationRepository.notify(
                sendTo = inspectorId,
                type = NotificationType.REPORT_FEEDBACK,
                title = "Новая оценка выполненного обращения",
                message = message,
                link = "report?reportId=$reportId"
            )
        }
    }

    companion object {
        fun factory(context: Context) = viewModelFactory {
            initializer {
                val reportRepository = ReportRepository(context, SessionManager(context))
                ReportViewModel(
                    repository = reportRepository,
                    notificationRepository = NotificationRepository(context, reportRepository)
                )
            }
        }
    }
}

private fun parseViolationType(raw: String?): ViolationType =
    runCatching {
        ViolationType.valueOf(raw ?: return ViolationType.NOT_SELECTED)
    }.getOrDefault(ViolationType.NOT_SELECTED)

private fun parseReportPriority(raw: String?): ReportPriority =
    runCatching {
        ReportPriority.valueOf(raw ?: return ReportPriority.NOT_SELECTED)
    }.getOrDefault(ReportPriority.NOT_SELECTED)