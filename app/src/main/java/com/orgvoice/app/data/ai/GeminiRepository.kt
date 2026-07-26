package com.orgvoice.app.data.ai

import com.google.ai.client.generativeai.GenerativeModel
import com.google.ai.client.generativeai.type.content
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class GeminiRepository {

    suspend fun parseAudioToOrg(
        apiKey: String,
        modelName: String,
        audioBytes: ByteArray,
        audioFilename: String,
        durationFormatted: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val systemPrompt = OrgPromptBuilder.buildSystemPrompt()
            val userPrompt = OrgPromptBuilder.buildUserPrompt(audioFilename, durationFormatted)
            
            val generativeModel = GenerativeModel(
                modelName = modelName,
                apiKey = apiKey,
                systemInstruction = content { text(systemPrompt) }
            )

            val promptContent = content {
                blob("audio/mp4", audioBytes)
                text(userPrompt)
            }
            
            val response = generativeModel.generateContent(promptContent)
            val text = response.text ?: ""
            Result.success(stripMarkdownCodeFences(text))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    private fun stripMarkdownCodeFences(text: String): String {
        return text.replace(Regex("^```(?:org)?\\s*\\n", RegexOption.MULTILINE), "")
                   .replace(Regex("\\n```\\s*\$", RegexOption.MULTILINE), "")
                   .trim()
    }
}
