package com.example.ecomonitorapp.data.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "card_document",
    foreignKeys = [
        ForeignKey(
            entity = ViolationCardEntity::class,
            parentColumns = ["id"],
            childColumns = ["card_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("card_id"),
        // один документ каждого типа на карточку
        Index(value = ["card_id", "type"], unique = true)
    ]
)
data class CardDocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long? = null,
    @ColumnInfo(name = "card_id") val cardId: Long,
    @ColumnInfo(name = "type") val type: String, // CardDocumentType.name
    @ColumnInfo(name = "file_name") val fileName: String,
    @ColumnInfo(name = "file_path") val filePath: String,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "uploaded_by") val uploadedBy: Long,
)