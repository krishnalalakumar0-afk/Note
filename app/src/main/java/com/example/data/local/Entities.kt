package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "notebooks")
data class NotebookEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val colorHex: String = "#2B4C7E",
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "sections",
    foreignKeys = [
        ForeignKey(
            entity = NotebookEntity::class,
            parentColumns = ["id"],
            childColumns = ["notebookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("notebookId")]
)
data class SectionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val notebookId: String,
    val title: String,
    val colorHex: String = "#D96B43",
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "pages",
    foreignKeys = [
        ForeignKey(
            entity = SectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sectionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("sectionId"), Index("lastOpenedAt")]
)
data class PageEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val sectionId: String,
    val title: String = "Untitled Page",
    val sortOrder: Int = 0,
    val orientation: String = "PORTRAIT",
    val template: String = "RULED",
    val paperColorHex: String = "#FFFFFF",
    val marginMm: Float = 15f,
    val showBorder: Boolean = false,
    val showPageNumber: Boolean = true,
    val isFavorite: Boolean = false,
    val tagsCsv: String = "",
    val strokesJson: String = "[]",
    val elementsJson: String = "[]",
    val plainTextCache: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long = System.currentTimeMillis()
)

data class PageSearchResult(
    val pageId: String,
    val pageTitle: String,
    val sectionId: String,
    val sectionTitle: String,
    val notebookId: String,
    val notebookTitle: String,
    val notebookColorHex: String,
    val plainTextCache: String,
    val tagsCsv: String,
    val isFavorite: Boolean,
    val updatedAt: Long,
    val lastOpenedAt: Long
)
