package com.mobicode.agent

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.coroutineContext

/**
 * Agent loop recovered from the bytecode of app-debug.apk (jadx could not decompile `run`; the control flow
 * was rebuilt instruction by instruction, see docs/compatibility.md §3). Behaviour is unchanged.
 */
class Agent {
    companion object {
        const val MAX_STEPS = 40
        const val SYSTEM_PROMPT =
            "You are MobiCode, an autonomous coding agent running inside an Android app.\n" +
            "You work in a workspace folder; every file path is relative to it.\n" +
            "Tools: list_dir, read_file, write_file, edit_file, grep, bash (Android sh with the basic toybox utilities only; no compilers unless the user installed them).\n" +
            "Read a file before editing it, prefer edit_file for small changes, check your results with tools, and keep working until the task is done.\n" +
            "Reply in the language the user writes in. Be concise."
    }

    private val history = JSONArray().apply {
        put(JSONObject().put("role", "system").put("content", SYSTEM_PROMPT))
    }

    fun reset() = rollback(1)

    private fun rollback(size: Int) {
        while (history.length() > size) history.remove(history.length() - 1)
    }

    // ---- ADDITIVE (0.2): lets the chats module persist and restore a conversation ----------------------------

    /** Serialised API-level history (system + user/assistant/tool messages). */
    fun historyJson(): String = history.toString()

    /** Restores a history produced by [historyJson]; falls back to a fresh conversation if it is unusable. */
    fun loadHistory(json: String?) {
        val arr = try { JSONArray(json ?: "") } catch (_: Exception) { null }
        val ok = arr != null && arr.length() > 0 && arr.optJSONObject(0)?.optString("role") == "system"
        rollback(0)
        if (ok) { for (i in 0 until arr!!.length()) history.put(arr.get(i)) }
        else history.put(JSONObject().put("role", "system").put("content", SYSTEM_PROMPT))
    }

    // ---------------------------------------------------------------------------------------------------------

    suspend fun run(llm: Llm, tools: Tools, userText: String, emit: (Msg) -> Unit) {
        history.put(JSONObject().put("role", "user").put("content", userText))
        val safe = history.length()
        try {
            var step = 1
            while (step <= MAX_STEPS) {
                coroutineContext.ensureActive()
                val m = withContext(Dispatchers.IO) { llm.chat(history, tools.schemas) }
                val content = if (m.isNull("content")) "" else m.getString("content")
                // an empty tool_calls array is treated exactly like a missing one (ends the turn)
                val calls = m.optJSONArray("tool_calls")?.takeIf { it.length() > 0 }
                history.put(
                    JSONObject().put("role", "assistant")
                        .put("content", if (content.isEmpty() && calls != null) JSONObject.NULL else content)
                        .also { if (calls != null) it.put("tool_calls", calls) }
                )
                if (content.isNotBlank()) emit(Msg(Kind.ASSISTANT, content))
                if (calls == null) return
                for (i in 0 until calls.length()) {
                    coroutineContext.ensureActive()
                    val call = calls.getJSONObject(i)
                    val fn = call.getJSONObject("function")
                    val name = fn.getString("name")
                    val args = try {
                        JSONObject(fn.optString("arguments").ifBlank { "{}" })
                    } catch (_: Exception) { JSONObject() }
                    emit(Msg(Kind.TOOL, "$name ${args.toString().take(200)}"))
                    val result = withContext(Dispatchers.IO) { tools.run(name, args) }
                    emit(Msg(Kind.TOOL, "→ ${result.take(400)}"))
                    history.put(JSONObject().put("role", "tool").put("tool_call_id", call.getString("id")).put("content", result))
                }
                step++
            }
            emit(Msg(Kind.ERROR, "Достигнут лимит в $MAX_STEPS шагов. Напиши «продолжай», чтобы идти дальше."))
        } catch (e: CancellationException) {
            rollback(safe)
            throw e
        } catch (e: Exception) {
            rollback(safe)
            emit(Msg(Kind.ERROR, e.message ?: e.toString()))
        }
    }
}
