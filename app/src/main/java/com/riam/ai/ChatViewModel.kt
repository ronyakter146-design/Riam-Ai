package com.riam.ai

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream
import java.io.File

class ChatViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)
    @OptIn(ExperimentalCoroutinesApi::class)
    private val engine = Dispatchers.IO.limitedParallelism(1)
    private var handle = 0L
    @Volatile private var stop = false

    var modelPath by mutableStateOf(store.modelPath); private set
    var loaded by mutableStateOf(false); private set
    var busy by mutableStateOf<String?>(null); private set
    var generating by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    var messages by mutableStateOf(store.history()); private set

    init {
        if (store.loadPending) {
            store.loadPending = false
            error = "Last load did not finish. Try a smaller model."
        } else if (modelPath != null) load()
    }

    fun choose(uri: Uri) {
        if (busy != null || generating) return
        busy = "Importing model…"; error = null
        viewModelScope.launch {
            try {
                release()
                modelPath = withContext(Dispatchers.IO) { store.import(uri) }
            } catch (e: Exception) { error = e.message ?: "Could not import file" }
            busy = null
        }
    }

    fun load() {
        val path = modelPath ?: run { error = "Choose a .gguf file first"; return }
        if (busy != null || generating || loaded) return
        busy = "Loading model…"; error = null
        viewModelScope.launch {
            try {
                store.loadPending = true
                handle = withContext(engine) {
                    Llama.load(path.toByteArray(), (Runtime.getRuntime().availableProcessors() / 2).coerceIn(2, 4))
                }
                loaded = handle != 0L
                if (!loaded) error = "Could not load this model (unsupported or too large)"
            } catch (e: Throwable) { error = "Load failed: ${e.message}" }
            store.loadPending = false
            busy = null
        }
    }

    private suspend fun release() {
        loaded = false
        stop = true
        withContext(engine) { if (handle != 0L) { Llama.free(handle); handle = 0L } }
    }

    fun unload() { if (busy == null) viewModelScope.launch { release() } }

    fun stopReply() { stop = true }

    fun clear() { stop = true; messages = emptyList(); error = null; store.save(messages) }

    fun send(text: String): Boolean {
        if (text.isBlank() || !loaded || generating) return false
        val id = System.currentTimeMillis()
        messages = messages + Message(id, true, text.trim())
        store.save(messages)
        val history = messages
        messages = messages + Message(id + 1, false, "")
        generating = true; stop = false; error = null
        viewModelScope.launch {
            var reply = ""
            var drawn = 0L
            val code = withContext(engine) {
                if (handle == 0L) return@withContext 0
                val roles = listOf("system") + history.map { if (it.fromUser) "user" else "assistant" }
                val texts = listOf(getApplication<Application>().getString(R.string.system_prompt)) + history.map { it.text }
                val bytes = ByteArrayOutputStream()
                Llama.generate(handle, roles.toTypedArray(), texts.map { it.toByteArray() }.toTypedArray()) { piece ->
                    if (piece.isNotEmpty()) {
                        bytes.write(piece)
                        reply = bytes.toString("UTF-8").trimEnd('\uFFFD')
                            .replace(Regex("<think>[\\s\\S]*?(</think>|$)"), "").trim()
                        val now = System.nanoTime()
                        if (now - drawn > 90_000_000) {
                            drawn = now
                            val shown = reply
                            viewModelScope.launch { update(id + 1, shown) }
                        }
                    }
                    !stop
                }
            }
            update(id + 1, reply)
            messages = messages.filterNot { it.id == id + 1 && it.text.isEmpty() }
            if (code == 1) error = "That message is too long for this model"
            else if (code == 2) error = "The model failed to respond. Try reloading it."
            else if (reply.isEmpty() && !stop) error = "The model returned no text"
            store.save(messages)
            generating = false
        }
        return true
    }

    private fun update(id: Long, text: String) {
        messages = messages.map { if (it.id == id) it.copy(text = text) else it }
    }

    val status: String get() = error ?: busy ?: modelPath?.let {
        (if (loaded) "Loaded: " else "Selected: ") + File(it).name
    } ?: "No model selected"

    override fun onCleared() {
        stop = true
        @OptIn(DelicateCoroutinesApi::class)
        GlobalScope.launch(engine) { if (handle != 0L) { Llama.free(handle); handle = 0L } }
    }
}
