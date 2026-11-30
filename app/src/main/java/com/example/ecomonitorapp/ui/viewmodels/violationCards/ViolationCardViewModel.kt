package com.example.ecomonitorapp.ui.viewmodels.violationCards

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ecomonitorapp.data.managers.SessionManager
import com.example.ecomonitorapp.data.repositories.NotificationRepository
import com.example.ecomonitorapp.data.repositories.ReportRepository
import com.example.ecomonitorapp.data.repositories.ViolationCardRepository
import com.example.ecomonitorapp.models.CardDocument
import com.example.ecomonitorapp.models.CardDocumentType
import com.example.ecomonitorapp.models.NotificationType
import com.example.ecomonitorapp.models.Report
import com.example.ecomonitorapp.models.ReportStatus
import com.example.ecomonitorapp.models.User
import com.example.ecomonitorapp.models.UserRole
import com.example.ecomonitorapp.models.ViolationCard
import com.example.ecomonitorapp.models.ViolationStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class CardWithReport(
    val card: ViolationCard,
    val report: Report,
    val verifiedBy: User?,
    val inspectedBy: User? = null,
)

sealed interface ViolationCardState {
    data object Idle : ViolationCardState
    data object Loading : ViolationCardState
    data class Success(val data: CardWithReport) : ViolationCardState
    data object Error : ViolationCardState
}

class ViolationCardViewModel(
    private val reportRepository: ReportRepository,
    private val cardRepository: ViolationCardRepository,
    private val notificationRepository: NotificationRepository
) : ViewModel() {
    private val _stateFlow = MutableStateFlow<ViolationCardState>(ViolationCardState.Idle)
    val stateFlow: StateFlow<ViolationCardState> = _stateFlow.asStateFlow()

    private val _isInspector = MutableStateFlow(false)
    val isInspector: StateFlow<Boolean> = _isInspector.asStateFlow()

    private val _documents = MutableStateFlow<List<CardDocument>>(emptyList())
    val documents: StateFlow<List<CardDocument>> = _documents.asStateFlow()

    private val _attachError = MutableStateFlow<String?>(null)
    val attachError: StateFlow<String?> = _attachError.asStateFlow()

    fun loadCard(id: Long) = viewModelScope.launch {
        _stateFlow.value = ViolationCardState.Loading
        _isInspector.value = cardRepository.isCurrentUserInspector()
        _documents.value = cardRepository.getDocuments(id)

        val card = reportRepository.getViolationCardById(id)
        _stateFlow.value = if (card != null) {
            val report = reportRepository.getReportById(card.report)
            if (report != null) {
                val moderator = reportRepository.getUserById(card.verifiedBy)
                val inspector = card.inspectedBy?.let { reportRepository.getUserById(it) }
                ViolationCardState.Success(CardWithReport(card, report, moderator, inspector))
            } else {
                ViolationCardState.Error
            }
        } else ViolationCardState.Error
    }

    fun attachDocument(cardId: Long, type: CardDocumentType, uri: Uri) = viewModelScope.launch {
        _attachError.value = null
        cardRepository.attachDocument(cardId, type, uri)
            .fold(
                onSuccess = { docs ->
                    _documents.value = _documents.value
                        .filterNot { it.type == docs.type } + docs

                    val card = reportRepository.getViolationCardById(cardId)
                    if (card != null) {
                        notificationRepository.notify(
                            sendTo = card.verifiedBy,
                            type = NotificationType.CARD_DOCUMENT_ATTACHED,
                            title = "К карточке прикреплён документ",
                            message = "К карточке №$cardId прикреплён новый документ.",
                            link = "violationCard/$cardId"
                        )
                    }
                },
                onFailure = { e -> _attachError.value = e.message }
            )
    }

    fun reset() {
        _stateFlow.value = ViolationCardState.Idle
    }

    // кнопка отправки инспектору — только из статуса «На рассмотрении»
    fun sendToInspector(cardId: Long) = viewModelScope.launch {
        val current = _stateFlow.value
        if (current is ViolationCardState.Success &&
            current.data.card.status == ViolationStatus.UNDER_CONSIDERATION
        ) {
            cardRepository.updateStatus(cardId, ViolationStatus.SENT_TO_INSPECTOR)
            loadCard(cardId)
            notificationRepository.notify(
                sendTo = current.data.card.verifiedBy,
                type = NotificationType.CARD_STATUS_CHANGED,
                title = "Карточка нарушения обновлена",
                message = "Статус карточки №$cardId изменён на «Отправлено инспектору».",
                link = "violationCard/$cardId"
            )
            notificationRepository.notifyRole(
                role = UserRole.INSPECTOR,
                type = NotificationType.CARD_SENT_TO_INSPECTOR,
                title = "Новая карточка нарушения",
                message = "Карточка №$cardId («${current.data.report.violationType.displayName}») отправлена инспектору.",
                link = "violationCard/$cardId"
            )
        }
    }

    // статусы INSPECTOR_APPOINTED / LIQUIDATION_PROCESS / LIQUIDATED выставляет ТОЛЬКО инспектор
    fun updateStatus(cardId: Long, newStatus: ViolationStatus) = viewModelScope.launch {
        val current = _stateFlow.value
        if (current !is ViolationCardState.Success) return@launch
        val card = current.data.card
        if (current.data.card.status == ViolationStatus.LIQUIDATED) return@launch

        // назначать инспектора / вести ликвидацию может только инспектор
        if (!_isInspector.value) return@launch

        cardRepository.updateStatus(cardId, newStatus)
        notificationRepository.notify(
            sendTo = card.verifiedBy,
            type = NotificationType.CARD_STATUS_CHANGED,
            title = "Карточка нарушения обновлена",
            message = "Статус карточки №$cardId изменён на «${newStatus.displayName}».",
            link = "violationCard/$cardId"
        )
        if (newStatus == ViolationStatus.LIQUIDATED) {
            reportRepository.updateReportStatus(card.report, ReportStatus.DONE)
            notificationRepository.notifyReportStatusChanged(card.report, ReportStatus.DONE)
        }
        loadCard(cardId)
    }

    companion object {
        fun factory(context: Context) = viewModelFactory {
            initializer {
                val session = SessionManager(context)
                val reportRepo = ReportRepository(context, session)
                ViolationCardViewModel(
                    reportRepo,
                    ViolationCardRepository(context, reportRepo, session),
                    NotificationRepository(context, reportRepo)
                )
            }
        }
    }
}