package com.example.drawingandfun

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Build
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class DrawingStorageTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun dotsAndEraserRevealBackgroundInsteadOfPaintingWhite() {
        val photo = Bitmap.createBitmap(60, 80, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        val model = DrawingModel()
        try {
            model.setColor(Color.BLACK)
            model.setBrush(48f)
            model.addStroke(listOf(DrawPoint(600f, 800f)))
            DrawingRenderer.render(model.state, photo).let { image ->
                try { assertEquals(Color.BLACK, image.getPixel(600, 800)); assertEquals(Color.RED, image.getPixel(200, 200)) } finally { image.recycle() }
            }
            model.setEraser(true)
            model.addStroke(listOf(DrawPoint(600f, 800f)))
            DrawingRenderer.render(model.state, photo).let { image ->
                try { assertEquals(Color.RED, image.getPixel(600, 800)) } finally { image.recycle() }
            }
            model.undo()
            model.setColor(Color.WHITE)
            model.addStroke(listOf(DrawPoint(600f, 800f)))
            DrawingRenderer.render(model.state, photo).let { image ->
                try { assertEquals(Color.WHITE, image.getPixel(600, 800)) } finally { image.recycle() }
            }
        } finally { photo.recycle() }
    }

    @Test fun draftRoundTripIncludesUndoHistoryAndBackground() {
        val name = "draft-test-${UUID.randomUUID()}"
        val photo = Bitmap.createBitmap(60, 80, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.CYAN) }
        try {
            val model = DrawingModel()
            model.addStroke(listOf(DrawPoint(10f, 20f)))
            model.setColor(Color.BLUE)
            model.addStroke(listOf(DrawPoint(30f, 40f)))
            model.undo()
            DrawingStore(context, name).save(model.state, photo)
            val store = DrawingStore(context, name)
            val (state, image) = store.load()
            assertEquals(1, state.strokes.size)
            assertEquals(1, state.undone.size)
            assertEquals(Color.BLUE, state.color)
            assertEquals(Color.CYAN, image!!.getPixel(0, 0))
            val restored = DrawingModel()
            restored.restore(state)
            assertTrue(restored.redo())
            assertEquals(30f, restored.state.strokes.last().points.single().x)
            store.save(DrawingState(), null)
            assertTrue(File(context.filesDir, name).listFiles()!!.none { it.extension == "png" })
            image.recycle()
        } finally { photo.recycle(); File(context.filesDir, name).deleteRecursively() }
    }

    @Test fun corruptDraftIsNotSilentlyReset() {
        val name = "draft-test-${UUID.randomUUID()}"
        val folder = File(context.filesDir, name).apply { mkdirs() }
        val file = File(folder, "draft.json").apply { writeText("{broken") }
        try {
            try { DrawingStore(context, name).load(); fail("Corrupt draft must fail") } catch (_: Exception) { }
            assertEquals("{broken", file.readText())
        } finally { folder.deleteRecursively() }
    }

    @Test fun gallerySaveProducesCompletePngAndImportIsBounded() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        val bitmap = Bitmap.createBitmap(2200, 1100, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.MAGENTA) }
        var uri: android.net.Uri? = null
        try {
            uri = DrawingFiles.saveToGallery(context, bitmap)
            context.contentResolver.query(uri, arrayOf(MediaStore.Images.Media.IS_PENDING, MediaStore.Images.Media.MIME_TYPE), null, null, null)!!.use {
                assertTrue(it.moveToFirst()); assertEquals(0, it.getInt(0)); assertEquals("image/png", it.getString(1))
            }
            context.contentResolver.openInputStream(uri).use { input ->
                val saved = BitmapFactory.decodeStream(input)
                assertEquals(2200, saved!!.width)
                assertEquals(Color.MAGENTA, saved.getPixel(0, 0))
                saved.recycle()
            }
            val imported = DrawingFiles.importImage(context, uri)
            assertTrue(maxOf(imported.width, imported.height) <= 1600)
            assertEquals(Color.MAGENTA, imported.getPixel(0, 0))
            assertEquals(imported.width, imported.height * 2)
            imported.recycle()
        } finally { uri?.let { context.contentResolver.delete(it, null, null) }; bitmap.recycle() }
    }
}
