package com.ktacrack.sudokueink

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.delay
import kotlin.math.abs

private const val STROKE_PAUSE_MS = 350L
private const val MIN_STROKE_SPAN = 0.06f
private const val BITMAP_SIZE = 128

private data class CellInk(
    val row: Int,
    val visualCol: Int,
    val initialValue: Int,
    val strokes: List<List<Offset>> = emptyList()
)

@Composable
internal fun boardHandwriting(
    enabled: Boolean,
    editableValue: (Int, Int) -> Int?,
    onStrikeThrough: (Int, Int, Int) -> Boolean,
    onCellSelected: (Int, Int) -> Unit,
    onDigit: (Int, Int, Int) -> Unit
): Modifier {
    if (!enabled) return Modifier

    val context = LocalContext.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val recognizer = remember(context) { lazy { DigitRecognizer(context) } }
    val palette = puzzleColors()
    val currentValue by rememberUpdatedState(editableValue)
    val eraseWrongValue by rememberUpdatedState(onStrikeThrough)
    val selectCell by rememberUpdatedState(onCellSelected)
    val submitDigit by rememberUpdatedState(onDigit)
    var ink by remember(isRtl) { mutableStateOf<CellInk?>(null) }
    var stroke by remember(isRtl) { mutableStateOf(emptyList<Offset>()) }
    var penDown by remember(isRtl) { mutableStateOf(false) }
    var erasedInk by remember(isRtl) { mutableStateOf<CellInk?>(null) }

    DisposableEffect(recognizer) {
        onDispose {
            if (recognizer.isInitialized()) recognizer.value.close()
        }
    }

    fun logicalColumn(visualCol: Int): Int = if (isRtl) 8 - visualCol else visualCol

    fun recognizeInk() {
        val cell = ink ?: return
        ink = null
        val col = logicalColumn(cell.visualCol)
        if (cell.strokes.isEmpty() || currentValue(cell.row, col) != cell.initialValue) return

        if (isStrikeThrough(cell.strokes)) {
            if (eraseWrongValue(cell.row, col, cell.initialValue)) erasedInk = cell
            return
        }

        // Normalize to cell coordinates and leave room for strokes over the grid lines.
        val paths = cell.strokes.map { points ->
            points.toInkPath { Offset((it.x + 0.5f) * 64f, (it.y + 0.5f) * 64f) }
        }
        val bitmap = pathsToBitmap(paths, BITMAP_SIZE, strokeWidth = 5f)
        val digit = try {
            recognizer.value.recognizeDigit(bitmap)
        } finally {
            bitmap.recycle()
        }
        submitDigit(cell.row, col, digit)
    }

    LaunchedEffect(ink, penDown) {
        val pending = ink
        if (!penDown && pending != null) {
            delay(STROKE_PAUSE_MS)
            if (!penDown && ink === pending) recognizeInk()
        }
    }

    LaunchedEffect(erasedInk) {
        if (erasedInk != null) {
            delay(160)
            erasedInk = null
        }
    }

    return Modifier
        .pointerInput(recognizer, isRtl) {
            awaitPointerEventScope {
                var activePen: PointerId? = null
                while (true) {
                    // Handle the pen before cell click and scroll gestures observe it.
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val cellWidth = size.width / 9f
                    val cellHeight = size.height / 9f

                    if (activePen == null && cellWidth > 0f && cellHeight > 0f) {
                        val down = event.changes.firstOrNull {
                            it.type == PointerType.Stylus && it.pressed && !it.previousPressed &&
                                !it.isConsumed && it.position.x >= 0f && it.position.x < size.width &&
                                it.position.y >= 0f && it.position.y < size.height
                        }
                        if (down != null) {
                            val row = (down.position.y / cellHeight).toInt().coerceIn(0, 8)
                            val visualCol = (down.position.x / cellWidth).toInt().coerceIn(0, 8)
                            if (ink?.let { it.row != row || it.visualCol != visualCol } == true) recognizeInk()
                            val col = logicalColumn(visualCol)
                            val value = currentValue(row, col)
                            if (value != null) {
                                if (ink == null) ink = CellInk(row, visualCol, value)
                                selectCell(row, col)
                            }
                            activePen = down.id
                            penDown = true
                        }
                    }

                    val change = event.changes.firstOrNull { it.id == activePen } ?: continue
                    val cell = ink
                    if (!change.isConsumed && cell != null && cellWidth > 0f && cellHeight > 0f) {
                        val points = (change.historical.map { it.position } + change.position).map {
                            Offset(
                                (it.x / cellWidth - cell.visualCol).coerceIn(-0.4f, 1.4f),
                                (it.y / cellHeight - cell.row).coerceIn(-0.4f, 1.4f)
                            )
                        }
                        if (stroke.lastOrNull() != points.last() || points.size > 1) {
                            stroke = stroke + points
                        }
                    }
                    if (!change.pressed) {
                        val start = stroke.firstOrNull()
                        if (!change.isConsumed && cell != null && start != null &&
                            stroke.any { (it - start).getDistance() >= MIN_STROKE_SPAN }
                        ) {
                            ink = cell.copy(strokes = cell.strokes + listOf(stroke))
                        }
                        stroke = emptyList()
                        activePen = null
                        penDown = false
                    }
                    change.consume()
                    for (pointer in event.changes) {
                        if (pointer.type == PointerType.Touch) pointer.consume()
                    }
                }
            }
        }
        .drawWithContent {
            drawContent()
            val activeInk = ink
            val cell = activeInk ?: erasedInk ?: return@drawWithContent
            val cellWidth = size.width / 9f
            val cellHeight = size.height / 9f
            val width = minOf(cellWidth, cellHeight) * 0.065f
            val color = if (activeInk == null) palette.accent.copy(alpha = 0.6f) else palette.accent
            val toBoard: (Offset) -> Offset = {
                Offset((it.x + cell.visualCol) * cellWidth, (it.y + cell.row) * cellHeight)
            }

            val visibleStrokes = if (activeInk == null) cell.strokes else cell.strokes + listOf(stroke)
            for (points in visibleStrokes) {
                if (points.size == 1) {
                    drawCircle(color, radius = width / 2f, center = toBoard(points.first()))
                } else if (points.isNotEmpty()) {
                    drawPath(
                        points.toInkPath(toBoard),
                        color,
                        style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }
        }
}

private fun List<Offset>.toInkPath(transform: (Offset) -> Offset): Path = Path().apply {
    val start = transform(first())
    moveTo(start.x, start.y)
    for (index in 1 until size) {
        val point = transform(this@toInkPath[index])
        lineTo(point.x, point.y)
    }
}


// Coordinates are relative to the cell. Requiring a central, straight crossing
// leaves curved digits and a normally sized vertical 1 to the recognizer.
internal fun isStrikeThrough(strokes: List<List<Offset>>): Boolean {
    if (strokes.size !in 1..2) return false
    val isCross = strokes.size == 2
    val slopes = strokes.map { stroke ->
        val start = stroke.firstOrNull() ?: return false
        val end = stroke.last()
        val delta = end - start
        val span = abs(delta.x)
        val minSpan = if (isCross) 0.34f else 0.55f
        if (span < minSpan || minOf(start.x, end.x) > 0.5f || maxOf(start.x, end.x) < 0.5f) {
            return false
        }
        val slope = delta.y / delta.x
        val centerY = start.y + (0.5f - start.x) * slope
        if (abs(centerY - 0.5f) > 0.16f) return false
        if (isCross && abs(slope) < 0.38f) return false
        if (!isCross && (minOf(start.x, end.x) > 0.26f || maxOf(start.x, end.x) < 0.74f)) {
            return false
        }
        val length = delta.getDistance()
        if (stroke.any { point ->
                val fromStart = point - start
                abs(fromStart.x * delta.y - fromStart.y * delta.x) / length > 0.09f
            } || stroke.zipWithNext().sumOf { (a, b) -> (b - a).getDistance().toDouble() } > length * 1.25
        ) return false
        slope
    }
    return !isCross || slopes[0] * slopes[1] < 0f
}
