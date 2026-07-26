package com.orgvoice.app

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.orgvoice.app.data.local.CaptureEntry
import com.orgvoice.app.data.local.CaptureStatus
import com.orgvoice.app.data.local.ThemeMode
import com.orgvoice.app.data.ai.GeminiRepository
import com.orgvoice.app.service.AudioRecordingService
import com.orgvoice.app.sync.OrgzlySyncBroadcast
import com.orgvoice.app.ui.navigation.OrgVoiceApp
import com.orgvoice.app.ui.theme.OrgVoiceTheme
import com.orgvoice.app.worker.OfflineProcessingWorker
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class MainActivity : ComponentActivity() {

    private var audioService by androidx.compose.runtime.mutableStateOf<AudioRecordingService?>(null)
    private var isBound = false
    private var currentAudioUri: android.net.Uri? = null
    private var currentAudioFilename: String = ""
    
    private var speechRecognizer: android.speech.SpeechRecognizer? = null
    private val _liveTranscription = kotlinx.coroutines.flow.MutableStateFlow("")
    val liveTranscription: kotlinx.coroutines.flow.StateFlow<String> = _liveTranscription

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as AudioRecordingService.LocalBinder
            audioService = binder.getService()
            isBound = true
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            audioService = null
            isBound = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as OrgVoiceApplication
        val geminiRepository = GeminiRepository()

        Intent(this, AudioRecordingService::class.java).also { intent ->
            bindService(intent, connection, Context.BIND_AUTO_CREATE)
        }

        if (android.speech.SpeechRecognizer.isRecognitionAvailable(this)) {
            speechRecognizer = android.speech.SpeechRecognizer.createSpeechRecognizer(this)
            speechRecognizer?.setRecognitionListener(object : android.speech.RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) {
                    android.util.Log.e("OrgVoice", "SpeechRecognizer error: $error")
                }
                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)
                    if (!matches.isNullOrEmpty()) {
                        _liveTranscription.value = matches[0]
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)
                    if (!matches.isNullOrEmpty()) {
                        _liveTranscription.value = matches[0]
                    }
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        setContent {
            OrgVoiceTheme {
                val coroutineScope = rememberCoroutineScope()
                
                val onboardingCompleted by app.settingsDataStore.onboardingCompleted.collectAsState(initial = false)
                val themeMode by app.settingsDataStore.themeMode.collectAsState(initial = ThemeMode.SYSTEM)
                val captures by app.captureHistoryStore.getCaptures().collectAsState(initial = emptyList())
                val folderUri by app.settingsDataStore.orgzlyTreeUri.collectAsState(initial = null)
                val targetFilename by app.settingsDataStore.targetFilename.collectAsState(initial = "inbox.org")
                val llmModel by app.settingsDataStore.llmModel.collectAsState(initial = "gemini-2.5-flash")
                val apiKeyExists = remember { androidx.compose.runtime.mutableStateOf(app.secureKeyStore.hasApiKey()) }

                val isRecording = audioService?.isRecording?.collectAsState()?.value ?: false
                val amplitude = audioService?.amplitudeFlow?.collectAsState()?.value ?: 0f
                val durationMs = audioService?.recordingDurationMs?.collectAsState()?.value ?: 0L
                val liveTrans = liveTranscription.collectAsState().value

                val amplitudes = remember { androidx.compose.runtime.mutableStateListOf<Float>() }
                
                androidx.compose.runtime.LaunchedEffect(isRecording) {
                    if (!isRecording) {
                        amplitudes.clear()
                    }
                }
                
                androidx.compose.runtime.LaunchedEffect(amplitude) {
                    if (isRecording) {
                        amplitudes.add(amplitude)
                        if (amplitudes.size > 50) {
                            amplitudes.removeAt(0)
                        }
                    }
                }

                val directoryLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocumentTree()
                ) { uri ->
                    uri?.let {
                        contentResolver.takePersistableUriPermission(
                            it,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        )
                        coroutineScope.launch {
                            app.settingsDataStore.setOrgzlyTreeUri(it.toString())
                        }
                    }
                }

                val context = androidx.compose.ui.platform.LocalContext.current
                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { }

                OrgVoiceApp(
                    isOnboardingCompleted = onboardingCompleted,
                    isRecording = isRecording,
                    isProcessing = false, // Todo: calculate processing from captures
                    amplitudes = amplitudes,
                    recordingDurationMs = durationMs,
                    liveTranscription = liveTrans,
                    onRecordStart = {
                        android.util.Log.d("OrgVoice", "onRecordStart triggered!")
                        val hasMic = androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
                        val hasNotification = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
                        
                        android.util.Log.d("OrgVoice", "hasMic: $hasMic, hasNotification: $hasNotification")
                        if (hasMic && hasNotification) {
                            _liveTranscription.value = ""
                            val speechIntent = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(android.speech.RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                            }
                            speechRecognizer?.startListening(speechIntent)

                            val timestamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date())
                            currentAudioFilename = "$timestamp.m4a"
                            coroutineScope.launch {
                                val uri = app.orgFileManager.createAudioFile(currentAudioFilename)
                                if (uri != null) {
                                    currentAudioUri = uri
                                    audioService?.startRecording(uri)
                                } else {
                                    withContext(Dispatchers.Main) {
                                        Toast.makeText(this@MainActivity, "Please select an Org folder in Settings first!", Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        } else {
                            val permissionsToRequest = mutableListOf(Manifest.permission.RECORD_AUDIO)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                permissionsToRequest.add(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            permissionLauncher.launch(permissionsToRequest.toTypedArray())
                        }
                    },
                    onRecordStop = {
                        speechRecognizer?.stopListening()
                        if (audioService?.isRecording?.value == true) {
                            audioService?.stopRecording()
                        }
                        val capturedUri = currentAudioUri
                        val capturedFilename = currentAudioFilename
                        val finalDuration = audioService?.recordingDurationMs?.value ?: 0L
                        
                        if (capturedUri != null) {
                            coroutineScope.launch {
                                processRecording(
                                    app,
                                    geminiRepository,
                                    capturedUri,
                                    capturedFilename,
                                    finalDuration,
                                    llmModel
                                )
                            }
                        }
                    },
                    onRecordCancel = {
                        speechRecognizer?.cancel()
                        _liveTranscription.value = ""
                        if (audioService?.isRecording?.value == true) {
                            audioService?.stopRecording()
                        }
                        currentAudioUri?.let { uri ->
                            androidx.documentfile.provider.DocumentFile.fromSingleUri(this@MainActivity, uri)?.delete()
                        }
                        currentAudioUri = null
                    },
                    captures = captures,
                    playerManager = app.audioPlayerManager,
                    onDeleteCapture = { id -> 
                        coroutineScope.launch { 
                            val entry = app.captureHistoryStore.getCaptures().first().find { it.id == id }
                            entry?.workRequestId?.let { 
                                WorkManager.getInstance(this@MainActivity).cancelWorkById(UUID.fromString(it))
                            }
                            entry?.audioUri?.let { uriStr ->
                                try {
                                    androidx.documentfile.provider.DocumentFile.fromSingleUri(this@MainActivity, android.net.Uri.parse(uriStr))?.delete()
                                } catch (e: Exception) {}
                            }
                            app.captureHistoryStore.deleteCapture(id) 
                        }
                    },
                    onPauseCapture = { id ->
                        coroutineScope.launch {
                            val entry = app.captureHistoryStore.getCaptures().first().find { it.id == id }
                            entry?.workRequestId?.let {
                                WorkManager.getInstance(this@MainActivity).cancelWorkById(UUID.fromString(it))
                                app.captureHistoryStore.updateCaptureStatus(id, CaptureStatus.PAUSED, "Paused manually")
                            }
                        }
                    },
                    onResumeCapture = { id ->
                        coroutineScope.launch {
                            val entry = app.captureHistoryStore.getCaptures().first().find { it.id == id }
                            if (entry != null) {
                                app.captureHistoryStore.updateCaptureStatus(id, CaptureStatus.QUEUED, "Resumed")
                                enqueueOfflineWorker(
                                    android.net.Uri.parse(entry.audioUri),
                                    android.net.Uri.parse(entry.audioUri).lastPathSegment ?: "audio.m4a",
                                    (entry.durationSeconds * 1000).toLong(),
                                    entry.id,
                                    llmModel
                                )
                            }
                        }
                    },
                    folderUri = folderUri,
                    targetFilename = targetFilename,
                    apiKeyExists = apiKeyExists.value,
                    themeMode = themeMode,
                    llmModel = llmModel,
                    isOrgzlyInstalled = OrgzlySyncBroadcast.isOrgzlyInstalled(this),
                    onSelectFolder = { directoryLauncher.launch(null) },
                    onSaveApiKey = { key ->
                        app.secureKeyStore.saveApiKey(key)
                        apiKeyExists.value = true
                    },
                    onTargetFilenameChanged = { name ->
                        coroutineScope.launch { app.settingsDataStore.setTargetFilename(name) }
                    },
                    onThemeModeChanged = { mode ->
                        coroutineScope.launch { app.settingsDataStore.setThemeMode(mode) }
                    },
                    onLlmModelChanged = { model ->
                        coroutineScope.launch { app.settingsDataStore.setLlmModel(model) }
                    },
                    onCompleteOnboarding = {
                        coroutineScope.launch { app.settingsDataStore.setOnboardingCompleted(true) }
                    }
                )
            }
        }
    }

    private suspend fun processRecording(
        app: OrgVoiceApplication,
        geminiRepository: GeminiRepository,
        uri: android.net.Uri,
        filename: String,
        durationMs: Long,
        modelName: String
    ) {
        val captureId = UUID.randomUUID().toString()
        val durationSec = (durationMs / 1000).toInt()
        val apiKey = app.secureKeyStore.getApiKey() ?: return

        val entry = CaptureEntry(
            id = captureId,
            title = "New Voice Note",
            audioUri = uri.toString(),
            orgContent = "",
            durationSeconds = durationSec,
            status = CaptureStatus.PROCESSING
        )
        app.captureHistoryStore.addCapture(entry)

        if (isNetworkAvailable()) {
            withContext(Dispatchers.Main) {
                Toast.makeText(this@MainActivity, "Sending to Gemini...", Toast.LENGTH_SHORT).show()
            }
            try {
                val audioBytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return
                val result = geminiRepository.parseAudioToOrg(apiKey, modelName, audioBytes, filename, "${durationSec}s")
                
                result.onSuccess { content ->
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@MainActivity, "Received and synced!", Toast.LENGTH_SHORT).show()
                    }
                    val title = com.orgvoice.app.data.ai.OrgPromptBuilder.extractTitleFromOrgContent(content)
                    app.orgFileManager.appendToInbox(content, app.settingsDataStore.targetFilename.first())
                    OrgzlySyncBroadcast.triggerSync(this@MainActivity)
                    app.captureHistoryStore.updateCaptureContent(captureId, CaptureStatus.SYNCED, content, title)
                }.onFailure {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@MainActivity, "API error. Queued.", Toast.LENGTH_LONG).show()
                    }
                    app.captureHistoryStore.updateCaptureStatus(captureId, CaptureStatus.QUEUED, it.message)
                    enqueueOfflineWorker(uri, filename, durationMs, captureId, modelName)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MainActivity, "Processing error. Queued.", Toast.LENGTH_LONG).show()
                }
                enqueueOfflineWorker(uri, filename, durationMs, captureId, modelName)
                app.captureHistoryStore.updateCaptureStatus(captureId, CaptureStatus.QUEUED, e.message)
            }
        } else {
            withContext(Dispatchers.Main) {
                Toast.makeText(this@MainActivity, "No network. Queued.", Toast.LENGTH_LONG).show()
            }
            app.captureHistoryStore.updateCaptureStatus(captureId, CaptureStatus.QUEUED_NO_NETWORK)
            enqueueOfflineWorker(uri, filename, durationMs, captureId, modelName)
        }
    }

    private fun enqueueOfflineWorker(uri: android.net.Uri, filename: String, durationMs: Long, captureId: String, modelName: String) {
        val workId = OfflineProcessingWorker.enqueue(
            context = this,
            audioUri = uri,
            audioFilename = filename,
            durationSeconds = (durationMs / 1000).toInt(),
            captureId = captureId,
            modelName = modelName
        )
        val app = application as OrgVoiceApplication
        kotlinx.coroutines.GlobalScope.launch {
            app.captureHistoryStore.updateWorkRequestId(captureId, workId.toString())
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isBound) {
            unbindService(connection)
            isBound = false
        }
    }
}
