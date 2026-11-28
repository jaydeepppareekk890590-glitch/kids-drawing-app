package com.example.drawingandfun

import org.junit.Assert.*
import org.junit.Test

class DrawingModelTest {
    private fun dot(x: Float = 10f) = listOf(DrawPoint(x, 20f))

    @Test fun dotsUndoRedoAndBranching() {
        val model = DrawingModel()
        assertFalse(model.undo())
        assertFalse(model.redo())
        assertTrue(model.addStroke(dot()))
        assertEquals(1, model.state.strokes.single().points.size)
        model.addStroke(dot(30f))
        assertTrue(model.undo())
        assertEquals(1, model.state.undone.size)
        assertTrue(model.redo())
        assertEquals(30f, model.state.strokes.last().points.single().x)
        model.undo()
        model.addStroke(dot(40f))
        assertTrue(model.state.undone.isEmpty())
        assertFalse(model.redo())
    }

    @Test fun snapshotsDoNotChangeAndToolsStayAttachedToStrokes() {
        val model = DrawingModel()
        val points = mutableListOf(DrawPoint(10f, 10f))
        model.setColor(123)
        model.setBrush(48f)
        model.addStroke(points)
        val previous = model.state
        points.add(DrawPoint(20f, 20f))
        model.setEraser(true)
        model.addStroke(dot())
        assertEquals(1, previous.strokes.size)
        assertEquals(1, previous.strokes.single().points.size)
        assertEquals(123, previous.strokes.single().color)
        assertEquals(48f, previous.strokes.single().width)
        assertTrue(model.state.strokes.last().erasing)
        model.setColor(456)
        assertFalse(model.state.erasing)
        model.setEraser(true)
        model.setBrush(12f)
        assertFalse(model.state.erasing)
    }

    @Test fun invalidPointsAndBoundsAreRejectedWithoutChangingDrawing() {
        val model = DrawingModel()
        assertTrue(model.addStroke(listOf(DrawPoint(0f, 0f), DrawPoint(1200f, 1600f))))
        val old = model.state
        listOf(emptyList(), listOf(DrawPoint(-1f, 1f)), listOf(DrawPoint(Float.NaN, 1f)), listOf(DrawPoint(1f, Float.POSITIVE_INFINITY)),
            listOf(DrawPoint(1201f, 1f)), List(DrawingModel.MAX_STROKE_POINTS + 1) { DrawPoint(1f, 1f) }).forEach {
            assertFalse(model.addStroke(it))
            assertSame(old, model.state)
        }
        try { model.setBrush(0f); fail("Zero brush must be rejected") } catch (_: IllegalArgumentException) { }
        try { model.setBrush(Float.NaN); fail("NaN brush must be rejected") } catch (_: IllegalArgumentException) { }
    }

    @Test fun historyLimitAndNewCanvas() {
        val model = DrawingModel()
        repeat(DrawingModel.MAX_STROKES) { assertTrue(model.addStroke(dot())) }
        assertFalse(model.addStroke(dot()))
        model.undo()
        assertTrue(model.addStroke(dot(50f)))
        model.clear()
        assertTrue(model.state.strokes.isEmpty())
        assertTrue(model.state.undone.isEmpty())
        assertFalse(model.redo())
    }

    @Test fun totalPointLimitAndRestoreValidation() {
        val model = DrawingModel()
        repeat(30) { assertTrue(model.addStroke(List(2000) { DrawPoint(it % 1200f, 100f) })) }
        assertFalse(model.addStroke(dot()))
        val restored = DrawingModel()
        restored.restore(model.state)
        assertEquals(60000, restored.state.strokes.sumOf { it.points.size })
        try { restored.restore(DrawingState(width = -1f)); fail("Invalid draft must be rejected") } catch (_: IllegalArgumentException) { }
    }
}
