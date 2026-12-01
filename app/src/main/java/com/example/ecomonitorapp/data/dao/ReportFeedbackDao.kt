package com.example.ecomonitorapp.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.ecomonitorapp.data.entities.ReportFeedbackEntity

@Dao
interface ReportFeedbackDao {
    @Insert
    suspend fun insert(feedback: ReportFeedbackEntity): Long

    @Query("SELECT * FROM report_feedback WHERE report_id = :reportId")
    suspend fun getByReportId(reportId: Long): ReportFeedbackEntity?
}