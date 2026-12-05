package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Preview
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.PageEntity
import com.example.pdf.PdfExportScope
import com.example.viewmodel.PdfPreviewUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfExportOptionsSheet(
    currentPage: PageEntity,
    sectionTitle: String,
    sectionPages: List<PageEntity>,
    notebookTitle: String,
    onDismiss: () -> Unit,
    onGeneratePreview: (PdfExportScope, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedScopeIndex by remember { mutableIntStateOf(0) } // 0=Current, 1=Selected, 2=Section, 3=Notebook
    var fileName by remember {
        mutableStateOf("${currentPage.title.ifBlank { "FolioNote" }}.pdf")
    }
    val checkedIds = remember(sectionPages) {
        mutableStateListOf(currentPage.id)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    Icons.Outlined.PictureAsPdf,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(28.dp)
                )
                Column {
                    Text("Export to A4 PDF", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Offline lossless vector & image A4 PDF export",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = fileName,
                onValueChange = { fileName = it },
                label = { Text("PDF File Name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pdf_filename_input")
            )

            Text("Export Scope", style = MaterialTheme.typography.titleSmall)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val options = listOf(
                    "1. Current Page (${currentPage.title})",
                    "2. Selected Pages (${checkedIds.size} selected)",
                    "3. Entire Section ($sectionTitle • ${sectionPages.size} pages)",
                    "4. Entire Notebook ($notebookTitle)"
                )
                options.forEachIndexed { idx, label ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selectedScopeIndex == idx) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainer,
                        border = if (selectedScopeIndex == idx) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedScopeIndex = idx
                                fileName = when (idx) {
                                    0 -> "${currentPage.title}.pdf"
                                    1 -> "${sectionTitle}_Selected.pdf"
                                    2 -> "$sectionTitle.pdf"
                                    else -> "$notebookTitle.pdf"
                                }
                            }
                            .testTag("pdf_scope_$idx")
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (selectedScopeIndex == idx) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            if (selectedScopeIndex == 1) {
                HorizontalDivider()
                Text("Select Pages in $sectionTitle", style = MaterialTheme.typography.titleSmall)
                sectionPages.forEachIndexed { idx, pg ->
                    val isChecked = checkedIds.contains(pg.id)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (isChecked) {
                                    if (checkedIds.size > 1) checkedIds.remove(pg.id)
                                } else {
                                    checkedIds.add(pg.id)
                                }
                            }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { checked ->
                                if (checked) {
                                    if (!checkedIds.contains(pg.id)) checkedIds.add(pg.id)
                                } else if (checkedIds.size > 1) {
                                    checkedIds.remove(pg.id)
                                }
                            }
                        )
                        Text("Page ${idx + 1}: ${pg.title}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = {
                    val scope = when (selectedScopeIndex) {
                        0 -> PdfExportScope.CurrentPage(currentPage)
                        1 -> PdfExportScope.SelectedPages(
                            sectionPages.filter { checkedIds.contains(it.id) }.ifEmpty { listOf(currentPage) }
                        )
                        2 -> PdfExportScope.EntireSection(sectionTitle, sectionPages)
                        else -> PdfExportScope.EntireNotebook(notebookTitle, sectionPages)
                    }
                    onDismiss()
                    onGeneratePreview(scope, fileName)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("preview_pdf_btn")
            ) {
                Icon(Icons.Outlined.Preview, contentDescription = null)
                Text("  Preview A4 PDF")
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfPreviewDialog(
    state: PdfPreviewUiState,
    onSaveToDevice: (String) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("PDF Preview", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "${state.suggestedFileName} • ${state.scopeLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Outlined.Close, contentDescription = "Close preview")
                        }
                    },
                    actions = {
                        Button(
                            onClick = { onSaveToDevice(state.suggestedFileName) },
                            enabled = !state.isGenerating && state.generatedPdf != null,
                            modifier = Modifier
                                .padding(end = 10.dp)
                                .testTag("save_pdf_choose_location_btn")
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(" Save PDF...")
                        }
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(innerPadding)
            ) {
                if (state.isGenerating) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator()
                        Text("Rendering exact A4 PDF pages...")
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        state.exportMessage?.let { msg ->
                            item {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        msg,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }

                        itemsIndexed(state.previewBitmaps) { idx, bmp ->
                            val dims = state.generatedPdf?.pagesMeta?.getOrNull(idx)
                            val aspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    shadowElevation = 6.dp,
                                    color = Color.White,
                                    modifier = Modifier
                                        .fillMaxWidth(if (aspect > 1f) 0.96f else 0.85f)
                                        .aspectRatio(aspect)
                                ) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "PDF Preview Page ${idx + 1}",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Text(
                                    "PDF Page ${idx + 1} of ${state.previewBitmaps.size}" +
                                        (dims?.let { " • A4 (${it.first} × ${it.second} pt)" } ?: ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
