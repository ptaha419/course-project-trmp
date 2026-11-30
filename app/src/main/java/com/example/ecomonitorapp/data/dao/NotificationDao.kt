package com.example.ecomonitorapp.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.example.ecomonitorapp.data.entities.NotificationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationDao {

    @Query("SELECT * FROM notification WHERE recipient_id = :userId ORDER BY created_at DESC")
    fun getForUser(userId: Long): Flow<List<NotificationEntity>>

    @Query("SELECT COUNT(*) FROM notification WHERE recipient_id = :userId AND is_read = 0")
    fun getUnreadCount(userId: Long): Flow<Int>

    @Insert
    suspend fun insert(notification: NotificationEntity): Long

    @Query("UPDATE notification SET is_read = 1 WHERE id = :id")
    suspend fun markAsRead(id: Long)

    @Query("UPDATE notification SET is_read = 1 WHERE recipient_id = :userId")
    suspend fun markAllAsRead(userId: Long)

    // для рассылки всем инспекторам
    @Query("SELECT id FROM user WHERE role = :role")
    suspend fun getUserIdsByRole(role: String): List<Long>
}