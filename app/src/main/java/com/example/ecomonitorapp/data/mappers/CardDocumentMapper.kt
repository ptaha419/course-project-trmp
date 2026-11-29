package com.example.ecomonitorapp.data.mappers

import com.example.ecomonitorapp.data.entities.CardDocumentEntity
import com.example.ecomonitorapp.models.CardDocument
import com.example.ecomonitorapp.models.CardDocumentType
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

fun CardDocumentEntity.toDomain() = CardDocument(
    id = id ?: 0L,
    cardId = cardId,
    type = runCatching { CardDocumentType.valueOf(type) }
        .getOrDefault(CardDocumentType.INSPECTION_PROTOCOL),
    fileName = fileName,
    filePath = filePath,
    createdAt = Instant.fromEpochMilliseconds(createdAt)
        .toLocalDateTime(TimeZone.currentSystemDefault()),
)