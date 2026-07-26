package com.orgvoice.app.data.local

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

@Serializable
enum class CaptureStatus { 
    PROCESSING, 
    PROCESSING_GEMINI, 
    PROCESSING_WRITING, 
    PROCESSING_SYNCING, 
    QUEUED, 
    QUEUED_NO_NETWORK, 
    SYNCED, 
    FAILED,
    PAUSED
}

@Serializable
data class CaptureEntry(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val tags: List<String> = emptyList(),
    val scheduledDate: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val audioUri: String,
    val orgContent: String,
    val durationSeconds: Int = 0,
    val status: CaptureStatus = CaptureStatus.PROCESSING,
    val errorMessage: String? = null,
    val workRequestId: String? = null
)

class CaptureHistoryStore(private val context: Context) {
    private val file = File(context.filesDir, "capture_history.json")
    private val mutex = Mutex()
    private val _captures = MutableStateFlow<List<CaptureEntry>>(emptyList())
    
    private val json = Json { 
        ignoreUnknownKeys = true 
        prettyPrint = true
    }

    init {
        loadFromFile()
    }

    fun getCaptures(): Flow<List<CaptureEntry>> = _captures.asStateFlow()

    suspend fun addCapture(entry: CaptureEntry) {
        mutex.withLock {
            val current = _captures.value.toMutableList()
            current.add(0, entry)
            saveToFile(current)
        }
    }

    suspend fun updateCaptureStatus(id: String, status: CaptureStatus, errorMessage: String? = null) {
        mutex.withLock {
            val current = _captures.value.toMutableList()
            val index = current.indexOfFirst { it.id == id }
            if (index != -1) {
                current[index] = current[index].copy(
                    status = status,
                    errorMessage = errorMessage ?: current[index].errorMessage
                )
                _captures.value = current
                saveToFile(current)
            }
        }
    }

    suspend fun updateCaptureContent(id: String, status: CaptureStatus, orgContent: String, title: String) {
        mutex.withLock {
            val current = _captures.value.toMutableList()
            val index = current.indexOfFirst { it.id == id }
            if (index != -1) {
                current[index] = current[index].copy(
                    status = status,
                    orgContent = orgContent,
                    title = title,
                    errorMessage = null
                )
                _captures.value = current
                saveToFile(current)
            }
        }
    }

    suspend fun updateWorkRequestId(id: String, workRequestId: String?) {
        mutex.withLock {
            val current = _captures.value.toMutableList()
            val index = current.indexOfFirst { it.id == id }
            if (index != -1) {
                current[index] = current[index].copy(workRequestId = workRequestId)
                _captures.value = current
                saveToFile(current)
            }
        }
    }

    suspend fun deleteCapture(id: String) {
        mutex.withLock {
            val current = _captures.value.toMutableList()
            if (current.removeIf { it.id == id }) {
                saveToFile(current)
            }
        }
    }

    private fun loadFromFile() {
        try {
            if (file.exists()) {
                val content = file.readText()
                if (content.isNotBlank()) {
                    _captures.value = json.decodeFromString(content)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private suspend fun saveToFile(captures: List<CaptureEntry>) {
        withContext(Dispatchers.IO) {
            try {
                val content = json.encodeToString(captures)
                file.writeText(content)
                _captures.value = captures
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
