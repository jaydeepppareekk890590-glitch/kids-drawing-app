package com.example.drawingandfun

data class DrawPoint(val x: Float, val y: Float)
class DrawStroke(val points: List<DrawPoint>, val color: Int, val width: Float, val erasing: Boolean = false)
data class DrawingState(
    val strokes: List<DrawStroke> = emptyList(),
    val undone: List<DrawStroke> = emptyList(),
    val color: Int = 0xFF20252B.toInt(),
    val width: Float = 24f,
    val erasing: Boolean = false
)

class DrawingModel {
    var state = DrawingState()
        private set

    fun restore(value: DrawingState) {
        require(valid(value))
        state = value
    }

    fun addStroke(points: List<DrawPoint>): Boolean {
        val stroke = DrawStroke(points.toList(), state.color, state.width, state.erasing)
        val next = state.copy(strokes = state.strokes + stroke, undone = emptyList())
        if (!valid(next)) return false
        state = next
        return true
    }

    fun undo(): Boolean {
        if (state.strokes.isEmpty()) return false
        state = state.copy(strokes = state.strokes.dropLast(1), undone = state.undone + state.strokes.last())
        return true
    }

    fun redo(): Boolean {
        if (state.undone.isEmpty()) return false
        state = state.copy(strokes = state.strokes + state.undone.last(), undone = state.undone.dropLast(1))
        return true
    }

    fun setColor(color: Int) { state = state.copy(color = color, erasing = false) }
    fun setBrush(width: Float) { require(width in 1f..120f); state = state.copy(width = width, erasing = false) }
    fun setEraser(value: Boolean) { state = state.copy(erasing = value) }
    fun clear() { state = DrawingState(color = state.color, width = state.width) }

    companion object {
        const val WIDTH = 1200
        const val HEIGHT = 1600
        const val MAX_STROKES = 500
        const val MAX_POINTS = 60000
        const val MAX_STROKE_POINTS = 2000

        fun valid(value: DrawingState): Boolean {
            val all = value.strokes + value.undone
            return value.width in 1f..120f && all.size <= MAX_STROKES && all.sumOf { it.points.size } <= MAX_POINTS && all.all { stroke ->
                stroke.width in 1f..120f && stroke.points.size in 1..MAX_STROKE_POINTS && stroke.points.all {
                    it.x.isFinite() && it.y.isFinite() && it.x in 0f..WIDTH.toFloat() && it.y in 0f..HEIGHT.toFloat()
                }
            }
        }
    }
}
