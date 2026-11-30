package com.example.ecomonitorapp.ui.viewmodels.notification

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ecomonitorapp.data.managers.SessionManager
import com.example.ecomonitorapp.data.repositories.NotificationRepository
import com.example.ecomonitorapp.data.repositories.ReportRepository
import com.example.ecomonitorapp.models.Notification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch


sealed interface NotificationState {
    data object Idle : NotificationState
    data class Loaded(val items: List<Notification>, val unreadCount: Int) : NotificationState
    data object Error : NotificationState
}

class NotificationViewModel(
    private val repository: NotificationRepository) : ViewModel() {

    private val _stateFlow = MutableStateFlow<NotificationState>(NotificationState.Idle)
    val stateFlow: StateFlow<NotificationState> = _stateFlow.asStateFlow()

    private val _unreadCount = MutableStateFlow(0)
    val unreadCountFlow: StateFlow<Int> = _unreadCount.asStateFlow()

    fun load() = viewModelScope.launch {
        val userId = repository.getCurrentUserId()
        if (userId == null) {
            _stateFlow.value = NotificationState.Error
            return@launch
        }
        repository.getNotifications(userId).collect { list ->
            _stateFlow.value = NotificationState.Loaded(list, list.count { !it.isRead })
        }
    }

    fun observeUnread() = viewModelScope.launch {
        repository.getCurrentUserId()?.let {
            repository.getUnreadCount(it).collect { _unreadCount.value = it }
        }
    }

    fun markAsRead(notification: Notification) = viewModelScope.launch {
        repository.markAsRead(notification.id)
    }

    fun markAllAsRead() = viewModelScope.launch {
        repository.getCurrentUserId()?.let { repository.markAllAsRead(it) }
    }

    companion object {
        fun factory(context: Context) = viewModelFactory {
            initializer {
                NotificationViewModel(NotificationRepository(context,
                    ReportRepository(context, SessionManager(context))
                ))
            }
        }
    }
}