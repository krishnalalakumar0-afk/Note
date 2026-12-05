package com.example.model

import java.util.UUID

object A4Spec {
    const val PORTRAIT_WIDTH_MM = 210f
    const val PORTRAIT_HEIGHT_MM = 297f
    const val ASPECT_RATIO = PORTRAIT_HEIGHT_MM / PORTRAIT_WIDTH_MM // ~1.4142857

    // Standard ISO 216 A4 in PostScript points (72 pt = 1 inch = 25.4 mm)
    const val PDF_PORTRAIT_WIDTH_PT = 595
    const val PDF_PORTRAIT_HEIGHT_PT = 842
}

enum class PageOrientation(
    val widthMm: Float,
    val heightMm: Float,
    val pdfWidthPt: Int,
    val pdfHeightPt: Int,
    val label: String
) {
    PORTRAIT(
        widthMm = A4Spec.PORTRAIT_WIDTH_MM,
        heightMm = A4Spec.PORTRAIT_HEIGHT_MM,
        pdfWidthPt = A4Spec.PDF_PORTRAIT_WIDTH_PT,
        pdfHeightPt = A4Spec.PDF_PORTRAIT_HEIGHT_PT,
        label = "Portrait"
    ),
    LANDSCAPE(
        widthMm = A4Spec.PORTRAIT_HEIGHT_MM,
        heightMm = A4Spec.PORTRAIT_WIDTH_MM,
        pdfWidthPt = A4Spec.PDF_PORTRAIT_HEIGHT_PT,
        pdfHeightPt = A4Spec.PDF_PORTRAIT_WIDTH_PT,
        label = "Landscape"
    );

    val aspectRatio: Float get() = widthMm / heightMm
}

enum class PaperTemplate(val label: String) {
    BLANK("Blank"),
    RULED("Ruled"),
    GRID("Grid"),
    DOTTED("Dotted"),
    CORNELL("Cornell")
}

enum class PaperTint(val hex: String, val argb: Long, val label: String) {
    PURE_WHITE("#FFFFFF", 0xFFFFFFFFL, "Pure White"),
    WARM_CREAM("#FFFDF5", 0xFFFFFDF5L, "Warm Cream"),
    SOFT_IVORY("#F7F4EB", 0xFFF7F4EBL, "Soft Ivory");

    companion object {
        fun fromHex(hex: String): PaperTint =
            entries.firstOrNull { it.hex.equals(hex, ignoreCase = true) } ?: PURE_WHITE
    }
}

enum class MarginPreset(val mm: Float, val label: String) {
    NONE(0f, "None (0 mm)"),
    NARROW(10f, "Narrow (10 mm)"),
    NORMAL(15f, "Normal (15 mm)"),
    WIDE(22f, "Wide (22 mm)"),
    ACADEMIC(25f, "Academic (25 mm)")
}

enum class DrawingTool(val label: String) {
    SELECT("Select"),
    PEN("Pen"),
    PENCIL("Pencil"),
    HIGHLIGHTER("Highlighter"),
    ERASER("Eraser"),
    TEXT("Text"),
    SHAPE("Shape"),
    LINE("Line"),
    ARROW("Arrow"),
    IMAGE("Image"),
    TABLE("Table"),
    EQUATION("Equation")
}

enum class StrokeKind {
    PEN,
    PENCIL,
    HIGHLIGHTER
}

enum class ShapeType(val label: String) {
    RECTANGLE("Rectangle"),
    ROUNDED_RECT("Rounded"),
    CIRCLE("Ellipse"),
    TRIANGLE("Triangle"),
    DIAMOND("Diamond"),
    STAR("Star")
}

enum class TextAlignOption(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

data class StrokePoint(
    val xMm: Float,
    val yMm: Float,
    val pressure: Float = 0.5f
)

data class InkStroke(
    val id: String = UUID.randomUUID().toString(),
    val kind: StrokeKind = StrokeKind.PEN,
    val colorArgb: Long = 0xFF111827L,
    val widthMm: Float = 0.7f,
    val points: List<StrokePoint> = emptyList()
)

sealed class PageElement {
    abstract val id: String
    abstract val xMm: Float
    abstract val yMm: Float
    abstract val widthMm: Float
    abstract val heightMm: Float

    data class TextElement(
        override val id: String = UUID.randomUUID().toString(),
        override val xMm: Float,
        override val yMm: Float,
        override val widthMm: Float = 90f,
        override val heightMm: Float = 24f,
        val text: String = "",
        val fontSizePt: Float = 12f,
        val colorArgb: Long = 0xFF111827L,
        val isBold: Boolean = false,
        val isItalic: Boolean = false,
        val isUnderline: Boolean = false,
        val alignment: TextAlignOption = TextAlignOption.LEFT,
        val backgroundArgb: Long = 0x00000000L
    ) : PageElement()

    data class ShapeElement(
        override val id: String = UUID.randomUUID().toString(),
        override val xMm: Float,
        override val yMm: Float,
        override val widthMm: Float = 45f,
        override val heightMm: Float = 35f,
        val shapeType: ShapeType = ShapeType.RECTANGLE,
        val strokeColorArgb: Long = 0xFF1D4ED8L,
        val fillColorArgb: Long = 0x00000000L,
        val strokeWidthMm: Float = 0.7f
    ) : PageElement()

    data class LineElement(
        override val id: String = UUID.randomUUID().toString(),
        override val xMm: Float,
        override val yMm: Float,
        override val widthMm: Float, // dx (can be positive; actual endpoints stored below)
        override val heightMm: Float,
        val x1Mm: Float,
        val y1Mm: Float,
        val x2Mm: Float,
        val y2Mm: Float,
        val colorArgb: Long = 0xFF111827L,
        val strokeWidthMm: Float = 0.8f,
        val hasStartArrow: Boolean = false,
        val hasEndArrow: Boolean = false
    ) : PageElement()

    data class ImageElement(
        override val id: String = UUID.randomUUID().toString(),
        override val xMm: Float,
        override val yMm: Float,
        override val widthMm: Float = 70f,
        override val heightMm: Float = 55f,
        val imageFileName: String
    ) : PageElement()

    data class TableElement(
        override val id: String = UUID.randomUUID().toString(),
        override val xMm: Float,
        override val yMm: Float,
        override val widthMm: Float = 120f,
        override val heightMm: Float = 48f,
        val rows: Int = 3,
        val cols: Int = 3,
        val cells: List<List<String>> = List(3) { r -> List(3) { c -> if (r == 0) "Header ${c + 1}" else "" } },
        val headerColorArgb: Long = 0xFFE6EEF9L,
        val borderColorArgb: Long = 0xFF475569L
    ) : PageElement()

    data class EquationElement(
        override val id: String = UUID.randomUUID().toString(),
        override val xMm: Float,
        override val yMm: Float,
        override val widthMm: Float = 85f,
        override val heightMm: Float = 20f,
        val expression: String = "E = mc²",
        val fontSizePt: Float = 15f,
        val colorArgb: Long = 0xFF1E293BL
    ) : PageElement()
}

data class PageContentSnapshot(
    val strokes: List<InkStroke> = emptyList(),
    val elements: List<PageElement> = emptyList()
)

enum class SaveStatus(val label: String) {
    SAVED("Saved"),
    SAVING("Saving..."),
    IDLE("Ready")
}
