package com.example.model

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

object PageContentSerializer {

    fun serializeStrokes(strokes: List<InkStroke>): String {
        val arr = JSONArray()
        for (stroke in strokes) {
            val obj = JSONObject().apply {
                put("id", stroke.id)
                put("kind", stroke.kind.name)
                put("color", stroke.colorArgb)
                put("width", stroke.widthMm.toDouble())
                val pts = JSONArray()
                for (pt in stroke.points) {
                    val pObj = JSONObject().apply {
                        put("x", pt.xMm.toDouble())
                        put("y", pt.yMm.toDouble())
                        put("p", pt.pressure.toDouble())
                    }
                    pts.put(pObj)
                }
                put("points", pts)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun deserializeStrokes(json: String): List<InkStroke> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val ptsArr = obj.optJSONArray("points") ?: JSONArray()
                    val pts = buildList {
                        for (j in 0 until ptsArr.length()) {
                            val pObj = ptsArr.getJSONObject(j)
                            add(
                                StrokePoint(
                                    xMm = pObj.getDouble("x").toFloat(),
                                    yMm = pObj.getDouble("y").toFloat(),
                                    pressure = pObj.optDouble("p", 0.5).toFloat()
                                )
                            )
                        }
                    }
                    add(
                        InkStroke(
                            id = obj.optString("id"),
                            kind = runCatching { StrokeKind.valueOf(obj.optString("kind", "PEN")) }
                                .getOrDefault(StrokeKind.PEN),
                            colorArgb = obj.optLong("color", 0xFF111827L),
                            widthMm = obj.optDouble("width", 0.7).toFloat(),
                            points = pts
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun serializeElements(elements: List<PageElement>): String {
        val arr = JSONArray()
        for (el in elements) {
            val obj = JSONObject()
            obj.put("id", el.id)
            obj.put("x", el.xMm.toDouble())
            obj.put("y", el.yMm.toDouble())
            obj.put("w", el.widthMm.toDouble())
            obj.put("h", el.heightMm.toDouble())
            when (el) {
                is PageElement.TextElement -> {
                    obj.put("type", "TEXT")
                    obj.put("text", el.text)
                    obj.put("fontSize", el.fontSizePt.toDouble())
                    obj.put("color", el.colorArgb)
                    obj.put("bold", el.isBold)
                    obj.put("italic", el.isItalic)
                    obj.put("underline", el.isUnderline)
                    obj.put("align", el.alignment.name)
                    obj.put("bg", el.backgroundArgb)
                }
                is PageElement.ShapeElement -> {
                    obj.put("type", "SHAPE")
                    obj.put("shapeType", el.shapeType.name)
                    obj.put("strokeColor", el.strokeColorArgb)
                    obj.put("fillColor", el.fillColorArgb)
                    obj.put("strokeWidth", el.strokeWidthMm.toDouble())
                }
                is PageElement.LineElement -> {
                    obj.put("type", "LINE")
                    obj.put("x1", el.x1Mm.toDouble())
                    obj.put("y1", el.y1Mm.toDouble())
                    obj.put("x2", el.x2Mm.toDouble())
                    obj.put("y2", el.y2Mm.toDouble())
                    obj.put("color", el.colorArgb)
                    obj.put("strokeWidth", el.strokeWidthMm.toDouble())
                    obj.put("startArrow", el.hasStartArrow)
                    obj.put("endArrow", el.hasEndArrow)
                }
                is PageElement.ImageElement -> {
                    obj.put("type", "IMAGE")
                    obj.put("fileName", el.imageFileName)
                }
                is PageElement.TableElement -> {
                    obj.put("type", "TABLE")
                    obj.put("rows", el.rows)
                    obj.put("cols", el.cols)
                    obj.put("headerColor", el.headerColorArgb)
                    obj.put("borderColor", el.borderColorArgb)
                    val rowsArr = JSONArray()
                    for (row in el.cells) {
                        val rowArr = JSONArray()
                        for (cell in row) {
                            rowArr.put(cell)
                        }
                        rowsArr.put(rowArr)
                    }
                    obj.put("cells", rowsArr)
                }
                is PageElement.EquationElement -> {
                    obj.put("type", "EQUATION")
                    obj.put("expression", el.expression)
                    obj.put("fontSize", el.fontSizePt.toDouble())
                    obj.put("color", el.colorArgb)
                }
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun deserializeElements(json: String): List<PageElement> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.optString("id")
                    val x = obj.optDouble("x", 20.0).toFloat()
                    val y = obj.optDouble("y", 20.0).toFloat()
                    val w = obj.optDouble("w", 60.0).toFloat()
                    val h = obj.optDouble("h", 30.0).toFloat()
                    when (obj.optString("type")) {
                        "TEXT" -> add(
                            PageElement.TextElement(
                                id = id,
                                xMm = x,
                                yMm = y,
                                widthMm = w,
                                heightMm = h,
                                text = obj.optString("text", ""),
                                fontSizePt = obj.optDouble("fontSize", 12.0).toFloat(),
                                colorArgb = obj.optLong("color", 0xFF111827L),
                                isBold = obj.optBoolean("bold", false),
                                isItalic = obj.optBoolean("italic", false),
                                isUnderline = obj.optBoolean("underline", false),
                                alignment = runCatching {
                                    TextAlignOption.valueOf(obj.optString("align", "LEFT"))
                                }.getOrDefault(TextAlignOption.LEFT),
                                backgroundArgb = obj.optLong("bg", 0x00000000L)
                            )
                        )
                        "SHAPE" -> add(
                            PageElement.ShapeElement(
                                id = id,
                                xMm = x,
                                yMm = y,
                                widthMm = w,
                                heightMm = h,
                                shapeType = runCatching {
                                    ShapeType.valueOf(obj.optString("shapeType", "RECTANGLE"))
                                }.getOrDefault(ShapeType.RECTANGLE),
                                strokeColorArgb = obj.optLong("strokeColor", 0xFF1D4ED8L),
                                fillColorArgb = obj.optLong("fillColor", 0x00000000L),
                                strokeWidthMm = obj.optDouble("strokeWidth", 0.7).toFloat()
                            )
                        )
                        "LINE" -> {
                            val x1 = obj.optDouble("x1", x.toDouble()).toFloat()
                            val y1 = obj.optDouble("y1", y.toDouble()).toFloat()
                            val x2 = obj.optDouble("x2", (x + w).toDouble()).toFloat()
                            val y2 = obj.optDouble("y2", (y + h).toDouble()).toFloat()
                            add(
                                PageElement.LineElement(
                                    id = id,
                                    xMm = min(x1, x2),
                                    yMm = min(y1, y2),
                                    widthMm = max(1f, abs(x2 - x1)),
                                    heightMm = max(1f, abs(y2 - y1)),
                                    x1Mm = x1,
                                    y1Mm = y1,
                                    x2Mm = x2,
                                    y2Mm = y2,
                                    colorArgb = obj.optLong("color", 0xFF111827L),
                                    strokeWidthMm = obj.optDouble("strokeWidth", 0.8).toFloat(),
                                    hasStartArrow = obj.optBoolean("startArrow", false),
                                    hasEndArrow = obj.optBoolean("endArrow", false)
                                )
                            )
                        }
                        "IMAGE" -> add(
                            PageElement.ImageElement(
                                id = id,
                                xMm = x,
                                yMm = y,
                                widthMm = w,
                                heightMm = h,
                                imageFileName = obj.optString("fileName", "")
                            )
                        )
                        "TABLE" -> {
                            val rows = obj.optInt("rows", 3).coerceAtLeast(1)
                            val cols = obj.optInt("cols", 3).coerceAtLeast(1)
                            val cellsArr = obj.optJSONArray("cells")
                            val cells = List(rows) { r ->
                                val rArr = cellsArr?.optJSONArray(r)
                                List(cols) { c -> rArr?.optString(c, "") ?: "" }
                            }
                            add(
                                PageElement.TableElement(
                                    id = id,
                                    xMm = x,
                                    yMm = y,
                                    widthMm = w,
                                    heightMm = h,
                                    rows = rows,
                                    cols = cols,
                                    cells = cells,
                                    headerColorArgb = obj.optLong("headerColor", 0xFFE6EEF9L),
                                    borderColorArgb = obj.optLong("borderColor", 0xFF475569L)
                                )
                            )
                        }
                        "EQUATION" -> add(
                            PageElement.EquationElement(
                                id = id,
                                xMm = x,
                                yMm = y,
                                widthMm = w,
                                heightMm = h,
                                expression = obj.optString("expression", ""),
                                fontSizePt = obj.optDouble("fontSize", 15.0).toFloat(),
                                colorArgb = obj.optLong("color", 0xFF1E293BL)
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun extractPlainText(elements: List<PageElement>): String {
        return elements.mapNotNull { el ->
            when (el) {
                is PageElement.TextElement -> el.text.takeIf { it.isNotBlank() }
                is PageElement.EquationElement -> el.expression.takeIf { it.isNotBlank() }
                is PageElement.TableElement -> el.cells.flatten().filter { it.isNotBlank() }.joinToString(" ")
                    .takeIf { it.isNotBlank() }
                else -> null
            }
        }.joinToString("\n")
    }
}
