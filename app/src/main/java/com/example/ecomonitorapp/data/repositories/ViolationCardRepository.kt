package com.example.ecomonitorapp.data.repositories

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.ecomonitorapp.data.dao.CardDocumentDao
import com.example.ecomonitorapp.data.dao.ReportDao
import com.example.ecomonitorapp.data.dao.ViolationCardDao
import com.example.ecomonitorapp.data.db.DbProvider
import com.example.ecomonitorapp.data.entities.CardDocumentEntity
import com.example.ecomonitorapp.data.entities.ReportEntity
import com.example.ecomonitorapp.data.entities.ViolationCardEntity
import com.example.ecomonitorapp.data.managers.SessionManager
import com.example.ecomonitorapp.data.mappers.toDomain
import com.example.ecomonitorapp.data.mappers.toViolationStatus
import com.example.ecomonitorapp.models.CardDocument
import com.example.ecomonitorapp.models.CardDocumentType
import com.example.ecomonitorapp.models.ReportStatus
import com.example.ecomonitorapp.models.User
import com.example.ecomonitorapp.models.UserRole
import com.example.ecomonitorapp.models.ViolationStatus
import com.example.ecomonitorapp.ui.screens.violationCards.CardWithReportRow
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import java.io.File
import java.io.IOException
import kotlin.time.Clock

class ViolationCardRepository(
    private val context: Context,
    private val reportRepository: ReportRepository,
    private val session: SessionManager)
{
    private val dao: ViolationCardDao = DbProvider.getDatabase(context).violationCardDao()

    private val docDao: CardDocumentDao =
        DbProvider.getDatabase(context).cardDocumentDao()

    suspend fun getViolationCardById(id: Long): ViolationCardEntity? = dao.getById(id)

    val currentUserId: Long?
        get() = session.getCurrentUserIdOrNull()

    suspend fun getCurrentUser(): User? =
        currentUserId?.let { reportRepository.getUserById(it) }

    suspend fun isCurrentUserInspector(): Boolean =
        getCurrentUser()?.role == UserRole.INSPECTOR


    suspend fun updateStatus(cardId: Long, newStatus: ViolationStatus) {
        val card = dao.getById(cardId) ?: return
        if (card.status == ViolationStatus.LIQUIDATED.name) return

        // инспектор записывается только в момент назначения,
        // чтобы дальше по цепочке статусов он не перезаписывался
        val newInspector =
            if (newStatus == ViolationStatus.INSPECTOR_APPOINTED) currentUserId
            else card.inspectedBy

        dao.update(card.copy(status = newStatus.name, inspectedBy = newInspector))
    }

    suspend fun getDocuments(cardId: Long): List<CardDocument> =
        docDao.getForCard(cardId).map { it.toDomain() }

    suspend fun attachDocument(
        cardId: Long,
        type: CardDocumentType,
        uri: Uri,
    ): Result<CardDocument> {
        val card = dao.getById(cardId)
            ?: return Result.failure(IllegalStateException("Карточка не найдена"))
        val status = card.status.toViolationStatus()

        // прикреплять может только инспектор и только до «Ликвидировано»
        if (!isCurrentUserInspector()) {
            return Result.failure(SecurityException("Прикреплять документы может только инспектор"))
        }
        if (status == ViolationStatus.LIQUIDATED) {
            return Result.failure(IllegalStateException("Карточка ликвидирована, документы менять нельзя"))
        }
        // какие типы разрешены в каком статусе
        val allowed = when (type) {
            CardDocumentType.INSPECTION_PROTOCOL ->
                status == ViolationStatus.INSPECTOR_APPOINTED ||
                        status == ViolationStatus.LIQUIDATION_PROCESS
            CardDocumentType.LIQUIDATION_PROTOCOL ->
                status == ViolationStatus.LIQUIDATION_PROCESS
        }
        if (!allowed) {
            return Result.failure(IllegalStateException("В текущем статусе этот документ прикрепить нельзя"))
        }

        // копируем файл во внутреннее хранилище — URI пикера жить долго не будет
        val originalName = queryFileName(uri)
        val dir = File(context.filesDir, "card_documents").apply { mkdirs() }
        val target = File(dir, "${cardId}_${type.name}_${System.currentTimeMillis()}_$originalName")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { input.copyTo(it) }
            } ?: return Result.failure(IOException("Не удалось прочитать файл"))
        } catch (e: Exception) {
            target.delete()
            return Result.failure(e)
        }

        // заменяем старый документ этого типа, если он есть
        docDao.getForCardByType(cardId, type.name)?.let { old ->
            File(old.filePath).delete()
            docDao.deleteByType(cardId, type.name)
        }

        val id = docDao.insert(
            CardDocumentEntity(
                cardId = cardId,
                type = type.name,
                fileName = originalName,
                filePath = target.absolutePath,
                uploadedBy = currentUserId ?: 0L,
            )
        )
        return Result.success(
            CardDocument(
                id = id, cardId = cardId, type = type, fileName = originalName,
                filePath = target.absolutePath,
                createdAt = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()),
            )
        )
    }

    private fun queryFileName(uri: Uri): String =
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
        }?.ifBlank { null } ?: "документ_${System.currentTimeMillis()}"
}