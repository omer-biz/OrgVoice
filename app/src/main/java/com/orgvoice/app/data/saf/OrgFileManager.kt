package com.orgvoice.app.data.saf

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.documentfile.provider.DocumentFile
import com.orgvoice.app.data.local.SettingsDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.FileOutputStream
import java.io.OutputStreamWriter

class OrgFileManager(
    private val context: Context,
    private val settingsDataStore: SettingsDataStore
) {
    /**
     * Synchronously determines if SAF is configured and accessible.
     * Often needed instantly in the UI.
     */
    fun isConfigured(): Boolean {
        val uriString = runBlocking { settingsDataStore.orgzlyTreeUri.firstOrNull() }
        if (uriString.isNullOrEmpty()) return false
        return try {
            val uri = Uri.parse(uriString)
            DocumentFile.fromTreeUri(context, uri)?.canWrite() == true
        } catch (e: Exception) {
            false
        }
    }

    private suspend fun getRootDirectory(): DocumentFile? = withContext(Dispatchers.IO) {
        val uriString = settingsDataStore.orgzlyTreeUri.firstOrNull() ?: return@withContext null
        try {
            DocumentFile.fromTreeUri(context, Uri.parse(uriString))
        } catch (e: Exception) {
            null
        }
    }

    suspend fun getOrCreateRecordingsDir(): DocumentFile? = withContext(Dispatchers.IO) {
        val root = getRootDirectory() ?: return@withContext null
        root.findFile("recordings") ?: root.createDirectory("recordings")
    }

    suspend fun createAudioFile(filename: String): Pair<Uri, ParcelFileDescriptor>? = withContext(Dispatchers.IO) {
        val recordingsDir = getOrCreateRecordingsDir() ?: return@withContext null
        val audioFile = recordingsDir.createFile("audio/mp4", filename) ?: return@withContext null
        val pfd = context.contentResolver.openFileDescriptor(audioFile.uri, "w") ?: return@withContext null
        Pair(audioFile.uri, pfd)
    }

    suspend fun appendToInbox(orgContent: String, targetFilename: String = "inbox.org") = withContext(Dispatchers.IO) {
        val root = getRootDirectory() ?: throw IllegalStateException("Storage not configured")
        
        var inboxFile = root.findFile(targetFilename)
        if (inboxFile == null) {
            val nameWithoutExt = targetFilename.substringBeforeLast(".")
            inboxFile = root.createFile("application/octet-stream", nameWithoutExt)
        }
        
        if (inboxFile == null) {
            throw IllegalStateException("Could not create or find target file: $targetFilename")
        }

        context.contentResolver.openFileDescriptor(inboxFile.uri, "wa")?.use { pfd ->
            FileOutputStream(pfd.fileDescriptor).use { fos ->
                OutputStreamWriter(fos).use { writer ->
                    writer.append("\n\n")
                    writer.append(orgContent)
                }
            }
        } ?: throw IllegalStateException("Could not open file descriptor for appending")
    }

    suspend fun getAudioFileUri(filename: String): Uri? = withContext(Dispatchers.IO) {
        val recordingsDir = getRootDirectory()?.findFile("recordings") ?: return@withContext null
        recordingsDir.findFile(filename)?.uri
    }
}
