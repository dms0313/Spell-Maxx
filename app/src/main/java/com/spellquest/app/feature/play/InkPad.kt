package com.spellquest.app.feature.play

import android.view.MotionEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spellquest.app.core.game.Settings
import com.spellquest.app.core.recognition.*
import kotlin.math.min

internal class InkEditor(initial: InkDocument, private val save: (InkDocument) -> Unit) {
    var document by mutableStateOf(initial)
        private set
    private val undoStack = mutableStateListOf<InkDocument>()
    private val redoStack = mutableStateListOf<InkDocument>()
    val canUndo get() = undoStack.isNotEmpty()
    val canRedo get() = redoStack.isNotEmpty()
    fun set(next: InkDocument, reversible: Boolean = true) {
        if (next == document) return
        if (reversible) {
            undoStack.add(document)
            if (undoStack.size > 40) undoStack.removeAt(0)
            redoStack.clear()
        }
        document = next
        save(next)
    }
    fun undo() {
        if (!canUndo) return
        redoStack.add(document)
        set(undoStack.removeAt(undoStack.lastIndex), false)
    }
    fun redo() {
        if (!canRedo) return
        undoStack.add(document)
        set(redoStack.removeAt(redoStack.lastIndex), false)
    }
    fun addStroke(width: Float, height: Float, points: List<InkSample>) {
        if (points.isEmpty()) return
        set(document.replace(InkPage(width, height, document.page.strokes + InkStroke(points))))
    }
    fun erase(width: Float, height: Float, points: List<InkSample>, radius: Float) {
        val kept = document.page.strokes.filterNot { s -> points.any { s.touches(it.x, it.y, radius) } }
        set(document.replace(InkPage(width, height, kept)))
    }
    fun clear() = set(document.copy(pages = listOf(InkPage()), current = 0, typed = ""))
}

private data class PaperSpace(val w: Float, val h: Float, val scale: Float, val x: Float, val y: Float)
private fun space(size: IntSize, page: InkPage, cell: Boolean): PaperSpace {
    val viewWidth = size.width.coerceAtLeast(1).toFloat()
    val viewHeight = size.height.coerceAtLeast(1).toFloat()
    val width = page.width.takeIf { it > 0 } ?: if (cell) min(viewWidth, viewHeight) else viewWidth
    val height = page.height.takeIf { it > 0 } ?: if (cell) width else viewHeight
    val scale = min(viewWidth / width, viewHeight / height)
    return PaperSpace(width, height, scale, (viewWidth - width * scale) / 2, (viewHeight - height * scale) / 2)
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun InkPad(
    editor: InkEditor, settings: Settings, erasing: Boolean, modifier: Modifier = Modifier,
    ink: Color = Color(0xff283c49), paper: Color = Color(0xfffffdf5), trace: String = "",
) {
    val document = editor.document
    val page = document.page
    val line = if (settings.highContrast) Color(0xff4a6058) else Color(0xffafc3b9)
    val shape = RoundedCornerShape(20.dp)
    var size by remember { mutableStateOf(IntSize.Zero) }
    val coords = space(size, page, document.cells)
    val active = remember(editor, document.current, erasing, document.keyboard) { mutableStateListOf<InkSample>() }
    var pointerId by remember(editor, document.current, erasing) { mutableIntStateOf(-1) }
    val density = LocalDensity.current.density
    fun sample(x: Float, y: Float, time: Long, pressure: Float) {
        val point = InkSample(((x-coords.x)/coords.scale).coerceIn(0f, coords.w),
            ((y-coords.y)/coords.scale).coerceIn(0f, coords.h), time, pressure.coerceIn(.12f, 1.45f))
        val last = active.lastOrNull()
        if (last == null || kotlin.math.abs(last.x-point.x) + kotlin.math.abs(last.y-point.y) >= .6f) active.add(point)
    }
    fun consume(event: MotionEvent): Boolean {
        val index = event.actionIndex
        val tool = event.getToolType(index)
        val pen = tool == MotionEvent.TOOL_TYPE_STYLUS || tool == MotionEvent.TOOL_TYPE_ERASER
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (pen || pointerId == -1 && !settings.stylusOnly && tool == MotionEvent.TOOL_TYPE_FINGER) {
                    val x = event.getX(index); val y = event.getY(index)
                    if (x in coords.x..(coords.x+coords.w*coords.scale) && y in coords.y..(coords.y+coords.h*coords.scale)) {
                        active.clear(); pointerId = event.getPointerId(index)
                        sample(x,y,event.eventTime,event.getPressure(index))
                    }
                }
            }
            MotionEvent.ACTION_MOVE -> {
                val n = event.findPointerIndex(pointerId)
                if (n >= 0) {
                    for (h in 0 until event.historySize) sample(event.getHistoricalX(n,h),event.getHistoricalY(n,h),
                        event.getHistoricalEventTime(h),event.getHistoricalPressure(n,h))
                    sample(event.getX(n),event.getY(n),event.eventTime,event.getPressure(n))
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> if (pointerId == event.getPointerId(index)) {
                // Android reports palm cancellation per pointer on supported digitizers.
                val canceled = android.os.Build.VERSION.SDK_INT >= 33 && event.flags and MotionEvent.FLAG_CANCELED != 0
                if (!canceled) {
                    sample(event.getX(index),event.getY(index),event.eventTime,event.getPressure(index))
                    if (erasing || tool == MotionEvent.TOOL_TYPE_ERASER)
                        editor.erase(coords.w,coords.h,active.toList(),18f*density/coords.scale)
                    else editor.addStroke(coords.w,coords.h,active.toList())
                }
                active.clear(); pointerId = -1
            }
            MotionEvent.ACTION_CANCEL -> { active.clear(); pointerId = -1 }
        }
        return true
    }
    Box(modifier.clip(shape).background(paper).border(1.dp, line, shape).onSizeChanged { size = it }
        .semantics { contentDescription = if (document.cells) "Handwriting canvas, letter ${document.current + 1}" else "Handwriting canvas, line ${document.current + 1}" }
        .pointerInteropFilter(onTouchEvent = ::consume), contentAlignment = Alignment.Center) {
        if (trace.isNotEmpty()) Text(trace, color = Color(0xffc5cfc8), fontSize = if (trace.length > 7) 34.sp else 49.sp,
            maxLines = 1)
        Canvas(Modifier.fillMaxSize()) {
            withTransform({ translate(coords.x,coords.y); scale(coords.scale,coords.scale, Offset.Zero) }) {
                clipRect(0f,0f,coords.w,coords.h) {
                    val guideWidth = 1.dp.toPx() / coords.scale
                    if (document.cells) drawRect(line.copy(alpha = .52f),size=androidx.compose.ui.geometry.Size(coords.w,coords.h),
                        style=androidx.compose.ui.graphics.drawscope.Stroke(2f*guideWidth))
                    if (settings.guidelines) {
                        val margin = min(16.dp.toPx()/coords.scale, coords.w*.08f)
                        listOf(.25f,.77f).forEach { y ->
                            drawLine(line, Offset(margin,coords.h*y),Offset(coords.w-margin,coords.h*y),guideWidth)
                        }
                        if (settings.dottedLine) drawLine(line.copy(alpha=.83f), Offset(margin,coords.h*.51f),
                            Offset(coords.w-margin,coords.h*.51f),guideWidth,pathEffect=PathEffect.dashPathEffect(floatArrayOf(5f*guideWidth,7f*guideWidth)))
                    }
                    val width = settings.strokeWidth.coerceIn(1f,14f)*density/coords.scale
                    page.strokes.forEach { paintStroke(it.points,ink,width) }
                    if (!erasing) paintStroke(active,ink,width)
                    else active.lastOrNull()?.let { drawCircle(line.copy(alpha=.6f),16.dp.toPx()/coords.scale,Offset(it.x,it.y)) }
                }
            }
        }
    }
}

private fun DrawScope.paintStroke(points: List<InkSample>, color: Color, width: Float) {
    if (points.isEmpty()) return
    var prev = points.first()
    drawCircle(color,width*(.45f+prev.pressure*.55f)/2,Offset(prev.x,prev.y))
    for (i in 1 until points.size) {
        val next = points[i]
        drawLine(color,Offset(prev.x,prev.y),Offset(next.x,next.y),width*(.45f + (prev.pressure+next.pressure)*.275f),cap=StrokeCap.Round)
        prev = next
    }
}

