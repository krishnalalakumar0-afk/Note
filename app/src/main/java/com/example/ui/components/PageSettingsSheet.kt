package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.PageEntity
import com.example.model.MarginPreset
import com.example.model.PageOrientation
import com.example.model.PaperTemplate
import com.example.model.PaperTint

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PageSettingsSheet(
    page: PageEntity,
    onDismiss: () -> Unit,
    onRenamePage: (String) -> Unit,
    onUpdateStyle: (
        orientation: PageOrientation?,
        template: PaperTemplate?,
        paperTint: PaperTint?,
        marginMm: Float?,
        showBorder: Boolean?,
        showPageNumber: Boolean?,
        isFavorite: Boolean?,
        tagsCsv: String?
    ) -> Unit,
    onInsertBlankAfter: () -> Unit,
    onDuplicatePage: () -> Unit,
    onMovePageUp: () -> Unit,
    onMovePageDown: () -> Unit,
    onDeletePage: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var titleText by remember(page.id, page.title) { mutableStateOf(page.title) }
    var tagsText by remember(page.id, page.tagsCsv) { mutableStateOf(page.tagsCsv) }

    val currOrientation = runCatching { PageOrientation.valueOf(page.orientation) }
        .getOrDefault(PageOrientation.PORTRAIT)
    val currTemplate = runCatching { PaperTemplate.valueOf(page.template) }
        .getOrDefault(PaperTemplate.RULED)
    val currTint = PaperTint.fromHex(page.paperColorHex)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("A4 Page Setup & Properties", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "ISO 216 Standard • ${currOrientation.widthMm.toInt()} × ${currOrientation.heightMm.toInt()} mm (1:1.414)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = {
                        onUpdateStyle(null, null, null, null, null, null, !page.isFavorite, null)
                    }
                ) {
                    Icon(
                        if (page.isFavorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                        contentDescription = "Toggle Favorite",
                        tint = if (page.isFavorite) Color(0xFFD97706) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Page Name
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = titleText,
                    onValueChange = { titleText = it },
                    label = { Text("Page Name") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("page_name_input")
                )
                Button(
                    onClick = { onRenamePage(titleText) },
                    modifier = Modifier.testTag("rename_page_confirm_btn")
                ) {
                    Text("Save")
                }
            }

            // Tags / Labels
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = tagsText,
                    onValueChange = { tagsText = it },
                    label = { Text("Tags / Labels (comma-separated)") },
                    placeholder = { Text("lecture, math, exam") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = { onUpdateStyle(null, null, null, null, null, null, null, tagsText) }
                ) {
                    Text("Set")
                }
            }

            HorizontalDivider()

            // A4 Orientation
            Text("A4 Orientation", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PageOrientation.entries.forEach { ori ->
                    FilterChip(
                        selected = currOrientation == ori,
                        onClick = { onUpdateStyle(ori, null, null, null, null, null, null, null) },
                        label = { Text("${ori.label} (${ori.widthMm.toInt()}×${ori.heightMm.toInt()}mm)") },
                        modifier = Modifier.testTag("orientation_${ori.name.lowercase()}")
                    )
                }
            }

            // Paper Template
            Text("Paper Template", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PaperTemplate.entries.forEach { tmpl ->
                    FilterChip(
                        selected = currTemplate == tmpl,
                        onClick = { onUpdateStyle(null, tmpl, null, null, null, null, null, null) },
                        label = { Text(tmpl.label) },
                        modifier = Modifier.testTag("template_${tmpl.name.lowercase()}")
                    )
                }
            }

            // Paper Background Color
            Text("Paper Background", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PaperTint.entries.forEach { tint ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = if (currTint == tint) 2.dp else 1.dp,
                                color = if (currTint == tint) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                onUpdateStyle(null, null, tint, null, null, null, null, null)
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(Color(tint.argb))
                                .border(1.dp, Color.Gray, CircleShape)
                        )
                        Text(tint.label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Margins
            Text("Page Margins", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MarginPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = kotlin.math.abs(page.marginMm - preset.mm) < 0.5f,
                        onClick = { onUpdateStyle(null, null, null, preset.mm, null, null, null, null) },
                        label = { Text(preset.label) }
                    )
                }
            }

            // Toggles: Border & Page Numbering
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Show Page Margin Border", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = page.showBorder,
                    onCheckedChange = {
                        onUpdateStyle(null, null, null, null, it, null, null, null)
                    }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Automatic Page Numbering", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = page.showPageNumber,
                    onCheckedChange = {
                        onUpdateStyle(null, null, null, null, null, it, null, null)
                    }
                )
            }

            HorizontalDivider()

            // Page Management Actions
            Text("Page Management", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = {
                    onInsertBlankAfter()
                    onDismiss()
                }) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" Insert Blank After")
                }
                OutlinedButton(onClick = {
                    onDuplicatePage()
                    onDismiss()
                }) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" Duplicate")
                }
                OutlinedButton(onClick = onMovePageUp) {
                    Icon(Icons.Outlined.ArrowUpward, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" Move Up")
                }
                OutlinedButton(onClick = onMovePageDown) {
                    Icon(Icons.Outlined.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" Move Down")
                }
                OutlinedButton(
                    onClick = {
                        onDeletePage()
                        onDismiss()
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" Delete Page")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
