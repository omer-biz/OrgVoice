package com.orgvoice.app.worker

import android.content.Context
import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkRequest
import androidx.work.Data
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.BackoffPolicy
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import com.orgvoice.app.data.ai.GeminiRepository
import com.orgvoice.app.data.local.CaptureStatus
import com.orgvoice.app.sync.OrgzlySyncBroadcast
import android.util.Log
import com.orgvoice.app.OrgVoiceApplication

class OfflineProcessingWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val audioUriStr = inputData.getString(KEY_AUDIO_URI) ?: return@withContext Result.failure()
        val audioFilename = inputData.getString(KEY_AUDIO_FILENAME) ?: return@withContext Result.failure()
        val durationSeconds = inputData.getInt(KEY_DURATION_SECONDS, 0)
        val captureId = inputData.getString(KEY_CAPTURE_ID) ?: return@withContext Result.failure()
        val modelName = inputData.getString(KEY_LLM_MODEL) ?: "gemini-2.5-flash"

        val audioUri = Uri.parse(audioUriStr)
        val app = applicationContext as OrgVoiceApplication
        
        try {
            val audioBytes = applicationContext.contentResolver.openInputStream(audioUri)?.use { it.readBytes() }
                ?: return@withContext Result.failure()

            val apiKey = app.secureKeyStore.getApiKey()
            if (apiKey.isNullOrEmpty()) {
                Log.e(TAG, "API Key missing")
                return@withContext Result.failure()
            }

            val repository = GeminiRepository()
            val durationFormatted = formatDuration(durationSeconds)

            app.captureHistoryStore.updateCaptureStatus(captureId, CaptureStatus.PROCESSING_GEMINI)
            val result = repository.parseAudioToOrg(
                apiKey = apiKey,
                modelName = modelName,
                audioBytes = audioBytes,
                audioFilename = audioFilename,
                durationFormatted = durationFormatted
            )

            result.fold(
                onSuccess = { orgContent ->
                    app.captureHistoryStore.updateCaptureStatus(captureId, CaptureStatus.PROCESSING_WRITING)
                    val targetFile = app.settingsDataStore.targetFilename.first()
                    app.orgFileManager.appendToInbox(orgContent, targetFile)
                    
                    app.captureHistoryStore.updateCaptureStatus(captureId, CaptureStatus.PROCESSING_SYNCING)
                    OrgzlySyncBroadcast.triggerSync(applicationContext)
                    
                    app.captureHistoryStore.updateCaptureStatus(captureId, CaptureStatus.SYNCED)
                    Result.success()
                },
                onFailure = { e ->
                    Log.e(TAG, "Failed to parse audio to Org", e)
                    app.captureHistoryStore.updateCaptureStatus(captureId, CaptureStatus.FAILED, e.message ?: "Unknown API Error")
                    Result.retry()
                }
            )
        } catch (e: Exception) {
            Log.e(TAG, "Exception during offline processing", e)
            app.captureHistoryStore.updateCaptureStatus(captureId, CaptureStatus.FAILED, e.message ?: "Unknown Error")
            Result.retry()
        }
    }
    
    private fun formatDuration(seconds: Int): String {
        val minutes = seconds / 60
        val remainingSeconds = seconds % 60
        return String.format("%d:%02d", minutes, remainingSeconds)
    }

    companion object {
        private const val TAG = "OfflineProcessingWorker"
        const val KEY_AUDIO_URI = "KEY_AUDIO_URI"
        const val KEY_AUDIO_FILENAME = "KEY_AUDIO_FILENAME"
        const val KEY_DURATION_SECONDS = "KEY_DURATION_SECONDS"
        const val KEY_CAPTURE_ID = "KEY_CAPTURE_ID"
        const val KEY_LLM_MODEL = "KEY_LLM_MODEL"

        fun enqueue(
            context: Context,
            audioUri: Uri,
            audioFilename: String,
            durationSeconds: Int,
            captureId: String,
            modelName: String
        ) {
            val data = Data.Builder()
                .putString(KEY_AUDIO_URI, audioUri.toString())
                .putString(KEY_AUDIO_FILENAME, audioFilename)
                .putInt(KEY_DURATION_SECONDS, durationSeconds)
                .putString(KEY_CAPTURE_ID, captureId)
                .putString(KEY_LLM_MODEL, modelName)
                .build()

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = OneTimeWorkRequestBuilder<OfflineProcessingWorker>()
                .setInputData(data)
                .setConstraints(constraints)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    WorkRequest.MIN_BACKOFF_MILLIS,
                    TimeUnit.MILLISECONDS
                )
                .build()

            WorkManager.getInstance(context).enqueue(request)
        }
    }
}
