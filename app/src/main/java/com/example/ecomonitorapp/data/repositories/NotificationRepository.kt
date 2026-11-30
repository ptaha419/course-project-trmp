package com.example.ecomonitorapp.data.repositories

import android.content.Context
import com.example.ecomonitorapp.data.dao.NotificationDao
import com.example.ecomonitorapp.data.dao.ReportDao
import com.example.ecomonitorapp.data.db.AppDatabase
import com.example.ecomonitorapp.data.db.DbProvider
import com.example.ecomonitorapp.data.entities.NotificationEntity
import com.example.ecomonitorapp.data.managers.SessionManager
import com.example.ecomonitorapp.data.mappers.toDomain
import com.example.ecomonitorapp.models.Notification
import com.example.ecomonitorapp.models.NotificationType
import com.example.ecomonitorapp.models.ReportStatus
import com.example.ecomonitorapp.models.UserRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.ZoneId
import kotlin.time.Instant
import java.time.format.DateTimeFormatter

class NotificationRepository(
    context: Context,
    private val reportRepository: ReportRepository
) {
    private val dao: NotificationDao = DbProvider.getDatabase(context).notificationDao()
    private val session = SessionManager(context)

    suspend fun notify(
        sendTo: Long,
        type: NotificationType,
        title: String,
        message: String,
        link: String? = null
    ) {
        dao.insert(
            NotificationEntity(
                sendTo = sendTo,
                type = type.name,
                title = title,
                message = message,
                link = link
            )
        )
    }

    suspend fun notifyRole(
        role: UserRole,
        type: NotificationType,
        title: String,
        message: String,
        link: String? = null
    ) {
        dao.getUserIdsByRole(role.name).forEach {
            notify(it, type, title, message, link)
        }
    }

    suspend fun notifyReportStatusChanged(reportId: Long, newStatus: ReportStatus) {
        val report = reportRepository.getReportById(reportId) ?: return
        notify(
            sendTo = report.reportedBy,
            type = NotificationType.REPORT_STATUS_CHANGED,
            title = "Статус обращения изменён",
            message = "Статус обращения №$reportId изменён на «${newStatus.displayName}».",
            link = "report?reportId=$reportId"
        )
    }

    fun getNotifications(userId: Long): Flow<List<Notification>> =
        dao.getForUser(userId).map { list -> list.map { it.toDomain() } }

    fun getUnreadCount(userId: Long): Flow<Int> = dao.getUnreadCount(userId)

    fun getCurrentUserId(): Long? = session.getCurrentUserIdOrNull()

    suspend fun markAsRead(id: Long) = dao.markAsRead(id)
    suspend fun markAllAsRead(userId: Long) = dao.markAllAsRead(userId)
}