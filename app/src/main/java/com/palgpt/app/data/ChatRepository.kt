package com.palgpt.app.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.TimeUnit

class ChatRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(180, TimeUnit.SECONDS)
        .build()

    suspend fun send(
        apiKey: String,
        model: String,
        systemPrompt: String,
        temperature: Float,
        messages: List<Message>
    ): String = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) throw IllegalStateException("API key OpenRouter kosong")

        val payload = JSONObject().apply {
            put("model", model)
            put("temperature", temperature.toDouble())
            put("messages", buildMessages(systemPrompt, messages))
        }

        val request = Request.Builder()
            .url("https://openrouter.ai/api/v1/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .addHeader("HTTP-Referer", "https://palgpt.app")
            .addHeader("X-Title", "PALGPT")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val err = runCatching {
                    JSONObject(body).optJSONObject("error")?.optString("message")
                }.getOrNull()
                throw RuntimeException("HTTP ${resp.code}: ${err ?: body.take(300)}")
            }
            val json = JSONObject(body)
            json.getJSONArray("choices").getJSONObject(0)
                .getJSONObject("message").getString("content")
        }
    }

    private fun buildMessages(systemPrompt: String, history: List<Message>): JSONArray {
        val arr = JSONArray()
        if (systemPrompt.isNotBlank()) {
            arr.put(JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            })
        }
        history.forEach { arr.put(buildOneMessage(it)) }
        return arr
    }

    private fun buildOneMessage(msg: Message): JSONObject {
        if (msg.images.isEmpty()) {
            return JSONObject().apply {
                put("role", msg.role)
                put("content", msg.content)
            }
        }
        val content = JSONArray()
        if (msg.content.isNotBlank()) {
            content.put(JSONObject().apply {
                put("type", "text")
                put("text", msg.content)
            })
        }
        msg.images.forEach { path ->
            val dataUrl = encodeFileToDataUrl(File(path))
            if (dataUrl != null) {
                content.put(JSONObject().apply {
                    put("type", "image_url")
                    put("image_url", JSONObject().put("url", dataUrl))
                })
            }
        }
        return JSONObject().apply {
            put("role", msg.role)
            put("content", content)
        }
    }

    private fun encodeFileToDataUrl(file: File): String? {
        if (!file.exists()) return null
        return runCatching {
            val original = BitmapFactory.decodeFile(file.absolutePath) ?: return null
            val maxDim = 1280
            val scale = minOf(1f, maxDim.toFloat() / maxOf(original.width, original.height))
            val bmp: Bitmap = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    original,
                    (original.width * scale).toInt().coerceAtLeast(1),
                    (original.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else original
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, 80, out)
            if (bmp !== original) bmp.recycle()
            original.recycle()
            val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            "data:image/jpeg;base64,$b64"
        }.getOrNull()
    }
}
