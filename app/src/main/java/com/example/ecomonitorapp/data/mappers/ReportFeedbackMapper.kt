package com.example.ecomonitorapp.data.mappers

import com.example.ecomonitorapp.data.entities.ReportFeedbackEntity
import com.example.ecomonitorapp.models.ReportFeedback

fun ReportFeedbackEntity.toDomain() = ReportFeedback(
    id = id,
    reportId = reportId,
    rating = rating,
    comment = comment,
    createdAt = createdAt
)

fun ReportFeedback.toEntity() = ReportFeedbackEntity(
    id = id,
    reportId = reportId,
    rating = rating,
    comment = comment ?: "",
    createdAt = createdAt
)