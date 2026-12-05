package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NotebookDao {
    @Query("SELECT * FROM notebooks ORDER BY sortOrder ASC, createdAt ASC")
    fun observeNotebooks(): Flow<List<NotebookEntity>>

    @Query("SELECT * FROM notebooks ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getAllNotebooksSync(): List<NotebookEntity>

    @Query("SELECT * FROM notebooks WHERE id = :notebookId")
    suspend fun getNotebookById(notebookId: String): NotebookEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotebook(notebook: NotebookEntity)

    @Update
    suspend fun updateNotebook(notebook: NotebookEntity)

    @Query("DELETE FROM notebooks WHERE id = :notebookId")
    suspend fun deleteNotebook(notebookId: String)

    // Sections
    @Query("SELECT * FROM sections WHERE notebookId = :notebookId ORDER BY sortOrder ASC, createdAt ASC")
    fun observeSections(notebookId: String): Flow<List<SectionEntity>>

    @Query("SELECT * FROM sections ORDER BY sortOrder ASC, createdAt ASC")
    fun observeAllSections(): Flow<List<SectionEntity>>

    @Query("SELECT * FROM sections WHERE notebookId = :notebookId ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getSectionsForNotebookSync(notebookId: String): List<SectionEntity>

    @Query("SELECT * FROM sections WHERE id = :sectionId")
    suspend fun getSectionById(sectionId: String): SectionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSection(section: SectionEntity)

    @Update
    suspend fun updateSection(section: SectionEntity)

    @Query("DELETE FROM sections WHERE id = :sectionId")
    suspend fun deleteSection(sectionId: String)

    // Pages
    @Query("SELECT * FROM pages WHERE sectionId = :sectionId ORDER BY sortOrder ASC, createdAt ASC")
    fun observePages(sectionId: String): Flow<List<PageEntity>>

    @Query("SELECT * FROM pages WHERE sectionId = :sectionId ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getPagesForSectionSync(sectionId: String): List<PageEntity>

    @Query(
        """
        SELECT p.* FROM pages p
        INNER JOIN sections s ON p.sectionId = s.id
        WHERE s.notebookId = :notebookId
        ORDER BY s.sortOrder ASC, p.sortOrder ASC, p.createdAt ASC
        """
    )
    suspend fun getPagesForNotebookSync(notebookId: String): List<PageEntity>

    @Query("SELECT * FROM pages WHERE id = :pageId")
    fun observePage(pageId: String): Flow<PageEntity?>

    @Query("SELECT * FROM pages WHERE id = :pageId")
    suspend fun getPageById(pageId: String): PageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPage(page: PageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPages(pages: List<PageEntity>)

    @Update
    suspend fun updatePage(page: PageEntity)

    @Query("DELETE FROM pages WHERE id = :pageId")
    suspend fun deletePage(pageId: String)

    @Query("UPDATE pages SET lastOpenedAt = :timestamp WHERE id = :pageId")
    suspend fun touchLastOpened(pageId: String, timestamp: Long)

    @Query(
        """
        UPDATE pages
        SET strokesJson = :strokesJson,
            elementsJson = :elementsJson,
            plainTextCache = :plainTextCache,
            updatedAt = :updatedAt
        WHERE id = :pageId
        """
    )
    suspend fun updatePageContent(
        pageId: String,
        strokesJson: String,
        elementsJson: String,
        plainTextCache: String,
        updatedAt: Long
    )

    @Query(
        """
        SELECT p.id AS pageId,
               p.title AS pageTitle,
               s.id AS sectionId,
               s.title AS sectionTitle,
               n.id AS notebookId,
               n.title AS notebookTitle,
               n.colorHex AS notebookColorHex,
               p.plainTextCache AS plainTextCache,
               p.tagsCsv AS tagsCsv,
               p.isFavorite AS isFavorite,
               p.updatedAt AS updatedAt,
               p.lastOpenedAt AS lastOpenedAt
        FROM pages p
        INNER JOIN sections s ON p.sectionId = s.id
        INNER JOIN notebooks n ON s.notebookId = n.id
        WHERE p.title LIKE '%' || :query || '%'
           OR p.plainTextCache LIKE '%' || :query || '%'
           OR p.tagsCsv LIKE '%' || :query || '%'
           OR s.title LIKE '%' || :query || '%'
           OR n.title LIKE '%' || :query || '%'
        ORDER BY p.updatedAt DESC
        """
    )
    fun searchPages(query: String): Flow<List<PageSearchResult>>

    @Query(
        """
        SELECT p.id AS pageId,
               p.title AS pageTitle,
               s.id AS sectionId,
               s.title AS sectionTitle,
               n.id AS notebookId,
               n.title AS notebookTitle,
               n.colorHex AS notebookColorHex,
               p.plainTextCache AS plainTextCache,
               p.tagsCsv AS tagsCsv,
               p.isFavorite AS isFavorite,
               p.updatedAt AS updatedAt,
               p.lastOpenedAt AS lastOpenedAt
        FROM pages p
        INNER JOIN sections s ON p.sectionId = s.id
        INNER JOIN notebooks n ON s.notebookId = n.id
        ORDER BY p.lastOpenedAt DESC
        LIMIT :limit
        """
    )
    fun observeRecentPages(limit: Int = 20): Flow<List<PageSearchResult>>

    @Query(
        """
        SELECT p.id AS pageId,
               p.title AS pageTitle,
               s.id AS sectionId,
               s.title AS sectionTitle,
               n.id AS notebookId,
               n.title AS notebookTitle,
               n.colorHex AS notebookColorHex,
               p.plainTextCache AS plainTextCache,
               p.tagsCsv AS tagsCsv,
               p.isFavorite AS isFavorite,
               p.updatedAt AS updatedAt,
               p.lastOpenedAt AS lastOpenedAt
        FROM pages p
        INNER JOIN sections s ON p.sectionId = s.id
        INNER JOIN notebooks n ON s.notebookId = n.id
        WHERE p.isFavorite = 1
        ORDER BY p.updatedAt DESC
        """
    )
    fun observeFavoritePages(): Flow<List<PageSearchResult>>

    @Query("SELECT COUNT(*) FROM notebooks")
    suspend fun countNotebooks(): Int
}
