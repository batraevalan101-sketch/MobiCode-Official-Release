package com.mobicode.agent.chats

import com.mobicode.agent.Kind
import com.mobicode.agent.Msg
import com.mobicode.agent.memory.MemoryUse
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Layout (all inside [dir]):
 *   index.json        – array of ChatMeta, newest first is NOT assumed (sorted on read)
 *   <id>.jsonl        – one JSON object per line: {"k":"USER","t":"…"} or {"mem":{…}}   (append-only)
 *   <id>.agent.json   – Agent.historyJson() snapshot
 * Index and snapshots are written atomically (tmp file + rename). A corrupt index is rebuilt from *.jsonl.
 */
class FileChatRepository(private val dir: File) : ChatRepository {
    private val lock = Any()
    private var cache: MutableMap<String, ChatMeta>? = null

    init { dir.mkdirs() }

    private fun msgFile(id: String) = File(dir, "$id.jsonl")
    private fun agentFile(id: String) = File(dir, "$id.agent.json")
    private fun indexFile() = File(dir, "index.json")

    private fun index(): MutableMap<String, ChatMeta> {
        cache?.let { return it }
        val m = LinkedHashMap<String, ChatMeta>()
        val f = indexFile()
        if (f.isFile) {
            try {
                val a = JSONArray(f.readText())
                for (i in 0 until a.length()) ChatMeta.fromJson(a.getJSONObject(i)).let { m[it.id] = it }
            } catch (_: Exception) { m.clear(); rebuild(m) }
        } else if (dir.listFiles { x -> x.name.endsWith(".jsonl") }?.isNotEmpty() == true) rebuild(m)
        cache = m
        return m
    }

    private fun rebuild(m: MutableMap<String, ChatMeta>) {
        dir.listFiles { x -> x.name.endsWith(".jsonl") }.orEmpty().forEach { f ->
            val id = f.name.removeSuffix(".jsonl")
            val msgs = readLines(f).first
            val first = msgs.firstOrNull { it.kind == Kind.USER }?.text.orEmpty()
            val t = f.lastModified()
            m[id] = ChatMeta(id, ChatText.titleFrom(first), t, t, t, messageCount = msgs.size,
                preview = ChatText.previewOf(msgs))
        }
        writeIndex(m)
    }

    private fun writeIndex(m: Map<String, ChatMeta>) {
        val a = JSONArray(); m.values.forEach { a.put(it.toJson()) }
        atomicWrite(indexFile(), a.toString())
    }

    private fun atomicWrite(f: File, text: String) {
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(f)) { f.writeText(text); tmp.delete() }
    }

    private fun readLines(f: File): Pair<List<Msg>, Map<Int, MemoryUse>> {
        val msgs = ArrayList<Msg>(); val uses = HashMap<Int, MemoryUse>()
        if (!f.isFile) return msgs to uses
        f.forEachLine { line ->
            if (line.isBlank()) return@forEachLine
            try {
                val o = JSONObject(line)
                if (o.has("mem")) {
                    val u = o.getJSONObject("mem"); val ts = u.optJSONArray("titles") ?: JSONArray()
                    uses[u.getInt("u")] = MemoryUse(u.optInt("n"), List(ts.length()) { ts.getString(it) }, u.optInt("tok"))
                } else msgs.add(Msg(Kind.valueOf(o.getString("k")), o.getString("t")))
            } catch (_: Exception) { /* a torn last line after a crash is skipped */ }
        }
        return msgs to uses
    }

    override fun list(includeArchived: Boolean): List<ChatMeta> = synchronized(lock) {
        index().values.filter { includeArchived || !it.archived }.sortedByDescending { it.updatedAt }
    }

    override fun get(id: String): ChatRecord? = synchronized(lock) {
        val meta = index()[id] ?: return null
        val (msgs, uses) = readLines(msgFile(id))
        ChatRecord(meta, msgs, uses)
    }

    override fun create(meta: ChatMeta): ChatMeta = synchronized(lock) {
        index()[meta.id] = meta; writeIndex(index()); meta
    }

    override fun update(meta: ChatMeta) = synchronized(lock) {
        if (index().containsKey(meta.id)) { index()[meta.id] = meta; writeIndex(index()) }
    }

    override fun delete(id: String) = synchronized(lock) {
        index().remove(id); writeIndex(index())
        msgFile(id).delete(); agentFile(id).delete()
        Unit
    }

    override fun appendMessage(id: String, msg: Msg, now: Long) = synchronized(lock) {
        val meta = index()[id] ?: throw IllegalArgumentException("Unknown chat $id")
        msgFile(id).appendText(JSONObject().put("k", msg.kind.name).put("t", msg.text).toString() + "\n")
        val preview = if (msg.kind == Kind.USER || msg.kind == Kind.ASSISTANT) ChatText.oneLine(msg.text, 80) else meta.preview
        index()[id] = meta.copy(updatedAt = now, lastMessageAt = now, messageCount = meta.messageCount + 1, preview = preview)
        writeIndex(index())
    }

    override fun appendMemoryUse(id: String, userIndex: Int, use: MemoryUse) = synchronized(lock) {
        if (!index().containsKey(id)) throw IllegalArgumentException("Unknown chat $id")
        val o = JSONObject().put("u", userIndex).put("n", use.count).put("titles", JSONArray(use.titles)).put("tok", use.approxTokens)
        msgFile(id).appendText(JSONObject().put("mem", o).toString() + "\n")
    }

    override fun duplicate(id: String, newId: String, now: Long): ChatMeta? = synchronized(lock) {
        val src = index()[id] ?: return null
        if (msgFile(id).isFile) msgFile(id).copyTo(msgFile(newId), overwrite = true)
        if (agentFile(id).isFile) agentFile(id).copyTo(agentFile(newId), overwrite = true)
        val copy = src.copy(id = newId, title = src.title + " (копия)", createdAt = now, updatedAt = now, pinned = false)
        index()[newId] = copy; writeIndex(index()); copy
    }

    override fun search(query: String, includeArchived: Boolean): List<ChatMeta> = synchronized(lock) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return list(includeArchived)
        index().values.filter { includeArchived || !it.archived }.filter { m ->
            m.title.lowercase().contains(q) || readLines(msgFile(m.id)).first.any { it.text.lowercase().contains(q) }
        }.sortedByDescending { it.updatedAt }
    }

    override fun loadAgentHistory(id: String): String? = synchronized(lock) {
        agentFile(id).takeIf { it.isFile }?.readText()
    }

    override fun saveAgentHistory(id: String, json: String) = synchronized(lock) {
        if (index().containsKey(id)) atomicWrite(agentFile(id), json)
    }
}
