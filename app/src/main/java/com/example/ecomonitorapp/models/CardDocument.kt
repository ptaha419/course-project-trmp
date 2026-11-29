package com.example.ecomonitorapp.models

import kotlinx.datetime.LocalDateTime

enum class CardDocumentType(val displayName: String) {
    INSPECTION_PROTOCOL("Протокол осмотра"),
    LIQUIDATION_PROTOCOL("Протокол ликвидации")
}

data class CardDocument(
    val id: Long,
    val cardId: Long,
    val type: CardDocumentType,
    val fileName: String,
    val filePath: String, // нужен, чтобы открыть файл из UI
    val createdAt: LocalDateTime,
)