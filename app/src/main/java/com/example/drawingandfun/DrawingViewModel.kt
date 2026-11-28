package com.example.drawingandfun

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class DrawingViewModel(application: Application) : AndroidViewModel(application) {
    private val model = DrawingModel()
    private val store = DrawingStore(application)
    private val lock = Mutex()
    private var revision = 0L
    private var writtenRevision = -1L
    private var saveJob: Job? = null
    private var loadJob: Job? = null
    val state get() = model.state
    var image: Bitmap? = null
        private set
    var ready = false
        private set
    var busy = false
        private set
    var status = R.string.loading
        private set
    var onChange: (() -> Unit)? = null
    val hasDrawing get() = state.strokes.isNotEmpty() || image != null

    init { reload() }

    fun reload() {
        if (busy) return
        loadJob?.cancel()
        ready = false
        status = R.string.loading
        onChange?.invoke()
        loadJob = viewModelScope.launch {
            try {
                val saved = withContext(Dispatchers.IO) { lock.withLock { store.load() } }
                model.restore(saved.first)
                image = saved.second
                ready = true
                status = 0
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { status = R.string.load_error }
            onChange?.invoke()
        }
    }

    fun stroke(points: List<DrawPoint>) {
        if (!ready || busy) return
        if (!model.addStroke(points)) { status = R.string.drawing_limit; onChange?.invoke(); return }
        changed()
    }

    fun undo() { if (ready && !busy && model.undo()) changed() }
    fun redo() { if (ready && !busy && model.redo()) changed() }
    fun color(value: Int) { if (ready && !busy) { model.setColor(value); changed() } }
    fun brush(value: Float) { if (ready && !busy) { model.setBrush(value); changed() } }
    fun eraser() { if (ready && !busy) { model.setEraser(!state.erasing); changed() } }

    fun newCanvas() {
        if (busy) return
        model.clear()
        image = null
        ready = true
        changed()
        flushDraft()
    }

    fun importImage(uri: Uri) {
        if (busy) return
        busy = true
        status = R.string.importing
        onChange?.invoke()
        viewModelScope.launch {
            try {
                loadJob?.join()
                if (!ready) return@launch
                image = withContext(Dispatchers.IO) { DrawingFiles.importImage(getApplication(), uri) }
                changed()
                flushDraft()
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { status = R.string.import_error }
            catch (_: OutOfMemoryError) { status = R.string.import_error }
            finally { busy = false; onChange?.invoke() }
        }
    }

    fun export(uri: Uri? = null) {
        if (!ready || busy || !hasDrawing) return
        val snapshot = state
        val background = image
        busy = true
        status = R.string.saving
        onChange?.invoke()
        flushDraft()
        viewModelScope.launch {
            try {
                withContext(NonCancellable + Dispatchers.IO) {
                    val bitmap = DrawingRenderer.render(snapshot, background)
                    try {
                        if (uri == null) DrawingFiles.saveToGallery(getApplication(), bitmap) else DrawingFiles.writePng(getApplication(), uri, bitmap)
                    } finally { bitmap.recycle() }
                }
                status = if (uri == null) R.string.saved_gallery else R.string.saved_file
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { status = R.string.save_error }
            catch (_: OutOfMemoryError) { status = R.string.save_error }
            finally { busy = false; onChange?.invoke() }
        }
    }

    private fun changed() {
        revision++
        status = 0
        onChange?.invoke()
        queueSave(false)
    }

    fun flushDraft() { if (ready) queueSave(true) }

    private fun queueSave(immediate: Boolean) {
        saveJob?.cancel()
        val snapshot = state
        val background = image
        val number = revision
        saveJob = viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (!immediate) delay(250)
            try {
                withContext(NonCancellable + Dispatchers.IO) {
                    lock.withLock {
                        if (number > writtenRevision) { store.save(snapshot, background); writtenRevision = number }
                    }
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { status = R.string.draft_error; onChange?.invoke() }
        }
    }
}
