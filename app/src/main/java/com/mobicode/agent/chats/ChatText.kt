package com.mobicode.agent.chats

import com.mobicode.agent.Agent
import com.mobicode.agent.Kind
import com.mobicode.agent.Msg
import org.json.JSONArray
import org.json.JSONObject

/** Pure text helpers: titles, previews, export, history rebuild. */
object ChatText {
    const val DEFAULT_TITLE = "Новый чат"

    fun oneLine(s: String, max: Int): String {
        val t = s.trim().replace(Regex("\\s+"), " ")
        return if (t.length <= max) t else t.take(max - 1).trimEnd() + "…"
    }

    /** Title = first ~40 characters of the first message (spec §4.3, no extra LLM call). */
    fun titleFrom(text: String, max: Int = 40): String =
        oneLine(text, max).ifEmpty { DEFAULT_TITLE }

    fun previewOf(msgs: List<Msg>): String =
        msgs.lastOrNull { it.kind == Kind.USER || it.kind == Kind.ASSISTANT }?.let { oneLine(it.text, 80) } ?: ""

    fun toMarkdown(rec: ChatRecord): String = buildString {
        append("# ").append(rec.meta.title).append("\n\n")
        rec.messages.forEach { m ->
            when (m.kind) {
                Kind.USER -> append("**Вы:**\n\n").append(m.text).append("\n\n")
                Kind.ASSISTANT -> append("**MobiCode:**\n\n").append(m.text).append("\n\n")
                Kind.TOOL -> append("`").append(m.text.replace("\n", " ")).append("`\n\n")
                Kind.ERROR -> append("> ⚠ ").append(m.text).append("\n\n")
            }
        }
    }.trimEnd() + "\n"

    fun toJson(rec: ChatRecord): String = JSONObject()
        .put("chat", rec.meta.toJson())
        .put("messages", JSONArray().also { a -> rec.messages.forEach { a.put(JSONObject().put("kind", it.kind.name).put("text", it.text)) } })
        .toString(2)

    /** Fallback when no agent snapshot exists (e.g. crash): system prompt + user/assistant texts only. */
    fun rebuildHistoryJson(msgs: List<Msg>): String {
        val a = JSONArray().put(JSONObject().put("role", "system").put("content", Agent.SYSTEM_PROMPT))
        msgs.forEach {
            when (it.kind) {
                Kind.USER -> a.put(JSONObject().put("role", "user").put("content", it.text))
                Kind.ASSISTANT -> a.put(JSONObject().put("role", "assistant").put("content", it.text))
                else -> Unit
            }
        }
        return a.toString()
    }
}
