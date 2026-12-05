package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.FolioNoteApp
import com.example.data.local.NotebookEntity
import com.example.data.local.PageEntity
import com.example.data.local.PageSearchResult
import com.example.data.local.SectionEntity
import com.example.model.DrawingTool
import com.example.model.InkStroke
import com.example.model.MarginPreset
import com.example.model.PageContentSerializer
import com.example.model.PageContentSnapshot
import com.example.model.PageElement
import com.example.model.PageOrientation
import com.example.model.PaperTemplate
import com.example.model.PaperTint
import com.example.model.SaveStatus
import com.example.model.ShapeType
import com.example.model.StrokeKind
import com.example.model.TextAlignOption
import com.example.pdf.A4PdfExporter
import com.example.pdf.GeneratedPdfResult
import com.example.pdf.PdfExportScope
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.InkPaletteColors
import com.example.ui.theme.NotebookTabColors
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class EditorToolState(
    val activeTool: DrawingTool = DrawingTool.PEN,
    val selectedShapeType: ShapeType = ShapeType.RECTANGLE,
    val strokeColorArgb: Long = InkPaletteColors[0],
    val highlighterColorArgb: Long = InkPaletteColors[8],
    val strokeWidthMm: Float = 0.7f,
    val highlighterWidthMm: Float = 7.0f,
    val selectedElementId: String? = null,
    val clipboardElement: PageElement? = null
)

data class PdfPreviewUiState(
    val isGenerating: Boolean = false,
    val scopeLabel: String = "",
    val suggestedFileName: String = "FolioNote.pdf",
    val generatedPdf: GeneratedPdfResult? = null,
    val previewBitmaps: List<Bitmap> = emptyList(),
    val exportMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class NotebookViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as FolioNoteApp
    private val repository = app.repository
    val imageStore = app.localImageStore
    private val pdfExporter = A4PdfExporter(application, imageStore)

    private val _selectedNotebookId = MutableStateFlow<String?>(null)
    val selectedNotebookId: StateFlow<String?> = _selectedNotebookId.asStateFlow()

    private val _selectedSectionId = MutableStateFlow<String?>(null)
    val selectedSectionId: StateFlow<String?> = _selectedSectionId.asStateFlow()

    private val _selectedPageId = MutableStateFlow<String?>(null)
    val selectedPageId: StateFlow<String?> = _selectedPageId.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _toolState = MutableStateFlow(EditorToolState())
    val toolState: StateFlow<EditorToolState> = _toolState.asStateFlow()

    private val _saveStatus = MutableStateFlow(SaveStatus.SAVED)
    val saveStatus: StateFlow<SaveStatus> = _saveStatus.asStateFlow()

    private val _isFullScreen = MutableStateFlow(false)
    val isFullScreen: StateFlow<Boolean> = _isFullScreen.asStateFlow()

    private val _hideAllToolbars = MutableStateFlow(false)
    val hideAllToolbars: StateFlow<Boolean> = _hideAllToolbars.asStateFlow()

    private val _zoomScale = MutableStateFlow(1.0f)
    val zoomScale: StateFlow<Float> = _zoomScale.asStateFlow()

    private val _pdfPreviewState = MutableStateFlow<PdfPreviewUiState?>(null)
    val pdfPreviewState: StateFlow<PdfPreviewUiState?> = _pdfPreviewState.asStateFlow()

    // Current working snapshot of strokes & elements for fast responsive UI + undo/redo
    private val _workingContent = MutableStateFlow(PageContentSnapshot())
    val workingContent: StateFlow<PageContentSnapshot> = _workingContent.asStateFlow()

    private val undoStacks = mutableMapOf<String, ArrayDeque<PageContentSnapshot>>()
    private val redoStacks = mutableMapOf<String, ArrayDeque<PageContentSnapshot>>()
    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()
    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private var loadedPageId: String? = null
    private var autoSaveJob: Job? = null

    val notebooks: StateFlow<List<NotebookEntity>> = repository.notebooks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allSections: StateFlow<List<SectionEntity>> = repository.allSections
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sections: StateFlow<List<SectionEntity>> = _selectedNotebookId
        .flatMapLatest { nbId ->
            if (nbId == null) flowOf(emptyList()) else repository.observeSections(nbId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pages: StateFlow<List<PageEntity>> = _selectedSectionId
        .flatMapLatest { secId ->
            if (secId == null) flowOf(emptyList()) else repository.observePages(secId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentPage: StateFlow<PageEntity?> = _selectedPageId
        .flatMapLatest { pageId ->
            if (pageId == null) flowOf(null) else repository.observePage(pageId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val recentPages: StateFlow<List<PageSearchResult>> = repository.recentPages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoritePages: StateFlow<List<PageSearchResult>> = repository.favoritePages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val searchResults: StateFlow<List<PageSearchResult>> = _searchQuery
        .flatMapLatest { query ->
            if (query.isBlank()) flowOf(emptyList()) else repository.searchPages(query)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val themeMode: StateFlow<AppThemeMode> = repository.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppThemeMode.SYSTEM)

    val stylusOnlyMode: StateFlow<Boolean> = repository.stylusOnlyMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val currentPageIndexAndTotal: StateFlow<Pair<Int, Int>> = combine(pages, _selectedPageId) { list, id ->
        val idx = list.indexOfFirst { it.id == id }
        val number = if (idx >= 0) idx + 1 else 1
        number to list.size.coerceAtLeast(1)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1 to 1)

    init {
        viewModelScope.launch {
            val (nbId, secId, pageId) = repository.ensureInitialOrLastOpened()
            _selectedNotebookId.value = nbId
            _selectedSectionId.value = secId
            openPageInternal(nbId, secId, pageId)
        }

        // Sync Room PageEntity -> workingContent when switching pages
        viewModelScope.launch {
            currentPage.collect { page ->
                if (page != null && page.id != loadedPageId) {
                    loadedPageId = page.id
                    val snapshot = PageContentSnapshot(
                        strokes = PageContentSerializer.deserializeStrokes(page.strokesJson),
                        elements = PageContentSerializer.deserializeElements(page.elementsJson)
                    )
                    _workingContent.value = snapshot
                    _toolState.value = _toolState.value.copy(selectedElementId = null)
                    updateUndoRedoFlags(page.id)
                    _saveStatus.value = SaveStatus.SAVED
                }
            }
        }
    }

    private suspend fun openPageInternal(notebookId: String, sectionId: String, pageId: String) {
        flushPendingSave()
        _selectedNotebookId.value = notebookId
        _selectedSectionId.value = sectionId
        _selectedPageId.value = pageId
        repository.touchLastOpened(pageId)
        repository.saveLastOpened(notebookId, sectionId, pageId)
    }

    fun selectNotebook(notebookId: String) {
        viewModelScope.launch {
            flushPendingSave()
            _selectedNotebookId.value = notebookId
            val secs = allSections.value.filter { it.notebookId == notebookId }
            val firstSec = secs.firstOrNull() ?: return@launch
            _selectedSectionId.value = firstSec.id
            val secPages = repository.getPagesForSectionSync(firstSec.id)
            val firstPage = secPages.firstOrNull()
            if (firstPage != null) {
                openPageInternal(notebookId, firstSec.id, firstPage.id)
            }
        }
    }

    fun selectSection(sectionId: String) {
        viewModelScope.launch {
            flushPendingSave()
            val sec = repository.getSectionById(sectionId) ?: return@launch
            _selectedNotebookId.value = sec.notebookId
            _selectedSectionId.value = sectionId
            val secPages = repository.getPagesForSectionSync(sectionId)
            val firstPage = secPages.firstOrNull()
            if (firstPage != null) {
                openPageInternal(sec.notebookId, sectionId, firstPage.id)
            }
        }
    }

    fun selectPage(pageId: String, notebookId: String? = null, sectionId: String? = null) {
        viewModelScope.launch {
            val page = repository.getPageById(pageId) ?: return@launch
            val secId = sectionId ?: page.sectionId
            val nbId = notebookId ?: repository.getSectionById(secId)?.notebookId ?: return@launch
            openPageInternal(nbId, secId, pageId)
        }
    }

    fun navigateRelativePage(delta: Int) {
        val list = pages.value
        val curIdx = list.indexOfFirst { it.id == _selectedPageId.value }
        if (curIdx < 0) return
        val nextIdx = (curIdx + delta).coerceIn(0, list.lastIndex)
        if (nextIdx != curIdx) {
            selectPage(list[nextIdx].id)
        }
    }

    // Notebook & Section CRUD
    fun createNotebook(title: String, colorHex: String) {
        viewModelScope.launch {
            flushPendingSave()
            val (nbId, secId, pageId) = repository.createNotebook(title, colorHex)
            openPageInternal(nbId, secId, pageId)
        }
    }

    fun renameNotebook(notebookId: String, title: String, colorHex: String? = null) {
        viewModelScope.launch { repository.renameNotebook(notebookId, title, colorHex) }
    }

    fun deleteNotebook(notebookId: String) {
        viewModelScope.launch {
            flushPendingSave()
            val next = repository.deleteNotebook(notebookId) ?: return@launch
            openPageInternal(next.first, next.second, next.third)
        }
    }

    fun createSection(title: String, colorHex: String) {
        val nbId = _selectedNotebookId.value ?: return
        viewModelScope.launch {
            flushPendingSave()
            val secId = repository.createSection(nbId, title, colorHex)
            selectSection(secId)
        }
    }

    fun renameSection(sectionId: String, title: String, colorHex: String? = null) {
        viewModelScope.launch { repository.renameSection(sectionId, title, colorHex) }
    }

    fun deleteSection(sectionId: String) {
        viewModelScope.launch {
            flushPendingSave()
            val next = repository.deleteSection(sectionId) ?: return@launch
            val nbId = _selectedNotebookId.value ?: return@launch
            openPageInternal(nbId, next.first, next.second)
        }
    }

    // Page Management
    fun createPage(
        title: String = "",
        template: PaperTemplate? = null,
        orientation: PageOrientation? = null,
        insertAfterCurrent: Boolean = false
    ) {
        val secId = _selectedSectionId.value ?: return
        val nbId = _selectedNotebookId.value ?: return
        val current = currentPage.value
        val chosenTemplate = template ?: current?.let {
            runCatching { PaperTemplate.valueOf(it.template) }.getOrDefault(PaperTemplate.RULED)
        } ?: PaperTemplate.RULED
        val chosenOrientation = orientation ?: current?.let {
            runCatching { PageOrientation.valueOf(it.orientation) }.getOrDefault(PageOrientation.PORTRAIT)
        } ?: PageOrientation.PORTRAIT
        viewModelScope.launch {
            flushPendingSave()
            val newPage = repository.createPage(
                sectionId = secId,
                title = title,
                template = chosenTemplate,
                orientation = chosenOrientation,
                afterPageId = if (insertAfterCurrent) current?.id else null
            )
            openPageInternal(nbId, secId, newPage.id)
        }
    }

    fun duplicateCurrentPage(pageId: String? = null) {
        val targetId = pageId ?: _selectedPageId.value ?: return
        viewModelScope.launch {
            flushPendingSave()
            val copy = repository.duplicatePage(targetId) ?: return@launch
            selectPage(copy.id)
        }
    }

    fun deletePage(pageId: String) {
        val nbId = _selectedNotebookId.value ?: return
        val secId = _selectedSectionId.value ?: return
        viewModelScope.launch {
            flushPendingSave()
            val nextPageId = repository.deletePage(pageId)
            if (nextPageId.isNotEmpty()) {
                openPageInternal(nbId, secId, nextPageId)
            }
        }
    }

    fun movePageOrder(pageId: String, delta: Int) {
        val secId = _selectedSectionId.value ?: return
        viewModelScope.launch { repository.movePageOrder(secId, pageId, delta) }
    }

    fun renamePage(pageId: String, newTitle: String) {
        viewModelScope.launch {
            val page = repository.getPageById(pageId) ?: return@launch
            repository.updatePageMetadata(page.copy(title = newTitle.ifBlank { page.title }))
        }
    }

    fun updateCurrentPageStyle(
        orientation: PageOrientation? = null,
        template: PaperTemplate? = null,
        paperTint: PaperTint? = null,
        marginMm: Float? = null,
        showBorder: Boolean? = null,
        showPageNumber: Boolean? = null,
        isFavorite: Boolean? = null,
        tagsCsv: String? = null
    ) {
        val page = currentPage.value ?: return
        viewModelScope.launch {
            repository.updatePageMetadata(
                page.copy(
                    orientation = orientation?.name ?: page.orientation,
                    template = template?.name ?: page.template,
                    paperColorHex = paperTint?.hex ?: page.paperColorHex,
                    marginMm = marginMm ?: page.marginMm,
                    showBorder = showBorder ?: page.showBorder,
                    showPageNumber = showPageNumber ?: page.showPageNumber,
                    isFavorite = isFavorite ?: page.isFavorite,
                    tagsCsv = tagsCsv ?: page.tagsCsv
                )
            )
        }
    }

    fun toggleOrientation() {
        val page = currentPage.value ?: return
        val curr = runCatching { PageOrientation.valueOf(page.orientation) }
            .getOrDefault(PageOrientation.PORTRAIT)
        val next = if (curr == PageOrientation.PORTRAIT) PageOrientation.LANDSCAPE else PageOrientation.PORTRAIT
        updateCurrentPageStyle(orientation = next)
    }

    // Tool & Theme & Full Screen Controls
    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setStylusOnlyMode(enabled: Boolean) {
        viewModelScope.launch { repository.setStylusOnlyMode(enabled) }
    }

    fun toggleFullScreen() {
        val next = !_isFullScreen.value
        _isFullScreen.value = next
        if (!next) {
            _hideAllToolbars.value = false
        }
    }

    fun setFullScreen(enabled: Boolean) {
        _isFullScreen.value = enabled
        if (!enabled) _hideAllToolbars.value = false
    }

    fun setHideAllToolbars(hidden: Boolean) {
        _hideAllToolbars.value = hidden
    }

    fun setZoomScale(scale: Float) {
        _zoomScale.value = scale.coerceIn(0.5f, 4.0f)
    }

    fun setActiveTool(tool: DrawingTool) {
        _toolState.value = _toolState.value.copy(
            activeTool = tool,
            selectedElementId = if (tool == DrawingTool.SELECT) _toolState.value.selectedElementId else null
        )
    }

    fun setShapeType(shapeType: ShapeType) {
        _toolState.value = _toolState.value.copy(
            activeTool = DrawingTool.SHAPE,
            selectedShapeType = shapeType
        )
    }

    fun setStrokeColor(colorArgb: Long) {
        val state = _toolState.value
        if (state.activeTool == DrawingTool.HIGHLIGHTER) {
            _toolState.value = state.copy(highlighterColorArgb = colorArgb)
        } else {
            _toolState.value = state.copy(strokeColorArgb = colorArgb)
        }
    }

    fun setStrokeWidth(widthMm: Float) {
        val state = _toolState.value
        if (state.activeTool == DrawingTool.HIGHLIGHTER) {
            _toolState.value = state.copy(highlighterWidthMm = widthMm.coerceIn(3f, 16f))
        } else {
            _toolState.value = state.copy(strokeWidthMm = widthMm.coerceIn(0.25f, 5f))
        }
    }

    fun selectElement(elementId: String?) {
        _toolState.value = _toolState.value.copy(selectedElementId = elementId)
    }

    // Canvas Content Mutations + Undo/Redo + Auto-save
    private fun applyContentMutation(
        recordUndo: Boolean = true,
        transform: (PageContentSnapshot) -> PageContentSnapshot
    ) {
        val pageId = _selectedPageId.value ?: return
        val before = _workingContent.value
        val after = transform(before)
        if (before == after) return

        if (recordUndo) {
            val undo = undoStacks.getOrPut(pageId) { ArrayDeque() }
            undo.addLast(before)
            if (undo.size > 50) undo.removeFirst()
            redoStacks.getOrPut(pageId) { ArrayDeque() }.clear()
            updateUndoRedoFlags(pageId)
        }

        _workingContent.value = after
        scheduleAutoSave(pageId, after)
    }

    private fun scheduleAutoSave(pageId: String, snapshot: PageContentSnapshot) {
        _saveStatus.value = SaveStatus.SAVING
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(250)
            repository.savePageContent(pageId, snapshot)
            _saveStatus.value = SaveStatus.SAVED
        }
    }

    private suspend fun flushPendingSave() {
        autoSaveJob?.cancel()
        autoSaveJob = null
        val pageId = loadedPageId ?: return
        if (_saveStatus.value == SaveStatus.SAVING) {
            repository.savePageContent(pageId, _workingContent.value)
            _saveStatus.value = SaveStatus.SAVED
        }
    }

    fun commitStroke(stroke: InkStroke) {
        if (stroke.points.isEmpty()) return
        applyContentMutation { snap ->
            snap.copy(strokes = snap.strokes + stroke)
        }
    }

    fun eraseStrokesMatching(predicate: (InkStroke) -> Boolean) {
        applyContentMutation { snap ->
            val filtered = snap.strokes.filterNot(predicate)
            snap.copy(strokes = filtered)
        }
    }

    fun addElement(element: PageElement, selectAfter: Boolean = true) {
        applyContentMutation { snap ->
            snap.copy(elements = snap.elements + element)
        }
        if (selectAfter) {
            _toolState.value = _toolState.value.copy(
                activeTool = DrawingTool.SELECT,
                selectedElementId = element.id
            )
        }
    }

    fun updateElement(updated: PageElement, recordUndo: Boolean = true) {
        applyContentMutation(recordUndo = recordUndo) { snap ->
            snap.copy(elements = snap.elements.map { if (it.id == updated.id) updated else it })
        }
    }

    fun commitElementSnapshot(before: PageContentSnapshot) {
        val pageId = _selectedPageId.value ?: return
        val after = _workingContent.value
        if (before == after) return
        val undo = undoStacks.getOrPut(pageId) { ArrayDeque() }
        undo.addLast(before)
        if (undo.size > 50) undo.removeFirst()
        redoStacks.getOrPut(pageId) { ArrayDeque() }.clear()
        updateUndoRedoFlags(pageId)
        scheduleAutoSave(pageId, after)
    }

    fun deleteSelectedElement() {
        val id = _toolState.value.selectedElementId ?: return
        applyContentMutation { snap ->
            snap.copy(elements = snap.elements.filterNot { it.id == id })
        }
        _toolState.value = _toolState.value.copy(selectedElementId = null)
    }

    fun copySelectedElement() {
        val id = _toolState.value.selectedElementId ?: return
        val el = _workingContent.value.elements.firstOrNull { it.id == id } ?: return
        _toolState.value = _toolState.value.copy(clipboardElement = el)
    }

    fun pasteClipboardElement() {
        val src = _toolState.value.clipboardElement ?: return
        val offset = 8f
        val newId = UUID.randomUUID().toString()
        val copy: PageElement = when (src) {
            is PageElement.TextElement -> src.copy(id = newId, xMm = src.xMm + offset, yMm = src.yMm + offset)
            is PageElement.ShapeElement -> src.copy(id = newId, xMm = src.xMm + offset, yMm = src.yMm + offset)
            is PageElement.LineElement -> src.copy(
                id = newId,
                xMm = src.xMm + offset,
                yMm = src.yMm + offset,
                x1Mm = src.x1Mm + offset,
                y1Mm = src.y1Mm + offset,
                x2Mm = src.x2Mm + offset,
                y2Mm = src.y2Mm + offset
            )
            is PageElement.ImageElement -> src.copy(id = newId, xMm = src.xMm + offset, yMm = src.yMm + offset)
            is PageElement.TableElement -> src.copy(id = newId, xMm = src.xMm + offset, yMm = src.yMm + offset)
            is PageElement.EquationElement -> src.copy(id = newId, xMm = src.xMm + offset, yMm = src.yMm + offset)
        }
        addElement(copy, selectAfter = true)
    }

    fun undo() {
        val pageId = _selectedPageId.value ?: return
        val undo = undoStacks[pageId] ?: return
        if (undo.isEmpty()) return
        val redo = redoStacks.getOrPut(pageId) { ArrayDeque() }
        redo.addLast(_workingContent.value)
        val prev = undo.removeLast()
        _workingContent.value = prev
        _toolState.value = _toolState.value.copy(selectedElementId = null)
        updateUndoRedoFlags(pageId)
        scheduleAutoSave(pageId, prev)
    }

    fun redo() {
        val pageId = _selectedPageId.value ?: return
        val redo = redoStacks[pageId] ?: return
        if (redo.isEmpty()) return
        val undo = undoStacks.getOrPut(pageId) { ArrayDeque() }
        undo.addLast(_workingContent.value)
        val next = redo.removeLast()
        _workingContent.value = next
        _toolState.value = _toolState.value.copy(selectedElementId = null)
        updateUndoRedoFlags(pageId)
        scheduleAutoSave(pageId, next)
    }

    private fun updateUndoRedoFlags(pageId: String) {
        _canUndo.value = undoStacks[pageId]?.isNotEmpty() == true
        _canRedo.value = redoStacks[pageId]?.isNotEmpty() == true
    }

    fun importAndInsertImage(uri: Uri) {
        val page = currentPage.value ?: return
        val orientation = runCatching { PageOrientation.valueOf(page.orientation) }
            .getOrDefault(PageOrientation.PORTRAIT)
        viewModelScope.launch {
            val result = imageStore.importImageFromUri(uri) ?: return@launch
            val (fileName, aspect) = result
            val w = 75f
            val h = (w / aspect).coerceIn(20f, orientation.heightMm - 30f)
            val x = ((orientation.widthMm - w) / 2f).coerceAtLeast(10f)
            val y = ((orientation.heightMm - h) / 2f).coerceAtLeast(15f)
            addElement(
                PageElement.ImageElement(
                    xMm = x,
                    yMm = y,
                    widthMm = w,
                    heightMm = h,
                    imageFileName = fileName
                )
            )
        }
    }

    // PDF Export with Preview
    fun preparePdfPreview(scope: PdfExportScope, customFileName: String) {
        viewModelScope.launch {
            flushPendingSave()
            val exportPages = when (scope) {
                is PdfExportScope.CurrentPage -> listOf(scope.page)
                is PdfExportScope.SelectedPages -> scope.pages
                is PdfExportScope.EntireSection -> repository.getPagesForSectionSync(
                    scope.pages.firstOrNull()?.sectionId ?: _selectedSectionId.value ?: ""
                ).ifEmpty { scope.pages }
                is PdfExportScope.EntireNotebook -> {
                    val nbId = _selectedNotebookId.value
                    if (nbId != null) repository.getPagesForNotebookSync(nbId) else scope.pages
                }
            }
            if (exportPages.isEmpty()) return@launch

            val safeFileName = A4PdfExporter.sanitizePdfName(customFileName)
            _pdfPreviewState.value = PdfPreviewUiState(
                isGenerating = true,
                scopeLabel = scope.label,
                suggestedFileName = safeFileName
            )
            val generated = pdfExporter.generatePdfToCache(exportPages, safeFileName)
            val bitmaps = pdfExporter.renderPreviewBitmaps(generated.previewFile, exportPages)
            _pdfPreviewState.value = PdfPreviewUiState(
                isGenerating = false,
                scopeLabel = scope.label,
                suggestedFileName = safeFileName,
                generatedPdf = generated,
                previewBitmaps = bitmaps
            )
        }
    }

    fun savePreviewPdfToUri(destinationUri: Uri) {
        val state = _pdfPreviewState.value ?: return
        val file = state.generatedPdf?.previewFile ?: return
        viewModelScope.launch {
            val ok = pdfExporter.copyPdfToUri(file, destinationUri)
            _pdfPreviewState.value = _pdfPreviewState.value?.copy(
                exportMessage = if (ok) "PDF saved successfully" else "Failed to save PDF"
            )
        }
    }

    fun dismissPdfPreview() {
        _pdfPreviewState.value = null
    }
}
