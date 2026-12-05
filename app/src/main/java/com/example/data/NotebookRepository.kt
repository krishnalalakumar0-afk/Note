package com.example.data

import com.example.data.local.NotebookDao
import com.example.data.local.NotebookEntity
import com.example.data.local.PageEntity
import com.example.data.local.PageSearchResult
import com.example.data.local.PreferencesStore
import com.example.data.local.SectionEntity
import com.example.model.PageContentSerializer
import com.example.model.PageContentSnapshot
import com.example.model.PageOrientation
import com.example.model.PaperTemplate
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.NotebookTabColors
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class NotebookRepository(
    private val dao: NotebookDao,
    private val prefs: PreferencesStore
) {
    val notebooks: Flow<List<NotebookEntity>> = dao.observeNotebooks()
    val allSections: Flow<List<SectionEntity>> = dao.observeAllSections()
    val recentPages: Flow<List<PageSearchResult>> = dao.observeRecentPages(20)
    val favoritePages: Flow<List<PageSearchResult>> = dao.observeFavoritePages()
    val themeMode: Flow<AppThemeMode> = prefs.themeMode
    val stylusOnlyMode: Flow<Boolean> = prefs.stylusOnlyMode

    fun observeSections(notebookId: String): Flow<List<SectionEntity>> =
        dao.observeSections(notebookId)

    fun observePages(sectionId: String): Flow<List<PageEntity>> =
        dao.observePages(sectionId)

    fun observePage(pageId: String): Flow<PageEntity?> =
        dao.observePage(pageId)

    fun searchPages(query: String): Flow<List<PageSearchResult>> =
        dao.searchPages(query.trim())

    suspend fun setThemeMode(mode: AppThemeMode) = prefs.setThemeMode(mode)

    suspend fun setStylusOnlyMode(enabled: Boolean) = prefs.setStylusOnlyMode(enabled)

    suspend fun saveLastOpened(notebookId: String, sectionId: String, pageId: String) =
        prefs.saveLastOpened(notebookId, sectionId, pageId)

    suspend fun ensureInitialOrLastOpened(): Triple<String, String, String> {
        val count = dao.countNotebooks()
        if (count == 0) {
            val nbId = UUID.randomUUID().toString()
            val secId = UUID.randomUUID().toString()
            val pageId = UUID.randomUUID().toString()
            val now = System.currentTimeMillis()
            dao.insertNotebook(
                NotebookEntity(
                    id = nbId,
                    title = "My Notebook",
                    colorHex = NotebookTabColors[0],
                    sortOrder = 0,
                    createdAt = now,
                    updatedAt = now
                )
            )
            dao.insertSection(
                SectionEntity(
                    id = secId,
                    notebookId = nbId,
                    title = "Quick Notes",
                    colorHex = NotebookTabColors[1],
                    sortOrder = 0,
                    createdAt = now,
                    updatedAt = now
                )
            )
            dao.insertPage(
                PageEntity(
                    id = pageId,
                    sectionId = secId,
                    title = "Untitled Page 1",
                    sortOrder = 0,
                    orientation = PageOrientation.PORTRAIT.name,
                    template = PaperTemplate.RULED.name,
                    createdAt = now,
                    updatedAt = now,
                    lastOpenedAt = now
                )
            )
            prefs.saveLastOpened(nbId, secId, pageId)
            return Triple(nbId, secId, pageId)
        }

        val (lastNb, lastSec, lastPg) = prefs.getLastOpened()
        if (lastPg != null) {
            val existingPage = dao.getPageById(lastPg)
            if (existingPage != null) {
                val sec = dao.getSectionById(existingPage.sectionId)
                if (sec != null) {
                    return Triple(sec.notebookId, sec.id, existingPage.id)
                }
            }
        }
        val notebooks = dao.getAllNotebooksSync()
        val nb = notebooks.firstOrNull { it.id == lastNb } ?: notebooks.first()
        var sections = dao.getSectionsForNotebookSync(nb.id)
        if (sections.isEmpty()) {
            val secId = createSection(nb.id, "General", NotebookTabColors[1])
            sections = dao.getSectionsForNotebookSync(nb.id)
        }
        val sec = sections.firstOrNull { it.id == lastSec } ?: sections.first()
        var pages = dao.getPagesForSectionSync(sec.id)
        if (pages.isEmpty()) {
            createPage(sec.id, "Page 1")
            pages = dao.getPagesForSectionSync(sec.id)
        }
        val page = pages.first()
        prefs.saveLastOpened(nb.id, sec.id, page.id)
        return Triple(nb.id, sec.id, page.id)
    }

    suspend fun createNotebook(title: String, colorHex: String): Triple<String, String, String> {
        val existing = dao.getAllNotebooksSync()
        val now = System.currentTimeMillis()
        val nbId = UUID.randomUUID().toString()
        val secId = UUID.randomUUID().toString()
        val pageId = UUID.randomUUID().toString()
        dao.insertNotebook(
            NotebookEntity(
                id = nbId,
                title = title.ifBlank { "Untitled Notebook" },
                colorHex = colorHex,
                sortOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1,
                createdAt = now,
                updatedAt = now
            )
        )
        dao.insertSection(
            SectionEntity(
                id = secId,
                notebookId = nbId,
                title = "Section 1",
                colorHex = NotebookTabColors[(existing.size + 1) % NotebookTabColors.size],
                sortOrder = 0,
                createdAt = now,
                updatedAt = now
            )
        )
        dao.insertPage(
            PageEntity(
                id = pageId,
                sectionId = secId,
                title = "Page 1",
                sortOrder = 0,
                createdAt = now,
                updatedAt = now,
                lastOpenedAt = now
            )
        )
        return Triple(nbId, secId, pageId)
    }

    suspend fun renameNotebook(notebookId: String, newTitle: String, colorHex: String? = null) {
        val nb = dao.getNotebookById(notebookId) ?: return
        dao.updateNotebook(
            nb.copy(
                title = newTitle.ifBlank { nb.title },
                colorHex = colorHex ?: nb.colorHex,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteNotebook(notebookId: String): Triple<String, String, String>? {
        dao.deleteNotebook(notebookId)
        val remaining = dao.getAllNotebooksSync()
        if (remaining.isEmpty()) {
            return ensureInitialOrLastOpened()
        }
        val nb = remaining.first()
        var sections = dao.getSectionsForNotebookSync(nb.id)
        if (sections.isEmpty()) {
            createSection(nb.id, "Section 1", NotebookTabColors[1])
            sections = dao.getSectionsForNotebookSync(nb.id)
        }
        val sec = sections.first()
        var pages = dao.getPagesForSectionSync(sec.id)
        if (pages.isEmpty()) {
            createPage(sec.id, "Page 1")
            pages = dao.getPagesForSectionSync(sec.id)
        }
        return Triple(nb.id, sec.id, pages.first().id)
    }

    suspend fun createSection(notebookId: String, title: String, colorHex: String): String {
        val existing = dao.getSectionsForNotebookSync(notebookId)
        val now = System.currentTimeMillis()
        val secId = UUID.randomUUID().toString()
        dao.insertSection(
            SectionEntity(
                id = secId,
                notebookId = notebookId,
                title = title.ifBlank { "New Section" },
                colorHex = colorHex,
                sortOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1,
                createdAt = now,
                updatedAt = now
            )
        )
        createPage(secId, "Page 1")
        return secId
    }

    suspend fun renameSection(sectionId: String, newTitle: String, colorHex: String? = null) {
        val sec = dao.getSectionById(sectionId) ?: return
        dao.updateSection(
            sec.copy(
                title = newTitle.ifBlank { sec.title },
                colorHex = colorHex ?: sec.colorHex,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteSection(sectionId: String): Pair<String, String>? {
        val sec = dao.getSectionById(sectionId) ?: return null
        dao.deleteSection(sectionId)
        var remaining = dao.getSectionsForNotebookSync(sec.notebookId)
        if (remaining.isEmpty()) {
            createSection(sec.notebookId, "General", NotebookTabColors[1])
            remaining = dao.getSectionsForNotebookSync(sec.notebookId)
        }
        val nextSec = remaining.first()
        var pages = dao.getPagesForSectionSync(nextSec.id)
        if (pages.isEmpty()) {
            createPage(nextSec.id, "Page 1")
            pages = dao.getPagesForSectionSync(nextSec.id)
        }
        return nextSec.id to pages.first().id
    }

    suspend fun createPage(
        sectionId: String,
        title: String = "",
        template: PaperTemplate = PaperTemplate.RULED,
        orientation: PageOrientation = PageOrientation.PORTRAIT,
        afterPageId: String? = null
    ): PageEntity {
        val existing = dao.getPagesForSectionSync(sectionId)
        val now = System.currentTimeMillis()
        val pageTitle = title.ifBlank { "Page ${existing.size + 1}" }
        val newSortOrder: Int
        if (afterPageId != null) {
            val anchorIdx = existing.indexOfFirst { it.id == afterPageId }
            if (anchorIdx >= 0) {
                newSortOrder = anchorIdx + 1
                val updated = existing.mapIndexed { idx, p ->
                    val targetOrder = if (idx <= anchorIdx) idx else idx + 1
                    if (p.sortOrder != targetOrder) p.copy(sortOrder = targetOrder) else p
                }
                dao.insertPages(updated)
            } else {
                newSortOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
            }
        } else {
            newSortOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
        }
        val page = PageEntity(
            id = UUID.randomUUID().toString(),
            sectionId = sectionId,
            title = pageTitle,
            sortOrder = newSortOrder,
            orientation = orientation.name,
            template = template.name,
            createdAt = now,
            updatedAt = now,
            lastOpenedAt = now
        )
        dao.insertPage(page)
        return page
    }

    suspend fun duplicatePage(pageId: String): PageEntity? {
        val source = dao.getPageById(pageId) ?: return null
        val existing = dao.getPagesForSectionSync(source.sectionId)
        val anchorIdx = existing.indexOfFirst { it.id == pageId }.coerceAtLeast(0)
        val updated = existing.mapIndexed { idx, p ->
            val targetOrder = if (idx <= anchorIdx) idx else idx + 1
            if (p.sortOrder != targetOrder) p.copy(sortOrder = targetOrder) else p
        }
        dao.insertPages(updated)
        val now = System.currentTimeMillis()
        val copy = source.copy(
            id = UUID.randomUUID().toString(),
            title = "${source.title} (Copy)",
            sortOrder = anchorIdx + 1,
            createdAt = now,
            updatedAt = now,
            lastOpenedAt = now
        )
        dao.insertPage(copy)
        return copy
    }

    suspend fun deletePage(pageId: String): String {
        val page = dao.getPageById(pageId) ?: return ""
        dao.deletePage(pageId)
        val remaining = dao.getPagesForSectionSync(page.sectionId)
        return if (remaining.isEmpty()) {
            createPage(page.sectionId, "Page 1").id
        } else {
            val reindexed = remaining.mapIndexed { idx, p -> p.copy(sortOrder = idx) }
            dao.insertPages(reindexed)
            reindexed.first().id
        }
    }

    suspend fun movePageOrder(sectionId: String, pageId: String, delta: Int) {
        val pages = dao.getPagesForSectionSync(sectionId).toMutableList()
        val idx = pages.indexOfFirst { it.id == pageId }
        if (idx < 0) return
        val target = (idx + delta).coerceIn(0, pages.lastIndex)
        if (target == idx) return
        val item = pages.removeAt(idx)
        pages.add(target, item)
        val reindexed = pages.mapIndexed { i, p -> p.copy(sortOrder = i) }
        dao.insertPages(reindexed)
    }

    suspend fun updatePageMetadata(page: PageEntity) {
        dao.updatePage(page.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun savePageContent(pageId: String, snapshot: PageContentSnapshot) {
        val strokesJson = PageContentSerializer.serializeStrokes(snapshot.strokes)
        val elementsJson = PageContentSerializer.serializeElements(snapshot.elements)
        val plainText = PageContentSerializer.extractPlainText(snapshot.elements)
        dao.updatePageContent(
            pageId = pageId,
            strokesJson = strokesJson,
            elementsJson = elementsJson,
            plainTextCache = plainText,
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun touchLastOpened(pageId: String) {
        dao.touchLastOpened(pageId, System.currentTimeMillis())
    }

    suspend fun getPageById(pageId: String): PageEntity? = dao.getPageById(pageId)
    suspend fun getSectionById(sectionId: String): SectionEntity? = dao.getSectionById(sectionId)
    suspend fun getNotebookById(notebookId: String): NotebookEntity? = dao.getNotebookById(notebookId)
    suspend fun getPagesForSectionSync(sectionId: String): List<PageEntity> = dao.getPagesForSectionSync(sectionId)
    suspend fun getPagesForNotebookSync(notebookId: String): List<PageEntity> = dao.getPagesForNotebookSync(notebookId)
}
