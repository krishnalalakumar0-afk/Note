package com.example.ui.canvas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.local.LocalImageStore
import com.example.data.local.PageEntity
import com.example.model.DrawingTool
import com.example.model.InkStroke
import com.example.model.PageContentSerializer
import com.example.model.PageContentSnapshot
import com.example.model.PageElement
import com.example.model.PageOrientation
import com.example.model.StrokeKind
import com.example.model.StrokePoint
import com.example.pdf.A4PageRenderer
import com.example.viewmodel.EditorToolState
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun A4CanvasView(
    page: PageEntity,
    content: PageContentSnapshot,
    pageNumber: Int,
    totalPages: Int,
    toolState: EditorToolState,
    stylusOnlyMode: Boolean,
    zoomScale: Float,
    imageStore: LocalImageStore,
    onZoomChange: (Float) -> Unit,
    onCommitStroke: (InkStroke) -> Unit,
    onEraseStrokes: ((InkStroke) -> Boolean) -> Unit,
    onSelectElement: (String?) -> Unit,
    onAddElement: (PageElement, Boolean) -> Unit,
    onUpdateElement: (PageElement, Boolean) -> Unit,
    onCommitElementSnapshot: (PageContentSnapshot) -> Unit,
    onEditElement: (PageElement) -> Unit,
    onCopySelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    modifier: Modifier = Modifier
) {
    val orientation = remember(page.orientation) {
        runCatching { PageOrientation.valueOf(page.orientation) }
            .getOrDefault(PageOrientation.PORTRAIT)
    }

    var panOffset by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(page.id) {
        panOffset = Offset.Zero
    }
    LaunchedEffect(zoomScale) {
        if (zoomScale <= 1.01f) {
            panOffset = Offset.Zero
        }
    }

    // Live interactive gesture state
    val liveStrokePoints = remember { mutableStateListOf<StrokePoint>() }
    var liveLinePreview by remember { mutableStateOf<Pair<Offset, Offset>?>(null) }
    var liveEraserMm by remember { mutableStateOf<Offset?>(null) }

    // Keep latest callbacks/state accessible inside pointerInput without restarting it unnecessarily
    val currentContent by rememberUpdatedState(content)
    val currentToolState by rememberUpdatedState(toolState)
    val currentStylusOnly by rememberUpdatedState(stylusOnlyMode)
    val currentZoom by rememberUpdatedState(zoomScale)
    val currentOrientation by rememberUpdatedState(orientation)

    // Render entity combining persisted page metadata + live working strokes/elements
    val renderPage = remember(page, content) {
        page.copy(
            strokesJson = PageContentSerializer.serializeStrokes(content.strokes),
            elementsJson = PageContentSerializer.serializeElements(content.elements)
        )
    }

    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(12.dp)
            .testTag("a4_desk_container"),
        contentAlignment = Alignment.Center
    ) {
        val availW = constraints.maxWidth.toFloat().coerceAtLeast(100f)
        val availH = constraints.maxHeight.toFloat().coerceAtLeast(100f)
        val targetAspect = orientation.aspectRatio

        val (paperWidthPx, paperHeightPx) = if (availW / availH > targetAspect) {
            (availH * targetAspect) to availH
        } else {
            availW to (availW / targetAspect)
        }
        val paperWidthDp = with(density) { paperWidthPx.toDp() }
        val paperHeightDp = with(density) { paperHeightPx.toDp() }
        val pxPerMm = paperWidthPx / orientation.widthMm

        // Outer pinch/pan handler for 2-finger gestures anywhere on desk
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(page.id) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.size >= 2) {
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                if (abs(zoomChange - 1f) > 0.002f || panChange != Offset.Zero) {
                                    onZoomChange(currentZoom * zoomChange)
                                    panOffset += panChange
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            // Exact A4 Sheet Container (maintains 210:297 or 297:210 ratio strictly)
            Box(
                modifier = Modifier
                    .size(paperWidthDp, paperHeightDp)
                    .graphicsLayer {
                        scaleX = zoomScale
                        scaleY = zoomScale
                        translationX = panOffset.x
                        translationY = panOffset.y
                    }
                    .shadow(elevation = 10.dp, shape = RoundedCornerShape(2.dp))
                    .testTag("a4_paper_sheet")
                    .pointerInput(page.id, paperWidthPx, paperHeightPx) {
                        var activeDragMode = DragMode.NONE
                        var activeDragElementId: String? = null
                        var beforeSnapshot: PageContentSnapshot? = null
                        var lastMm = Offset.Zero
                        var startMm = Offset.Zero
                        var hasMoved = false

                        awaitEachGesture {
                            val firstDown = awaitFirstDown(requireUnconsumed = false)
                            val tool = currentToolState.activeTool
                            val isStylus = firstDown.type == PointerType.Stylus
                            val isBarrelEraser = firstDown.type == PointerType.Eraser

                            val downMm = Offset(
                                x = (firstDown.position.x / pxPerMm).coerceIn(0f, currentOrientation.widthMm),
                                y = (firstDown.position.y / pxPerMm).coerceIn(0f, currentOrientation.heightMm)
                            )
                            startMm = downMm
                            lastMm = downMm
                            hasMoved = false
                            activeDragMode = DragMode.NONE
                            activeDragElementId = null
                            beforeSnapshot = null

                            val shouldPanInsteadOfInk =
                                currentStylusOnly && firstDown.type == PointerType.Touch &&
                                    (tool == DrawingTool.PEN || tool == DrawingTool.PENCIL || tool == DrawingTool.HIGHLIGHTER)

                            if (isBarrelEraser || (tool == DrawingTool.ERASER && !shouldPanInsteadOfInk)) {
                                activeDragMode = DragMode.ERASE
                                liveEraserMm = downMm
                                eraseNearPoint(downMm, onEraseStrokes)
                            } else if (shouldPanInsteadOfInk) {
                                activeDragMode = DragMode.PAN
                            } else {
                                when (tool) {
                                    DrawingTool.PEN, DrawingTool.PENCIL, DrawingTool.HIGHLIGHTER -> {
                                        activeDragMode = DragMode.INK
                                        liveStrokePoints.clear()
                                        liveStrokePoints.add(
                                            StrokePoint(
                                                xMm = downMm.x,
                                                yMm = downMm.y,
                                                pressure = if (isStylus) firstDown.pressure.coerceIn(0.15f, 1f) else 0.5f
                                            )
                                        )
                                    }
                                    DrawingTool.LINE, DrawingTool.ARROW -> {
                                        activeDragMode = DragMode.LINE_DRAW
                                        liveLinePreview = downMm to downMm
                                    }
                                    DrawingTool.SELECT -> {
                                        val selectedId = currentToolState.selectedElementId
                                        val selectedEl = currentContent.elements.firstOrNull { it.id == selectedId }
                                        if (selectedEl != null && isOnResizeHandle(selectedEl, downMm, pxPerMm)) {
                                            activeDragMode = DragMode.RESIZE_ELEMENT
                                            activeDragElementId = selectedEl.id
                                            beforeSnapshot = currentContent
                                        } else {
                                            val hit = hitTestElement(currentContent.elements, downMm)
                                            if (hit != null) {
                                                onSelectElement(hit.id)
                                                activeDragMode = DragMode.MOVE_ELEMENT
                                                activeDragElementId = hit.id
                                                beforeSnapshot = currentContent
                                            } else {
                                                onSelectElement(null)
                                                activeDragMode = DragMode.PAN
                                            }
                                        }
                                    }
                                    DrawingTool.TEXT,
                                    DrawingTool.SHAPE,
                                    DrawingTool.TABLE,
                                    DrawingTool.EQUATION,
                                    DrawingTool.IMAGE -> {
                                        activeDragMode = DragMode.TAP_INSERT
                                    }
                                    DrawingTool.ERASER -> Unit
                                }
                            }

                            var cancelledForMultiTouch = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.size >= 2) {
                                    // Cancel provisional ink / line when 2nd finger lands for pinch-zoom
                                    if (activeDragMode == DragMode.INK && liveStrokePoints.size < 8) {
                                        liveStrokePoints.clear()
                                        cancelledForMultiTouch = true
                                    } else if (activeDragMode == DragMode.LINE_DRAW) {
                                        liveLinePreview = null
                                        cancelledForMultiTouch = true
                                    }
                                    activeDragMode = DragMode.NONE
                                    break
                                }

                                val change = event.changes.firstOrNull { it.id == firstDown.id }
                                    ?: event.changes.firstOrNull() ?: break
                                if (!change.pressed) break

                                val currMm = Offset(
                                    x = (change.position.x / pxPerMm).coerceIn(0f, currentOrientation.widthMm),
                                    y = (change.position.y / pxPerMm).coerceIn(0f, currentOrientation.heightMm)
                                )
                                val deltaMm = currMm - lastMm
                                if (hypot(currMm.x - startMm.x, currMm.y - startMm.y) > 1.2f) {
                                    hasMoved = true
                                }

                                when (activeDragMode) {
                                    DragMode.INK -> {
                                        val last = liveStrokePoints.lastOrNull()
                                        if (last == null || hypot(currMm.x - last.xMm, currMm.y - last.yMm) > 0.35f) {
                                            liveStrokePoints.add(
                                                StrokePoint(
                                                    xMm = currMm.x,
                                                    yMm = currMm.y,
                                                    pressure = if (change.type == PointerType.Stylus) {
                                                        change.pressure.coerceIn(0.15f, 1f)
                                                    } else 0.5f
                                                )
                                            )
                                        }
                                        change.consume()
                                    }
                                    DragMode.ERASE -> {
                                        liveEraserMm = currMm
                                        eraseNearPoint(currMm, onEraseStrokes)
                                        change.consume()
                                    }
                                    DragMode.LINE_DRAW -> {
                                        liveLinePreview = startMm to currMm
                                        change.consume()
                                    }
                                    DragMode.MOVE_ELEMENT -> {
                                        val id = activeDragElementId
                                        val el = currentContent.elements.firstOrNull { it.id == id }
                                        if (el != null && (abs(deltaMm.x) > 0.01f || abs(deltaMm.y) > 0.01f)) {
                                            val moved = moveElementBy(el, deltaMm.x, deltaMm.y, currentOrientation)
                                            onUpdateElement(moved, false)
                                        }
                                        change.consume()
                                    }
                                    DragMode.RESIZE_ELEMENT -> {
                                        val id = activeDragElementId
                                        val el = currentContent.elements.firstOrNull { it.id == id }
                                        if (el != null && (abs(deltaMm.x) > 0.01f || abs(deltaMm.y) > 0.01f)) {
                                            val resized = resizeElementTo(el, currMm, currentOrientation)
                                            onUpdateElement(resized, false)
                                        }
                                        change.consume()
                                    }
                                    DragMode.PAN -> {
                                        if (currentZoom > 1.02f) {
                                            val screenDelta = (change.position - change.previousPosition) * currentZoom
                                            panOffset += screenDelta
                                            change.consume()
                                        }
                                    }
                                    DragMode.TAP_INSERT, DragMode.NONE -> Unit
                                }
                                lastMm = currMm
                            }

                            // Pointer up finalization
                            if (!cancelledForMultiTouch) {
                                when (activeDragMode) {
                                    DragMode.INK -> {
                                        if (liveStrokePoints.isNotEmpty()) {
                                            val kind = when (tool) {
                                                DrawingTool.HIGHLIGHTER -> StrokeKind.HIGHLIGHTER
                                                DrawingTool.PENCIL -> StrokeKind.PENCIL
                                                else -> StrokeKind.PEN
                                            }
                                            val color = if (kind == StrokeKind.HIGHLIGHTER) {
                                                currentToolState.highlighterColorArgb
                                            } else {
                                                currentToolState.strokeColorArgb
                                            }
                                            val width = if (kind == StrokeKind.HIGHLIGHTER) {
                                                currentToolState.highlighterWidthMm
                                            } else {
                                                currentToolState.strokeWidthMm
                                            }
                                            onCommitStroke(
                                                InkStroke(
                                                    kind = kind,
                                                    colorArgb = color,
                                                    widthMm = width,
                                                    points = liveStrokePoints.toList()
                                                )
                                            )
                                            liveStrokePoints.clear()
                                        }
                                    }
                                    DragMode.ERASE -> {
                                        liveEraserMm = null
                                    }
                                    DragMode.LINE_DRAW -> {
                                        val pair = liveLinePreview
                                        liveLinePreview = null
                                        if (pair != null) {
                                            val (p1, p2) = pair
                                            val end = if (hypot(p2.x - p1.x, p2.y - p1.y) < 4f) {
                                                Offset((p1.x + 35f).coerceAtMost(currentOrientation.widthMm - 10f), p1.y)
                                            } else p2
                                            val newLine = PageElement.LineElement(
                                                xMm = min(p1.x, end.x),
                                                yMm = min(p1.y, end.y),
                                                widthMm = max(1f, abs(end.x - p1.x)),
                                                heightMm = max(1f, abs(end.y - p1.y)),
                                                x1Mm = p1.x,
                                                y1Mm = p1.y,
                                                x2Mm = end.x,
                                                y2Mm = end.y,
                                                colorArgb = currentToolState.strokeColorArgb,
                                                strokeWidthMm = currentToolState.strokeWidthMm.coerceAtLeast(0.6f),
                                                hasEndArrow = tool == DrawingTool.ARROW
                                            )
                                            onAddElement(newLine, true)
                                        }
                                    }
                                    DragMode.MOVE_ELEMENT, DragMode.RESIZE_ELEMENT -> {
                                        val before = beforeSnapshot
                                        if (before != null && hasMoved) {
                                            onCommitElementSnapshot(before)
                                        }
                                    }
                                    DragMode.TAP_INSERT -> {
                                        if (!hasMoved) {
                                            insertAtTapPoint(
                                                tool = tool,
                                                tapMm = startMm,
                                                toolState = currentToolState,
                                                orientation = currentOrientation,
                                                onAddElement = onAddElement,
                                                onEditElement = onEditElement
                                            )
                                        }
                                    }
                                    DragMode.PAN, DragMode.NONE -> Unit
                                }
                            }
                        }
                    }
            ) {
                // Main crisp A4 Canvas (1:1 visual parity with PDF export!)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawIntoCanvas { composeCanvas ->
                        A4PageRenderer.drawPage(
                            canvas = composeCanvas.nativeCanvas,
                            page = renderPage,
                            pageNumber = pageNumber,
                            totalPages = totalPages,
                            canvasWidthPx = size.width,
                            canvasHeightPx = size.height,
                            imageLoader = { fileName -> imageStore.getBitmapSync(fileName) }
                        )

                        // Live in-progress stroke
                        if (liveStrokePoints.isNotEmpty()) {
                            val kind = when (toolState.activeTool) {
                                DrawingTool.HIGHLIGHTER -> StrokeKind.HIGHLIGHTER
                                DrawingTool.PENCIL -> StrokeKind.PENCIL
                                else -> StrokeKind.PEN
                            }
                            val tempStroke = InkStroke(
                                kind = kind,
                                colorArgb = if (kind == StrokeKind.HIGHLIGHTER) {
                                    toolState.highlighterColorArgb
                                } else toolState.strokeColorArgb,
                                widthMm = if (kind == StrokeKind.HIGHLIGHTER) {
                                    toolState.highlighterWidthMm
                                } else toolState.strokeWidthMm,
                                points = liveStrokePoints.toList()
                            )
                            A4PageRenderer.drawStroke(composeCanvas.nativeCanvas, tempStroke, pxPerMm)
                        }
                    }

                    // Live line/arrow preview
                    liveLinePreview?.let { (p1, p2) ->
                        drawLine(
                            color = Color(toolState.strokeColorArgb),
                            start = Offset(p1.x * pxPerMm, p1.y * pxPerMm),
                            end = Offset(p2.x * pxPerMm, p2.y * pxPerMm),
                            strokeWidth = max(2f, toolState.strokeWidthMm * pxPerMm)
                        )
                    }

                    // Live eraser indicator
                    liveEraserMm?.let { pt ->
                        drawCircle(
                            color = Color(0xFFD96B43),
                            radius = 5f * pxPerMm,
                            center = Offset(pt.x * pxPerMm, pt.y * pxPerMm),
                            style = Stroke(width = 2f)
                        )
                    }

                    // Selected element bounding box & resize handle
                    val selectedEl = content.elements.firstOrNull { it.id == toolState.selectedElementId }
                    if (selectedEl != null) {
                        val leftPx = selectedEl.xMm * pxPerMm
                        val topPx = selectedEl.yMm * pxPerMm
                        val wPx = max(12f, selectedEl.widthMm * pxPerMm)
                        val hPx = max(12f, selectedEl.heightMm * pxPerMm)
                        drawRect(
                            color = Color(0xFF2B4C7E),
                            topLeft = Offset(leftPx, topPx),
                            size = Size(wPx, hPx),
                            style = Stroke(
                                width = 2.2f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                            )
                        )
                        val handleCenter = if (selectedEl is PageElement.LineElement) {
                            Offset(selectedEl.x2Mm * pxPerMm, selectedEl.y2Mm * pxPerMm)
                        } else {
                            Offset(leftPx + wPx, topPx + hPx)
                        }
                        drawCircle(
                            color = Color.White,
                            radius = 12f,
                            center = handleCenter
                        )
                        drawCircle(
                            color = Color(0xFF2B4C7E),
                            radius = 12f,
                            center = handleCenter,
                            style = Stroke(width = 3f)
                        )
                    }
                }

                // Floating action bar for currently selected element (Edit / Copy / Delete)
                val selectedEl = content.elements.firstOrNull { it.id == toolState.selectedElementId }
                if (selectedEl != null) {
                    val barX = (selectedEl.xMm * pxPerMm).roundToInt().coerceIn(8, (paperWidthPx - 260).toInt().coerceAtLeast(8))
                    val preferAbove = selectedEl.yMm > 24f
                    val barY = if (preferAbove) {
                        ((selectedEl.yMm * pxPerMm) - 96f).roundToInt().coerceAtLeast(8)
                    } else {
                        (((selectedEl.yMm + selectedEl.heightMm) * pxPerMm) + 12f).roundToInt()
                            .coerceAtMost((paperHeightPx - 80f).roundToInt())
                    }
                    Surface(
                        modifier = Modifier.offset { IntOffset(barX, barY) },
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 6.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (selectedEl is PageElement.TextElement ||
                                selectedEl is PageElement.TableElement ||
                                selectedEl is PageElement.EquationElement ||
                                selectedEl is PageElement.ShapeElement
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier
                                        .clickable { onEditElement(selectedEl) }
                                        .testTag("element_edit_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.Edit,
                                            contentDescription = "Edit element",
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            "Edit",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .clickable { onCopySelected() }
                                    .testTag("element_copy_btn")
                            ) {
                                Icon(
                                    Icons.Outlined.ContentCopy,
                                    contentDescription = "Copy element",
                                    modifier = Modifier
                                        .padding(6.dp)
                                        .size(18.dp)
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier
                                    .clickable { onDeleteSelected() }
                                    .testTag("element_delete_btn")
                            ) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete element",
                                    modifier = Modifier
                                        .padding(6.dp)
                                        .size(18.dp),
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class DragMode {
    NONE, INK, ERASE, LINE_DRAW, MOVE_ELEMENT, RESIZE_ELEMENT, TAP_INSERT, PAN
}

private fun eraseNearPoint(pointMm: Offset, onEraseStrokes: ((InkStroke) -> Boolean) -> Unit) {
    onEraseStrokes { stroke ->
        val threshold = stroke.widthMm * 0.5f + 4.5f
        stroke.points.any { pt ->
            hypot(pt.xMm - pointMm.x, pt.yMm - pointMm.y) <= threshold
        }
    }
}

private fun hitTestElement(elements: List<PageElement>, ptMm: Offset): PageElement? {
    for (el in elements.asReversed()) {
        if (el is PageElement.LineElement) {
            val dist = pointToSegmentDistance(ptMm.x, ptMm.y, el.x1Mm, el.y1Mm, el.x2Mm, el.y2Mm)
            if (dist <= 5f) return el
        } else {
            val pad = 2.5f
            if (ptMm.x in (el.xMm - pad)..(el.xMm + el.widthMm + pad) &&
                ptMm.y in (el.yMm - pad)..(el.yMm + el.heightMm + pad)
            ) {
                return el
            }
        }
    }
    return null
}

private fun isOnResizeHandle(el: PageElement, ptMm: Offset, pxPerMm: Float): Boolean {
    val handleX = if (el is PageElement.LineElement) el.x2Mm else el.xMm + el.widthMm
    val handleY = if (el is PageElement.LineElement) el.y2Mm else el.yMm + el.heightMm
    val radiusMm = max(6f, 22f / pxPerMm)
    return hypot(ptMm.x - handleX, ptMm.y - handleY) <= radiusMm
}

private fun moveElementBy(
    el: PageElement,
    dx: Float,
    dy: Float,
    orientation: PageOrientation
): PageElement {
    val maxX = (orientation.widthMm - el.widthMm).coerceAtLeast(0f)
    val maxY = (orientation.heightMm - el.heightMm).coerceAtLeast(0f)
    val nx = (el.xMm + dx).coerceIn(0f, maxX)
    val ny = (el.yMm + dy).coerceIn(0f, maxY)
    return when (el) {
        is PageElement.TextElement -> el.copy(xMm = nx, yMm = ny)
        is PageElement.ShapeElement -> el.copy(xMm = nx, yMm = ny)
        is PageElement.ImageElement -> el.copy(xMm = nx, yMm = ny)
        is PageElement.TableElement -> el.copy(xMm = nx, yMm = ny)
        is PageElement.EquationElement -> el.copy(xMm = nx, yMm = ny)
        is PageElement.LineElement -> {
            val nx1 = (el.x1Mm + dx).coerceIn(0f, orientation.widthMm)
            val ny1 = (el.y1Mm + dy).coerceIn(0f, orientation.heightMm)
            val nx2 = (el.x2Mm + dx).coerceIn(0f, orientation.widthMm)
            val ny2 = (el.y2Mm + dy).coerceIn(0f, orientation.heightMm)
            el.copy(
                x1Mm = nx1,
                y1Mm = ny1,
                x2Mm = nx2,
                y2Mm = ny2,
                xMm = min(nx1, nx2),
                yMm = min(ny1, ny2),
                widthMm = max(1f, abs(nx2 - nx1)),
                heightMm = max(1f, abs(ny2 - ny1))
            )
        }
    }
}

private fun resizeElementTo(
    el: PageElement,
    targetMm: Offset,
    orientation: PageOrientation
): PageElement {
    return when (el) {
        is PageElement.LineElement -> {
            val nx2 = targetMm.x.coerceIn(0f, orientation.widthMm)
            val ny2 = targetMm.y.coerceIn(0f, orientation.heightMm)
            el.copy(
                x2Mm = nx2,
                y2Mm = ny2,
                xMm = min(el.x1Mm, nx2),
                yMm = min(el.y1Mm, ny2),
                widthMm = max(1f, abs(nx2 - el.x1Mm)),
                heightMm = max(1f, abs(ny2 - el.y1Mm))
            )
        }
        is PageElement.TextElement -> el.copy(
            widthMm = (targetMm.x - el.xMm).coerceIn(20f, orientation.widthMm - el.xMm),
            heightMm = (targetMm.y - el.yMm).coerceIn(10f, orientation.heightMm - el.yMm)
        )
        is PageElement.ShapeElement -> el.copy(
            widthMm = (targetMm.x - el.xMm).coerceIn(10f, orientation.widthMm - el.xMm),
            heightMm = (targetMm.y - el.yMm).coerceIn(10f, orientation.heightMm - el.yMm)
        )
        is PageElement.ImageElement -> el.copy(
            widthMm = (targetMm.x - el.xMm).coerceIn(15f, orientation.widthMm - el.xMm),
            heightMm = (targetMm.y - el.yMm).coerceIn(15f, orientation.heightMm - el.yMm)
        )
        is PageElement.TableElement -> el.copy(
            widthMm = (targetMm.x - el.xMm).coerceIn(30f, orientation.widthMm - el.xMm),
            heightMm = (targetMm.y - el.yMm).coerceIn(18f, orientation.heightMm - el.yMm)
        )
        is PageElement.EquationElement -> el.copy(
            widthMm = (targetMm.x - el.xMm).coerceIn(25f, orientation.widthMm - el.xMm),
            heightMm = (targetMm.y - el.yMm).coerceIn(12f, orientation.heightMm - el.yMm)
        )
    }
}

private fun insertAtTapPoint(
    tool: DrawingTool,
    tapMm: Offset,
    toolState: EditorToolState,
    orientation: PageOrientation,
    onAddElement: (PageElement, Boolean) -> Unit,
    onEditElement: (PageElement) -> Unit
) {
    when (tool) {
        DrawingTool.TEXT -> {
            val w = 95f
            val h = 28f
            val x = tapMm.x.coerceIn(8f, (orientation.widthMm - w - 8f).coerceAtLeast(8f))
            val y = tapMm.y.coerceIn(10f, (orientation.heightMm - h - 10f).coerceAtLeast(10f))
            val el = PageElement.TextElement(
                xMm = x,
                yMm = y,
                widthMm = w,
                heightMm = h,
                text = "",
                colorArgb = toolState.strokeColorArgb
            )
            onAddElement(el, true)
            onEditElement(el)
        }
        DrawingTool.SHAPE -> {
            val w = 44f
            val h = 34f
            val x = (tapMm.x - w / 2f).coerceIn(8f, (orientation.widthMm - w - 8f).coerceAtLeast(8f))
            val y = (tapMm.y - h / 2f).coerceIn(10f, (orientation.heightMm - h - 10f).coerceAtLeast(10f))
            val el = PageElement.ShapeElement(
                xMm = x,
                yMm = y,
                widthMm = w,
                heightMm = h,
                shapeType = toolState.selectedShapeType,
                strokeColorArgb = toolState.strokeColorArgb,
                strokeWidthMm = toolState.strokeWidthMm.coerceAtLeast(0.6f)
            )
            onAddElement(el, true)
        }
        DrawingTool.TABLE -> {
            val w = 120f
            val h = 45f
            val x = (tapMm.x - w / 2f).coerceIn(10f, (orientation.widthMm - w - 10f).coerceAtLeast(10f))
            val y = (tapMm.y - h / 2f).coerceIn(12f, (orientation.heightMm - h - 12f).coerceAtLeast(12f))
            val el = PageElement.TableElement(xMm = x, yMm = y, widthMm = w, heightMm = h)
            onAddElement(el, true)
            onEditElement(el)
        }
        DrawingTool.EQUATION -> {
            val w = 85f
            val h = 20f
            val x = (tapMm.x - w / 2f).coerceIn(10f, (orientation.widthMm - w - 10f).coerceAtLeast(10f))
            val y = (tapMm.y - h / 2f).coerceIn(12f, (orientation.heightMm - h - 12f).coerceAtLeast(12f))
            val el = PageElement.EquationElement(
                xMm = x,
                yMm = y,
                widthMm = w,
                heightMm = h,
                expression = "∫ f(x) dx = F(x) + C",
                colorArgb = toolState.strokeColorArgb
            )
            onAddElement(el, true)
            onEditElement(el)
        }
        else -> Unit
    }
}

private fun pointToSegmentDistance(
    px: Float,
    py: Float,
    x1: Float,
    y1: Float,
    x2: Float,
    y2: Float
): Float {
    val dx = x2 - x1
    val dy = y2 - y1
    val lenSq = dx * dx + dy * dy
    if (lenSq == 0f) return hypot(px - x1, py - y1)
    val t = (((px - x1) * dx + (py - y1) * dy) / lenSq).coerceIn(0f, 1f)
    return hypot(px - (x1 + t * dx), py - (y1 + t * dy))
}
