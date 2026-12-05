package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CloseFullscreen
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.HorizontalRule
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.DrawingTool
import com.example.model.ShapeType
import com.example.ui.theme.InkPaletteColors
import com.example.viewmodel.EditorToolState
import kotlin.math.roundToInt

@Composable
fun WritingRibbonToolbar(
    toolState: EditorToolState,
    canUndo: Boolean,
    canRedo: Boolean,
    stylusOnlyMode: Boolean,
    onSelectTool: (DrawingTool) -> Unit,
    onSelectShape: (ShapeType) -> Unit,
    onSelectColor: (Long) -> Unit,
    onSelectWidth: (Float) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onPaste: () -> Unit,
    onPickImage: () -> Unit,
    onToggleStylusOnly: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var shapeMenuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Row 1: Primary Tools & Insert Objects
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ToolButton(
                    icon = Icons.Outlined.NearMe,
                    label = "Select",
                    selected = toolState.activeTool == DrawingTool.SELECT,
                    testTag = "tool_select",
                    onClick = { onSelectTool(DrawingTool.SELECT) }
                )
                ToolButton(
                    icon = Icons.Outlined.Create,
                    label = "Pen",
                    selected = toolState.activeTool == DrawingTool.PEN,
                    testTag = "tool_pen",
                    onClick = { onSelectTool(DrawingTool.PEN) }
                )
                ToolButton(
                    icon = Icons.Outlined.Brush,
                    label = "Pencil",
                    selected = toolState.activeTool == DrawingTool.PENCIL,
                    testTag = "tool_pencil",
                    onClick = { onSelectTool(DrawingTool.PENCIL) }
                )
                ToolButton(
                    icon = Icons.Outlined.BorderColor,
                    label = "Highlight",
                    selected = toolState.activeTool == DrawingTool.HIGHLIGHTER,
                    testTag = "tool_highlighter",
                    onClick = { onSelectTool(DrawingTool.HIGHLIGHTER) }
                )
                ToolButton(
                    icon = Icons.Outlined.AutoFixHigh,
                    label = "Eraser",
                    selected = toolState.activeTool == DrawingTool.ERASER,
                    testTag = "tool_eraser",
                    onClick = { onSelectTool(DrawingTool.ERASER) }
                )

                ToolbarDivider()

                ToolButton(
                    icon = Icons.Outlined.TextFields,
                    label = "Text",
                    selected = toolState.activeTool == DrawingTool.TEXT,
                    testTag = "tool_text",
                    onClick = { onSelectTool(DrawingTool.TEXT) }
                )

                Box {
                    ToolButton(
                        icon = Icons.Outlined.Category,
                        label = toolState.selectedShapeType.label,
                        selected = toolState.activeTool == DrawingTool.SHAPE,
                        testTag = "tool_shape",
                        onClick = {
                            if (toolState.activeTool == DrawingTool.SHAPE) {
                                shapeMenuExpanded = true
                            } else {
                                onSelectTool(DrawingTool.SHAPE)
                                shapeMenuExpanded = true
                            }
                        }
                    )
                    DropdownMenu(
                        expanded = shapeMenuExpanded,
                        onDismissRequest = { shapeMenuExpanded = false }
                    ) {
                        ShapeType.entries.forEach { st ->
                            DropdownMenuItem(
                                text = { Text(st.label) },
                                onClick = {
                                    shapeMenuExpanded = false
                                    onSelectShape(st)
                                }
                            )
                        }
                    }
                }

                ToolButton(
                    icon = Icons.Outlined.HorizontalRule,
                    label = "Line",
                    selected = toolState.activeTool == DrawingTool.LINE,
                    testTag = "tool_line",
                    onClick = { onSelectTool(DrawingTool.LINE) }
                )
                ToolButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowForward,
                    label = "Arrow",
                    selected = toolState.activeTool == DrawingTool.ARROW,
                    testTag = "tool_arrow",
                    onClick = { onSelectTool(DrawingTool.ARROW) }
                )
                ToolButton(
                    icon = Icons.Outlined.TableChart,
                    label = "Table",
                    selected = toolState.activeTool == DrawingTool.TABLE,
                    testTag = "tool_table",
                    onClick = { onSelectTool(DrawingTool.TABLE) }
                )
                ToolButton(
                    icon = Icons.Outlined.Functions,
                    label = "Math",
                    selected = toolState.activeTool == DrawingTool.EQUATION,
                    testTag = "tool_equation",
                    onClick = { onSelectTool(DrawingTool.EQUATION) }
                )
                ToolButton(
                    icon = Icons.Outlined.Image,
                    label = "Image",
                    selected = false,
                    testTag = "tool_image",
                    onClick = onPickImage
                )

                ToolbarDivider()

                IconButton(
                    onClick = onUndo,
                    enabled = canUndo,
                    modifier = Modifier.testTag("undo_btn")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo")
                }
                IconButton(
                    onClick = onRedo,
                    enabled = canRedo,
                    modifier = Modifier.testTag("redo_btn")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = "Redo")
                }
                if (toolState.clipboardElement != null) {
                    IconButton(
                        onClick = onPaste,
                        modifier = Modifier.testTag("paste_btn")
                    ) {
                        Icon(Icons.Outlined.ContentPaste, contentDescription = "Paste element")
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Row 2: Color Swatches, Stroke Widths, Stylus-Only Palm Rejection toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val activeColor = if (toolState.activeTool == DrawingTool.HIGHLIGHTER) {
                    toolState.highlighterColorArgb
                } else {
                    toolState.strokeColorArgb
                }
                val palette = if (toolState.activeTool == DrawingTool.HIGHLIGHTER) {
                    InkPaletteColors.drop(8)
                } else {
                    InkPaletteColors.take(8)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                    palette.forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .border(
                                    width = if (c == activeColor) 2.5.dp else 1.dp,
                                    color = if (c == activeColor) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape
                                )
                                .clickable { onSelectColor(c) }
                        )
                    }
                }

                ToolbarDivider()

                val widths = if (toolState.activeTool == DrawingTool.HIGHLIGHTER) {
                    listOf(4f to "4mm", 7f to "7mm", 11f to "11mm")
                } else {
                    listOf(0.4f to "Fine", 0.7f to "Med", 1.4f to "Bold", 2.6f to "Marker")
                }
                val currentW = if (toolState.activeTool == DrawingTool.HIGHLIGHTER) {
                    toolState.highlighterWidthMm
                } else {
                    toolState.strokeWidthMm
                }

                widths.forEach { (wVal, wLabel) ->
                    val isSel = kotlin.math.abs(currentW - wVal) < 0.15f
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                        border = if (isSel) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier.clickable { onSelectWidth(wVal) }
                    ) {
                        Text(
                            wLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                ToolbarDivider()

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (stylusOnlyMode) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.clickable { onToggleStylusOnly(!stylusOnlyMode) }
                ) {
                    Text(
                        if (stylusOnlyMode) "Stylus Only: ON" else "Touch + Stylus",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (stylusOnlyMode) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun FullScreenFloatingToolbar(
    toolState: EditorToolState,
    pageIndex: Int,
    totalPages: Int,
    zoomScale: Float,
    canUndo: Boolean,
    canRedo: Boolean,
    onSelectTool: (DrawingTool) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onZoomChange: (Float) -> Unit,
    onToggleOrientation: () -> Unit,
    onHideAllToolbars: () -> Unit,
    onExitFullScreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ToolButton(Icons.Outlined.Create, "Pen", toolState.activeTool == DrawingTool.PEN, "fs_pen") {
                    onSelectTool(DrawingTool.PEN)
                }
                ToolButton(Icons.Outlined.Brush, "Pencil", toolState.activeTool == DrawingTool.PENCIL, "fs_pencil") {
                    onSelectTool(DrawingTool.PENCIL)
                }
                ToolButton(Icons.Outlined.BorderColor, "Hi-Lite", toolState.activeTool == DrawingTool.HIGHLIGHTER, "fs_hi") {
                    onSelectTool(DrawingTool.HIGHLIGHTER)
                }
                ToolButton(Icons.Outlined.AutoFixHigh, "Erase", toolState.activeTool == DrawingTool.ERASER, "fs_erase") {
                    onSelectTool(DrawingTool.ERASER)
                }
                ToolButton(Icons.Outlined.TextFields, "Text", toolState.activeTool == DrawingTool.TEXT, "fs_text") {
                    onSelectTool(DrawingTool.TEXT)
                }
                ToolButton(Icons.Outlined.NearMe, "Select", toolState.activeTool == DrawingTool.SELECT, "fs_select") {
                    onSelectTool(DrawingTool.SELECT)
                }

                ToolbarDivider()

                IconButton(onClick = onUndo, enabled = canUndo) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo")
                }
                IconButton(onClick = onRedo, enabled = canRedo) {
                    Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = "Redo")
                }

                ToolbarDivider()

                // Page switcher inside Full Screen
                IconButton(onClick = onPrevPage, enabled = pageIndex > 1) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Previous page")
                }
                Text("$pageIndex/$totalPages", style = MaterialTheme.typography.labelSmall)
                IconButton(onClick = onNextPage, enabled = pageIndex < totalPages) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Next page")
                }

                ToolbarDivider()

                // Zoom Controls
                IconButton(onClick = { onZoomChange(zoomScale - 0.25f) }) {
                    Icon(Icons.Outlined.ZoomOut, contentDescription = "Zoom out")
                }
                Text(
                    "${(zoomScale * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .clickable { onZoomChange(1.0f) }
                        .padding(horizontal = 4.dp)
                )
                IconButton(onClick = { onZoomChange(zoomScale + 0.25f) }) {
                    Icon(Icons.Outlined.ZoomIn, contentDescription = "Zoom in")
                }

                IconButton(onClick = onToggleOrientation) {
                    Icon(Icons.Outlined.ScreenRotation, contentDescription = "Switch Portrait/Landscape")
                }
            }

            ToolbarDivider()

            IconButton(
                onClick = onHideAllToolbars,
                modifier = Modifier.testTag("hide_all_toolbars_btn")
            ) {
                Icon(Icons.Outlined.VisibilityOff, contentDescription = "Hide all toolbars")
            }

            IconButton(
                onClick = onExitFullScreen,
                modifier = Modifier.testTag("exit_fullscreen_btn")
            ) {
                Icon(Icons.Outlined.CloseFullscreen, contentDescription = "Exit full screen")
            }
        }
    }
}

@Composable
fun ZenModeRestorePill(
    onShowToolbars: () -> Unit,
    onExitFullScreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .navigationBarsPadding()
            .padding(14.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                onClick = onShowToolbars,
                modifier = Modifier.testTag("restore_toolbars_btn")
            ) {
                Icon(Icons.Outlined.Visibility, contentDescription = "Show toolbars")
            }
            IconButton(onClick = onExitFullScreen) {
                Icon(Icons.Outlined.CloseFullscreen, contentDescription = "Exit full screen")
            }
        }
    }
}

@Composable
private fun ToolButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(19.dp)
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ToolbarDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .width(1.dp)
            .height(24.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}
