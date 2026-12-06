package com.mobicode.agent.chats

import com.mobicode.agent.Kind
import com.mobicode.agent.Msg
import com.mobicode.agent.memory.MemoryUse

/** Presentation model: the flat `List<Msg>` of the original app grouped into what the UI draws. Pure, no logic of the agent is touched. */
sealed interface UiItem {
    val key: String
    data class User(val index: Int, val text: String) : UiItem { override val key = "u$index" }
    data class Assistant(val index: Int, val text: String, val memory: MemoryUse?) : UiItem { override val key = "a$index" }
    /** `call` is the "name {args}" line, `result` the following "→ …" line (null while the tool is still running). */
    data class Tool(val index: Int, val call: String, val result: String?) : UiItem {
        override val key = "t$index"
        val name: String get() = call.substringBefore(' ').ifEmpty { "tool" }
        val args: String get() = call.substringAfter(' ', "")
        /** One-line summary for the collapsed card: the command / path / pattern, else the raw args. */
        val preview: String get() = toolPreview(args)
    }
    data class Error(val index: Int, val text: String) : UiItem { override val key = "e$index" }
}

fun buildUiItems(msgs: List<Msg>, memoryUses: Map<Int, MemoryUse> = emptyMap()): List<UiItem> {
    val out = ArrayList<UiItem>()
    var pendingUse: MemoryUse? = null
    var i = 0
    while (i < msgs.size) {
        val m = msgs[i]
        when (m.kind) {
            Kind.USER -> { out.add(UiItem.User(i, m.text)); pendingUse = memoryUses[i] }
            Kind.ASSISTANT -> { out.add(UiItem.Assistant(i, m.text, pendingUse)); pendingUse = null }
            Kind.ERROR -> out.add(UiItem.Error(i, m.text))
            Kind.TOOL -> {
                if (m.text.startsWith("→")) out.add(UiItem.Tool(i, "", m.text.removePrefix("→").trim()))
                else {
                    val next = msgs.getOrNull(i + 1)
                    if (next != null && next.kind == Kind.TOOL && next.text.startsWith("→")) {
                        out.add(UiItem.Tool(i, m.text, next.text.removePrefix("→").trim())); i++
                    } else out.add(UiItem.Tool(i, m.text, null))
                }
            }
        }
        i++
    }
    return out
}

/** args is the (possibly truncated at 200 chars) JSON the agent printed; never throws. */
fun toolPreview(args: String): String {
    val o = try { org.json.JSONObject(args) } catch (_: Exception) { null }
    val v = listOf("command", "path", "pattern").firstNotNullOfOrNull { k -> o?.optString(k, "")?.takeIf { it.isNotEmpty() } }
    return ChatText.oneLine(v ?: args, 120)
}
