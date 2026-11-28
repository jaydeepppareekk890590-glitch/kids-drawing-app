package com.example.drawingandfun

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View

class DrawingView(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private var state = DrawingState()
    private var image: Bitmap? = null
    private val paths = HashMap<DrawStroke, Path>()
    private val paint = DrawingRenderer.paint()
    private val page = RectF()
    private var scale = 1f
    private var pointer = -1
    private var points = mutableListOf<DrawPoint>()
    private var activePath = Path()
    private var activeStroke: DrawStroke? = null
    var onStroke: ((List<DrawPoint>) -> Unit)? = null

    init { contentDescription = context.getString(R.string.canvas); isFocusable = true }

    fun showDrawing(value: DrawingState, background: Bitmap?) {
        state = value
        image = background
        if (points.isNotEmpty()) activeStroke = DrawStroke(points, state.color, state.width, state.erasing)
        paths.keys.retainAll(value.strokes.toSet())
        value.strokes.forEach { if (it !in paths) paths[it] = DrawingRenderer.path(it.points) }
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        scale = minOf(w.toFloat() / DrawingModel.WIDTH, h.toFloat() / DrawingModel.HEIGHT).coerceAtLeast(0.0001f)
        val pageWidth = DrawingModel.WIDTH * scale
        val pageHeight = DrawingModel.HEIGHT * scale
        page.set((w - pageWidth) / 2f, (h - pageHeight) / 2f, (w + pageWidth) / 2f, (h + pageHeight) / 2f)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val position = canvas.save()
        canvas.translate(page.left, page.top)
        canvas.scale(scale, scale)
        canvas.clipRect(0f, 0f, DrawingModel.WIDTH.toFloat(), DrawingModel.HEIGHT.toFloat())
        DrawingRenderer.background(canvas, image)
        val layer = canvas.saveLayer(0f, 0f, DrawingModel.WIDTH.toFloat(), DrawingModel.HEIGHT.toFloat(), null)
        state.strokes.forEach { DrawingRenderer.stroke(canvas, it, paths[it]!!, paint) }
        activeStroke?.let { DrawingRenderer.stroke(canvas, it, activePath, paint) }
        canvas.restoreToCount(layer)
        canvas.restoreToCount(position)
    }

    private fun addPoint(x: Float, y: Float) {
        if (points.size >= DrawingModel.MAX_STROKE_POINTS) return
        val point = DrawPoint(((x - page.left) / scale).coerceIn(0f, DrawingModel.WIDTH.toFloat()),
            ((y - page.top) / scale).coerceIn(0f, DrawingModel.HEIGHT.toFloat()))
        if (points.lastOrNull() == point) return
        if (points.isEmpty()) activePath.moveTo(point.x, point.y) else activePath.lineTo(point.x, point.y)
        points.add(point)
    }

    private fun finish(cancelled: Boolean) {
        if (!cancelled && points.isNotEmpty()) onStroke?.invoke(points.toList())
        pointer = -1
        points.clear()
        activePath.reset()
        activeStroke = null
        parent?.requestDisallowInterceptTouchEvent(false)
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (!page.contains(event.x, event.y)) return false
                pointer = event.getPointerId(0)
                points.clear()
                activePath.reset()
                activeStroke = DrawStroke(points, state.color, state.width, state.erasing)
                parent?.requestDisallowInterceptTouchEvent(true)
                addPoint(event.x, event.y)
            }
            MotionEvent.ACTION_MOVE -> {
                val index = event.findPointerIndex(pointer)
                if (index >= 0) {
                    for (sample in 0 until event.historySize) addPoint(event.getHistoricalX(index, sample), event.getHistoricalY(index, sample))
                    addPoint(event.getX(index), event.getY(index))
                }
            }
            MotionEvent.ACTION_POINTER_UP -> if (event.getPointerId(event.actionIndex) == pointer) finish(false)
            MotionEvent.ACTION_UP -> {
                val index = event.findPointerIndex(pointer)
                if (index >= 0) { addPoint(event.getX(index), event.getY(index)); finish(false); performClick() }
            }
            MotionEvent.ACTION_CANCEL -> finish(true)
        }
        invalidate()
        return true
    }

    override fun performClick(): Boolean { super.performClick(); return true }
}
