package com.palgpt.app.data

import android.content.Context
import org.json.JSONArray
import java.io.File

class Store(context: Context) {

    private val prefs = context.getSharedPreferences("palgpt_prefs", Context.MODE_PRIVATE)
    private val messagesFile = File(context.filesDir, "messages.json")
    private val imagesDir = File(context.filesDir, "images").apply { if (!exists()) mkdirs() }

    var apiKey: String
        get() = prefs.getString("api_key", "") ?: ""
        set(v) = prefs.edit().putString("api_key", v).apply()

    var model: String
        get() = prefs.getString("model", "openai/gpt-4o-mini") ?: "openai/gpt-4o-mini"
        set(v) = prefs.edit().putString("model", v).apply()

    var systemPrompt: String
        get() = prefs.getString("system_prompt", "You are a helpful assistant.") ?: "You are a helpful assistant."
        set(v) = prefs.edit().putString("system_prompt", v).apply()

    var temperature: Float
        get() = prefs.getFloat("temperature", 0.7f)
        set(v) = prefs.edit().putFloat("temperature", v).apply()

    fun imagesDir(): File = imagesDir

    fun loadMessages(): List<Message> {
        if (!messagesFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(messagesFile.readText())
            (0 until arr.length()).map { Message.fromJson(arr.getJSONObject(it)) }
        }.getOrDefault(emptyList())
    }

    fun saveMessages(list: List<Message>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        runCatching { messagesFile.writeText(arr.toString()) }
    }

    fun clear() {
        messagesFile.delete()
        imagesDir.listFiles()?.forEach { it.delete() }
    }
}
