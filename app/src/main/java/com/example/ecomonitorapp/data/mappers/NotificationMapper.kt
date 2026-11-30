package com.example.ecomonitorapp.data.mappers

import com.example.ecomonitorapp.data.entities.NotificationEntity
import com.example.ecomonitorapp.models.Notification
import com.example.ecomonitorapp.models.NotificationType

fun NotificationEntity.toDomain() = Notification(
    id = id ?: 0L,
    type = runCatching { NotificationType.valueOf(type) }
        .getOrDefault(NotificationType.REPORT_CREATED),
    title = title,
    message = message,
    link = link,
    isRead = isRead,
    createdAt = createdAt
)