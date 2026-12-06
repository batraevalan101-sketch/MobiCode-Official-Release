package com.mobicode.agent.memory

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Table `chat_memory` of the spec. Local only (app-private file); nothing here ever leaves the device except through the LLM prompt block. */
interface MemoryStore {
    fun load(): List<MemoryEntry>
    fun save(entries: List<MemoryEntry>)
}

class FileMemoryStore(private val file: File) : MemoryStore {
    @Synchronized override fun load(): List<MemoryEntry> {
        if (!file.isFile) return emptyList()
        return try {
            val a = JSONArray(file.readText())
            List(a.length()) { i ->
                val o = a.getJSONObject(i)
                MemoryEntry(o.getString("chatId"), o.optString("title"), o.optString("summary"),
                    o.optLong("updatedAt"), o.optBoolean("enabled", true))
            }
        } catch (_: Exception) { emptyList() }
    }

    @Synchronized override fun save(entries: List<MemoryEntry>) {
        file.parentFile?.mkdirs()
        val a = JSONArray()
        entries.forEach {
            a.put(JSONObject().put("chatId", it.chatId).put("title", it.title).put("summary", it.summary)
                .put("updatedAt", it.updatedAt).put("enabled", it.enabled))
        }
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(a.toString())
        if (!tmp.renameTo(file)) { file.writeText(a.toString()); tmp.delete() }
    }
}

/** In-memory store for tests. */
class InMemoryMemoryStore(initial: List<MemoryEntry> = emptyList()) : MemoryStore {
    private var data = initial
    override fun load() = data
    override fun save(entries: List<MemoryEntry>) { data = entries }
}
