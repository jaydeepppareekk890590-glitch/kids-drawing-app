package com.example.drawingandfun

import android.os.Build
import android.os.Bundle
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.ViewModelProvider

class MainActivity : AppCompatActivity() {
    private lateinit var model: DrawingViewModel
    private lateinit var drawingView: DrawingView
    private lateinit var statusView: TextView
    private val controls = mutableListOf<Button>()
    private val swatches = mutableListOf<Pair<Int, Button>>()
    private lateinit var undoButton: Button
    private lateinit var redoButton: Button
    private lateinit var eraserButton: Button
    private lateinit var brushButton: Button
    private lateinit var saveButton: Button
    private lateinit var retryButton: Button
    private lateinit var newButton: Button
    private val accent = Color.rgb(36, 104, 90)
    private val ink = Color.rgb(29, 53, 48)
    private val paper = Color.rgb(244, 247, 246)
    private val palette = listOf("Black" to 0xFF20252B.toInt(), "Red" to 0xFFD64D4D.toInt(), "Orange" to 0xFFF1953A.toInt(),
        "Yellow" to 0xFFF1CB44.toInt(), "Green" to 0xFF4A9D69.toInt(), "Teal" to 0xFF258F95.toInt(),
        "Blue" to 0xFF4B7EE3.toInt(), "Purple" to 0xFF9267CE.toInt(), "Pink" to 0xFFE883AF.toInt(), "White" to Color.WHITE)

    private val imagePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) model.importImage(uri)
    }
    private val fileSaver = registerForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri != null) model.export(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        model = ViewModelProvider(this)[DrawingViewModel::class.java]
        window.statusBarColor = paper
        window.navigationBarColor = paper
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = true
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = true
        buildLayout()
        model.onChange = { refresh() }
        refresh()
    }

    private fun buildLayout() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(paper); setPadding(dp(16), dp(8), dp(16), dp(8)) }
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(dp(16) + bars.left, dp(8) + bars.top, dp(16) + bars.right, dp(8) + bars.bottom)
            insets
        }
        setContentView(root)
        val header = row()
        header.addView(TextView(this).apply { text = getString(R.string.app_name); textSize = 26f; setTextColor(ink); setTypeface(typeface, android.graphics.Typeface.BOLD) }, LinearLayout.LayoutParams(0, dp(52), 1f))
        root.addView(header)
        val fileRow = row()
        fileRow.addView(button(R.string.import_image, "import_image") { imagePicker.launch(arrayOf("image/*")) }, LinearLayout.LayoutParams(0, dp(48), 1f).apply { rightMargin = dp(8) })
        saveButton = button(R.string.save_image, "save_image", primary = true) {
            if (Build.VERSION.SDK_INT >= 29) model.export() else fileSaver.launch("Drawing-${System.currentTimeMillis()}.png")
        }
        fileRow.addView(saveButton, LinearLayout.LayoutParams(0, dp(48), 1f))
        root.addView(fileRow, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
        drawingView = DrawingView(this).apply { tag = "drawing_canvas"; setBackgroundColor(Color.rgb(225, 233, 230)); onStroke = { model.stroke(it) } }
        root.addView(drawingView, LinearLayout.LayoutParams(-1, 0, 1f))
        statusView = TextView(this).apply { tag = "drawing_status"; textSize = 13f; setTextColor(accent); setPadding(dp(4), dp(6), dp(4), dp(2)); accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
        root.addView(statusView)
        retryButton = button(R.string.retry, "retry") { model.reload() }
        root.addView(retryButton, LinearLayout.LayoutParams(-1, dp(44)))
        val colorScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val colorRow = row()
        palette.forEach { (name, color) ->
            val swatch = Button(this).apply {
                tag = "color_$name"
                contentDescription = name
                textSize = 17f
                minimumWidth = 0
                minWidth = 0
                minimumHeight = 0
                minHeight = 0
                setPadding(0, 0, 0, 0)
                setOnClickListener { model.color(color) }
            }
            swatches.add(color to swatch)
            colorRow.addView(swatch, LinearLayout.LayoutParams(dp(44), dp(44)).apply { setMargins(dp(3), dp(8), dp(3), dp(8)) })
        }
        colorScroll.addView(colorRow)
        root.addView(colorScroll)
        val tools = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val toolRow = row()
        brushButton = button(R.string.brush, "brush") { showBrushes() }
        eraserButton = button(R.string.eraser, "eraser") { model.eraser() }
        undoButton = button(R.string.undo, "undo") { model.undo() }
        redoButton = button(R.string.redo, "redo") { model.redo() }
        newButton = button(R.string.new_canvas, "new_canvas") {
            if (model.hasDrawing || !model.ready) AlertDialog.Builder(this).setTitle(R.string.new_title).setMessage(R.string.new_message)
                .setPositiveButton(R.string.new_canvas) { _, _ -> model.newCanvas() }.setNegativeButton(R.string.cancel, null).show()
            else model.newCanvas()
        }
        listOf(brushButton, eraserButton, undoButton, redoButton, newButton).forEach {
            toolRow.addView(it, LinearLayout.LayoutParams(dp(68), dp(48)).apply { rightMargin = dp(6) })
        }
        tools.addView(toolRow)
        root.addView(tools)
    }

    private fun refresh() {
        val enabled = model.ready && !model.busy
        drawingView.isEnabled = enabled
        controls.forEach { it.isEnabled = enabled; it.alpha = if (enabled) 1f else 0.45f }
        newButton.isEnabled = !model.busy
        newButton.alpha = if (!model.busy) 1f else 0.45f
        undoButton.isEnabled = enabled && model.state.strokes.isNotEmpty()
        redoButton.isEnabled = enabled && model.state.undone.isNotEmpty()
        saveButton.isEnabled = enabled && model.hasDrawing
        listOf(undoButton, redoButton, saveButton).forEach { it.alpha = if (it.isEnabled) 1f else 0.45f }
        eraserButton.background = shape(if (model.state.erasing) accent else Color.rgb(229, 237, 233))
        eraserButton.setTextColor(if (model.state.erasing) Color.WHITE else ink)
        eraserButton.isSelected = model.state.erasing
        brushButton.text = getString(R.string.brush)
        swatches.forEach { (color, button) ->
            val selected = color == model.state.color && !model.state.erasing
            button.isSelected = selected
            button.isEnabled = enabled
            button.alpha = if (enabled) 1f else 0.45f
            button.text = if (selected) "✓" else ""
            button.setTextColor(if (color in listOf(Color.WHITE, 0xFFF1CB44.toInt(), 0xFFF1953A.toInt())) ink else Color.WHITE)
            button.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color); setStroke(dp(if (selected) 3 else 1), if (selected) accent else Color.rgb(190, 200, 195)) }
        }
        statusView.visibility = if (model.status == 0) View.GONE else View.VISIBLE
        if (model.status != 0) statusView.setText(model.status)
        statusView.setTextColor(if (model.status in listOf(R.string.load_error, R.string.save_error, R.string.import_error, R.string.draft_error, R.string.drawing_limit)) Color.rgb(167, 48, 48) else accent)
        retryButton.visibility = if (!model.ready && model.status == R.string.load_error) View.VISIBLE else View.GONE
        retryButton.isEnabled = !model.busy
        drawingView.showDrawing(model.state, model.image)
    }

    private fun showBrushes() {
        val widths = listOf(12f, 24f, 48f)
        AlertDialog.Builder(this).setTitle(R.string.brush_size)
            .setSingleChoiceItems(arrayOf(getString(R.string.small), getString(R.string.medium), getString(R.string.large)), widths.indexOf(model.state.width)) { dialog, index ->
                model.brush(widths[index]); dialog.dismiss()
            }.setNegativeButton(R.string.cancel, null).show()
    }

    override fun onStop() { model.flushDraft(); super.onStop() }
    override fun onDestroy() { model.onChange = null; super.onDestroy() }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun row() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private fun shape(color: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(16).toFloat() }
    private fun button(label: Int, tagName: String, primary: Boolean = false, action: () -> Unit) = Button(this).apply {
        text = getString(label)
        tag = tagName
        isAllCaps = false
        textSize = 13f
        minWidth = 0
        minimumWidth = 0
        minHeight = 0
        minimumHeight = 0
        setPadding(dp(8), 0, dp(8), 0)
        setTextColor(if (primary) Color.WHITE else ink)
        background = shape(if (primary) accent else Color.rgb(229, 237, 233))
        setOnClickListener { action() }
        controls.add(this)
    }
}
