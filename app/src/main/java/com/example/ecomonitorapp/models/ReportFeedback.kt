package com.example.ecomonitorapp.models

data class ReportFeedback(
    val id: Long? = null,
    val reportId: Long,
    val rating: Int,
    val comment: String?,
    val createdAt: Long
)