package com.example.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.local.PageEntity
import com.example.model.InkStroke
import com.example.model.PageContentSerializer
import com.example.model.PageElement
import com.example.model.PageOrientation
import com.example.model.PaperTemplate
import com.example.model.PaperTint
import com.example.model.ShapeType
import com.example.model.StrokeKind
import com.example.model.TextAlignOption
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object A4PageRenderer {

    private const val PT_TO_MM = 25.4f / 72f

    fun drawPage(
        canvas: Canvas,
        page: PageEntity,
        pageNumber: Int,
        totalPages: Int,
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        imageLoader: (String) -> Bitmap?
    ) {
        val orientation = runCatching { PageOrientation.valueOf(page.orientation) }
            .getOrDefault(PageOrientation.PORTRAIT)
        val template = runCatching { PaperTemplate.valueOf(page.template) }
            .getOrDefault(PaperTemplate.RULED)
        val paperTint = PaperTint.fromHex(page.paperColorHex)
        val strokes = PageContentSerializer.deserializeStrokes(page.strokesJson)
        val elements = PageContentSerializer.deserializeElements(page.elementsJson)

        val scale = min(canvasWidthPx / orientation.widthMm, canvasHeightPx / orientation.heightMm)
        val widthPx = orientation.widthMm * scale
        val heightPx = orientation.heightMm * scale

        // 1. Paper Background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = paperTint.argb.toInt()
        }
        canvas.drawRect(0f, 0f, widthPx, heightPx, bgPaint)

        // 2. Template Lines / Grid / Dots / Cornell
        drawTemplate(
            canvas = canvas,
            template = template,
            widthMm = orientation.widthMm,
            heightMm = orientation.heightMm,
            marginMm = page.marginMm,
            scale = scale
        )

        // 3. Optional Page Border along margins
        if (page.showBorder) {
            val m = page.marginMm.coerceAtLeast(5f) * scale
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = max(1f, 0.35f * scale)
                color = Color.argb(180, 71, 85, 105)
            }
            canvas.drawRect(m, m, widthPx - m, heightPx - m, borderPaint)
        }

        // 4. Highlighter strokes first (underneath text & pen ink)
        strokes.filter { it.kind == StrokeKind.HIGHLIGHTER }.forEach { stroke ->
            drawStroke(canvas, stroke, scale)
        }

        // 5. Elements (Images, Shapes, Tables, Lines, Text, Equations)
        elements.forEach { element ->
            drawElement(canvas, element, scale, imageLoader)
        }

        // 6. Pen & Pencil strokes on top
        strokes.filter { it.kind != StrokeKind.HIGHLIGHTER }.forEach { stroke ->
            drawStroke(canvas, stroke, scale)
        }

        // 7. Footer Page Number
        if (page.showPageNumber) {
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(170, 100, 116, 139)
                textSize = 9f * PT_TO_MM * scale
                textAlign = Paint.Align.RIGHT
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val rightX = (orientation.widthMm - max(10f, page.marginMm)) * scale
            val bottomY = (orientation.heightMm - 7.5f) * scale
            canvas.drawText("Page $pageNumber of $totalPages", rightX, bottomY, footerPaint)
        }
    }

    private fun drawTemplate(
        canvas: Canvas,
        template: PaperTemplate,
        widthMm: Float,
        heightMm: Float,
        marginMm: Float,
        scale: Float
    ) {
        val m = marginMm.coerceIn(0f, 35f)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(0.5f, 0.22f * scale)
            color = Color.argb(255, 203, 213, 225)
        }
        val accentMarginPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(0.75f, 0.3f * scale)
            color = Color.argb(150, 220, 107, 92)
        }

        when (template) {
            PaperTemplate.BLANK -> Unit
            PaperTemplate.RULED -> {
                val topStart = max(20f, m + 6f)
                val bottomEnd = heightMm - max(12f, m)
                val spacing = 7f
                var y = topStart
                val xStart = m * scale
                val xEnd = (widthMm - m) * scale
                while (y <= bottomEnd) {
                    canvas.drawLine(xStart, y * scale, xEnd, y * scale, linePaint)
                    y += spacing
                }
                if (m >= 10f) {
                    val ruleMarginX = (m + 12f) * scale
                    canvas.drawLine(ruleMarginX, m * scale, ruleMarginX, (heightMm - m) * scale, accentMarginPaint)
                }
            }
            PaperTemplate.GRID -> {
                val spacing = 5f
                val xStart = m
                val xEnd = widthMm - m
                val yStart = m
                val yEnd = heightMm - m
                var x = xStart
                while (x <= xEnd + 0.01f) {
                    canvas.drawLine(x * scale, yStart * scale, x * scale, yEnd * scale, linePaint)
                    x += spacing
                }
                var y = yStart
                while (y <= yEnd + 0.01f) {
                    canvas.drawLine(xStart * scale, y * scale, xEnd * scale, y * scale, linePaint)
                    y += spacing
                }
            }
            PaperTemplate.DOTTED -> {
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = Color.argb(255, 148, 163, 184)
                }
                val spacing = 5f
                val radius = max(0.75f, 0.35f * scale)
                var y = max(10f, m)
                while (y <= heightMm - max(10f, m)) {
                    var x = max(10f, m)
                    while (x <= widthMm - max(10f, m)) {
                        canvas.drawCircle(x * scale, y * scale, radius, dotPaint)
                        x += spacing
                    }
                    y += spacing
                }
            }
            PaperTemplate.CORNELL -> {
                val headerY = max(24f, m + 14f)
                val summaryY = heightMm - max(36f, m + 26f)
                val cueX = max(58f, m + 46f)
                val strongLine = Paint(linePaint).apply {
                    strokeWidth = max(1f, 0.4f * scale)
                    color = Color.argb(255, 148, 163, 184)
                }
                // Header divider
                canvas.drawLine(m * scale, headerY * scale, (widthMm - m) * scale, headerY * scale, strongLine)
                // Summary divider
                canvas.drawLine(m * scale, summaryY * scale, (widthMm - m) * scale, summaryY * scale, strongLine)
                // Cue vertical line
                canvas.drawLine(cueX * scale, headerY * scale, cueX * scale, summaryY * scale, accentMarginPaint)
                // Ruled lines inside note & summary areas
                var y = headerY + 7f
                while (y < summaryY - 1f) {
                    canvas.drawLine((cueX + 2f) * scale, y * scale, (widthMm - m) * scale, y * scale, linePaint)
                    y += 7f
                }
                y = summaryY + 7f
                while (y < heightMm - max(12f, m)) {
                    canvas.drawLine(m * scale, y * scale, (widthMm - m) * scale, y * scale, linePaint)
                    y += 7f
                }
            }
        }
    }

    fun drawStroke(canvas: Canvas, stroke: InkStroke, scale: Float) {
        if (stroke.points.isEmpty()) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = if (stroke.kind == StrokeKind.HIGHLIGHTER) Paint.Cap.SQUARE else Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = stroke.colorArgb.toInt()
            alpha = when (stroke.kind) {
                StrokeKind.HIGHLIGHTER -> 90
                StrokeKind.PENCIL -> 205
                StrokeKind.PEN -> 255
            }
        }
        if (stroke.points.size == 1) {
            val pt = stroke.points.first()
            paint.style = Paint.Style.FILL
            val r = (stroke.widthMm * scale * 0.5f).coerceAtLeast(1f)
            canvas.drawCircle(pt.xMm * scale, pt.yMm * scale, r, paint)
            return
        }

        if (stroke.kind == StrokeKind.HIGHLIGHTER) {
            val path = Path()
            val pts = stroke.points
            path.moveTo(pts[0].xMm * scale, pts[0].yMm * scale)
            for (i in 1 until pts.size) {
                val prev = pts[i - 1]
                val curr = pts[i]
                val midX = ((prev.xMm + curr.xMm) * 0.5f) * scale
                val midY = ((prev.yMm + curr.yMm) * 0.5f) * scale
                path.quadTo(prev.xMm * scale, prev.yMm * scale, midX, midY)
            }
            path.lineTo(pts.last().xMm * scale, pts.last().yMm * scale)
            paint.strokeWidth = max(2f, stroke.widthMm * scale)
            canvas.drawPath(path, paint)
        } else {
            val pts = stroke.points
            for (i in 1 until pts.size) {
                val p0 = pts[i - 1]
                val p1 = pts[i]
                val avgPressure = ((p0.pressure + p1.pressure) * 0.5f).coerceIn(0.15f, 1.0f)
                val pressureFactor = 0.65f + 0.7f * avgPressure
                paint.strokeWidth = max(0.8f, stroke.widthMm * pressureFactor * scale)
                canvas.drawLine(p0.xMm * scale, p0.yMm * scale, p1.xMm * scale, p1.yMm * scale, paint)
            }
        }
    }

    private fun drawElement(
        canvas: Canvas,
        element: PageElement,
        scale: Float,
        imageLoader: (String) -> Bitmap?
    ) {
        when (element) {
            is PageElement.ImageElement -> {
                val bmp = imageLoader(element.imageFileName)
                val dst = RectF(
                    element.xMm * scale,
                    element.yMm * scale,
                    (element.xMm + element.widthMm) * scale,
                    (element.yMm + element.heightMm) * scale
                )
                if (bmp != null) {
                    canvas.drawBitmap(bmp, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
                } else {
                    val placeholderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        color = Color.GRAY
                        strokeWidth = max(1f, 0.3f * scale)
                    }
                    canvas.drawRect(dst, placeholderPaint)
                }
            }
            is PageElement.ShapeElement -> drawShape(canvas, element, scale)
            is PageElement.LineElement -> drawLineOrArrow(canvas, element, scale)
            is PageElement.TextElement -> drawTextBox(canvas, element, scale)
            is PageElement.TableElement -> drawTable(canvas, element, scale)
            is PageElement.EquationElement -> drawEquation(canvas, element, scale)
        }
    }

    private fun drawShape(canvas: Canvas, shape: PageElement.ShapeElement, scale: Float) {
        val left = shape.xMm * scale
        val top = shape.yMm * scale
        val right = (shape.xMm + shape.widthMm) * scale
        val bottom = (shape.yMm + shape.heightMm) * scale
        val rect = RectF(left, top, right, bottom)

        val fillAlpha = Color.alpha(shape.fillColorArgb.toInt())
        val fillPaint = if (fillAlpha > 0) {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = shape.fillColorArgb.toInt()
            }
        } else null

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = shape.strokeColorArgb.toInt()
            strokeWidth = max(1f, shape.strokeWidthMm * scale)
            strokeJoin = Paint.Join.ROUND
        }

        val path = Path()
        when (shape.shapeType) {
            ShapeType.RECTANGLE -> path.addRect(rect, Path.Direction.CW)
            ShapeType.ROUNDED_RECT -> {
                val r = min(rect.width(), rect.height()) * 0.14f
                path.addRoundRect(rect, r, r, Path.Direction.CW)
            }
            ShapeType.CIRCLE -> path.addOval(rect, Path.Direction.CW)
            ShapeType.TRIANGLE -> {
                path.moveTo((left + right) / 2f, top)
                path.lineTo(right, bottom)
                path.lineTo(left, bottom)
                path.close()
            }
            ShapeType.DIAMOND -> {
                val cx = (left + right) / 2f
                val cy = (top + bottom) / 2f
                path.moveTo(cx, top)
                path.lineTo(right, cy)
                path.lineTo(cx, bottom)
                path.lineTo(left, cy)
                path.close()
            }
            ShapeType.STAR -> {
                val cx = (left + right) / 2f
                val cy = (top + bottom) / 2f
                val rxOuter = rect.width() / 2f
                val ryOuter = rect.height() / 2f
                val rxInner = rxOuter * 0.42f
                val ryInner = ryOuter * 0.42f
                for (i in 0 until 10) {
                    val angle = Math.toRadians(-90.0 + i * 36.0)
                    val rx = if (i % 2 == 0) rxOuter else rxInner
                    val ry = if (i % 2 == 0) ryOuter else ryInner
                    val px = cx + (rx * cos(angle)).toFloat()
                    val py = cy + (ry * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
            }
        }
        fillPaint?.let { canvas.drawPath(path, it) }
        canvas.drawPath(path, strokePaint)
    }

    private fun drawLineOrArrow(canvas: Canvas, line: PageElement.LineElement, scale: Float) {
        val x1 = line.x1Mm * scale
        val y1 = line.y1Mm * scale
        val x2 = line.x2Mm * scale
        val y2 = line.y2Mm * scale
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            color = line.colorArgb.toInt()
            strokeWidth = max(1f, line.strokeWidthMm * scale)
        }
        canvas.drawLine(x1, y1, x2, y2, paint)

        val headLen = max(6f, line.strokeWidthMm * 4.5f * scale)
        if (line.hasEndArrow) {
            drawArrowHead(canvas, x1, y1, x2, y2, headLen, paint)
        }
        if (line.hasStartArrow) {
            drawArrowHead(canvas, x2, y2, x1, y1, headLen, paint)
        }
    }

    private fun drawArrowHead(
        canvas: Canvas,
        fromX: Float,
        fromY: Float,
        toX: Float,
        toY: Float,
        headLen: Float,
        paint: Paint
    ) {
        val angle = atan2((toY - fromY).toDouble(), (toX - fromX).toDouble())
        val spread = Math.toRadians(28.0)
        val xA = toX - (headLen * cos(angle - spread)).toFloat()
        val yA = toY - (headLen * sin(angle - spread)).toFloat()
        val xB = toX - (headLen * cos(angle + spread)).toFloat()
        val yB = toY - (headLen * sin(angle + spread)).toFloat()
        val headPath = Path().apply {
            moveTo(xA, yA)
            lineTo(toX, toY)
            lineTo(xB, yB)
        }
        canvas.drawPath(headPath, paint)
    }

    private fun drawTextBox(canvas: Canvas, textEl: PageElement.TextElement, scale: Float) {
        val left = textEl.xMm * scale
        val top = textEl.yMm * scale
        val widthPx = max(12f, textEl.widthMm * scale)
        val heightPx = max(12f, textEl.heightMm * scale)

        if (Color.alpha(textEl.backgroundArgb.toInt()) > 0) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = textEl.backgroundArgb.toInt()
            }
            canvas.drawRoundRect(
                RectF(left, top, left + widthPx, top + heightPx),
                2f * scale,
                2f * scale,
                bgPaint
            )
        }

        if (textEl.text.isEmpty()) return

        val styleBits = (if (textEl.isBold) Typeface.BOLD else 0) or
            (if (textEl.isItalic) Typeface.ITALIC else 0)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textEl.colorArgb.toInt()
            textSize = textEl.fontSizePt * PT_TO_MM * scale
            typeface = Typeface.create(Typeface.SANS_SERIF, styleBits)
            isUnderlineText = textEl.isUnderline
        }
        val align = when (textEl.alignment) {
            TextAlignOption.LEFT -> Layout.Alignment.ALIGN_NORMAL
            TextAlignOption.CENTER -> Layout.Alignment.ALIGN_CENTER
            TextAlignOption.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
        }
        val pad = 1.5f * scale
        val availWidth = (widthPx - pad * 2).toInt().coerceAtLeast(1)
        val layout = StaticLayout.Builder
            .obtain(textEl.text, 0, textEl.text.length, tp, availWidth)
            .setAlignment(align)
            .setLineSpacing(0f, 1.15f)
            .build()

        canvas.save()
        canvas.clipRect(left, top, left + widthPx, top + heightPx)
        canvas.translate(left + pad, top + pad)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawTable(canvas: Canvas, table: PageElement.TableElement, scale: Float) {
        val left = table.xMm * scale
        val top = table.yMm * scale
        val w = table.widthMm * scale
        val h = table.heightMm * scale
        val rows = table.rows.coerceAtLeast(1)
        val cols = table.cols.coerceAtLeast(1)
        val cellW = w / cols
        val cellH = h / rows

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = table.headerColorArgb.toInt()
        }
        canvas.drawRect(left, top, left + w, top + cellH, headerPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = table.borderColorArgb.toInt()
            strokeWidth = max(0.8f, 0.35f * scale)
        }
        canvas.drawRect(left, top, left + w, top + h, borderPaint)
        for (r in 1 until rows) {
            val y = top + r * cellH
            canvas.drawLine(left, y, left + w, y, borderPaint)
        }
        for (c in 1 until cols) {
            val x = left + c * cellW
            canvas.drawLine(x, top, x, top + h, borderPaint)
        }

        val pad = 1.5f * scale
        for (r in 0 until rows) {
            val rowCells = table.cells.getOrNull(r) ?: emptyList()
            for (c in 0 until cols) {
                val cellText = rowCells.getOrNull(c) ?: ""
                if (cellText.isNotBlank()) {
                    val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(30, 41, 59)
                        textSize = 9.5f * PT_TO_MM * scale
                        typeface = Typeface.create(
                            Typeface.SANS_SERIF,
                            if (r == 0) Typeface.BOLD else Typeface.NORMAL
                        )
                    }
                    val cx = left + c * cellW
                    val cy = top + r * cellH
                    val availW = (cellW - pad * 2).toInt().coerceAtLeast(1)
                    val layout = StaticLayout.Builder
                        .obtain(cellText, 0, cellText.length, tp, availW)
                        .build()
                    canvas.save()
                    canvas.clipRect(cx, cy, cx + cellW, cy + cellH)
                    canvas.translate(cx + pad, cy + pad)
                    layout.draw(canvas)
                    canvas.restore()
                }
            }
        }
    }

    private fun drawEquation(canvas: Canvas, eq: PageElement.EquationElement, scale: Float) {
        val left = eq.xMm * scale
        val top = eq.yMm * scale
        val w = eq.widthMm * scale
        val h = eq.heightMm * scale

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(24, 43, 76, 126)
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.argb(95, 43, 76, 126)
            strokeWidth = max(0.75f, 0.3f * scale)
            pathEffect = DashPathEffect(floatArrayOf(2f * scale, 1.5f * scale), 0f)
        }
        val rect = RectF(left, top, left + w, top + h)
        canvas.drawRoundRect(rect, 2f * scale, 2f * scale, bgPaint)
        canvas.drawRoundRect(rect, 2f * scale, 2f * scale, borderPaint)

        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = eq.colorArgb.toInt()
            textSize = eq.fontSizePt * PT_TO_MM * scale
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
        }
        val availW = (w - 4f * scale).toInt().coerceAtLeast(1)
        val layout = StaticLayout.Builder
            .obtain(eq.expression, 0, eq.expression.length, tp, availW)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .build()
        canvas.save()
        canvas.clipRect(rect)
        val dy = max(0f, (h - layout.height) / 2f)
        canvas.translate(left + 2f * scale, top + dy)
        layout.draw(canvas)
        canvas.restore()
    }
}
