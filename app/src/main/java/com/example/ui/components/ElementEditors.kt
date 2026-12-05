package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.model.PageElement
import com.example.model.ShapeType
import com.example.model.TextAlignOption
import com.example.ui.theme.InkPaletteColors
import kotlin.math.roundToInt

@Composable
fun TextBoxEditorDialog(
    element: PageElement.TextElement,
    onDismiss: () -> Unit,
    onSave: (PageElement.TextElement) -> Unit
) {
    var text by remember { mutableStateOf(element.text) }
    var fontSize by remember { mutableFloatStateOf(element.fontSizePt) }
    var isBold by remember { mutableStateOf(element.isBold) }
    var isItalic by remember { mutableStateOf(element.isItalic) }
    var isUnderline by remember { mutableStateOf(element.isUnderline) }
    var alignment by remember { mutableStateOf(element.alignment) }
    var colorArgb by remember { mutableLongStateOf(element.colorArgb) }
    var hasCardBg by remember { mutableStateOf(element.backgroundArgb != 0x00000000L) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Text Box") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Note text") },
                    minLines = 3,
                    maxLines = 7,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("text_box_input")
                )

                // Formatting toggles
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = isBold,
                        onClick = { isBold = !isBold },
                        label = { Icon(Icons.Outlined.FormatBold, contentDescription = "Bold") }
                    )
                    FilterChip(
                        selected = isItalic,
                        onClick = { isItalic = !isItalic },
                        label = { Icon(Icons.Outlined.FormatItalic, contentDescription = "Italic") }
                    )
                    FilterChip(
                        selected = isUnderline,
                        onClick = { isUnderline = !isUnderline },
                        label = { Icon(Icons.Outlined.FormatUnderlined, contentDescription = "Underline") }
                    )
                    FilterChip(
                        selected = alignment == TextAlignOption.LEFT,
                        onClick = { alignment = TextAlignOption.LEFT },
                        label = { Icon(Icons.AutoMirrored.Outlined.FormatAlignLeft, contentDescription = "Align Left") }
                    )
                    FilterChip(
                        selected = alignment == TextAlignOption.CENTER,
                        onClick = { alignment = TextAlignOption.CENTER },
                        label = { Icon(Icons.Outlined.FormatAlignCenter, contentDescription = "Align Center") }
                    )
                    FilterChip(
                        selected = alignment == TextAlignOption.RIGHT,
                        onClick = { alignment = TextAlignOption.RIGHT },
                        label = { Icon(Icons.AutoMirrored.Outlined.FormatAlignRight, contentDescription = "Align Right") }
                    )
                    FilterChip(
                        selected = hasCardBg,
                        onClick = { hasCardBg = !hasCardBg },
                        label = { Text("Tint Box") }
                    )
                }

                // Font Size
                Column {
                    Text(
                        "Font Size: ${fontSize.roundToInt()} pt",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = fontSize,
                        onValueChange = { fontSize = it },
                        valueRange = 9f..32f
                    )
                }

                // Ink Color Row
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InkPaletteColors.take(8).forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .border(
                                    width = if (c == colorArgb) 3.dp else 1.dp,
                                    color = if (c == colorArgb) MaterialTheme.colorScheme.primary else Color.Gray,
                                    shape = CircleShape
                                )
                                .clickable { colorArgb = c }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val lineCount = maxOf(1, text.lines().size)
                    val suggestedH = maxOf(element.heightMm, (lineCount * fontSize * 0.5f) + 10f)
                    onSave(
                        element.copy(
                            text = text,
                            fontSizePt = fontSize,
                            isBold = isBold,
                            isItalic = isItalic,
                            isUnderline = isUnderline,
                            alignment = alignment,
                            colorArgb = colorArgb,
                            backgroundArgb = if (hasCardBg) 0xFFF1F5F9L else 0x00000000L,
                            heightMm = suggestedH.coerceAtMost(240f)
                        )
                    )
                },
                modifier = Modifier.testTag("save_text_box_btn")
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun TableEditorDialog(
    element: PageElement.TableElement,
    onDismiss: () -> Unit,
    onSave: (PageElement.TableElement) -> Unit
) {
    var rows by remember { mutableIntStateOf(element.rows) }
    var cols by remember { mutableIntStateOf(element.cols) }
    var grid by remember {
        mutableStateOf(
            List(element.rows) { r ->
                List(element.cols) { c ->
                    element.cells.getOrNull(r)?.getOrNull(c) ?: ""
                }
            }
        )
    }

    fun resizeGrid(newR: Int, newC: Int) {
        val clampedR = newR.coerceIn(1, 8)
        val clampedC = newC.coerceIn(1, 6)
        rows = clampedR
        cols = clampedC
        grid = List(clampedR) { r ->
            List(clampedC) { c ->
                grid.getOrNull(r)?.getOrNull(c) ?: if (r == 0) "Col ${c + 1}" else ""
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Table ($rows × $cols)") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Rows", style = MaterialTheme.typography.labelMedium)
                        IconButton(onClick = { resizeGrid(rows - 1, cols) }) {
                            Icon(Icons.Outlined.Remove, contentDescription = "Remove row")
                        }
                        Text("$rows")
                        IconButton(onClick = { resizeGrid(rows + 1, cols) }) {
                            Icon(Icons.Outlined.Add, contentDescription = "Add row")
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Cols", style = MaterialTheme.typography.labelMedium)
                        IconButton(onClick = { resizeGrid(rows, cols - 1) }) {
                            Icon(Icons.Outlined.Remove, contentDescription = "Remove column")
                        }
                        Text("$cols")
                        IconButton(onClick = { resizeGrid(rows, cols + 1) }) {
                            Icon(Icons.Outlined.Add, contentDescription = "Add column")
                        }
                    }
                }

                Column(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (r in 0 until rows) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (c in 0 until cols) {
                                OutlinedTextField(
                                    value = grid[r][c],
                                    onValueChange = { updated ->
                                        grid = grid.mapIndexed { ri, rowList ->
                                            if (ri != r) rowList else rowList.mapIndexed { ci, valStr ->
                                                if (ci == c) updated else valStr
                                            }
                                        }
                                    },
                                    label = { Text(if (r == 0) "H${c + 1}" else "R${r}C${c + 1}") },
                                    singleLine = true,
                                    modifier = Modifier.width(105.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        element.copy(
                            rows = rows,
                            cols = cols,
                            cells = grid,
                            heightMm = maxOf(element.heightMm, rows * 13f)
                        )
                    )
                },
                modifier = Modifier.testTag("save_table_btn")
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EquationEditorDialog(
    element: PageElement.EquationElement,
    onDismiss: () -> Unit,
    onSave: (PageElement.EquationElement) -> Unit
) {
    var expression by remember { mutableStateOf(element.expression) }
    var fontSize by remember { mutableFloatStateOf(element.fontSizePt) }
    val mathSymbols = listOf(
        "∑", "∫", "√", "π", "α", "β", "θ", "Δ", "∞", "≤", "≥", "≠",
        "±", "×", "÷", "²", "³", "½", "→", "∈", "∀", "∂"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mathematical Equation") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = expression,
                    onValueChange = { expression = it },
                    label = { Text("Expression") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("equation_input")
                )

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = expression.ifBlank { "Preview" },
                        fontFamily = FontFamily.Serif,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                Text("Quick Math Symbols", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    mathSymbols.forEach { sym ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.clickable { expression += sym }
                        ) {
                            Text(
                                text = sym,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Column {
                    Text("Size: ${fontSize.roundToInt()} pt", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = fontSize,
                        onValueChange = { fontSize = it },
                        valueRange = 11f..28f
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        element.copy(
                            expression = expression.ifBlank { "E = mc²" },
                            fontSizePt = fontSize
                        )
                    )
                },
                modifier = Modifier.testTag("save_equation_btn")
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShapeEditorDialog(
    element: PageElement.ShapeElement,
    onDismiss: () -> Unit,
    onSave: (PageElement.ShapeElement) -> Unit
) {
    var shapeType by remember { mutableStateOf(element.shapeType) }
    var strokeColor by remember { mutableLongStateOf(element.strokeColorArgb) }
    var hasFill by remember { mutableStateOf(element.fillColorArgb != 0x00000000L) }
    var strokeWidth by remember { mutableFloatStateOf(element.strokeWidthMm) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Shape Properties") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Shape", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ShapeType.entries.forEach { st ->
                        FilterChip(
                            selected = shapeType == st,
                            onClick = { shapeType = st },
                            label = { Text(st.label) }
                        )
                    }
                }

                FilterChip(
                    selected = hasFill,
                    onClick = { hasFill = !hasFill },
                    label = { Text("Soft Tint Fill") }
                )

                Text("Stroke Color", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InkPaletteColors.take(8).forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .border(
                                    width = if (c == strokeColor) 3.dp else 1.dp,
                                    color = if (c == strokeColor) MaterialTheme.colorScheme.primary else Color.Gray,
                                    shape = CircleShape
                                )
                                .clickable { strokeColor = c }
                        )
                    }
                }

                Text("Border Thickness: ${"%.1f".format(strokeWidth)} mm", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = strokeWidth,
                    onValueChange = { strokeWidth = it },
                    valueRange = 0.3f..3.0f
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val fillArgb = if (hasFill) {
                        (strokeColor and 0x00FFFFFFL) or 0x2A000000L
                    } else 0x00000000L
                    onSave(
                        element.copy(
                            shapeType = shapeType,
                            strokeColorArgb = strokeColor,
                            fillColorArgb = fillArgb,
                            strokeWidthMm = strokeWidth
                        )
                    )
                }
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
