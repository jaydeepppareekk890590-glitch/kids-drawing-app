package com.example.drawingandfun

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode

object DrawingRenderer {
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val eraseMode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    fun path(points: List<DrawPoint>) = Path().apply {
        if (points.isNotEmpty()) {
            moveTo(points[0].x, points[0].y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
        }
    }

    fun paint() = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND }

    fun stroke(canvas: Canvas, stroke: DrawStroke, path: Path, paint: Paint) {
        paint.color = stroke.color
        paint.strokeWidth = stroke.width
        paint.xfermode = if (stroke.erasing) eraseMode else null
        if (stroke.points.size == 1) canvas.drawPoint(stroke.points[0].x, stroke.points[0].y, paint) else canvas.drawPath(path, paint)
    }

    fun background(canvas: Canvas, bitmap: Bitmap?) {
        canvas.drawColor(Color.WHITE)
        if (bitmap != null) {
            val scale = minOf(DrawingModel.WIDTH.toFloat() / bitmap.width, DrawingModel.HEIGHT.toFloat() / bitmap.height)
            val width = bitmap.width * scale
            val height = bitmap.height * scale
            val left = (DrawingModel.WIDTH - width) / 2f
            val top = (DrawingModel.HEIGHT - height) / 2f
            val position = canvas.save()
            canvas.translate(left, top)
            canvas.scale(scale, scale)
            canvas.drawBitmap(bitmap, 0f, 0f, bitmapPaint)
            canvas.restoreToCount(position)
        }
    }

    fun render(state: DrawingState, bitmap: Bitmap?): Bitmap {
        require(DrawingModel.valid(state))
        val output = Bitmap.createBitmap(DrawingModel.WIDTH, DrawingModel.HEIGHT, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(output)
            background(canvas, bitmap)
            val layer = canvas.saveLayer(0f, 0f, DrawingModel.WIDTH.toFloat(), DrawingModel.HEIGHT.toFloat(), null)
            val paint = paint()
            state.strokes.forEach { stroke(canvas, it, path(it.points), paint) }
            canvas.restoreToCount(layer)
            return output
        } catch (e: Throwable) { output.recycle(); throw e }
    }
}
