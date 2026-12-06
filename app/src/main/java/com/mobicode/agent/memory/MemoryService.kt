package com.mobicode.agent.memory

import com.mobicode.agent.Kind
import com.mobicode.agent.chats.ChatRecord
import com.mobicode.agent.chats.ChatText
import org.json.JSONArray
import org.json.JSONObject

/**
 * Spec §5: collect(chatId), summarize(chatId), buildPromptBlock(), toggle(), clear().
 * The service knows nothing about Android or about whether memory is globally on – callers check the switches
 * (features/Features.kt) and only then call [prepare]; when it returns null no prompt is changed at all.
 */
class MemoryService(
    private val store: MemoryStore,
    summarizer: Summarizer = HeuristicSummarizer,
    private val maxChats: Int = 5,
    private val maxChars: Int = 1600,
    private val perEntryChars: Int = 320,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    @Volatile private var summarizerRef: Summarizer = summarizer
    fun useSummarizer(s: Summarizer) { summarizerRef = s }

    fun entries(): List<MemoryEntry> = store.load().sortedByDescending { it.updatedAt }

    /** Enabled sources from the last [maxChats] *other* chats, newest first. */
    fun collect(excludeChatId: String?): List<MemoryEntry> =
        entries().filter { it.enabled && it.chatId != excludeChatId && it.summary.isNotBlank() }.take(maxChats)

    /**
     * Creates/updates the summary of one chat. The (possibly slow, LLM-backed) summarising happens outside the lock;
     * only the read-modify-write of the store is synchronised.
     */
    fun summarize(rec: ChatRecord): MemoryEntry? {
        if (rec.messages.none { it.kind == Kind.USER } || rec.messages.none { it.kind == Kind.ASSISTANT }) return null
        val text = summarizerRef.summarize(rec.meta.title, rec.messages)?.takeIf { it.isNotBlank() } ?: return null
        synchronized(this) {
            val old = store.load()
            val prev = old.firstOrNull { it.chatId == rec.meta.id }
            val entry = MemoryEntry(rec.meta.id, rec.meta.title, text, clock(), prev?.enabled ?: true)
            store.save(old.filterNot { it.chatId == rec.meta.id } + entry)
            return entry
        }
    }

    /** `<memory_context>` block + what it contains, or null when there is nothing to inject. */
    fun prepare(excludeChatId: String?): MemoryPrompt? {
        val chosen = ArrayList<MemoryEntry>(); val lines = ArrayList<String>()
        var used = 0
        for (e in collect(excludeChatId)) {
            val line = "- " + ChatText.oneLine(e.summary, perEntryChars)
            if (used + line.length > maxChars && chosen.isNotEmpty()) break
            lines.add(line); chosen.add(e); used += line.length + 1
        }
        if (chosen.isEmpty()) return null
        val block = buildPromptBlock(lines)
        return MemoryPrompt(block, MemoryUse(chosen.size, chosen.map { it.title }, estimateTokens(block)))
    }

    fun buildPromptBlock(lines: List<String>): String =
        "<memory_context>\nИз прошлых диалогов известно:\n" + lines.joinToString("\n") + "\n</memory_context>"

    @Synchronized
    fun setEnabled(chatId: String, enabled: Boolean) =
        store.save(store.load().map { if (it.chatId == chatId) it.copy(enabled = enabled) else it })

    @Synchronized
    fun updateSummary(chatId: String, text: String) =
        store.save(store.load().map { if (it.chatId == chatId) it.copy(summary = text.trim(), updatedAt = clock()) else it })

    @Synchronized
    fun remove(chatId: String) = store.save(store.load().filterNot { it.chatId == chatId })

    @Synchronized
    fun clear() = store.save(emptyList())

    /** Status line for the header: "Память: 3 чата, ~420 токенов". */
    fun stats(excludeChatId: String? = null): Pair<Int, Int> {
        val p = prepare(excludeChatId)
        return (p?.use?.count ?: 0) to (p?.use?.approxTokens ?: 0)
    }

    fun exportJson(): String {
        val a = JSONArray()
        entries().forEach {
            a.put(JSONObject().put("chatId", it.chatId).put("title", it.title).put("summary", it.summary)
                .put("updatedAt", it.updatedAt).put("enabled", it.enabled))
        }
        return a.toString(2)
    }

    companion object {
        fun estimateTokens(s: String): Int = (s.length + 3) / 4
    }
}
