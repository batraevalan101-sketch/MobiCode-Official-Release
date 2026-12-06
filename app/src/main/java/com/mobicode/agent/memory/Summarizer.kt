package com.mobicode.agent.memory

import com.mobicode.agent.Kind
import com.mobicode.agent.Llm
import com.mobicode.agent.Msg
import com.mobicode.agent.chats.ChatText
import org.json.JSONArray
import org.json.JSONObject

/** Turns a finished conversation into a short memory summary. null = nothing worth remembering. */
interface Summarizer {
    fun summarize(title: String, messages: List<Msg>): String?
}

/** Default, offline, deterministic: topic (first request) + outcome (last answer) + touched files. */
object HeuristicSummarizer : Summarizer {
    private val pathRe = Regex("\"path\"\\s*:\\s*\"([^\"]+)\"")

    override fun summarize(title: String, messages: List<Msg>): String? {
        val firstUser = messages.firstOrNull { it.kind == Kind.USER }?.text ?: return null
        val lastAssistant = messages.lastOrNull { it.kind == Kind.ASSISTANT }?.text
        val files = messages.asSequence()
            .filter { it.kind == Kind.TOOL && (it.text.startsWith("write_file ") || it.text.startsWith("edit_file ")) }
            .mapNotNull { pathRe.find(it.text)?.groupValues?.get(1) }
            .distinct().take(5).toList()
        return buildString {
            append("Тема: ").append(ChatText.oneLine(firstUser, 140)).append('.')
            if (lastAssistant != null) append(" Итог: ").append(ChatText.oneLine(lastAssistant, 200)).append('.')
            if (files.isNotEmpty()) append(" Файлы: ").append(files.joinToString(", ")).append('.')
        }
    }
}

/**
 * Optional (flag "memory_llm_summaries", off by default): asks the configured model for a 2–3 sentence summary.
 * Any failure falls back to [HeuristicSummarizer], so memory never blocks the chat.
 */
class LlmSummarizer(private val llm: Llm, private val fallback: Summarizer = HeuristicSummarizer) : Summarizer {
    override fun summarize(title: String, messages: List<Msg>): String? {
        val transcript = messages.filter { it.kind == Kind.USER || it.kind == Kind.ASSISTANT }
            .joinToString("\n") { (if (it.kind == Kind.USER) "User: " else "Assistant: ") + it.text }
            .take(6000)
        if (transcript.isBlank()) return null
        return try {
            val req = JSONArray()
                .put(JSONObject().put("role", "system").put("content",
                    "Summarize the conversation as durable facts about the user's project and preferences in 2-3 short sentences " +
                    "(max 300 characters), in the user's language. Output only the summary."))
                .put(JSONObject().put("role", "user").put("content", transcript))
            llm.complete(req).trim().take(400).ifBlank { fallback.summarize(title, messages) }
        } catch (_: Exception) { fallback.summarize(title, messages) }
    }
}
