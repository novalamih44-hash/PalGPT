package com.palgpt.app.data

import org.json.JSONArray
import org.json.JSONObject

data class Message(
    val role: String,
    val content: String,
    val images: List<String> = emptyList(),
    val timestamp: Long = System.currentTimeMillis()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("role", role)
        put("content", content)
        put("timestamp", timestamp)
        put("images", JSONArray(images))
    }

    companion object {
        fun fromJson(o: JSONObject): Message = Message(
            role = o.getString("role"),
            content = o.optString("content", ""),
            images = o.optJSONArray("images")?.let { arr ->
                (0 until arr.length()).map { arr.getString(it) }
            } ?: emptyList(),
            timestamp = o.optLong("timestamp", System.currentTimeMillis())
        )
    }
}
