package com.mobicode.agent.chats

import com.mobicode.agent.Msg
import com.mobicode.agent.memory.MemoryUse

/**
 * Storage abstraction (spec §4.5). All calls are blocking: callers run them on a background dispatcher.
 * Implementations: [FileChatRepository] (app-private files). A server-backed implementation can be added later
 * without touching the UI.
 */
interface ChatRepository {
    fun list(includeArchived: Boolean = false): List<ChatMeta>
    fun get(id: String): ChatRecord?
    fun create(meta: ChatMeta): ChatMeta
    fun update(meta: ChatMeta)
    fun delete(id: String)
    fun appendMessage(id: String, msg: Msg, now: Long)
    fun appendMemoryUse(id: String, userIndex: Int, use: MemoryUse)
    fun duplicate(id: String, newId: String, now: Long): ChatMeta?
    fun search(query: String, includeArchived: Boolean = false): List<ChatMeta>

    /** Serialised LLM-level history (Agent.historyJson) so a chat can be continued after restart. */
    fun loadAgentHistory(id: String): String?
    fun saveAgentHistory(id: String, json: String)
}
