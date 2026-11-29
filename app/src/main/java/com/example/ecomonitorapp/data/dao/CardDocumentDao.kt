package com.example.ecomonitorapp.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.ecomonitorapp.data.entities.CardDocumentEntity

@Dao
interface CardDocumentDao {
    @Query("SELECT * FROM card_document WHERE card_id = :cardId ORDER BY created_at")
    suspend fun getForCard(cardId: Long): List<CardDocumentEntity>

    @Query("SELECT * FROM card_document WHERE card_id = :cardId AND type = :type LIMIT 1")
    suspend fun getForCardByType(cardId: Long, type: String): CardDocumentEntity?

    @Insert
    suspend fun insert(doc: CardDocumentEntity): Long

    @Query("DELETE FROM card_document WHERE card_id = :cardId AND type = :type")
    suspend fun deleteByType(cardId: Long, type: String)
}