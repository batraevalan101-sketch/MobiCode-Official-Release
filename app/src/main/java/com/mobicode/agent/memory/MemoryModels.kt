package com.mobicode.agent.memory

/** One remembered conversation: a short summary that may be injected into new prompts. */
data class MemoryEntry(
    val chatId: String,
    val title: String,
    val summary: String,
    val updatedAt: Long,
    val enabled: Boolean = true,
)

/** What was actually mixed into a request (shown as the badge under the assistant message). */
data class MemoryUse(val count: Int, val titles: List<String>, val approxTokens: Int)

data class MemoryPrompt(val block: String, val use: MemoryUse)
