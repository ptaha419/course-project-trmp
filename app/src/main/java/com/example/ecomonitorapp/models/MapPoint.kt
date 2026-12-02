package com.example.ecomonitorapp.models

data class MapPoint(
    val reportId: Long,
    val latitude: Double,
    val longitude: Double,
    val violationType: ViolationType,
    val reportPriority: ReportPriority,
    val cardId: Long?,
    val cardStatus: ViolationStatus?,
    val reportStatus: ReportStatus?
)