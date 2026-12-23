package com.riam.ai

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Message(val id: Long, val fromUser: Boolean, val text: String)

class Store(private val context: Context) {
    private val prefs = context.getSharedPreferences("riam", Context.MODE_PRIVATE)
    private val dir = File(context.filesDir, "models").apply { mkdirs() }

    var modelPath: String?
        get() = prefs.getString("model", null)?.takeIf { File(it).exists() }
        set(v) { prefs.edit().putString("model", v).apply() }

    /** True if the app died mid-load (usually out of memory), so don't auto-load again. */
    var loadPending: Boolean
        get() = prefs.getBoolean("pending", false)
        set(v) { prefs.edit().putBoolean("pending", v).commit() }

    fun history(): List<Message> = runCatching {
        val a = JSONArray(prefs.getString("chat", "[]"))
        List(a.length()) { a.getJSONObject(it).run { Message(getLong("id"), getBoolean("u"), getString("t")) } }
    }.getOrDefault(emptyList())

    fun save(list: List<Message>) {
        val a = JSONArray()
        list.filter { it.text.isNotEmpty() }.takeLast(200)
            .forEach { a.put(JSONObject().put("id", it.id).put("u", it.fromUser).put("t", it.text)) }
        prefs.edit().putString("chat", a.toString()).apply()
    }

    /** llama.cpp needs a real file path, so the picked document is copied into app storage. */
    fun import(uri: Uri): String {
        var name = "model.gguf"
        var size = 0L
        context.contentResolver.query(uri, null, null, null, null)?.use {
            if (it.moveToFirst()) {
                name = it.getString(it.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
                size = it.getLong(it.getColumnIndexOrThrow(OpenableColumns.SIZE))
            }
        }
        require(name.endsWith(".gguf", true)) { "Please choose a .gguf file" }
        require(size < dir.usableSpace) { "Not enough free storage to import this model" }
        val part = File(dir, "import.part")
        try {
            context.contentResolver.openInputStream(uri)!!.use { input ->
                val magic = ByteArray(4)
                require(input.read(magic) == 4 && String(magic) == "GGUF") { "Not a valid GGUF file" }
                part.outputStream().use { it.write(magic); input.copyTo(it, 1 shl 20) }
            }
            val target = File(dir, File(name).name)
            require(part.renameTo(target)) { "Could not save the model" }
            dir.listFiles()?.filter { it != target }?.forEach { it.delete() }
            modelPath = target.path
            return target.path
        } finally { part.delete() }
    }
}
