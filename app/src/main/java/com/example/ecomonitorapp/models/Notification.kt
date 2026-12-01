package com.example.ecomonitorapp.models

import androidx.room.ColumnInfo
import androidx.room.PrimaryKey
import kotlinx.datetime.LocalDateTime

enum class NotificationType(val displayName: String) {
    WELCOME("Добро пожаловать"),
    REPORT_CREATED("Обращение отправлено"),
    REPORT_STATUS_CHANGED("Изменение статуса обращения"),
    CARD_STATUS_CHANGED("Изменение карточки нарушения"),
    CARD_DOCUMENT_ATTACHED("К карточке прикреплён документ"),
    CARD_SENT_TO_INSPECTOR("Новая карточка для инспектора"),
    REPORT_FEEDBACK("Оценка устранения нарушения")
}

data class Notification(
    val id: Long,
    val type: NotificationType,
    val title: String,
    val message: String,
    val link: String?,
    val isRead: Boolean,
    val createdAt: Long
)