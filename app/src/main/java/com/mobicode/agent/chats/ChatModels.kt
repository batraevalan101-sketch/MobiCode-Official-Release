package com.mobicode.agent.chats

import com.mobicode.agent.Msg
import com.mobicode.agent.memory.MemoryUse
import org.json.JSONObject

/** Chat header as stored in index.json (table `chats` in the spec). */
data class ChatMeta(
    val id: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val lastMessageAt: Long,
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val model: String = "",
    /** chats.metadata.memory_enabled: null = default (use memory when the global switch is on). */
    val memoryEnabled: Boolean? = null,
    val messageCount: Int = 0,
    val preview: String = "",
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("title", title).put("createdAt", createdAt).put("updatedAt", updatedAt)
        .put("lastMessageAt", lastMessageAt).put("pinned", pinned).put("archived", archived)
        .put("model", model).put("messageCount", messageCount).put("preview", preview)
        .also { if (memoryEnabled != null) it.put("memoryEnabled", memoryEnabled) }

    companion object {
        fun fromJson(o: JSONObject) = ChatMeta(
            id = o.getString("id"),
            title = o.optString("title", ""),
            createdAt = o.optLong("createdAt"),
            updatedAt = o.optLong("updatedAt"),
            lastMessageAt = o.optLong("lastMessageAt"),
            pinned = o.optBoolean("pinned"),
            archived = o.optBoolean("archived"),
            model = o.optString("model", ""),
            memoryEnabled = if (o.has("memoryEnabled")) o.getBoolean("memoryEnabled") else null,
            messageCount = o.optInt("messageCount"),
            preview = o.optString("preview", ""),
        )
    }
}

/** A chat with its UI messages. `memoryUses` is keyed by the index of the USER message that triggered the request. */
data class ChatRecord(
    val meta: ChatMeta,
    val messages: List<Msg>,
    val memoryUses: Map<Int, MemoryUse> = emptyMap(),
)
