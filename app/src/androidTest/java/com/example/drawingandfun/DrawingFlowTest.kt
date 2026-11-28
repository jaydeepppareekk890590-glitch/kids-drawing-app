package com.example.drawingandfun

import android.app.Activity
import android.app.Instrumentation
import android.content.ContentValues
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.MediaStore
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class DrawingFlowTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private lateinit var scenario: ActivityScenario<MainActivity>
    private val media = mutableListOf<Uri>()

    @Before fun prepare() {
        assertTrue(context.packageName.endsWith(".verification"))
        File(context.filesDir, "drawing-draft").deleteRecursively()
        Intents.init()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        await { state { it.ready } }
    }

    @After fun close() {
        scenario.close()
        SystemClock.sleep(200)
        Intents.release()
        media.forEach { context.contentResolver.delete(it, null, null) }
    }

    private fun model(activity: MainActivity) = ViewModelProvider(activity)[DrawingViewModel::class.java]
    private fun <T> state(block: (DrawingViewModel) -> T): T {
        var result: T? = null
        scenario.onActivity { result = block(model(it)) }
        @Suppress("UNCHECKED_CAST")
        return result as T
    }
    private fun await(condition: () -> Boolean) {
        val end = SystemClock.uptimeMillis() + 10000
        while (!condition() && SystemClock.uptimeMillis() < end) SystemClock.sleep(40)
        assertTrue("Condition did not complete", condition())
    }
    private fun find(view: View, tag: String): View? {
        if (view.tag == tag) return view
        if (view is ViewGroup) for (index in 0 until view.childCount) find(view.getChildAt(index), tag)?.let { return it }
        return null
    }
    private fun click(tag: String) { scenario.onActivity { find(it.window.decorView, tag)!!.performClick() }; instrumentation.waitForIdleSync() }
    private fun stroke(points: List<DrawPoint>, cancel: Boolean = false) {
        scenario.onActivity { activity ->
            val view = find(activity.window.decorView, "drawing_canvas")!!
            val scale = minOf(view.width.toFloat() / DrawingModel.WIDTH, view.height.toFloat() / DrawingModel.HEIGHT)
            val left = (view.width - DrawingModel.WIDTH * scale) / 2f
            val top = (view.height - DrawingModel.HEIGHT * scale) / 2f
            val down = SystemClock.uptimeMillis()
            points.forEachIndexed { index, point ->
                val action = if (index == 0) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_MOVE
                MotionEvent.obtain(down, down + index * 16, action, left + point.x * scale, top + point.y * scale, 0).let { view.dispatchTouchEvent(it); it.recycle() }
            }
            val point = points.last()
            MotionEvent.obtain(down, down + points.size * 16, if (cancel) MotionEvent.ACTION_CANCEL else MotionEvent.ACTION_UP,
                left + point.x * scale, top + point.y * scale, 0).let { view.dispatchTouchEvent(it); it.recycle() }
        }
        instrumentation.waitForIdleSync()
    }

    @Test fun drawingToolsHistoryDraftAndScreenshots() {
        capture("canvas")
        assertFalse(state { it.state.strokes.isNotEmpty() })
        stroke(listOf(DrawPoint(150f, 150f)))
        assertEquals(1, state { it.state.strokes.single().points.size })
        stroke(listOf(DrawPoint(300f, 200f), DrawPoint(400f, 300f)), cancel = true)
        assertEquals(1, state { it.state.strokes.size })
        click("undo")
        assertEquals(0, state { it.state.strokes.size })
        click("redo")
        assertEquals(1, state { it.state.strokes.size })
        click("brush")
        capture("brush-size")
        onView(withText(context.getString(R.string.large))).inRoot(isDialog()).perform(click())
        click("color_Blue")
        stroke(listOf(DrawPoint(200f, 900f), DrawPoint(600f, 500f), DrawPoint(1000f, 900f)))
        stroke(listOf(DrawPoint(300f, 830f), DrawPoint(300f, 1300f), DrawPoint(900f, 1300f), DrawPoint(900f, 830f)))
        click("color_Orange")
        stroke(listOf(DrawPoint(500f, 1300f), DrawPoint(500f, 1030f), DrawPoint(690f, 1030f), DrawPoint(690f, 1300f)))
        click("color_Yellow")
        stroke(listOf(DrawPoint(950f, 300f)))
        capture("drawing")
        click("eraser")
        stroke(listOf(DrawPoint(145f, 150f), DrawPoint(155f, 150f)))
        assertTrue(state { it.state.strokes.last().erasing })
        capture("eraser")
        val count = state { it.state.strokes.size }
        click("undo")
        click("color_Green")
        stroke(listOf(DrawPoint(150f, 1400f), DrawPoint(1050f, 1400f)))
        assertTrue(state { it.state.undone.isEmpty() })
        assertEquals(count, state { it.state.strokes.size })
        await { runCatching { DrawingStore(context).load().first.strokes.size == count }.getOrDefault(false) }
        scenario.recreate()
        await { state { it.ready } }
        assertEquals(count, state { it.state.strokes.size })
        assertEquals(0xFF4A9D69.toInt(), state { it.state.color })
        click("new_canvas")
        capture("new-confirmation")
        onView(withText(context.getString(R.string.cancel))).inRoot(isDialog()).perform(click())
        assertEquals(count, state { it.state.strokes.size })
        scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
        SystemClock.sleep(900)
        assertEquals(count, state { it.state.strokes.size })
        scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
        SystemClock.sleep(700)
        scenario.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        await { state { it.ready } }
        assertEquals(count, state { it.state.strokes.size })
        click("new_canvas")
        onView(withText(context.getString(R.string.new_canvas))).inRoot(isDialog()).perform(click())
        assertFalse(state { it.hasDrawing })
        assertTrue(state { it.state.undone.isEmpty() })
    }

    @Test fun imageImportSaveAndFailureKeepTheDrawing() {
        org.junit.Assume.assumeTrue(Build.VERSION.SDK_INT >= 29)
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "Fixture-${UUID.randomUUID()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/DrawingAndFunTest")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)!!
        media.add(uri)
        val bitmap = Bitmap.createBitmap(600, 800, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply {
            drawColor(Color.rgb(230, 241, 238))
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(178, 211, 200) }
            drawCircle(450f, 180f, 110f, paint)
            paint.color = Color.rgb(206, 225, 217)
            drawRect(0f, 530f, 600f, 800f, paint)
        }
        DrawingFiles.writePng(context, uri, bitmap)
        bitmap.recycle()
        intending(hasAction(Intent.ACTION_OPEN_DOCUMENT)).respondWith(Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(uri)))
        click("import_image")
        await { state { !it.busy && it.image != null } }
        stroke(listOf(DrawPoint(200f, 1200f), DrawPoint(400f, 600f), DrawPoint(600f, 1200f), DrawPoint(800f, 650f), DrawPoint(1000f, 1200f)))
        capture("image-background")
        if (Build.VERSION.SDK_INT >= 29) {
            click("save_image")
            await { state { !it.busy && it.status == R.string.saved_gallery } }
            context.contentResolver.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, arrayOf(MediaStore.Images.Media._ID),
                MediaStore.Images.Media.DISPLAY_NAME + " LIKE ?", arrayOf("Drawing-%"), null)!!.use { cursor ->
                while (cursor.moveToNext()) media.add(android.content.ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cursor.getLong(0)))
            }
            capture("saved-image")
        }
        val count = state { it.state.strokes.size }
        Intents.release()
        Intents.init()
        intending(hasAction(Intent.ACTION_OPEN_DOCUMENT)).respondWith(Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(Uri.parse("content://missing.example/image"))))
        click("import_image")
        await { state { !it.busy && it.status == R.string.import_error } }
        assertEquals(count, state { it.state.strokes.size })
        assertNotNull(state { it.image })
        capture("import-error")
    }

    private fun capture(name: String) {
        instrumentation.waitForIdleSync()
        SystemClock.sleep(350)
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
        assertNotNull(bitmap)
        val directory = File(context.filesDir, "screenshots").apply { mkdirs() }
        File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }
}
