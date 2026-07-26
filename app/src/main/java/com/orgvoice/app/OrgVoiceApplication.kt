package com.orgvoice.app

import android.app.Application
import com.orgvoice.app.audio.AudioPlayerManager
import com.orgvoice.app.data.local.CaptureHistoryStore
import com.orgvoice.app.data.local.SecureKeyStore
import com.orgvoice.app.data.local.SettingsDataStore
import com.orgvoice.app.data.saf.OrgFileManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class OrgVoiceApplication : Application() {

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    val settingsDataStore by lazy { SettingsDataStore(this) }
    val secureKeyStore by lazy { SecureKeyStore(this) }
    val captureHistoryStore by lazy { CaptureHistoryStore(this) }
    val orgFileManager by lazy { OrgFileManager(this, settingsDataStore) }
    val audioPlayerManager by lazy { AudioPlayerManager(this, applicationScope) }

    override fun onCreate() {
        super.onCreate()
    }

    override fun onTerminate() {
        audioPlayerManager.release()
        super.onTerminate()
    }
}
