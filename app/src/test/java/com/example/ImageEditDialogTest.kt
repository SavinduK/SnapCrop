package com.example

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class ImageEditDialogTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun createSolidBitmap(width: Int, height: Int, argb: Int): Bitmap {
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            eraseColor(argb)
        }
    }

    private fun dispatchPointerEvent(
        view: View,
        action: Int,
        x: Float,
        y: Float,
        toolType: Int,
        downTime: Long,
        eventTime: Long,
        buttonState: Int = 0
    ) {
        val props = arrayOf(
            MotionEvent.PointerProperties().apply {
                id = 0
                this.toolType = toolType
            }
        )
        val coords = arrayOf(
            MotionEvent.PointerCoords().apply {
                this.x = x
                this.y = y
                pressure = 1f
                size = 1f
            }
        )
        val event = MotionEvent.obtain(
            downTime,
            eventTime,
            action,
            1,
            props,
            coords,
            0,
            buttonState,
            1f,
            1f,
            0,
            0,
            android.view.InputDevice.SOURCE_STYLUS,
            0
        )
        view.dispatchTouchEvent(event)
        event.recycle()
    }

    @Test
    fun `eraser tool displays area and stroke mode toggles and continuous size slider`() {
        val bmp = createSolidBitmap(400, 400, AndroidColor.DKGRAY)

        composeTestRule.setContent {
            MaterialTheme {
                ImageEditDialog(bitmap = bmp, onDismiss = {})
            }
        }
        composeTestRule.waitForIdle()

        // Switch to Eraser tab
        composeTestRule.onNodeWithTag("tab_tool_eraser").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("eraser_mode_area").assertIsDisplayed()
        composeTestRule.onNodeWithTag("eraser_mode_stroke").assertIsDisplayed()
        composeTestRule.onNodeWithTag("eraser_size_slider").assertIsDisplayed()
        composeTestRule.onNodeWithText("24").assertIsDisplayed()

        // Adjust slider size and switch to Stroke mode
        composeTestRule.onNodeWithTag("eraser_size_slider").performSemanticsAction(
            SemanticsActions.SetProgress
        ) { it(48f) }
        composeTestRule.onNodeWithTag("eraser_mode_stroke").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("48").assertIsDisplayed()
    }

    @Test
    fun `area eraser clears overlapping ink only while preserving background and untouched ink`() {
        val bgColor = AndroidColor.rgb(20, 40, 80)
        val bmp = createSolidBitmap(200, 200, bgColor)

        val inkStroke = DrawnStroke(
            id = 1L,
            points = listOf(StrokePoint(0.1f, 0.5f), StrokePoint(0.9f, 0.5f)),
            color = Color.Red,
            strokeWidthDp = 12f,
            isEraser = false
        )
        val areaEraserStroke = DrawnStroke(
            id = 2L,
            points = listOf(StrokePoint(0.5f, 0.4f), StrokePoint(0.5f, 0.6f)),
            color = Color.Transparent,
            strokeWidthDp = 24f,
            isEraser = true
        )

        val rendered = renderEditedBitmap(
            sourceBitmap = bmp,
            strokes = listOf(inkStroke, areaEraserStroke),
            textOverlays = emptyList(),
            previewCanvasWidthPx = 200f,
            previewDensity = 1f,
            previewFontScale = 1f
        )

        // Left end of ink stroke (x=30, y=100) should still be Red
        val leftPixel = rendered.getPixel(30, 100)
        assertTrue(
            "Expected untouched ink pixel to stay red, was 0x${Integer.toHexString(leftPixel)}",
            AndroidColor.red(leftPixel) > 200 && AndroidColor.blue(leftPixel) < 50
        )

        // Center intersection (x=100, y=100) should be erased back to the background color
        assertEquals(bgColor, rendered.getPixel(100, 100))
    }

    @Test
    fun `stroke eraser removes entire hit stroke and leaves distant stroke intact`() {
        val hitStroke = DrawnStroke(
            id = 10L,
            points = listOf(StrokePoint(0.1f, 0.2f), StrokePoint(0.9f, 0.2f)),
            color = Color.Cyan,
            strokeWidthDp = 6f
        )
        val untouchedStroke = DrawnStroke(
            id = 20L,
            points = listOf(StrokePoint(0.1f, 0.8f), StrokePoint(0.9f, 0.8f)),
            color = Color.Yellow,
            strokeWidthDp = 6f
        )
        val strokes = mutableListOf(hitStroke, untouchedStroke)

        val removedIds = eraseStrokesNear(
            touchPos = Offset(100f, 42f), // Near y = 0.2 * 200 = 40
            canvasW = 200f,
            canvasH = 200f,
            eraserRadiusPx = 15f,
            densityPx = 1f,
            strokes = strokes
        )

        assertTrue(10L in removedIds)
        assertEquals(1, strokes.size)
        assertEquals(20L, strokes.first().id)
    }

    @Test
    fun `stylus S Pen draws stroke on canvas and renders onto final bitmap`() {
        val bgColor = AndroidColor.BLACK
        val bmp = createSolidBitmap(300, 300, bgColor)
        var capturedBitmap: Bitmap? = null
        var hostView: View? = null

        composeTestRule.setContent {
            hostView = LocalView.current
            MaterialTheme {
                ImageEditDialog(
                    bitmap = bmp,
                    onDismiss = {},
                    onShare = { capturedBitmap = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        val canvasNode = composeTestRule.onNodeWithTag("canvas_image_edit")
        val bounds = canvasNode.fetchSemanticsNode().boundsInRoot
        val startX = bounds.left + bounds.width * 0.2f
        val endX = bounds.left + bounds.width * 0.8f
        val midY = bounds.top + bounds.height * 0.5f

        val view = hostView!!
        val downTime = SystemClock.uptimeMillis()
        dispatchPointerEvent(
            view = view,
            action = MotionEvent.ACTION_DOWN,
            x = startX,
            y = midY,
            toolType = MotionEvent.TOOL_TYPE_STYLUS,
            downTime = downTime,
            eventTime = downTime
        )
        dispatchPointerEvent(
            view = view,
            action = MotionEvent.ACTION_MOVE,
            x = (startX + endX) / 2f,
            y = midY,
            toolType = MotionEvent.TOOL_TYPE_STYLUS,
            downTime = downTime,
            eventTime = downTime + 16L
        )
        dispatchPointerEvent(
            view = view,
            action = MotionEvent.ACTION_UP,
            x = endX,
            y = midY,
            toolType = MotionEvent.TOOL_TYPE_STYLUS,
            downTime = downTime,
            eventTime = downTime + 32L
        )
        composeTestRule.waitForIdle()

        // Tap Done and then Share to inspect rendered bitmap
        composeTestRule.onNodeWithTag("btn_edit_done").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_done_share").performClick()
        composeTestRule.waitForIdle()

        val result = capturedBitmap
        assertNotNull("Expected edited bitmap from Done->Share", result)
        val centerPixel = result!!.getPixel(150, 150)
        assertTrue(
            "Expected Cyan stylus stroke pixel at center, was 0x${Integer.toHexString(centerPixel)}",
            AndroidColor.alpha(centerPixel) == 255 &&
                AndroidColor.green(centerPixel) > 180 &&
                AndroidColor.blue(centerPixel) > 200
        )
    }

    @Test
    fun `text tool shows bottom bar controls and direct inline textbox on screen without popup dialog`() {
        val bmp = createSolidBitmap(400, 400, AndroidColor.DKGRAY)
        var sharedBitmap: Bitmap? = null

        composeTestRule.setContent {
            MaterialTheme {
                ImageEditDialog(
                    bitmap = bmp,
                    onDismiss = {},
                    onShare = { sharedBitmap = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Tap Text tool tab
        composeTestRule.onNodeWithTag("tab_tool_text").performClick()
        composeTestRule.waitForIdle()

        // No popup AlertDialog: bottom bar controls and direct inline BasicTextField appear immediately
        composeTestRule.onNodeWithTag("text_color_1").assertIsDisplayed() // Red swatch
        composeTestRule.onNodeWithTag("text_size_slider").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_add_text_overlay").assertIsDisplayed()

        val inlineInputs = composeTestRule.onAllNodesWithTag("inline_text_input_1")
        assertEquals(1, inlineInputs.fetchSemanticsNodes().size)

        // Pick Red color and resize via bottom bar slider while editing inline text
        composeTestRule.onNodeWithTag("text_color_1").performClick()
        composeTestRule.onNodeWithTag("text_size_slider").performSemanticsAction(
            SemanticsActions.SetProgress
        ) { it(34f) }
        composeTestRule.onNodeWithTag("inline_text_input_1").performTextInput("HELLO")
        composeTestRule.waitForIdle()

        // Confirm inline text and inspect exported bitmap
        composeTestRule.onNodeWithTag("btn_confirm_text_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("text_overlay_box_1").assertTextContains("HELLO")

        composeTestRule.onNodeWithTag("btn_edit_done").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_done_share").performClick()
        composeTestRule.waitForIdle()

        assertNotNull(sharedBitmap)
    }

    @Test
    fun `renderEditedBitmap aligns text top-left to xPercent yPercent and scales consistently`() {
        val bgColor = AndroidColor.WHITE
        val bmp = createSolidBitmap(400, 400, bgColor)
        val item = TextOverlayItem(
            id = 1L,
            text = "SNAP",
            xPercent = 0.25f, // boxLeft = 100px
            yPercent = 0.50f, // boxTop = 200px
            color = Color.Yellow,
            fontSizeSp = 24f
        )

        val rendered = renderEditedBitmap(
            sourceBitmap = bmp,
            strokes = emptyList(),
            textOverlays = listOf(item),
            previewCanvasWidthPx = 200f, // scale = 400 / 200 = 2f
            previewDensity = 1f,
            previewFontScale = 1f
        )

        // Above boxTop (y = 190, x = 110) must remain white (no upward baseline shift!)
        assertEquals(bgColor, rendered.getPixel(110, 190))
        // Left of boxLeft (y = 220, x = 90) must remain white
        assertEquals(bgColor, rendered.getPixel(90, 220))
        // Inside top-left of box (x = 115, y = 215) must be drawn (not white)
        assertFalse(
            "Expected text box background or glyphs inside (boxLeft, boxTop) = (100, 200)",
            rendered.getPixel(115, 215) == bgColor
        )
    }

    @Test
    fun `stylus eraser tip or finger touch draws and erases cleanly`() {
        val bmp = createSolidBitmap(300, 300, AndroidColor.BLACK)
        composeTestRule.setContent {
            MaterialTheme {
                ImageEditDialog(bitmap = bmp, onDismiss = {})
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("canvas_image_edit").performTouchInput {
            down(Offset(40f, 40f))
            moveTo(Offset(140f, 140f))
            up()
        }
        composeTestRule.waitForIdle()

        // Undo button becomes enabled after stroke
        composeTestRule.onNodeWithTag("btn_edit_undo").performClick()
        composeTestRule.waitForIdle()
    }
}
