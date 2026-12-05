package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.NotebookRepository
import com.example.data.local.FolioDatabase
import com.example.data.local.LocalImageStore
import com.example.data.local.PreferencesStore
import com.example.model.A4Spec
import com.example.model.InkStroke
import com.example.model.PageContentSerializer
import com.example.model.PageContentSnapshot
import com.example.model.PageElement
import com.example.model.PageOrientation
import com.example.model.PaperTemplate
import com.example.model.ShapeType
import com.example.model.StrokeKind
import com.example.model.StrokePoint
import com.example.pdf.A4PdfExporter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FolioNoteOfflineAndPdfTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun offlineLifecycle_createWriteCloseReopenAndExportMultiPageA4Pdf(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_folionote_lifecycle.db"
        context.deleteDatabase(dbName)

        val prefs = PreferencesStore(context)
        val imageStore = LocalImageStore(context)

        // 1. Open DB, create notebook + section + multiple A4 pages (Portrait & Landscape)
        var db = Room.databaseBuilder(context, FolioDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        var repo = NotebookRepository(db.notebookDao(), prefs)

        val (nbId, sec1Id, page1Id) = repo.createNotebook("Physics 101", "#2B4C7E")
        val page1 = repo.getPageById(page1Id)!!
        repo.updatePageMetadata(
            page1.copy(
                title = "Kinematics Notes",
                template = PaperTemplate.CORNELL.name,
                marginMm = 15f,
                showBorder = true,
                isFavorite = true,
                tagsCsv = "physics,lecture1"
            )
        )

        // Create a second page in Landscape orientation with Grid template
        val page2 = repo.createPage(
            sectionId = sec1Id,
            title = "Free Body Diagram",
            template = PaperTemplate.GRID,
            orientation = PageOrientation.LANDSCAPE,
            afterPageId = page1Id
        )

        // Save an offline bitmap image
        val sampleBmp = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.CYAN)
        }
        val (imgFileName, _) = imageStore.saveBitmapDirectly(sampleBmp)

        // Write strokes, typed text, shapes, arrows, table, and equation onto Page 1
        val content1 = PageContentSnapshot(
            strokes = listOf(
                InkStroke(
                    kind = StrokeKind.PEN,
                    colorArgb = 0xFF111827L,
                    widthMm = 0.8f,
                    points = listOf(
                        StrokePoint(25f, 40f, 0.4f),
                        StrokePoint(70f, 45f, 0.8f),
                        StrokePoint(120f, 42f, 0.6f)
                    )
                ),
                InkStroke(
                    kind = StrokeKind.HIGHLIGHTER,
                    colorArgb = 0xFFFACC15L,
                    widthMm = 7f,
                    points = listOf(StrokePoint(25f, 42f), StrokePoint(90f, 42f))
                )
            ),
            elements = listOf(
                PageElement.TextElement(
                    xMm = 65f,
                    yMm = 55f,
                    widthMm = 110f,
                    heightMm = 30f,
                    text = "Newton's Second Law: Force equals mass times acceleration.",
                    isBold = true
                ),
                PageElement.EquationElement(
                    xMm = 65f,
                    yMm = 95f,
                    widthMm = 80f,
                    heightMm = 20f,
                    expression = "∑ F = m · a"
                )
            )
        )
        repo.savePageContent(page1Id, content1)

        // Write diagram + table + image onto Page 2
        val content2 = PageContentSnapshot(
            strokes = listOf(
                InkStroke(
                    kind = StrokeKind.PENCIL,
                    colorArgb = 0xFF1D4ED8L,
                    widthMm = 0.6f,
                    points = listOf(StrokePoint(30f, 30f), StrokePoint(60f, 60f))
                )
            ),
            elements = listOf(
                PageElement.ShapeElement(
                    xMm = 40f,
                    yMm = 40f,
                    widthMm = 50f,
                    heightMm = 40f,
                    shapeType = ShapeType.RECTANGLE
                ),
                PageElement.LineElement(
                    xMm = 90f,
                    yMm = 60f,
                    widthMm = 40f,
                    heightMm = 1f,
                    x1Mm = 90f,
                    y1Mm = 60f,
                    x2Mm = 130f,
                    y2Mm = 60f,
                    hasEndArrow = true
                ),
                PageElement.TableElement(
                    xMm = 40f,
                    yMm = 100f,
                    widthMm = 120f,
                    heightMm = 40f,
                    rows = 2,
                    cols = 2,
                    cells = listOf(listOf("Mass", "Accel"), listOf("5 kg", "2 m/s²"))
                ),
                PageElement.ImageElement(
                    xMm = 180f,
                    yMm = 40f,
                    widthMm = 60f,
                    heightMm = 40f,
                    imageFileName = imgFileName
                )
            )
        )
        repo.savePageContent(page2.id, content2)
        repo.saveLastOpened(nbId, sec1Id, page2.id)

        // 2. Simulate closing the application completely
        db.close()

        // 3. Reopen database & repository offline and verify full restoration
        db = Room.databaseBuilder(context, FolioDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        repo = NotebookRepository(db.notebookDao(), prefs)

        val (restoredNb, restoredSec, restoredPage) = repo.ensureInitialOrLastOpened()
        assertEquals(nbId, restoredNb)
        assertEquals(sec1Id, restoredSec)
        assertEquals(page2.id, restoredPage)

        val restoredPages = repo.getPagesForNotebookSync(nbId)
        assertEquals(2, restoredPages.size)
        assertEquals("Kinematics Notes", restoredPages[0].title)
        assertEquals("Free Body Diagram", restoredPages[1].title)

        val restoredStrokes1 = PageContentSerializer.deserializeStrokes(restoredPages[0].strokesJson)
        val restoredEls1 = PageContentSerializer.deserializeElements(restoredPages[0].elementsJson)
        assertEquals(2, restoredStrokes1.size)
        assertEquals(2, restoredEls1.size)

        // Verify search finds typed content offline
        val searchHits = repo.searchPages("Newton").first()
        assertTrue(searchHits.any { it.pageId == page1Id })

        // 4. Export the complete multi-page notebook to an A4 PDF and verify dimensions & header
        val exporter = A4PdfExporter(context, imageStore)
        val pdfResult = exporter.generatePdfToCache(restoredPages, "Physics_101_Complete")
        assertTrue(pdfResult.previewFile.exists())
        assertTrue(pdfResult.previewFile.length() > 100L)
        assertEquals(2, pdfResult.pageCount)

        // Verify exact ISO 216 A4 point sizes (Portrait 595x842, Landscape 842x595)
        assertEquals(A4Spec.PDF_PORTRAIT_WIDTH_PT to A4Spec.PDF_PORTRAIT_HEIGHT_PT, pdfResult.pagesMeta[0])
        assertEquals(A4Spec.PDF_PORTRAIT_HEIGHT_PT to A4Spec.PDF_PORTRAIT_WIDTH_PT, pdfResult.pagesMeta[1])

        // Verify valid PDF magic header
        val header = pdfResult.previewFile.inputStream().use {
            val buf = ByteArray(5)
            it.read(buf)
            String(buf)
        }
        assertEquals("%PDF-", header)

        // Verify preview bitmap rendering preserves exact A4 aspect ratio 1:1.414
        val previews = exporter.renderPreviewBitmaps(pdfResult.previewFile, restoredPages)
        assertEquals(2, previews.size)
        val p1Ratio = previews[0].height.toFloat() / previews[0].width.toFloat()
        val p2Ratio = previews[1].width.toFloat() / previews[1].height.toFloat()
        assertTrue("Portrait A4 ratio mismatch: $p1Ratio", abs(p1Ratio - A4Spec.ASPECT_RATIO) < 0.03f)
        assertTrue("Landscape A4 ratio mismatch: $p2Ratio", abs(p2Ratio - A4Spec.ASPECT_RATIO) < 0.03f)

        assertNotNull(imageStore.getBitmapSync(imgFileName))
        db.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun composeUi_a4PaperProportionAndFullScreenZenMode() {
        composeRule.waitUntil(timeoutMillis = 8_000) {
            composeRule.onAllNodesWithTag("a4_paper_sheet").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        // Verify A4 paper sheet is visible and maintains exact 1:1.414 proportion
        val sheetNode = composeRule.onNodeWithTag("a4_paper_sheet")
        sheetNode.assertIsDisplayed()
        val bounds = sheetNode.fetchSemanticsNode().boundsInRoot
        val ratio = bounds.height / bounds.width
        assertTrue("Rendered A4 sheet ratio $ratio must match 1.414", abs(ratio - A4Spec.ASPECT_RATIO) < 0.02f)

        // Enter Full-Screen Writing Mode
        composeRule.onNodeWithTag("enter_fullscreen_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fullscreen_writing_container").assertIsDisplayed()

        // Hide all toolbars for distraction-free Zen writing
        composeRule.onNodeWithTag("hide_all_toolbars_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("restore_toolbars_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("restore_toolbars_btn").assertIsDisplayed()

        // Restore toolbars & exit full screen
        composeRule.onNodeWithTag("restore_toolbars_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("exit_fullscreen_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("exit_fullscreen_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("enter_fullscreen_btn").assertIsDisplayed()
    }
}
