package com.example.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.example.data.local.LocalImageStore
import com.example.data.local.PageEntity
import com.example.model.PageOrientation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

sealed class PdfExportScope(val label: String) {
    data class CurrentPage(val page: PageEntity) : PdfExportScope("Current Page")
    data class SelectedPages(val pages: List<PageEntity>) : PdfExportScope("Selected Pages")
    data class EntireSection(val sectionTitle: String, val pages: List<PageEntity>) :
        PdfExportScope("Entire Section")
    data class EntireNotebook(val notebookTitle: String, val pages: List<PageEntity>) :
        PdfExportScope("Entire Notebook")
}

data class GeneratedPdfResult(
    val previewFile: File,
    val pageCount: Int,
    val pagesMeta: List<Pair<Int, Int>> // widthPt x heightPt per page
)

class A4PdfExporter(
    private val context: Context,
    private val imageStore: LocalImageStore
) {

    suspend fun generatePdfToCache(
        pages: List<PageEntity>,
        fileName: String
    ): GeneratedPdfResult = withContext(Dispatchers.IO) {
        val safeName = sanitizePdfName(fileName)
        val pdfDir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val outFile = File(pdfDir, safeName)

        val pagesMeta = pages.map { page ->
            val orientation = runCatching { PageOrientation.valueOf(page.orientation) }
                .getOrDefault(PageOrientation.PORTRAIT)
            orientation.pdfWidthPt to orientation.pdfHeightPt
        }

        val nativeSucceeded = tryNativePdfDocument(pages, outFile)
        if (!nativeSucceeded) {
            writePureA4PdfFallback(pages, outFile)
        }

        GeneratedPdfResult(
            previewFile = outFile,
            pageCount = pages.size,
            pagesMeta = pagesMeta
        )
    }

    private fun tryNativePdfDocument(pages: List<PageEntity>, outFile: File): Boolean {
        val document = PdfDocument()
        val total = pages.size.coerceAtLeast(1)
        return try {
            pages.forEachIndexed { index, page ->
                val orientation = runCatching { PageOrientation.valueOf(page.orientation) }
                    .getOrDefault(PageOrientation.PORTRAIT)
                val pageInfo = PdfDocument.PageInfo.Builder(
                    orientation.pdfWidthPt,
                    orientation.pdfHeightPt,
                    index + 1
                ).create()
                val pdfPage = document.startPage(pageInfo)
                A4PageRenderer.drawPage(
                    canvas = pdfPage.canvas,
                    page = page,
                    pageNumber = index + 1,
                    totalPages = total,
                    canvasWidthPx = orientation.pdfWidthPt.toFloat(),
                    canvasHeightPx = orientation.pdfHeightPt.toFloat(),
                    imageLoader = { file -> imageStore.getBitmapSync(file) }
                )
                document.finishPage(pdfPage)
            }
            FileOutputStream(outFile).use { fos ->
                document.writeTo(fos)
            }
            true
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { document.close() }
        }
    }

    /**
     * Pure-Kotlin ISO 216 A4 PDF 1.4 writer used if native PdfDocument is unbacked (e.g. JVM tests).
     * Renders every page at 150 DPI via A4PageRenderer and writes exact A4 MediaBoxes (595x842 / 842x595).
     */
    private fun writePureA4PdfFallback(pages: List<PageEntity>, outFile: File) {
        val total = pages.size.coerceAtLeast(1)
        val out = ByteArrayOutputStream()
        val offsets = mutableListOf<Int>()

        fun writeAscii(s: String) {
            out.write(s.toByteArray(Charsets.US_ASCII))
        }

        fun beginObj(id: Int) {
            offsets.add(out.size())
            writeAscii("$id 0 obj\n")
        }

        writeAscii("%PDF-1.4\n%\u00E2\u00E3\u00CF\u00D3\n")

        // Object 1: Catalog, Object 2: Pages
        // Per page i (0..n-1): Page obj = 3 + i*3, Contents obj = 4 + i*3, Image XObject = 5 + i*3
        val pageObjIds = pages.indices.map { 3 + it * 3 }

        beginObj(1)
        writeAscii("<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")

        beginObj(2)
        val kidsStr = pageObjIds.joinToString(" ") { "$it 0 R" }
        writeAscii("<< /Type /Pages /Kids [ $kidsStr ] /Count ${pages.size} >>\nendobj\n")

        pages.forEachIndexed { idx, page ->
            val orientation = runCatching { PageOrientation.valueOf(page.orientation) }
                .getOrDefault(PageOrientation.PORTRAIT)
            val wPt = orientation.pdfWidthPt
            val hPt = orientation.pdfHeightPt
            val dpiScale = 2f
            val bmpW = (wPt * dpiScale).toInt()
            val bmpH = (hPt * dpiScale).toInt()

            val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(bmp)
            A4PageRenderer.drawPage(
                canvas = c,
                page = page,
                pageNumber = idx + 1,
                totalPages = total,
                canvasWidthPx = bmpW.toFloat(),
                canvasHeightPx = bmpH.toFloat(),
                imageLoader = { file -> imageStore.getBitmapSync(file) }
            )
            val jpgStream = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, 92, jpgStream)
            val jpgBytes = jpgStream.toByteArray()
            bmp.recycle()

            val pageId = 3 + idx * 3
            val contentsId = 4 + idx * 3
            val imgId = 5 + idx * 3

            beginObj(pageId)
            writeAscii(
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $wPt $hPt] " +
                    "/Resources << /XObject << /Im0 $imgId 0 R >> >> " +
                    "/Contents $contentsId 0 R >>\nendobj\n"
            )

            val contentCmd = "q\n$wPt 0 0 $hPt 0 0 cm\n/Im0 Do\nQ\n"
            beginObj(contentsId)
            writeAscii("<< /Length ${contentCmd.length} >>\nstream\n$contentCmd\nendstream\nendobj\n")

            beginObj(imgId)
            writeAscii(
                "<< /Type /XObject /Subtype /Image /Width $bmpW /Height $bmpH " +
                    "/ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode " +
                    "/Length ${jpgBytes.size} >>\nstream\n"
            )
            out.write(jpgBytes)
            writeAscii("\nendstream\nendobj\n")
        }

        val xrefOffset = out.size()
        val totalObjs = offsets.size + 1
        writeAscii("xref\n0 $totalObjs\n0000000000 65535 f \n")
        for (off in offsets) {
            writeAscii(String.format("%010d 00000 n \n", off))
        }
        writeAscii("trailer\n<< /Size $totalObjs /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF\n")

        FileOutputStream(outFile).use { fos ->
            fos.write(out.toByteArray())
        }
    }

    suspend fun renderPreviewBitmaps(
        pdfFile: File,
        pages: List<PageEntity>,
        targetLongEdgePx: Int = 900
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        val rendered = runCatching {
            val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    buildList {
                        for (i in 0 until renderer.pageCount) {
                            renderer.openPage(i).use { p ->
                                val aspect = p.width.toFloat() / p.height.coerceAtLeast(1).toFloat()
                                val (bmpW, bmpH) = if (p.width >= p.height) {
                                    targetLongEdgePx to (targetLongEdgePx / aspect).toInt().coerceAtLeast(1)
                                } else {
                                    (targetLongEdgePx * aspect).toInt().coerceAtLeast(1) to targetLongEdgePx
                                }
                                val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(Color.WHITE)
                                p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                add(bmp)
                            }
                        }
                    }
                }
            }
        }.getOrNull()

        if (!rendered.isNullOrEmpty()) return@withContext rendered

        val total = pages.size.coerceAtLeast(1)
        pages.mapIndexed { idx, page ->
            val orientation = runCatching { PageOrientation.valueOf(page.orientation) }
                .getOrDefault(PageOrientation.PORTRAIT)
            val aspect = orientation.aspectRatio
            val (bmpW, bmpH) = if (orientation == PageOrientation.LANDSCAPE) {
                targetLongEdgePx to (targetLongEdgePx / aspect).toInt().coerceAtLeast(1)
            } else {
                (targetLongEdgePx * aspect).toInt().coerceAtLeast(1) to targetLongEdgePx
            }
            val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(bmp)
            A4PageRenderer.drawPage(
                canvas = c,
                page = page,
                pageNumber = idx + 1,
                totalPages = total,
                canvasWidthPx = bmpW.toFloat(),
                canvasHeightPx = bmpH.toFloat(),
                imageLoader = { file -> imageStore.getBitmapSync(file) }
            )
            bmp
        }
    }

    suspend fun copyPdfToUri(sourceFile: File, destinationUri: Uri): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                    sourceFile.inputStream().use { input ->
                        input.copyTo(out)
                    }
                } != null
            }.getOrDefault(false)
        }

    companion object {
        fun sanitizePdfName(rawName: String): String {
            val cleaned = rawName.trim()
                .replace(Regex("[^a-zA-Z0-9._ -]"), "_")
                .ifBlank { "FolioNote_Export" }
            return if (cleaned.endsWith(".pdf", ignoreCase = true)) cleaned else "$cleaned.pdf"
        }
    }
}
