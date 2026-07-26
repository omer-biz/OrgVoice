package com.orgvoice.app.data.ai

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

object OrgPromptBuilder {

    fun buildSystemPrompt(): String {
        return """
            You are an expert Org-mode data parser. Your only job is to convert raw voice transcripts into a single valid Org-mode node.
            RULES:
            1. Always start with a first-level TODO header: "* TODO <Actionable Title>"
            2. Extract categories, projects, or contexts and append them as tags at the end of the header (e.g., :Work: :Phone:).
            3. If the user mentions a date, time, or scheduling (e.g., "schedule a meeting tomorrow at 3pm", "due next Friday"), calculate the exact future date based on today's timestamp and output standard Org scheduling syntax on the second line:
               SCHEDULED: <YYYY-MM-DD Day HH:MM>
               or DEADLINE: <YYYY-MM-DD Day>
            4. Below the scheduling line (or header if unscheduled), insert the audio file link provided in the user prompt.
            5. Any extra spoken context or descriptions go in the body text below the link.
            6. Output ONLY raw Org syntax. No markdown code fences, no pleasantries.
        """.trimIndent()
    }

    fun buildUserPrompt(audioFilename: String, durationFormatted: String): String {
        val now = LocalDateTime.now()
        val dayOfWeek = now.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
        val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
        val timeFormatter = DateTimeFormatter.ofPattern("hh:mm a")
        
        val dateStr = now.format(dateFormatter)
        val timeStr = now.format(timeFormatter)

        return """
            Today is $dayOfWeek, $dateStr. Current time: $timeStr.
            Audio file link to include: [[file:recordings/$audioFilename][🎙️ Voice Note ($durationFormatted)]]

            Please transcribe the attached audio and parse it into a valid Org-mode node following your rules.
        """.trimIndent()
    }

    fun extractTitleFromOrgContent(orgContent: String): String {
        val firstLine = orgContent.lines().firstOrNull { it.trimStart().startsWith("* ") } ?: return "New Voice Note"
        
        var title = firstLine.trimStart().removePrefix("*").trim()
        if (title.startsWith("TODO ")) title = title.removePrefix("TODO").trim()
        if (title.startsWith("DONE ")) title = title.removePrefix("DONE").trim()
        
        // Remove trailing tags like :Work:Phone:
        title = title.replace(Regex("(:[a-zA-Z0-9_@]+)+:$"), "").trim()
        
        return title.ifEmpty { "New Voice Note" }
    }
}
