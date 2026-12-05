package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import com.example.R
import com.example.data.local.NotebookEntity
import com.example.data.local.PageEntity
import com.example.data.local.PageSearchResult
import com.example.data.local.SectionEntity
import com.example.model.PageOrientation
import com.example.model.PaperTemplate
import com.example.ui.theme.NotebookTabColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NavigationPane(
    notebooks: List<NotebookEntity>,
    sections: List<SectionEntity>,
    pages: List<PageEntity>,
    recentPages: List<PageSearchResult>,
    favoritePages: List<PageSearchResult>,
    searchQuery: String,
    searchResults: List<PageSearchResult>,
    selectedNotebookId: String?,
    selectedSectionId: String?,
    selectedPageId: String?,
    onSearchQueryChange: (String) -> Unit,
    onSelectNotebook: (String) -> Unit,
    onSelectSection: (String) -> Unit,
    onSelectPage: (String, String?, String?) -> Unit,
    onCreateNotebook: (String, String) -> Unit,
    onRenameNotebook: (String, String, String) -> Unit,
    onDeleteNotebook: (String) -> Unit,
    onCreateSection: (String, String) -> Unit,
    onRenameSection: (String, String, String) -> Unit,
    onDeleteSection: (String) -> Unit,
    onCreatePage: (Boolean, PaperTemplate) -> Unit,
    onDuplicatePage: (String) -> Unit,
    onDeletePage: (String) -> Unit,
    onMovePageOrder: (String, Int) -> Unit,
    onClosePane: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Notebooks, 1=Recent, 2=Favorites
    var showCreateNotebook by remember { mutableStateOf(false) }
    var editingNotebook by remember { mutableStateOf<NotebookEntity?>(null) }
    var showCreateSection by remember { mutableStateOf(false) }
    var editingSection by remember { mutableStateOf<SectionEntity?>(null) }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface)
            .padding(12.dp)
            .testTag("navigation_pane")
    ) {
        // Header + Search
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "FolioNote",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )
            if (onClosePane != null) {
                IconButton(onClick = onClosePane) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close sidebar")
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Search titles, text, tags...") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("global_search_input")
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (searchQuery.isNotBlank()) {
            Text(
                "Search Results (${searchResults.size})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            SearchResultList(
                results = searchResults,
                emptyMessage = "No pages matching \"$searchQuery\"",
                onSelect = { res ->
                    onSelectPage(res.pageId, res.notebookId, res.sectionId)
                    onClosePane?.invoke()
                }
            )
            return
        }

        // Tabs: Notebooks | Recent | Starred
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Notebooks", maxLines = 1) },
                icon = { Icon(Icons.Outlined.Book, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Recent", maxLines = 1) },
                icon = { Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Starred", maxLines = 1) },
                icon = { Icon(Icons.Outlined.Star, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        when (selectedTab) {
            1 -> SearchResultList(
                results = recentPages,
                emptyMessage = "Recently opened pages will appear here",
                onSelect = { res ->
                    onSelectPage(res.pageId, res.notebookId, res.sectionId)
                    onClosePane?.invoke()
                }
            )
            2 -> SearchResultList(
                results = favoritePages,
                emptyMessage = "Star any A4 page in Page Setup to pin it here",
                onSelect = { res ->
                    onSelectPage(res.pageId, res.notebookId, res.sectionId)
                    onClosePane?.invoke()
                }
            )
            else -> {
                // 1. Notebooks strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("NOTEBOOKS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(
                        onClick = { showCreateNotebook = true },
                        modifier = Modifier.testTag("add_notebook_btn")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" Notebook")
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(notebooks, key = { it.id }) { nb ->
                        val isSel = nb.id == selectedNotebookId
                        val nbColor = parseHexColor(nb.colorHex)
                        var menuOpen by remember { mutableStateOf(false) }
                        Box {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSel) nbColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(
                                    width = if (isSel) 1.5.dp else 1.dp,
                                    color = if (isSel) nbColor else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .clickable { onSelectNotebook(nb.id) }
                                    .testTag("notebook_chip_${nb.title}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(nbColor)
                                    )
                                    Text(
                                        nb.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    IconButton(
                                        onClick = { menuOpen = true },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(Icons.Outlined.MoreVert, contentDescription = "Notebook options", modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("Rename / Color") },
                                    leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                                    onClick = {
                                        menuOpen = false
                                        editingNotebook = nb
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete Notebook") },
                                    leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
                                    onClick = {
                                        menuOpen = false
                                        onDeleteNotebook(nb.id)
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(8.dp))

                // 2. Colored Section Tabs (OneNote style)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("SECTIONS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(
                        onClick = { showCreateSection = true },
                        modifier = Modifier.testTag("add_section_btn")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" Section")
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    sections.forEach { sec ->
                        val isSel = sec.id == selectedSectionId
                        val secColor = parseHexColor(sec.colorHex)
                        var secMenuOpen by remember { mutableStateOf(false) }
                        Box {
                            Surface(
                                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 3.dp, bottomEnd = 3.dp),
                                color = if (isSel) secColor else secColor.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .clickable { onSelectSection(sec.id) }
                                    .testTag("section_tab_${sec.title}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        sec.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isSel) Color.White else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    IconButton(
                                        onClick = { secMenuOpen = true },
                                        modifier = Modifier.size(22.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.MoreVert,
                                            contentDescription = "Section options",
                                            tint = if (isSel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                            DropdownMenu(expanded = secMenuOpen, onDismissRequest = { secMenuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("Rename / Color") },
                                    leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                                    onClick = {
                                        secMenuOpen = false
                                        editingSection = sec
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete Section") },
                                    leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
                                    onClick = {
                                        secMenuOpen = false
                                        onDeleteSection(sec.id)
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 3. Pages in Section + Add / Insert Blank Page
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilledTonalButton(
                        onClick = { onCreatePage(false, PaperTemplate.RULED) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("add_page_btn")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" New Page", maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = { onCreatePage(true, PaperTemplate.BLANK) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("insert_blank_page_btn")
                    ) {
                        Icon(Icons.Outlined.NoteAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" Blank After", maxLines = 1)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(pages, key = { _, p -> p.id }) { idx, pg ->
                        val isSel = pg.id == selectedPageId
                        val ori = runCatching { PageOrientation.valueOf(pg.orientation) }
                            .getOrDefault(PageOrientation.PORTRAIT)
                        var pgMenuOpen by remember { mutableStateOf(false) }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = if (isSel) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectPage(pg.id, null, null)
                                    onClosePane?.invoke()
                                }
                                .testTag("page_item_${pg.title}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Text(
                                        "${idx + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            pg.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (pg.isFavorite) {
                                            Icon(
                                                Icons.Outlined.Star,
                                                contentDescription = "Favorite",
                                                tint = Color(0xFFD97706),
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        "A4 ${ori.label} • ${pg.template.lowercase().replaceFirstChar { it.uppercase() }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Box {
                                    IconButton(
                                        onClick = { pgMenuOpen = true },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Outlined.MoreVert, contentDescription = "Page actions", modifier = Modifier.size(18.dp))
                                    }
                                    DropdownMenu(expanded = pgMenuOpen, onDismissRequest = { pgMenuOpen = false }) {
                                        DropdownMenuItem(
                                            text = { Text("Duplicate Page") },
                                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                                            onClick = {
                                                pgMenuOpen = false
                                                onDuplicatePage(pg.id)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Move Up") },
                                            leadingIcon = { Icon(Icons.Outlined.ArrowUpward, contentDescription = null) },
                                            onClick = {
                                                pgMenuOpen = false
                                                onMovePageOrder(pg.id, -1)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Move Down") },
                                            leadingIcon = { Icon(Icons.Outlined.ArrowDownward, contentDescription = null) },
                                            onClick = {
                                                pgMenuOpen = false
                                                onMovePageOrder(pg.id, 1)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Delete Page") },
                                            leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
                                            onClick = {
                                                pgMenuOpen = false
                                                onDeletePage(pg.id)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateNotebook) {
        NameAndColorDialog(
            title = "New Notebook",
            initialName = "",
            initialColorHex = NotebookTabColors[notebooks.size % NotebookTabColors.size],
            onDismiss = { showCreateNotebook = false },
            onConfirm = { name, color ->
                showCreateNotebook = false
                onCreateNotebook(name, color)
            }
        )
    }

    editingNotebook?.let { nb ->
        NameAndColorDialog(
            title = "Edit Notebook",
            initialName = nb.title,
            initialColorHex = nb.colorHex,
            onDismiss = { editingNotebook = null },
            onConfirm = { name, color ->
                editingNotebook = null
                onRenameNotebook(nb.id, name, color)
            }
        )
    }

    if (showCreateSection) {
        NameAndColorDialog(
            title = "New Section",
            initialName = "",
            initialColorHex = NotebookTabColors[(sections.size + 2) % NotebookTabColors.size],
            onDismiss = { showCreateSection = false },
            onConfirm = { name, color ->
                showCreateSection = false
                onCreateSection(name, color)
            }
        )
    }

    editingSection?.let { sec ->
        NameAndColorDialog(
            title = "Edit Section",
            initialName = sec.title,
            initialColorHex = sec.colorHex,
            onDismiss = { editingSection = null },
            onConfirm = { name, color ->
                editingSection = null
                onRenameSection(sec.id, name, color)
            }
        )
    }
}

@Composable
private fun SearchResultList(
    results: List<PageSearchResult>,
    emptyMessage: String,
    onSelect: (PageSearchResult) -> Unit
) {
    if (results.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_notebook_1796462525537),
                contentDescription = "Empty notebook illustration",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
            Text(
                emptyMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items(results, key = { it.pageId }) { item ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(item) }
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Outlined.Description,
                        contentDescription = null,
                        tint = parseHexColor(item.notebookColorHex)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.pageTitle, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${item.notebookTitle} › ${item.sectionTitle}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (item.plainTextCache.isNotBlank()) {
                            Text(
                                item.plainTextCache.replace("\n", " "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NameAndColorDialog(
    title: String,
    initialName: String,
    initialColorHex: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var colorHex by remember { mutableStateOf(initialColorHex) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("name_dialog_input")
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NotebookTabColors.forEach { hex ->
                        val c = parseHexColor(hex)
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (hex.equals(colorHex, ignoreCase = true)) 3.dp else 1.dp,
                                    color = if (hex.equals(colorHex, ignoreCase = true)) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim(), colorHex) },
                modifier = Modifier.testTag("name_dialog_confirm")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

fun parseHexColor(hex: String): Color {
    return runCatching { Color(hex.toColorInt()) }.getOrDefault(Color(0xFF2B4C7E))
}
