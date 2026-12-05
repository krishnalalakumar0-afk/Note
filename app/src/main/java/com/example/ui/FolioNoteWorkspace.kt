package com.example.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Brightness4
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.PageElement
import com.example.model.PageOrientation
import com.example.model.SaveStatus
import com.example.ui.canvas.A4CanvasView
import com.example.ui.components.EquationEditorDialog
import com.example.ui.components.FullScreenFloatingToolbar
import com.example.ui.components.NavigationPane
import com.example.ui.components.PageSettingsSheet
import com.example.ui.components.PdfExportOptionsSheet
import com.example.ui.components.PdfPreviewDialog
import com.example.ui.components.ShapeEditorDialog
import com.example.ui.components.TableEditorDialog
import com.example.ui.components.TextBoxEditorDialog
import com.example.ui.components.WritingRibbonToolbar
import com.example.ui.components.ZenModeRestorePill
import com.example.ui.components.parseHexColor
import com.example.ui.theme.AppThemeMode
import com.example.viewmodel.NotebookViewModel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolioNoteWorkspace(viewModel: NotebookViewModel) {
    val notebooks by viewModel.notebooks.collectAsStateWithLifecycle()
    val sections by viewModel.sections.collectAsStateWithLifecycle()
    val pages by viewModel.pages.collectAsStateWithLifecycle()
    val currentPage by viewModel.currentPage.collectAsStateWithLifecycle()
    val recentPages by viewModel.recentPages.collectAsStateWithLifecycle()
    val favoritePages by viewModel.favoritePages.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val selectedNotebookId by viewModel.selectedNotebookId.collectAsStateWithLifecycle()
    val selectedSectionId by viewModel.selectedSectionId.collectAsStateWithLifecycle()
    val selectedPageId by viewModel.selectedPageId.collectAsStateWithLifecycle()
    val workingContent by viewModel.workingContent.collectAsStateWithLifecycle()
    val toolState by viewModel.toolState.collectAsStateWithLifecycle()
    val saveStatus by viewModel.saveStatus.collectAsStateWithLifecycle()
    val isFullScreen by viewModel.isFullScreen.collectAsStateWithLifecycle()
    val hideAllToolbars by viewModel.hideAllToolbars.collectAsStateWithLifecycle()
    val zoomScale by viewModel.zoomScale.collectAsStateWithLifecycle()
    val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by viewModel.canRedo.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val stylusOnlyMode by viewModel.stylusOnlyMode.collectAsStateWithLifecycle()
    val (pageNumber, totalPages) = viewModel.currentPageIndexAndTotal.collectAsStateWithLifecycle().value
    val pdfPreviewState by viewModel.pdfPreviewState.collectAsStateWithLifecycle()

    var showPageSettings by remember { mutableStateOf(false) }
    var showPdfExportSheet by remember { mutableStateOf(false) }
    var editingElement by remember { mutableStateOf<PageElement?>(null) }
    var showThemeMenu by remember { mutableStateOf(false) }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()

    // Photo Picker launcher (zero storage permissions)
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importAndInsertImage(uri)
        }
    }

    // Storage Access Framework PDF Save launcher
    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            viewModel.savePreviewPdfToUri(uri)
        }
    }

    // System bars immersive control for Full-Screen Writing Mode
    val view = LocalView.current
    val context = LocalContext.current
    LaunchedEffect(isFullScreen) {
        val window = (context as? Activity)?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (isFullScreen) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            val window = (context as? Activity)?.window ?: return@onDispose
            WindowCompat.getInsetsController(window, view)
                .show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Back button behavior for Full-Screen / Zen Mode
    BackHandler(enabled = isFullScreen) {
        if (hideAllToolbars) {
            viewModel.setHideAllToolbars(false)
        } else {
            viewModel.setFullScreen(false)
        }
    }

    val activeNotebook = notebooks.firstOrNull { it.id == selectedNotebookId }
    val activeSection = sections.firstOrNull { it.id == selectedSectionId }

    val page = currentPage
    if (page == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (isFullScreen) {
        // Dedicated Full-Screen Writing Mode (hides all sidebars & menus, keeps exact A4 ratio)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .testTag("fullscreen_writing_container")
        ) {
            A4CanvasView(
                page = page,
                content = workingContent,
                pageNumber = pageNumber,
                totalPages = totalPages,
                toolState = toolState,
                stylusOnlyMode = stylusOnlyMode,
                zoomScale = zoomScale,
                imageStore = viewModel.imageStore,
                onZoomChange = viewModel::setZoomScale,
                onCommitStroke = viewModel::commitStroke,
                onEraseStrokes = viewModel::eraseStrokesMatching,
                onSelectElement = viewModel::selectElement,
                onAddElement = viewModel::addElement,
                onUpdateElement = viewModel::updateElement,
                onCommitElementSnapshot = viewModel::commitElementSnapshot,
                onEditElement = { el -> editingElement = el },
                onCopySelected = viewModel::copySelectedElement,
                onDeleteSelected = viewModel::deleteSelectedElement,
                modifier = Modifier.fillMaxSize()
            )

            // Small saved badge in top-right corner when toolbars are visible
            AnimatedVisibility(
                visible = !hideAllToolbars,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(12.dp)
            ) {
                SaveStatusChip(saveStatus = saveStatus)
            }

            // Minimal floating toolbar OR Zen restore pill
            AnimatedVisibility(
                visible = !hideAllToolbars,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                FullScreenFloatingToolbar(
                    toolState = toolState,
                    pageIndex = pageNumber,
                    totalPages = totalPages,
                    zoomScale = zoomScale,
                    canUndo = canUndo,
                    canRedo = canRedo,
                    onSelectTool = viewModel::setActiveTool,
                    onUndo = viewModel::undo,
                    onRedo = viewModel::redo,
                    onPrevPage = { viewModel.navigateRelativePage(-1) },
                    onNextPage = { viewModel.navigateRelativePage(1) },
                    onZoomChange = viewModel::setZoomScale,
                    onToggleOrientation = viewModel::toggleOrientation,
                    onHideAllToolbars = { viewModel.setHideAllToolbars(true) },
                    onExitFullScreen = { viewModel.setFullScreen(false) }
                )
            }

            AnimatedVisibility(
                visible = hideAllToolbars,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomEnd)
            ) {
                ZenModeRestorePill(
                    onShowToolbars = { viewModel.setHideAllToolbars(false) },
                    onExitFullScreen = { viewModel.setFullScreen(false) }
                )
            }
        }
    } else {
        // Normal OneNote-inspired Workspace (adaptive side pane on tablets, modal drawer on phones)
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 840.dp

            val workspaceContent: @Composable () -> Unit = {
                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    topBar = {
                        Column {
                            TopAppBar(
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                ),
                                navigationIcon = {
                                    if (!isWideScreen) {
                                        IconButton(
                                            onClick = {
                                                coroutineScope.launch { drawerState.open() }
                                            },
                                            modifier = Modifier.testTag("open_notebooks_drawer_btn")
                                        ) {
                                            Icon(Icons.Outlined.Menu, contentDescription = "Notebooks and pages")
                                        }
                                    }
                                },
                                title = {
                                    Column(
                                        modifier = Modifier.clickable { showPageSettings = true }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                page.title,
                                                style = MaterialTheme.typography.titleLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            SaveStatusChip(saveStatus = saveStatus)
                                        }
                                        val secColor = activeSection?.let { parseHexColor(it.colorHex) }
                                            ?: MaterialTheme.colorScheme.primary
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(secColor)
                                            )
                                            val ori = runCatching { PageOrientation.valueOf(page.orientation) }
                                                .getOrDefault(PageOrientation.PORTRAIT)
                                            Text(
                                                "${activeNotebook?.title ?: ""} › ${activeSection?.title ?: ""} • A4 ${ori.label}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                },
                                actions = {
                                    IconButton(
                                        onClick = { showPageSettings = true },
                                        modifier = Modifier.testTag("page_settings_btn")
                                    ) {
                                        Icon(Icons.Outlined.Tune, contentDescription = "A4 page setup")
                                    }
                                    IconButton(
                                        onClick = { viewModel.toggleFullScreen() },
                                        modifier = Modifier.testTag("enter_fullscreen_btn")
                                    ) {
                                        Icon(Icons.Outlined.Fullscreen, contentDescription = "Full screen writing mode")
                                    }
                                    IconButton(
                                        onClick = { showPdfExportSheet = true },
                                        modifier = Modifier.testTag("open_pdf_export_btn")
                                    ) {
                                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = "Export A4 PDF")
                                    }
                                    Box {
                                        IconButton(
                                            onClick = { showThemeMenu = true },
                                            modifier = Modifier.testTag("theme_mode_btn")
                                        ) {
                                            Icon(Icons.Outlined.Brightness4, contentDescription = "Theme mode")
                                        }
                                        DropdownMenu(
                                            expanded = showThemeMenu,
                                            onDismissRequest = { showThemeMenu = false }
                                        ) {
                                            AppThemeMode.entries.forEach { mode ->
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            if (mode == themeMode) "✓ ${mode.label} Theme"
                                                            else "${mode.label} Theme"
                                                        )
                                                    },
                                                    onClick = {
                                                        showThemeMenu = false
                                                        viewModel.setThemeMode(mode)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            WritingRibbonToolbar(
                                toolState = toolState,
                                canUndo = canUndo,
                                canRedo = canRedo,
                                stylusOnlyMode = stylusOnlyMode,
                                onSelectTool = viewModel::setActiveTool,
                                onSelectShape = viewModel::setShapeType,
                                onSelectColor = viewModel::setStrokeColor,
                                onSelectWidth = viewModel::setStrokeWidth,
                                onUndo = viewModel::undo,
                                onRedo = viewModel::redo,
                                onPaste = viewModel::pasteClipboardElement,
                                onPickImage = {
                                    imagePickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onToggleStylusOnly = viewModel::setStylusOnlyMode
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    },
                    bottomBar = {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Page Pager
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { viewModel.navigateRelativePage(-1) },
                                        enabled = pageNumber > 1
                                    ) {
                                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Previous page")
                                    }
                                    Text(
                                        "Page $pageNumber of $totalPages",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.testTag("page_counter_label")
                                    )
                                    IconButton(
                                        onClick = { viewModel.navigateRelativePage(1) },
                                        enabled = pageNumber < totalPages
                                    ) {
                                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Next page")
                                    }
                                    IconButton(
                                        onClick = { viewModel.createPage(insertAfterCurrent = true) },
                                        modifier = Modifier.testTag("quick_add_page_btn")
                                    ) {
                                        Icon(Icons.Outlined.Add, contentDescription = "Insert new page")
                                    }
                                }

                                // Zoom & Quick Orientation
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = viewModel::toggleOrientation) {
                                        Icon(
                                            Icons.Outlined.ScreenRotation,
                                            contentDescription = "Toggle Portrait/Landscape",
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    IconButton(onClick = { viewModel.setZoomScale(zoomScale - 0.25f) }) {
                                        Icon(Icons.Outlined.ZoomOut, contentDescription = "Zoom out", modifier = Modifier.size(19.dp))
                                    }
                                    Text(
                                        "${(zoomScale * 100).roundToInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier
                                            .clickable { viewModel.setZoomScale(1.0f) }
                                            .padding(horizontal = 4.dp)
                                    )
                                    IconButton(onClick = { viewModel.setZoomScale(zoomScale + 0.25f) }) {
                                        Icon(Icons.Outlined.ZoomIn, contentDescription = "Zoom in", modifier = Modifier.size(19.dp))
                                    }
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    A4CanvasView(
                        page = page,
                        content = workingContent,
                        pageNumber = pageNumber,
                        totalPages = totalPages,
                        toolState = toolState,
                        stylusOnlyMode = stylusOnlyMode,
                        zoomScale = zoomScale,
                        imageStore = viewModel.imageStore,
                        onZoomChange = viewModel::setZoomScale,
                        onCommitStroke = viewModel::commitStroke,
                        onEraseStrokes = viewModel::eraseStrokesMatching,
                        onSelectElement = viewModel::selectElement,
                        onAddElement = viewModel::addElement,
                        onUpdateElement = viewModel::updateElement,
                        onCommitElementSnapshot = viewModel::commitElementSnapshot,
                        onEditElement = { el -> editingElement = el },
                        onCopySelected = viewModel::copySelectedElement,
                        onDeleteSelected = viewModel::deleteSelectedElement,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    )
                }
            }

            if (isWideScreen) {
                Row(modifier = Modifier.fillMaxSize()) {
                    NavigationPane(
                        notebooks = notebooks,
                        sections = sections,
                        pages = pages,
                        recentPages = recentPages,
                        favoritePages = favoritePages,
                        searchQuery = searchQuery,
                        searchResults = searchResults,
                        selectedNotebookId = selectedNotebookId,
                        selectedSectionId = selectedSectionId,
                        selectedPageId = selectedPageId,
                        onSearchQueryChange = viewModel::setSearchQuery,
                        onSelectNotebook = viewModel::selectNotebook,
                        onSelectSection = viewModel::selectSection,
                        onSelectPage = viewModel::selectPage,
                        onCreateNotebook = viewModel::createNotebook,
                        onRenameNotebook = viewModel::renameNotebook,
                        onDeleteNotebook = viewModel::deleteNotebook,
                        onCreateSection = viewModel::createSection,
                        onRenameSection = viewModel::renameSection,
                        onDeleteSection = viewModel::deleteSection,
                        onCreatePage = { after, tmpl ->
                            viewModel.createPage(template = tmpl, insertAfterCurrent = after)
                        },
                        onDuplicatePage = { id -> viewModel.duplicateCurrentPage(id) },
                        onDeletePage = viewModel::deletePage,
                        onMovePageOrder = viewModel::movePageOrder,
                        modifier = Modifier
                            .width(310.dp)
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        workspaceContent()
                    }
                }
            } else {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    gesturesEnabled = drawerState.isOpen,
                    drawerContent = {
                        ModalDrawerSheet(modifier = Modifier.width(320.dp)) {
                            NavigationPane(
                                notebooks = notebooks,
                                sections = sections,
                                pages = pages,
                                recentPages = recentPages,
                                favoritePages = favoritePages,
                                searchQuery = searchQuery,
                                searchResults = searchResults,
                                selectedNotebookId = selectedNotebookId,
                                selectedSectionId = selectedSectionId,
                                selectedPageId = selectedPageId,
                                onSearchQueryChange = viewModel::setSearchQuery,
                                onSelectNotebook = viewModel::selectNotebook,
                                onSelectSection = viewModel::selectSection,
                                onSelectPage = viewModel::selectPage,
                                onCreateNotebook = viewModel::createNotebook,
                                onRenameNotebook = viewModel::renameNotebook,
                                onDeleteNotebook = viewModel::deleteNotebook,
                                onCreateSection = viewModel::createSection,
                                onRenameSection = viewModel::renameSection,
                                onDeleteSection = viewModel::deleteSection,
                                onCreatePage = { after, tmpl ->
                                    viewModel.createPage(template = tmpl, insertAfterCurrent = after)
                                },
                                onDuplicatePage = { id -> viewModel.duplicateCurrentPage(id) },
                                onDeletePage = viewModel::deletePage,
                                onMovePageOrder = viewModel::movePageOrder,
                                onClosePane = { coroutineScope.launch { drawerState.close() } }
                            )
                        }
                    }
                ) {
                    workspaceContent()
                }
            }
        }
    }

    // Modal Editors & Sheets (Available in both Normal & Full-Screen modes)
    editingElement?.let { el ->
        when (el) {
            is PageElement.TextElement -> {
                TextBoxEditorDialog(
                    element = el,
                    onDismiss = { editingElement = null },
                    onSave = { updated ->
                        editingElement = null
                        viewModel.updateElement(updated, recordUndo = true)
                    }
                )
            }
            is PageElement.TableElement -> {
                TableEditorDialog(
                    element = el,
                    onDismiss = { editingElement = null },
                    onSave = { updated ->
                        editingElement = null
                        viewModel.updateElement(updated, recordUndo = true)
                    }
                )
            }
            is PageElement.EquationElement -> {
                EquationEditorDialog(
                    element = el,
                    onDismiss = { editingElement = null },
                    onSave = { updated ->
                        editingElement = null
                        viewModel.updateElement(updated, recordUndo = true)
                    }
                )
            }
            is PageElement.ShapeElement -> {
                ShapeEditorDialog(
                    element = el,
                    onDismiss = { editingElement = null },
                    onSave = { updated ->
                        editingElement = null
                        viewModel.updateElement(updated, recordUndo = true)
                    }
                )
            }
            else -> editingElement = null
        }
    }

    if (showPageSettings) {
        PageSettingsSheet(
            page = page,
            onDismiss = { showPageSettings = false },
            onRenamePage = { newTitle -> viewModel.renamePage(page.id, newTitle) },
            onUpdateStyle = viewModel::updateCurrentPageStyle,
            onInsertBlankAfter = {
                viewModel.createPage(
                    template = com.example.model.PaperTemplate.BLANK,
                    insertAfterCurrent = true
                )
            },
            onDuplicatePage = { viewModel.duplicateCurrentPage(page.id) },
            onMovePageUp = { viewModel.movePageOrder(page.id, -1) },
            onMovePageDown = { viewModel.movePageOrder(page.id, 1) },
            onDeletePage = { viewModel.deletePage(page.id) }
        )
    }

    if (showPdfExportSheet) {
        PdfExportOptionsSheet(
            currentPage = page,
            sectionTitle = activeSection?.title ?: "Section",
            sectionPages = pages,
            notebookTitle = activeNotebook?.title ?: "Notebook",
            onDismiss = { showPdfExportSheet = false },
            onGeneratePreview = viewModel::preparePdfPreview
        )
    }

    pdfPreviewState?.let { previewState ->
        PdfPreviewDialog(
            state = previewState,
            onSaveToDevice = { fileName ->
                createPdfLauncher.launch(fileName)
            },
            onDismiss = viewModel::dismissPdfPreview
        )
    }
}

@Composable
private fun SaveStatusChip(saveStatus: SaveStatus) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = when (saveStatus) {
            SaveStatus.SAVED -> MaterialTheme.colorScheme.tertiaryContainer
            SaveStatus.SAVING -> MaterialTheme.colorScheme.secondaryContainer
            SaveStatus.IDLE -> MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.testTag("save_status_chip")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                if (saveStatus == SaveStatus.SAVING) Icons.Outlined.Sync else Icons.Outlined.CheckCircle,
                contentDescription = saveStatus.label,
                modifier = Modifier.size(12.dp),
                tint = if (saveStatus == SaveStatus.SAVED) MaterialTheme.colorScheme.onTertiaryContainer
                else MaterialTheme.colorScheme.onSecondaryContainer
            )
            Text(
                saveStatus.label,
                style = MaterialTheme.typography.labelSmall,
                color = if (saveStatus == SaveStatus.SAVED) MaterialTheme.colorScheme.onTertiaryContainer
                else MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}
