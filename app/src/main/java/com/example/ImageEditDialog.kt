package com.example

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.InputDevice
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.hypot
import kotlin.math.roundToInt

enum class EditTool {
    PEN,
    ERASER,
    TEXT
}

enum class EraserMode {
    AREA,
    STROKE
}

data class StrokePoint(val x: Float, val y: Float)

data class DrawnStroke(
    val id: Long = System.nanoTime(),
    val points: List<StrokePoint>,
    val color: Color,
    val strokeWidthDp: Float,
    val isEraser: Boolean = false
)

class TextOverlayItem(
    val id: Long = System.nanoTime() + (0..1000).random(),
    text: String,
    xPercent: Float, // 0..1 relative to canvas width
    yPercent: Float, // 0..1 relative to canvas height
    color: Color = Color.White,
    fontSizeSp: Float = 22f
) {
    var text by mutableStateOf(text)
    var xPercent by mutableFloatStateOf(xPercent)
    var yPercent by mutableFloatStateOf(yPercent)
    var color by mutableStateOf(color)
    var fontSizeSp by mutableFloatStateOf(fontSizeSp)
}

private enum class UndoEntryType {
    STROKE,
    TEXT
}

private data class UndoEntry(
    val type: UndoEntryType,
    val id: Long
)

internal const val TEXT_BOX_PAD_H_DP = 10f
internal const val TEXT_BOX_PAD_V_DP = 6f
internal const val TEXT_BOX_CORNER_DP = 8f
internal val TEXT_BOX_BG_COLOR = Color(0xB3090D16)

/**
 * Dedicated Image Editing Fullscreen Screen
 *
 * Supported Editing Tools:
 * - Pen Tool: Freehand drawing/annotation with finger or stylus (S Pen) with palm rejection & hover preview
 * - Eraser Tool: Area eraser & Stroke eraser modes with continuous size slider
 * - Text Box Tool: Direct inline on-screen text entry with bottom-bar color & size controls and 1:1 final rendering
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun ImageEditDialog(
    bitmap: Bitmap,
    onDismiss: () -> Unit,
    onShare: (Bitmap) -> Unit = {},
    onSaveToDevice: (Bitmap) -> Unit = {},
    onSaveToTemporary: (Bitmap) -> Unit = {},
    onCloseDiscard: () -> Unit = onDismiss,
    onDone: (Bitmap) -> Unit = {}
) {
    val density = LocalDensity.current
    val view = LocalView.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    // Enable adjustResize while the editor is open so inline text editing keeps the bottom bar visible
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val originalSoftInputMode = window?.attributes?.softInputMode
        window?.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                WindowManager.LayoutParams.SOFT_INPUT_STATE_UNCHANGED
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.requestUnbufferedDispatch(InputDevice.SOURCE_STYLUS)
        }
        onDispose {
            if (originalSoftInputMode != null) {
                window.setSoftInputMode(originalSoftInputMode)
            }
        }
    }

    // Active tool state
    var currentTool by remember { mutableStateOf(EditTool.PEN) }

    // Palette shared across Pen & Text
    val penColors = remember {
        listOf(
            Color(0xFF00E5FF), // Cyan
            Color(0xFFFF3B30), // Red
            Color(0xFFFFCC00), // Yellow
            Color(0xFF34C759), // Green
            Color(0xFFFFFFFF), // White
            Color(0xFF0F172A)  // Dark Slate
        )
    }
    var selectedColor by remember { mutableStateOf(penColors[0]) }
    var strokeWidthDp by remember { mutableFloatStateOf(6f) }

    // Eraser state
    var eraserMode by remember { mutableStateOf(EraserMode.AREA) }
    var eraserRadiusDp by remember { mutableFloatStateOf(24f) }
    var currentEraserTouchPos by remember { mutableStateOf<Offset?>(null) }

    // Stylus hover state (Air View)
    var stylusHoverPos by remember { mutableStateOf<Offset?>(null) }
    var stylusHoverType by remember { mutableStateOf(PointerType.Stylus) }

    // Strokes, Text & Undo History
    val strokes = remember { mutableStateListOf<DrawnStroke>() }
    var currentStrokePoints by remember { mutableStateOf<List<StrokePoint>>(emptyList()) }
    var isCurrentStrokeEraser by remember { mutableStateOf(false) }
    val textOverlays = remember { mutableStateListOf<TextOverlayItem>() }
    val undoHistory = remember { mutableStateListOf<UndoEntry>() }
    var nextIdSeed by remember { mutableLongStateOf(1L) }

    // Inline Text state (no popup dialog)
    var selectedTextId by remember { mutableStateOf<Long?>(null) }
    var editingTextId by remember { mutableStateOf<Long?>(null) }
    var textFontSizeSp by remember { mutableFloatStateOf(22f) }

    // Canvas dimensions for 1:1 export scaling
    var previewCanvasWidthPx by remember { mutableFloatStateOf(0f) }

    // Done actions modal
    var showDoneActionModal by remember { mutableStateOf(false) }
    var finishedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    fun allocateId(): Long {
        val id = nextIdSeed
        nextIdSeed += 1L
        return id
    }

    fun pruneBlankTextOverlays(exceptId: Long? = null) {
        val removedIds = textOverlays
            .filter { it.id != exceptId && it.text.isBlank() }
            .map { it.id }
            .toSet()
        if (removedIds.isNotEmpty()) {
            textOverlays.removeAll { it.id in removedIds }
            undoHistory.removeAll { it.type == UndoEntryType.TEXT && it.id in removedIds }
        }
    }

    fun commitActiveTextEditing(clearSelection: Boolean = true) {
        pruneBlankTextOverlays(exceptId = null)
        editingTextId = null
        if (clearSelection) {
            selectedTextId = null
        }
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    fun createInlineTextAt(xPercent: Float, yPercent: Float): TextOverlayItem {
        pruneBlankTextOverlays(exceptId = null)
        val item = TextOverlayItem(
            id = allocateId(),
            text = "",
            xPercent = xPercent.coerceIn(0.02f, 0.72f),
            yPercent = yPercent.coerceIn(0.04f, 0.86f),
            color = selectedColor,
            fontSizeSp = textFontSizeSp
        )
        textOverlays.add(item)
        undoHistory.add(UndoEntry(UndoEntryType.TEXT, item.id))
        selectedTextId = item.id
        editingTextId = item.id
        return item
    }

    fun performUndo() {
        while (undoHistory.isNotEmpty()) {
            val last = undoHistory.removeAt(undoHistory.lastIndex)
            when (last.type) {
                UndoEntryType.STROKE -> {
                    val idx = strokes.indexOfLast { it.id == last.id }
                    if (idx >= 0) {
                        strokes.removeAt(idx)
                        return
                    }
                }
                UndoEntryType.TEXT -> {
                    val idx = textOverlays.indexOfLast { it.id == last.id }
                    if (idx >= 0) {
                        val removed = textOverlays.removeAt(idx)
                        if (selectedTextId == removed.id) selectedTextId = null
                        if (editingTextId == removed.id) {
                            editingTextId = null
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        }
                        return
                    }
                }
            }
        }
        if (strokes.isNotEmpty()) {
            strokes.removeAt(strokes.lastIndex)
        } else if (textOverlays.isNotEmpty()) {
            val removed = textOverlays.removeAt(textOverlays.lastIndex)
            if (selectedTextId == removed.id) selectedTextId = null
            if (editingTextId == removed.id) editingTextId = null
        }
    }

    BackHandler {
        when {
            showDoneActionModal -> showDoneActionModal = false
            editingTextId != null -> commitActiveTextEditing(clearSelection = true)
            else -> onDismiss()
        }
    }

    val hasVisibleStrokes = strokes.any { !it.isEraser }
    val hasAnnotations = hasVisibleStrokes || textOverlays.any { it.text.isNotBlank() }

    val insetsTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val safeTopPadding = maxOf(insetsTop, 36.dp)

    val insetsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val safeBottomPadding = maxOf(insetsBottom, 20.dp) + 6.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF090D16))
            .testTag("image_editing_window")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = safeTopPadding)
                .imePadding()
        ) {
            // Top Bar: Cancel, Title, Undo, Clear, Done
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        onDismiss()
                    },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF090D16))
                        .testTag("btn_edit_cancel")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.editor_cancel),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Text(
                    text = stringResource(R.string.editor_title),
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Undo action
                    IconButton(
                        onClick = { performUndo() },
                        enabled = strokes.isNotEmpty() || textOverlays.isNotEmpty(),
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF090D16))
                            .testTag("btn_edit_undo")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Undo",
                            tint = if (strokes.isNotEmpty() || textOverlays.isNotEmpty()) Color.White else Color(0x55FFFFFF),
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // Clear all annotations
                    IconButton(
                        onClick = {
                            strokes.clear()
                            textOverlays.clear()
                            undoHistory.clear()
                            selectedTextId = null
                            editingTextId = null
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        },
                        enabled = strokes.isNotEmpty() || textOverlays.isNotEmpty(),
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF090D16))
                            .testTag("btn_edit_clear_all")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = stringResource(R.string.editor_clear_all),
                            tint = if (strokes.isNotEmpty() || textOverlays.isNotEmpty()) Color(0xFFFF6B6B) else Color(0x55FFFFFF),
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // Done / Save Edits
                    Surface(
                        onClick = {
                            commitActiveTextEditing(clearSelection = true)
                            val editedBitmap = renderEditedBitmap(
                                sourceBitmap = bitmap,
                                strokes = strokes.toList(),
                                textOverlays = textOverlays.filter { it.text.isNotBlank() },
                                previewCanvasWidthPx = previewCanvasWidthPx,
                                previewDensity = density.density,
                                previewFontScale = density.fontScale
                            )
                            finishedBitmap = editedBitmap
                            showDoneActionModal = true
                        },
                        shape = RoundedCornerShape(percent = 50),
                        color = Color(0xFF00E5FF),
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("btn_edit_done")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.editor_done),
                                color = Color(0xFF090D16),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Middle Canvas: Image + Annotation layer
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                val imgAspect = (bitmap.width.toFloat() / bitmap.height.toFloat()).coerceIn(0.2f, 5f)

                BoxWithConstraints(
                    modifier = Modifier
                        .aspectRatio(imgAspect)
                        .clipToBounds()
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(8.dp))
                        .clip(RoundedCornerShape(8.dp))
                ) {
                    val canvasW = constraints.maxWidth.toFloat()
                    val canvasH = constraints.maxHeight.toFloat()
                    LaunchedEffect(canvasW) {
                        if (canvasW > 0f) {
                            previewCanvasWidthPx = canvasW
                        }
                    }

                    val latestTool by rememberUpdatedState(currentTool)
                    val latestColor by rememberUpdatedState(selectedColor)
                    val latestStrokeWidthDp by rememberUpdatedState(strokeWidthDp)
                    val latestEraserMode by rememberUpdatedState(eraserMode)
                    val latestEraserRadiusDp by rememberUpdatedState(eraserRadiusDp)
                    val latestCanvasW by rememberUpdatedState(canvasW)
                    val latestCanvasH by rememberUpdatedState(canvasH)
                    val latestEditingTextId by rememberUpdatedState(editingTextId)
                    val latestSelectedTextId by rememberUpdatedState(selectedTextId)

                    // Base Image
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Editing image",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Ink & Area-Eraser Canvas (Offscreen compositing allows BlendMode.Clear to erase only ink)
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                            .testTag("canvas_image_edit")
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    var activePointerId: PointerId? = null
                                    var activePointerType: PointerType? = null
                                    var activeIsEraserGesture = false
                                    var textDownOffset: Offset? = null

                                    fun addNormalizedPoint(pos: Offset) {
                                        val w = latestCanvasW.coerceAtLeast(1f)
                                        val h = latestCanvasH.coerceAtLeast(1f)
                                        val nx = (pos.x / w).coerceIn(0f, 1f)
                                        val ny = (pos.y / h).coerceIn(0f, 1f)
                                        val pt = StrokePoint(nx, ny)
                                        val prev = currentStrokePoints.lastOrNull()
                                        if (prev == null || hypot((pt.x - prev.x) * w, (pt.y - prev.y) * h) >= 0.75f) {
                                            currentStrokePoints = currentStrokePoints + pt
                                        }
                                    }

                                    fun applyEraserAt(pos: Offset) {
                                        val w = latestCanvasW
                                        val h = latestCanvasH
                                        val radiusPx = with(density) { latestEraserRadiusDp.dp.toPx() }
                                        currentEraserTouchPos = pos
                                        if (latestEraserMode == EraserMode.AREA) {
                                            addNormalizedPoint(pos)
                                        } else {
                                            val removedIds = eraseStrokesNear(
                                                touchPos = pos,
                                                canvasW = w,
                                                canvasH = h,
                                                eraserRadiusPx = radiusPx,
                                                densityPx = density.density,
                                                strokes = strokes
                                            )
                                            if (strokes.isEmpty()) {
                                                undoHistory.removeAll { it.type == UndoEntryType.STROKE }
                                            } else if (removedIds.isNotEmpty()) {
                                                undoHistory.removeAll { it.type == UndoEntryType.STROKE && it.id in removedIds }
                                            }
                                        }
                                    }

                                    fun finishStroke() {
                                        if (currentStrokePoints.isNotEmpty()) {
                                            val shouldCommit = if (isCurrentStrokeEraser) {
                                                latestEraserMode == EraserMode.AREA && strokes.any { !it.isEraser }
                                            } else {
                                                true
                                            }
                                            if (shouldCommit) {
                                                val strokeId = allocateId()
                                                val widthForStroke = if (isCurrentStrokeEraser) {
                                                    latestEraserRadiusDp * 2f
                                                } else {
                                                    latestStrokeWidthDp
                                                }
                                                strokes.add(
                                                    DrawnStroke(
                                                        id = strokeId,
                                                        points = currentStrokePoints,
                                                        color = if (isCurrentStrokeEraser) Color.Transparent else latestColor,
                                                        strokeWidthDp = widthForStroke,
                                                        isEraser = isCurrentStrokeEraser
                                                    )
                                                )
                                                undoHistory.add(UndoEntry(UndoEntryType.STROKE, strokeId))
                                            }
                                        }
                                        currentStrokePoints = emptyList()
                                        isCurrentStrokeEraser = false
                                        currentEraserTouchPos = null
                                    }

                                    fun handlePointerRelease(upChange: androidx.compose.ui.input.pointer.PointerInputChange?) {
                                        if (latestTool == EditTool.TEXT && !activeIsEraserGesture) {
                                            val downPos = textDownOffset
                                            val upPos = upChange?.position ?: downPos
                                            if (downPos != null && upPos != null &&
                                                hypot(upPos.x - downPos.x, upPos.y - downPos.y) < 36f
                                            ) {
                                                val w = latestCanvasW.coerceAtLeast(1f)
                                                val h = latestCanvasH.coerceAtLeast(1f)
                                                val activeId = latestEditingTextId
                                                if (activeId != null) {
                                                    val editingItem = textOverlays.firstOrNull { it.id == activeId }
                                                    if (editingItem != null && editingItem.text.isBlank()) {
                                                        editingItem.xPercent = (upPos.x / w).coerceIn(0.02f, 0.72f)
                                                        editingItem.yPercent = (upPos.y / h).coerceIn(0.04f, 0.86f)
                                                    } else {
                                                        commitActiveTextEditing(clearSelection = true)
                                                    }
                                                } else if (latestSelectedTextId != null) {
                                                    selectedTextId = null
                                                } else {
                                                    createInlineTextAt(upPos.x / w, upPos.y / h)
                                                }
                                            }
                                            textDownOffset = null
                                        } else {
                                            if (upChange != null && !activeIsEraserGesture && latestTool == EditTool.PEN) {
                                                upChange.historical.forEach { addNormalizedPoint(it.position) }
                                                addNormalizedPoint(upChange.position)
                                            } else if (upChange != null && (activeIsEraserGesture || latestTool == EditTool.ERASER)) {
                                                if (latestEraserMode == EraserMode.AREA) {
                                                    upChange.historical.forEach { addNormalizedPoint(it.position) }
                                                }
                                                applyEraserAt(upChange.position)
                                            }
                                            finishStroke()
                                        }
                                        activePointerId = null
                                        activePointerType = null
                                        activeIsEraserGesture = false
                                    }

                                    while (true) {
                                        val event = awaitPointerEvent()

                                        // Handle hover & release when no pointer is pressed
                                        if (event.changes.none { it.pressed }) {
                                            val hoverChange = event.changes.firstOrNull {
                                                it.type == PointerType.Stylus || it.type == PointerType.Eraser
                                            }
                                            if (event.type == PointerEventType.Exit || hoverChange == null) {
                                                stylusHoverPos = null
                                            } else {
                                                stylusHoverPos = hoverChange.position
                                                stylusHoverType = hoverChange.type
                                            }

                                            if (activePointerId != null) {
                                                val upChange = event.changes.firstOrNull { it.id == activePointerId }
                                                handlePointerRelease(upChange)
                                            }
                                            continue
                                        }

                                        val stylusPressed = event.changes.firstOrNull {
                                            it.pressed && (it.type == PointerType.Stylus || it.type == PointerType.Eraser)
                                        }
                                        if (stylusPressed != null) {
                                            stylusHoverPos = null
                                        }

                                        // Palm rejection: if a stylus touches down while finger/palm touch was active, switch to stylus
                                        if (stylusPressed != null &&
                                            activePointerType == PointerType.Touch &&
                                            activePointerId != stylusPressed.id
                                        ) {
                                            if (currentStrokePoints.size <= 3) {
                                                currentStrokePoints = emptyList()
                                                isCurrentStrokeEraser = false
                                                currentEraserTouchPos = null
                                            } else {
                                                finishStroke()
                                            }
                                            activePointerId = null
                                            activePointerType = null
                                            activeIsEraserGesture = false
                                            textDownOffset = null
                                        }

                                        if (activePointerId == null) {
                                            val down = stylusPressed?.takeIf {
                                                it.changedToDownIgnoreConsumed() || it.pressed
                                            } ?: event.changes.firstOrNull {
                                                it.changedToDownIgnoreConsumed()
                                            }
                                            if (down != null) {
                                                activePointerId = down.id
                                                activePointerType = down.type
                                                val isStylusEraser = down.type == PointerType.Eraser ||
                                                    (down.type == PointerType.Stylus && event.buttons.isSecondaryPressed)
                                                activeIsEraserGesture = isStylusEraser

                                                when {
                                                    isStylusEraser || latestTool == EditTool.ERASER -> {
                                                        isCurrentStrokeEraser = (latestEraserMode == EraserMode.AREA)
                                                        currentStrokePoints = emptyList()
                                                        applyEraserAt(down.position)
                                                        down.consume()
                                                    }
                                                    latestTool == EditTool.PEN -> {
                                                        isCurrentStrokeEraser = false
                                                        currentStrokePoints = emptyList()
                                                        addNormalizedPoint(down.position)
                                                        down.consume()
                                                    }
                                                    latestTool == EditTool.TEXT -> {
                                                        textDownOffset = down.position
                                                        down.consume()
                                                    }
                                                }
                                            }
                                        } else {
                                            val tracked = event.changes.firstOrNull { it.id == activePointerId }
                                            if (tracked == null || !tracked.pressed) {
                                                handlePointerRelease(tracked)
                                            } else {
                                                when {
                                                    activeIsEraserGesture || latestTool == EditTool.ERASER -> {
                                                        if (latestEraserMode == EraserMode.AREA) {
                                                            tracked.historical.forEach { addNormalizedPoint(it.position) }
                                                        }
                                                        applyEraserAt(tracked.position)
                                                        tracked.consume()
                                                    }
                                                    latestTool == EditTool.PEN -> {
                                                        tracked.historical.forEach { addNormalizedPoint(it.position) }
                                                        addNormalizedPoint(tracked.position)
                                                        tracked.consume()
                                                    }
                                                    latestTool == EditTool.TEXT -> {
                                                        tracked.consume()
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                    ) {
                        // Draw all committed strokes (including Area Eraser clearing strokes)
                        for (stroke in strokes) {
                            drawComposeStroke(
                                points = stroke.points,
                                canvasW = canvasW,
                                canvasH = canvasH,
                                color = stroke.color,
                                strokeWidthPx = stroke.strokeWidthDp.dp.toPx(),
                                isEraser = stroke.isEraser
                            )
                        }

                        // Draw active in-progress stroke
                        if (currentStrokePoints.isNotEmpty()) {
                            drawComposeStroke(
                                points = currentStrokePoints,
                                canvasW = canvasW,
                                canvasH = canvasH,
                                color = if (isCurrentStrokeEraser) Color.Transparent else selectedColor,
                                strokeWidthPx = if (isCurrentStrokeEraser) {
                                    (eraserRadiusDp * 2f).dp.toPx()
                                } else {
                                    strokeWidthDp.dp.toPx()
                                },
                                isEraser = isCurrentStrokeEraser
                            )
                        }
                    }

                    // Overlay Canvas for live Eraser Ring & S Pen Hover Cursor (kept separate from Offscreen BlendMode.Clear layer)
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val indicatorPos = currentEraserTouchPos ?: stylusHoverPos
                        val showEraserCursor = currentEraserTouchPos != null ||
                            (stylusHoverPos != null && (currentTool == EditTool.ERASER || stylusHoverType == PointerType.Eraser))

                        if (indicatorPos != null && showEraserCursor) {
                            val radiusPx = eraserRadiusDp.dp.toPx()
                            drawCircle(
                                color = if (eraserMode == EraserMode.AREA) Color(0x3500E5FF) else Color(0x35FF6B6B),
                                radius = radiusPx,
                                center = indicatorPos
                            )
                            drawCircle(
                                color = if (eraserMode == EraserMode.AREA) Color(0xFF00E5FF) else Color(0xFFFF6B6B),
                                radius = radiusPx,
                                center = indicatorPos,
                                style = Stroke(width = 2.dp.toPx())
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 3.dp.toPx(),
                                center = indicatorPos
                            )
                        } else if (stylusHoverPos != null && currentTool == EditTool.PEN) {
                            val penRadiusPx = (strokeWidthDp.dp.toPx() / 2f).coerceAtLeast(3.dp.toPx())
                            drawCircle(
                                color = selectedColor.copy(alpha = 0.85f),
                                radius = penRadiusPx,
                                center = stylusHoverPos!!,
                                style = Stroke(width = 1.5.dp.toPx())
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.7f),
                                radius = 2.dp.toPx(),
                                center = stylusHoverPos!!
                            )
                        }
                    }

                    // Text Overlays directly on top of the image (Inline editable & draggable with 1:1 exact positioning)
                    for (item in textOverlays) {
                        val isSelected = selectedTextId == item.id
                        val isEditing = editingTextId == item.id
                        var boxSize by remember(item.id) { mutableStateOf(IntSize.Zero) }
                        val focusRequester = remember(item.id) { FocusRequester() }

                        LaunchedEffect(isEditing) {
                            if (isEditing) {
                                focusRequester.requestFocus()
                                keyboardController?.show()
                            }
                        }

                        // Keep box inside canvas bounds if font size changes make it extend past right/bottom
                        LaunchedEffect(boxSize, canvasW, canvasH) {
                            if (canvasW > 0f && canvasH > 0f && boxSize.width > 0 && boxSize.height > 0) {
                                val maxXPercent = ((canvasW - boxSize.width.toFloat()).coerceAtLeast(0f) / canvasW)
                                val maxYPercent = ((canvasH - boxSize.height.toFloat()).coerceAtLeast(0f) / canvasH)
                                if (item.xPercent > maxXPercent) {
                                    item.xPercent = maxXPercent
                                }
                                if (item.yPercent > maxYPercent) {
                                    item.yPercent = maxYPercent
                                }
                            }
                        }

                        val maxPosX = (canvasW - (boxSize.width.takeIf { it > 0 }?.toFloat() ?: 40f)).coerceAtLeast(0f)
                        val maxPosY = (canvasH - (boxSize.height.takeIf { it > 0 }?.toFloat() ?: 30f)).coerceAtLeast(0f)
                        val posX = (item.xPercent * canvasW).coerceIn(0f, maxPosX)
                        val posY = (item.yPercent * canvasH).coerceIn(0f, maxPosY)
                        val maxBoxWidthDp = with(density) { (canvasW - posX).coerceAtLeast(48f).toDp() }
                        val sharedTextStyle = TextStyle(
                            color = item.color,
                            fontSize = item.fontSizeSp.sp,
                            fontWeight = FontWeight.Bold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        )

                        // Exact text box matching renderEditedBitmap 1:1 (no extra icons inside the box!)
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(posX.roundToInt(), posY.roundToInt()) }
                                .widthIn(max = maxBoxWidthDp)
                                .onSizeChanged { boxSize = it }
                                .clip(RoundedCornerShape(TEXT_BOX_CORNER_DP.dp))
                                .background(TEXT_BOX_BG_COLOR)
                                .then(
                                    if (isSelected || isEditing) {
                                        Modifier.border(
                                            width = 1.5.dp,
                                            color = Color(0xFF00E5FF),
                                            shape = RoundedCornerShape(TEXT_BOX_CORNER_DP.dp)
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .pointerInput(item.id, isEditing) {
                                    if (!isEditing) {
                                        detectDragGestures(
                                            onDragStart = {
                                                selectedTextId = item.id
                                                selectedColor = item.color
                                                textFontSizeSp = item.fontSizeSp
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                val maxX = ((canvasW - boxSize.width.toFloat()).coerceAtLeast(0f) / canvasW).coerceAtLeast(0f)
                                                val maxY = ((canvasH - boxSize.height.toFloat()).coerceAtLeast(0f) / canvasH).coerceAtLeast(0f)
                                                val newX = (item.xPercent * canvasW + dragAmount.x) / canvasW
                                                val newY = (item.yPercent * canvasH + dragAmount.y) / canvasH
                                                item.xPercent = newX.coerceIn(0f, maxX)
                                                item.yPercent = newY.coerceIn(0f, maxY)
                                            }
                                        )
                                    }
                                }
                                .clickable {
                                    if (editingTextId != null && editingTextId != item.id) {
                                        pruneBlankTextOverlays(exceptId = item.id)
                                    }
                                    currentTool = EditTool.TEXT
                                    selectedTextId = item.id
                                    editingTextId = item.id
                                    selectedColor = item.color
                                    textFontSizeSp = item.fontSizeSp
                                }
                                .padding(horizontal = TEXT_BOX_PAD_H_DP.dp, vertical = TEXT_BOX_PAD_V_DP.dp)
                                .testTag("text_overlay_box_${item.id}")
                        ) {
                            if (isEditing) {
                                BasicTextField(
                                    value = item.text,
                                    onValueChange = { item.text = it },
                                    textStyle = sharedTextStyle,
                                    cursorBrush = SolidColor(Color(0xFF00E5FF)),
                                    modifier = Modifier
                                        .focusRequester(focusRequester)
                                        .width(IntrinsicSize.Min)
                                        .widthIn(min = if (item.text.isEmpty()) 108.dp else 16.dp)
                                        .testTag("inline_text_input_${item.id}"),
                                    decorationBox = { innerTextField ->
                                        Box {
                                            if (item.text.isEmpty()) {
                                                Text(
                                                    text = stringResource(R.string.editor_add_text_hint),
                                                    color = item.color.copy(alpha = 0.55f),
                                                    style = sharedTextStyle.copy(color = item.color.copy(alpha = 0.55f))
                                                )
                                            }
                                            innerTextField()
                                        }
                                    }
                                )
                            } else {
                                Text(
                                    text = item.text,
                                    style = sharedTextStyle
                                )
                            }
                        }

                        // Floating Move / Done / Delete controls positioned OUTSIDE the text box so text alignment stays 1:1
                        if (isSelected || isEditing) {
                            val handleHeightPx = with(density) { 30.dp.toPx() }
                            val handleGapPx = with(density) { 6.dp.toPx() }
                            val placeAbove = posY >= handleHeightPx + handleGapPx
                            val handleY = if (placeAbove) {
                                posY - handleHeightPx - handleGapPx
                            } else {
                                (posY + (boxSize.height.takeIf { it > 0 }?.toFloat() ?: 36f) + handleGapPx)
                                    .coerceAtMost((canvasH - handleHeightPx).coerceAtLeast(0f))
                            }
                            val handleX = posX.coerceIn(0f, (canvasW - with(density) { 110.dp.toPx() }).coerceAtLeast(0f))

                            Surface(
                                shape = RoundedCornerShape(percent = 50),
                                color = Color(0xEB0F172A),
                                border = BorderStroke(1.dp, Color(0x6600E5FF)),
                                modifier = Modifier
                                    .zIndex(20f)
                                    .offset { IntOffset(handleX.roundToInt(), handleY.roundToInt()) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    // Drag handle (works even while BasicTextField is focused)
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(Color(0x2200E5FF))
                                            .pointerInput(item.id) {
                                                detectDragGestures { change, dragAmount ->
                                                    change.consume()
                                                    val maxX = ((canvasW - boxSize.width.toFloat()).coerceAtLeast(0f) / canvasW).coerceAtLeast(0f)
                                                    val maxY = ((canvasH - boxSize.height.toFloat()).coerceAtLeast(0f) / canvasH).coerceAtLeast(0f)
                                                    val newX = (item.xPercent * canvasW + dragAmount.x) / canvasW
                                                    val newY = (item.yPercent * canvasH + dragAmount.y) / canvasH
                                                    item.xPercent = newX.coerceIn(0f, maxX)
                                                    item.yPercent = newY.coerceIn(0f, maxY)
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.OpenWith,
                                            contentDescription = stringResource(R.string.editor_move_text_cd),
                                            tint = Color(0xFF00E5FF),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }

                                    if (isEditing) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(Color(0x3310B981))
                                                .clickable { commitActiveTextEditing(clearSelection = true) }
                                                .testTag("btn_confirm_text_${item.id}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = stringResource(R.string.editor_confirm_text_cd),
                                                tint = Color(0xFF34D399),
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(Color(0x33EF4444))
                                            .clickable {
                                                textOverlays.remove(item)
                                                undoHistory.removeAll { it.type == UndoEntryType.TEXT && it.id == item.id }
                                                if (selectedTextId == item.id) selectedTextId = null
                                                if (editingTextId == item.id) {
                                                    editingTextId = null
                                                    focusManager.clearFocus()
                                                    keyboardController?.hide()
                                                }
                                            }
                                            .testTag("btn_delete_text_${item.id}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = stringResource(R.string.editor_delete_text_cd),
                                            tint = Color(0xFFF87171),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Tools Dock with generous safe bottom padding
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                color = Color(0xFF131B2E),
                tonalElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = safeBottomPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Tool-specific sub-options
                    when (currentTool) {
                        EditTool.PEN -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                // Color palette
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    penColors.forEach { c ->
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(c)
                                                .border(
                                                    width = if (selectedColor == c) 2.5.dp else 1.dp,
                                                    color = if (selectedColor == c) Color.White else Color(0x44FFFFFF),
                                                    shape = CircleShape
                                                )
                                                .clickable { selectedColor = c }
                                        )
                                    }
                                }

                                // Stroke width selector: circles in the selected pencil color
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    listOf(
                                        Triple(3f, 6.dp, "small"),
                                        Triple(6f, 11.dp, "medium"),
                                        Triple(12f, 18.dp, "large")
                                    ).forEach { (width, dotSize, tag) ->
                                        val isSelected = strokeWidthDp == width
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(if (isSelected) Color(0x3300E5FF) else Color(0x20FFFFFF))
                                                .border(
                                                    width = if (isSelected) 2.dp else 1.dp,
                                                    color = if (isSelected) Color(0xFF00E5FF) else Color(0x33FFFFFF),
                                                    shape = CircleShape
                                                )
                                                .clickable { strokeWidthDp = width }
                                                .testTag("stroke_size_$tag"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(dotSize)
                                                    .clip(CircleShape)
                                                    .background(selectedColor)
                                                    .then(
                                                        if (selectedColor == Color(0xFF0F172A)) {
                                                            Modifier.border(0.8.dp, Color.White, CircleShape)
                                                        } else {
                                                            Modifier
                                                        }
                                                    )
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        EditTool.ERASER -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Row 1: Area vs Stroke mode pills + Clear All
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        EraserModeChip(
                                            label = stringResource(R.string.editor_eraser_area),
                                            isSelected = eraserMode == EraserMode.AREA,
                                            onClick = { eraserMode = EraserMode.AREA },
                                            testTag = "eraser_mode_area"
                                        )
                                        EraserModeChip(
                                            label = stringResource(R.string.editor_eraser_stroke),
                                            isSelected = eraserMode == EraserMode.STROKE,
                                            onClick = { eraserMode = EraserMode.STROKE },
                                            testTag = "eraser_mode_stroke"
                                        )
                                    }

                                    TextButton(
                                        onClick = {
                                            strokes.clear()
                                            undoHistory.removeAll { it.type == UndoEntryType.STROKE }
                                        },
                                        enabled = hasVisibleStrokes,
                                        modifier = Modifier.testTag("btn_eraser_clear_all")
                                    ) {
                                        Text(
                                            text = stringResource(R.string.editor_clear_all),
                                            color = if (hasVisibleStrokes) Color(0xFFFF6B6B) else Color(0x66FF6B6B),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }

                                // Row 2: Continuous Eraser Size Slider
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.size(30.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val dotDp = (6f + ((eraserRadiusDp - 8f) / 52f) * 20f).dp
                                        Box(
                                            modifier = Modifier
                                                .size(dotDp)
                                                .clip(CircleShape)
                                                .background(Color(0x3300E5FF))
                                                .border(1.5.dp, Color(0xFF00E5FF), CircleShape)
                                        )
                                    }

                                    Slider(
                                        value = eraserRadiusDp,
                                        onValueChange = { eraserRadiusDp = it },
                                        valueRange = 8f..60f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = Color(0xFF00E5FF),
                                            activeTrackColor = Color(0xFF00E5FF),
                                            inactiveTrackColor = Color(0x33FFFFFF)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(32.dp)
                                            .testTag("eraser_size_slider")
                                    )

                                    Text(
                                        text = "${eraserRadiusDp.roundToInt()}",
                                        color = Color(0xFF94A3B8),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.width(28.dp)
                                    )
                                }
                            }
                        }

                        EditTool.TEXT -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Row 1: Text Color Palette + "+ Text" Button
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        penColors.forEachIndexed { index, c ->
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(c)
                                                    .border(
                                                        width = if (selectedColor == c) 2.5.dp else 1.dp,
                                                        color = if (selectedColor == c) Color.White else Color(0x44FFFFFF),
                                                        shape = CircleShape
                                                    )
                                                    .clickable {
                                                        selectedColor = c
                                                        val targetId = editingTextId ?: selectedTextId
                                                        if (targetId != null) {
                                                            textOverlays.firstOrNull { it.id == targetId }?.color = c
                                                        }
                                                    }
                                                    .testTag("text_color_$index")
                                            )
                                        }
                                    }

                                    Surface(
                                        onClick = {
                                            val activeId = editingTextId
                                            if (activeId != null) {
                                                val activeItem = textOverlays.firstOrNull { it.id == activeId }
                                                if (activeItem != null && activeItem.text.isBlank()) {
                                                    // Already focused empty inline box on screen
                                                    return@Surface
                                                }
                                            }
                                            val count = textOverlays.size
                                            createInlineTextAt(
                                                xPercent = 0.18f + (count % 3) * 0.06f,
                                                yPercent = 0.28f + (count % 4) * 0.10f
                                            )
                                        },
                                        shape = RoundedCornerShape(percent = 50),
                                        color = Color(0xFF00E5FF),
                                        modifier = Modifier
                                            .height(34.dp)
                                            .testTag("btn_add_text_overlay")
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 14.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = stringResource(R.string.editor_add_text_btn),
                                                color = Color(0xFF090D16),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                // Row 2: Text Size Slider in bottom bar
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.editor_text_size),
                                        color = Color(0xFF94A3B8),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )

                                    Slider(
                                        value = textFontSizeSp,
                                        onValueChange = { newSize ->
                                            textFontSizeSp = newSize
                                            val targetId = editingTextId ?: selectedTextId
                                            if (targetId != null) {
                                                textOverlays.firstOrNull { it.id == targetId }?.fontSizeSp = newSize
                                            }
                                        },
                                        valueRange = 12f..48f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = Color(0xFF00E5FF),
                                            activeTrackColor = Color(0xFF00E5FF),
                                            inactiveTrackColor = Color(0x33FFFFFF)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(32.dp)
                                            .testTag("text_size_slider")
                                    )

                                    Text(
                                        text = "${textFontSizeSp.roundToInt()}sp",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.width(38.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Primary Tool Selector Tabs
                    Surface(
                        shape = RoundedCornerShape(percent = 50),
                        color = Color(0x28FFFFFF)
                    ) {
                        Row(
                            modifier = Modifier.padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            // Pen
                            ToolTabButton(
                                icon = Icons.Default.Edit,
                                label = stringResource(R.string.editor_pen),
                                isSelected = currentTool == EditTool.PEN,
                                onClick = {
                                    commitActiveTextEditing(clearSelection = true)
                                    currentTool = EditTool.PEN
                                },
                                testTag = "tab_tool_pen"
                            )

                            // Eraser
                            ToolTabButton(
                                icon = Icons.Default.AutoFixHigh,
                                label = stringResource(R.string.editor_eraser),
                                isSelected = currentTool == EditTool.ERASER,
                                onClick = {
                                    commitActiveTextEditing(clearSelection = true)
                                    currentTool = EditTool.ERASER
                                },
                                testTag = "tab_tool_eraser"
                            )

                            // Text Box (shows direct inline textbox on screen if none exists)
                            ToolTabButton(
                                icon = Icons.Default.TextFields,
                                label = stringResource(R.string.editor_text),
                                isSelected = currentTool == EditTool.TEXT,
                                onClick = {
                                    currentTool = EditTool.TEXT
                                    if (textOverlays.isEmpty()) {
                                        createInlineTextAt(xPercent = 0.25f, yPercent = 0.40f)
                                    } else if (editingTextId == null && selectedTextId == null) {
                                        val lastItem = textOverlays.last()
                                        selectedTextId = lastItem.id
                                        selectedColor = lastItem.color
                                        textFontSizeSp = lastItem.fontSizeSp
                                    }
                                },
                                testTag = "tab_tool_text"
                            )
                        }
                    }
                }
            }
        }
    }

    // Modal popup after clicking Done: Share, Save (Device or Temporary dropdown), Close (delete & return to selection screen)
    if (showDoneActionModal && finishedBitmap != null) {
        EditDoneActionDialog(
            bitmap = finishedBitmap!!,
            onShare = {
                showDoneActionModal = false
                onShare(finishedBitmap!!)
            },
            onSaveToDevice = {
                showDoneActionModal = false
                onSaveToDevice(finishedBitmap!!)
            },
            onSaveToTemporary = {
                showDoneActionModal = false
                onSaveToTemporary(finishedBitmap!!)
            },
            onCloseDiscard = {
                showDoneActionModal = false
                onCloseDiscard()
            },
            onDismiss = {
                showDoneActionModal = false
            }
        )
    }
}

private fun DrawScope.drawComposeStroke(
    points: List<StrokePoint>,
    canvasW: Float,
    canvasH: Float,
    color: Color,
    strokeWidthPx: Float,
    isEraser: Boolean
) {
    if (points.isEmpty() || canvasW <= 0f || canvasH <= 0f) return
    val blendMode = if (isEraser) BlendMode.Clear else BlendMode.SrcOver
    val drawColor = if (isEraser) Color.Black else color

    if (points.size == 1) {
        drawCircle(
            color = drawColor,
            radius = strokeWidthPx / 2f,
            center = Offset(points[0].x * canvasW, points[0].y * canvasH),
            blendMode = blendMode
        )
        return
    }

    val path = Path()
    val startX = points[0].x * canvasW
    val startY = points[0].y * canvasH
    path.moveTo(startX, startY)

    if (points.size == 2) {
        path.lineTo(points[1].x * canvasW, points[1].y * canvasH)
    } else {
        for (i in 1 until points.size - 1) {
            val cx = points[i].x * canvasW
            val cy = points[i].y * canvasH
            val nx = points[i + 1].x * canvasW
            val ny = points[i + 1].y * canvasH
            path.quadraticTo(cx, cy, (cx + nx) / 2f, (cy + ny) / 2f)
        }
        val last = points.last()
        path.lineTo(last.x * canvasW, last.y * canvasH)
    }

    drawPath(
        path = path,
        color = drawColor,
        style = Stroke(
            width = strokeWidthPx,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        ),
        blendMode = blendMode
    )
}

@Composable
private fun EraserModeChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(percent = 50),
        color = if (isSelected) Color(0x3300E5FF) else Color(0x18FFFFFF),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) Color(0xFF00E5FF) else Color(0x33FFFFFF)
        ),
        modifier = Modifier
            .height(34.dp)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (isSelected) Color(0xFF00E5FF) else Color.White,
                fontSize = 12.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun ToolTabButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(percent = 50),
        color = if (isSelected) Color(0xFF00E5FF) else Color.Transparent,
        modifier = Modifier
            .height(36.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isSelected) Color(0xFF090D16) else Color.White,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = label,
                color = if (isSelected) Color(0xFF090D16) else Color.White,
                fontSize = 13.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

/**
 * Computes shortest distance from point (px, py) to line segment (x1, y1)-(x2, y2) in pixels.
 */
private fun distanceToSegment(
    px: Float, py: Float,
    x1: Float, y1: Float,
    x2: Float, y2: Float
): Float {
    val dx = x2 - x1
    val dy = y2 - y1
    val l2 = dx * dx + dy * dy
    if (l2 == 0f) return hypot(px - x1, py - y1)
    val t = (((px - x1) * dx + (py - y1) * dy) / l2).coerceIn(0f, 1f)
    val projX = x1 + t * dx
    val projY = y1 + t * dy
    return hypot(px - projX, py - projY)
}

/**
 * Erases entire non-eraser strokes whose points or segments lie within touch proximity of the eraser circle.
 * Returns the set of removed stroke IDs (or null if all strokes were cleared).
 */
internal fun eraseStrokesNear(
    touchPos: Offset,
    canvasW: Float,
    canvasH: Float,
    eraserRadiusPx: Float,
    densityPx: Float,
    strokes: MutableList<DrawnStroke>
): Set<Long> {
    if (canvasW <= 0f || canvasH <= 0f) return emptySet()
    val removedIds = mutableSetOf<Long>()
    strokes.removeAll { stroke ->
        if (stroke.isEraser) return@removeAll false
        val strokeHalfWidthPx = (stroke.strokeWidthDp * densityPx) / 2f
        val effectiveRadius = eraserRadiusPx + strokeHalfWidthPx + 4f
        val isHit = when {
            stroke.points.size == 1 -> {
                val pt = stroke.points[0]
                hypot(pt.x * canvasW - touchPos.x, pt.y * canvasH - touchPos.y) <= effectiveRadius
            }
            stroke.points.size >= 2 -> {
                var hit = false
                for (i in 0 until stroke.points.size - 1) {
                    val p1 = stroke.points[i]
                    val p2 = stroke.points[i + 1]
                    val dist = distanceToSegment(
                        px = touchPos.x,
                        py = touchPos.y,
                        x1 = p1.x * canvasW,
                        y1 = p1.y * canvasH,
                        x2 = p2.x * canvasW,
                        y2 = p2.y * canvasH
                    )
                    if (dist <= effectiveRadius) {
                        hit = true
                        break
                    }
                }
                hit
            }
            else -> false
        }
        if (isHit) {
            removedIds.add(stroke.id)
        }
        isHit
    }

    // If no visible ink strokes remain, clear any orphaned area-eraser masks
    if (strokes.none { !it.isEraser }) {
        strokes.clear()
    }
    return removedIds
}

/**
 * Renders source bitmap combined with all user drawn strokes (including Area Eraser masks)
 * and text overlays into a single high-quality edited output bitmap with 1:1 scale and alignment.
 */
internal fun renderEditedBitmap(
    sourceBitmap: Bitmap,
    strokes: List<DrawnStroke>,
    textOverlays: List<TextOverlayItem>,
    previewCanvasWidthPx: Float = 0f,
    previewDensity: Float = 3f,
    previewFontScale: Float = 1f
): Bitmap {
    val result = sourceBitmap.copy(Bitmap.Config.ARGB_8888, true)
    val canvas = AndroidCanvas(result)
    val width = result.width.toFloat()
    val height = result.height.toFloat()

    val safeDensity = previewDensity.coerceAtLeast(0.5f)
    val safeFontScale = previewFontScale.coerceAtLeast(0.5f)
    val scale = if (previewCanvasWidthPx > 0f) {
        width / previewCanvasWidthPx
    } else {
        (width / 360f).coerceAtLeast(1.2f) / safeDensity
    }

    // 1. Draw strokes & Area-Eraser clearing strokes onto a dedicated transparent ink layer
    if (strokes.any { !it.isEraser }) {
        val strokeLayer = Bitmap.createBitmap(result.width, result.height, Bitmap.Config.ARGB_8888)
        val strokeCanvas = AndroidCanvas(strokeLayer)

        val strokePaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            style = AndroidPaint.Style.STROKE
            strokeCap = AndroidPaint.Cap.ROUND
            strokeJoin = AndroidPaint.Join.ROUND
        }
        val dotPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            style = AndroidPaint.Style.FILL
        }
        val clearXfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)

        for (stroke in strokes) {
            if (stroke.points.isEmpty()) continue
            val strokeWidthPx = stroke.strokeWidthDp * safeDensity * scale

            if (stroke.isEraser) {
                strokePaint.xfermode = clearXfermode
                strokePaint.color = android.graphics.Color.TRANSPARENT
                dotPaint.xfermode = clearXfermode
                dotPaint.color = android.graphics.Color.TRANSPARENT
            } else {
                strokePaint.xfermode = null
                strokePaint.color = stroke.color.toArgb()
                dotPaint.xfermode = null
                dotPaint.color = stroke.color.toArgb()
            }

            if (stroke.points.size == 1) {
                strokeCanvas.drawCircle(
                    stroke.points[0].x * width,
                    stroke.points[0].y * height,
                    strokeWidthPx / 2f,
                    dotPaint
                )
            } else {
                val path = AndroidPath()
                val startX = stroke.points[0].x * width
                val startY = stroke.points[0].y * height
                path.moveTo(startX, startY)

                if (stroke.points.size == 2) {
                    path.lineTo(stroke.points[1].x * width, stroke.points[1].y * height)
                } else {
                    for (i in 1 until stroke.points.size - 1) {
                        val cx = stroke.points[i].x * width
                        val cy = stroke.points[i].y * height
                        val nx = stroke.points[i + 1].x * width
                        val ny = stroke.points[i + 1].y * height
                        path.quadTo(cx, cy, (cx + nx) / 2f, (cy + ny) / 2f)
                    }
                    val last = stroke.points.last()
                    path.lineTo(last.x * width, last.y * height)
                }
                strokePaint.strokeWidth = strokeWidthPx
                strokeCanvas.drawPath(path, strokePaint)
            }
        }

        canvas.drawBitmap(strokeLayer, 0f, 0f, null)
        strokeLayer.recycle()
    }

    // 2. Draw text overlays using StaticLayout with top-left box alignment & exact preview scaling
    val textPaint = TextPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    val bgPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = TEXT_BOX_BG_COLOR.toArgb()
        style = AndroidPaint.Style.FILL
    }

    for (item in textOverlays) {
        if (item.text.isBlank()) continue
        val textSizePx = item.fontSizeSp * safeFontScale * safeDensity * scale
        textPaint.textSize = textSizePx
        textPaint.color = item.color.toArgb()

        val padH = TEXT_BOX_PAD_H_DP * safeDensity * scale
        val padV = TEXT_BOX_PAD_V_DP * safeDensity * scale
        val cornerRadius = TEXT_BOX_CORNER_DP * safeDensity * scale

        val boxLeft = (item.xPercent * width).coerceIn(0f, (width - padH * 2f - 4f).coerceAtLeast(0f))
        val boxTop = (item.yPercent * height).coerceIn(0f, (height - padV * 2f - 4f).coerceAtLeast(0f))
        val maxTextWidthPx = ((width - boxLeft - padH * 2f).coerceAtLeast(textSizePx)).roundToInt().coerceAtLeast(1)

        val staticLayout = StaticLayout.Builder
            .obtain(item.text, 0, item.text.length, textPaint, maxTextWidthPx)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1f)
            .setIncludePad(false)
            .build()

        var maxLineWidth = 0f
        for (i in 0 until staticLayout.lineCount) {
            maxLineWidth = maxOf(maxLineWidth, staticLayout.getLineWidth(i))
        }

        val boxWidth = (maxLineWidth + padH * 2f).coerceAtMost(width)
        val boxHeight = (staticLayout.height + padV * 2f).coerceAtMost(height)
        val clampedBoxLeft = boxLeft.coerceIn(0f, (width - boxWidth).coerceAtLeast(0f))
        val clampedBoxTop = boxTop.coerceIn(0f, (height - boxHeight).coerceAtLeast(0f))

        val rectF = android.graphics.RectF(
            clampedBoxLeft,
            clampedBoxTop,
            (clampedBoxLeft + boxWidth).coerceAtMost(width),
            (clampedBoxTop + boxHeight).coerceAtMost(height)
        )
        canvas.drawRoundRect(rectF, cornerRadius, cornerRadius, bgPaint)

        canvas.save()
        canvas.translate(clampedBoxLeft + padH, clampedBoxTop + padV)
        staticLayout.draw(canvas)
        canvas.restore()
    }

    return result
}

/**
 * Done Popup Modal
 *
 * Options:
 * 1. Share: Share edited screenshot directly
 * 2. Save: Dropdown with Save to Device or Save to App Temporary Storage (24-hour retention)
 * 3. Close: Delete edits and return back to selection screen
 */
@Composable
fun EditDoneActionDialog(
    bitmap: Bitmap,
    onShare: () -> Unit,
    onSaveToDevice: () -> Unit,
    onSaveToTemporary: () -> Unit,
    onCloseDiscard: () -> Unit,
    onDismiss: () -> Unit
) {
    var showSaveDropdown by remember { mutableStateOf(false) }

    val insetsTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val safeTopPadding = maxOf(insetsTop, 36.dp)

    val insetsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val safeBottomPadding = maxOf(insetsBottom, 28.dp) + 8.dp

    BackHandler { onDismiss() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF090D16))
            .testTag("edit_done_popup_modal")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 20.dp, end = 20.dp, top = safeTopPadding, bottom = safeBottomPadding),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header: Title and back/close modal button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.editor_popup_title),
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(0x20FFFFFF))
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Return to edit",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Expanded middle preview of the edited image in fullscreen view
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF1E293B),
                border = BorderStroke(1.dp, Color(0x33FFFFFF)),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Edited screenshot preview",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                }
            }

            // 3 Primary Options: Share, Save, Close (Delete edits)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Option 1: Share
                Surface(
                    onClick = onShare,
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0x220284C7),
                    border = BorderStroke(1.dp, Color(0x660284C7)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_done_share")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0284C7)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.editor_popup_share),
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(R.string.editor_popup_share_desc),
                                color = Color(0xFF94A3B8),
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                // Option 2: Save (Device or Temporary as dropdown)
                Box(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        onClick = { showSaveDropdown = true },
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0x2210B981),
                        border = BorderStroke(1.dp, Color(0x6610B981)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_done_save")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF10B981)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Download,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.editor_popup_save),
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = stringResource(R.string.editor_popup_save_desc),
                                    color = Color(0xFF94A3B8),
                                    fontSize = 12.sp
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = null,
                                tint = Color(0xFF10B981),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showSaveDropdown,
                        onDismissRequest = { showSaveDropdown = false },
                        modifier = Modifier
                            .background(Color(0xF20F172A))
                            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(14.dp))
                    ) {
                        DropdownMenuItem(
                            text = {
                                Column(modifier = Modifier.padding(vertical = 2.dp)) {
                                    Text(
                                        text = stringResource(R.string.save_option_device),
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = stringResource(R.string.save_option_device_desc),
                                        color = Color(0xFF94A3B8),
                                        fontSize = 11.sp
                                    )
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Download,
                                    contentDescription = null,
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            onClick = {
                                showSaveDropdown = false
                                onSaveToDevice()
                            },
                            modifier = Modifier.testTag("menu_done_save_device")
                        )

                        DropdownMenuItem(
                            text = {
                                Column(modifier = Modifier.padding(vertical = 2.dp)) {
                                    Text(
                                        text = stringResource(R.string.save_option_app_storage),
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = stringResource(R.string.save_option_app_storage_desc),
                                        color = Color(0xFFFBBF24),
                                        fontSize = 11.sp
                                    )
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.AccessTime,
                                    contentDescription = null,
                                    tint = Color(0xFFFBBF24),
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            onClick = {
                                showSaveDropdown = false
                                onSaveToTemporary()
                            },
                            modifier = Modifier.testTag("menu_done_save_temporary")
                        )
                    }
                }

                // Option 3: Close (Delete edits & return back to selection screen)
                Surface(
                    onClick = onCloseDiscard,
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0x22EF4444),
                    border = BorderStroke(1.dp, Color(0x66EF4444)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_done_close_delete")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0x33EF4444)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = null,
                                tint = Color(0xFFF87171),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.editor_popup_close),
                                color = Color(0xFFF87171),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(R.string.editor_popup_close_desc),
                                color = Color(0xFF94A3B8),
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
