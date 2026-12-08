package com.palgpt.app.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.palgpt.app.data.ChatRepository
import com.palgpt.app.data.Message
import com.palgpt.app.data.Store
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

const val MAX_PHOTOS = 5

data class UiState(
    val messages: List<Message> = emptyList(),
    val input: String = "",
    val pendingImages: List<String> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val apiKey: String = "",
    val model: String = "openai/gpt-4o-mini",
    val systemPrompt: String = "You are a helpful assistant.",
    val temperature: Float = 0.7f
)

class ChatViewModel(
    private val context: Context,
    private val store: Store,
    private val repo: ChatRepository = ChatRepository()
) : ViewModel() {

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        _state.value = _state.value.copy(
            messages = store.loadMessages(),
            apiKey = store.apiKey,
            model = store.model,
            systemPrompt = store.systemPrompt,
            temperature = store.temperature
        )
    }

    fun onInput(v: String) { _state.value = _state.value.copy(input = v) }

    fun addPhotos(uris: List<Uri>) {
        val current = _state.value.pendingImages
        val remaining = MAX_PHOTOS - current.size
        if (remaining <= 0) {
            _state.value = _state.value.copy(error = "Maksimal $MAX_PHOTOS foto per pesan")
            return
        }
        val picked = uris.take(remaining)
        val saved = picked.mapNotNull { copyToPrivateStorage(it) }
        val skipped = uris.size - picked.size
        _state.value = _state.value.copy(
            pendingImages = current + saved,
            error = if (skipped > 0) "$skipped foto dilewati, limit $MAX_PHOTOS" else null
        )
    }

    fun removePhoto(path: String) {
        _state.value = _state.value.copy(
            pendingImages = _state.value.pendingImages - path
        )
        runCatching { File(path).delete() }
    }

    private fun copyToPrivateStorage(uri: Uri): String? = runCatching {
        val out = File(store.imagesDir(), "${UUID.randomUUID()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            out.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        out.absolutePath
    }.getOrNull()

    fun send() {
        val s = _state.value
        if (s.isLoading) return
        if (s.input.isBlank() && s.pendingImages.isEmpty()) return
        if (s.apiKey.isBlank()) {
            _state.value = s.copy(error = "API key OpenRouter belum diisi. Buka Settings")
            return
        }

        val userMsg = Message(role = "user", content = s.input.trim(), images = s.pendingImages)
        val withUser = s.messages + userMsg
        _state.value = s.copy(
            messages = withUser,
            input = "",
            pendingImages = emptyList(),
            isLoading = true,
            error = null
        )
        store.saveMessages(withUser)

        viewModelScope.launch {
            runCatching {
                repo.send(
                    apiKey = s.apiKey,
                    model = s.model,
                    systemPrompt = s.systemPrompt,
                    temperature = s.temperature,
                    messages = withUser
                )
            }.onSuccess { reply ->
                val aiMsg = Message(role = "assistant", content = reply)
                val updated = _state.value.messages + aiMsg
                _state.value = _state.value.copy(messages = updated, isLoading = false)
                store.saveMessages(updated)
            }.onFailure { e ->
                _state.value = _state.value.copy(
                    isLoading = false,
                    error = e.message ?: "Gagal kirim"
                )
            }
        }
    }

    fun newChat() {
        _state.value = _state.value.copy(
            messages = emptyList(),
            input = "",
            pendingImages = emptyList(),
            error = null
        )
        store.clear()
    }

    fun saveSettings(apiKey: String, model: String, systemPrompt: String, temperature: Float) {
        store.apiKey = apiKey
        store.model = model
        store.systemPrompt = systemPrompt
        store.temperature = temperature
        _state.value = _state.value.copy(
            apiKey = apiKey,
            model = model,
            systemPrompt = systemPrompt,
            temperature = temperature
        )
    }

    fun clearError() { _state.value = _state.value.copy(error = null) }
}
