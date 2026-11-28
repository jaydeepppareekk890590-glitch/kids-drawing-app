package com.example.drawingandfun

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class DrawingStore(context: Context, name: String = "drawing-draft") {
    private val directory = File(context.filesDir, name)
    private val draft = AtomicFile(File(directory, "draft.json"))
    private var savedImage: Bitmap? = null
    private var savedName = ""

    fun load(): Pair<DrawingState, Bitmap?> {
        if (!draft.baseFile.exists() && !File(draft.baseFile.path + ".bak").exists()) return DrawingState() to null
        val text = draft.openRead().use { input ->
            require(input.channel.size() <= 8_000_000)
            val bytes = input.readBytes()
            require(bytes.size <= 8_000_000)
            bytes.toString(Charsets.UTF_8)
        }
        val document = JSONObject(text)
        require(document.getInt("version") == 1)
        val state = DrawingState(readStrokes(document.getJSONArray("strokes")), readStrokes(document.getJSONArray("undone")),
            document.getInt("color"), document.getDouble("width").toFloat(), document.getBoolean("erasing"))
        require(DrawingModel.valid(state))
        val filename = document.getString("image")
        val image = if (filename.isBlank()) null else {
            require(filename.matches(Regex("background-[a-f0-9-]+\\.png")))
            val file = File(directory, filename)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            require(bounds.outWidth in 1..1600 && bounds.outHeight in 1..1600)
            requireNotNull(BitmapFactory.decodeFile(file.path))
        }
        savedImage = image
        savedName = filename
        return state to image
    }

    fun save(state: DrawingState, image: Bitmap?) {
        require(DrawingModel.valid(state))
        check(directory.exists() || directory.mkdirs())
        var filename = savedName
        if (image == null) filename = "" else if (image !== savedImage || filename.isBlank()) {
            require(image.width <= 1600 && image.height <= 1600)
            filename = "background-${UUID.randomUUID()}.png"
            val file = File(directory, filename)
            try { file.outputStream().use { check(image.compress(Bitmap.CompressFormat.PNG, 100, it)) } }
            catch (e: Exception) { file.delete(); throw e }
        }
        val document = JSONObject().put("version", 1).put("strokes", writeStrokes(state.strokes)).put("undone", writeStrokes(state.undone))
            .put("color", state.color).put("width", state.width).put("erasing", state.erasing).put("image", filename)
        val bytes = document.toString().toByteArray()
        require(bytes.size <= 8_000_000)
        val stream = draft.startWrite()
        try { stream.write(bytes); draft.finishWrite(stream) } catch (e: Exception) { draft.failWrite(stream); throw e }
        savedImage = image
        savedName = filename
        directory.listFiles()?.filter { it.name.startsWith("background-") && it.extension == "png" && it.name != filename }?.forEach { it.delete() }
    }

    private fun writeStrokes(strokes: List<DrawStroke>) = JSONArray().apply {
        strokes.forEach { stroke ->
            val points = JSONArray()
            stroke.points.forEach { points.put(JSONArray().put(it.x).put(it.y)) }
            put(JSONObject().put("points", points).put("color", stroke.color).put("width", stroke.width).put("erasing", stroke.erasing))
        }
    }

    private fun readStrokes(array: JSONArray): List<DrawStroke> {
        require(array.length() <= DrawingModel.MAX_STROKES)
        return (0 until array.length()).map { index ->
            val stroke = array.getJSONObject(index)
            val points = stroke.getJSONArray("points")
            require(points.length() in 1..DrawingModel.MAX_STROKE_POINTS)
            DrawStroke((0 until points.length()).map {
                val point = points.getJSONArray(it)
                require(point.length() == 2)
                DrawPoint(point.getDouble(0).toFloat(), point.getDouble(1).toFloat())
            }, stroke.getInt("color"), stroke.getDouble("width").toFloat(), stroke.getBoolean("erasing"))
        }
    }
}
