package com.mobicode.agent

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mobicode.agent.chats.ChatMeta
import com.mobicode.agent.chats.ChatRepository
import com.mobicode.agent.chats.ChatText
import com.mobicode.agent.chats.FileChatRepository
import com.mobicode.agent.features.AndroidSettingsStore
import com.mobicode.agent.features.Features
import com.mobicode.agent.memory.FileMemoryStore
import com.mobicode.agent.memory.HeuristicSummarizer
import com.mobicode.agent.memory.LlmSummarizer
import com.mobicode.agent.memory.MemoryEntry
import com.mobicode.agent.memory.MemoryPrompt
import com.mobicode.agent.memory.MemoryService
import com.mobicode.agent.memory.MemoryUse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors

/**
 * Public surface of 0.1 is unchanged: prefs, msgs, busy, defaultWorkspace, send(), stop(), newChat().
 *
 * Everything below the "0.2 additive layer" marker is new. With FEATURE_CHATS off none of it runs and the class
 * behaves like the original (send/stop/newChat bodies take the original path). See docs/compatibility.md.
 */
class ChatVM(app: Application) : AndroidViewModel(app) {
    val prefs = Prefs(app)
    val msgs = mutableStateListOf<Msg>()
    var busy by mutableStateOf(false)
        private set
    val defaultWorkspace: String = (app.getExternalFilesDir(null) ?: app.filesDir).resolve("workspace").path

    private var agent = Agent()          // `val` in 0.1; a new instance per chat so a stale run can never touch another chat's history
    private var job: Job? = null

    // ===================================== 0.2 additive layer =====================================

    val features = Features(
        AndroidSettingsStore(app.getSharedPreferences("mobicode_features", 0)),
        BuildConfig.FEATURE_CHATS, BuildConfig.FEATURE_MEMORY,
    )

    // One thread for all file access: keeps appends ordered and keeps disk I/O off the main thread.
    private val io = Executors.newSingleThreadExecutor { Thread(it, "mobicode-store").apply { isDaemon = true } }
    private val ioDispatcher = io.asCoroutineDispatcher()
    private val repo: ChatRepository = FileChatRepository(File(app.filesDir, "chats"))
    private val memory = MemoryService(FileMemoryStore(File(app.filesDir, "memory/memory.json")))

    var chatsOn by mutableStateOf(features.chats); private set
    var memoryModuleOn by mutableStateOf(features.memoryModule); private set
    var memoryOn by mutableStateOf(features.memoryEnabled); private set
    var memoryLlm by mutableStateOf(features.memoryLlmSummaries); private set
    var themeMode by mutableStateOf(features.theme); private set

    var chatList by mutableStateOf<List<ChatMeta>>(emptyList()); private set
    var chatListLoading by mutableStateOf(features.chats); private set
    var activeChatId by mutableStateOf<String?>(null); private set
    val activeMeta: ChatMeta? get() = chatList.firstOrNull { it.id == activeChatId }

    val memoryUses = mutableStateMapOf<Int, MemoryUse>()
    var memoryEntries by mutableStateOf<List<MemoryEntry>>(emptyList()); private set
    var memoryStats by mutableStateOf(0 to 0); private set          // (chats, ~tokens) that would be injected now
    var skipMemoryOnce by mutableStateOf(false)

    /** One-line messages for the snackbar host. */
    val events = MutableSharedFlow<String>(extraBufferCapacity = 8)

    /** True when memory would be mixed into the next request of the active chat. */
    val memoryActive: Boolean
        get() = chatsOn && memoryOn && activeMeta?.memoryEnabled != false && !skipMemoryOnce

    private var generation = 0          // bumped whenever the visible chat changes; stale runs check it before touching the UI
    private var persistedCount = 0      // how many entries of `msgs` are already stored for the active chat

    init {
        if (features.chats) {
            viewModelScope.launch {
                chatList = withContext(ioDispatcher) { repo.list() }
                chatListLoading = false
                features.lastChatId?.let { id -> if (chatList.any { it.id == id }) openChat(id) }
                if (features.memoryModule) refreshMemory()
            }
        }
    }

    private fun newId() = UUID.randomUUID().toString().replace("-", "").take(16)

    private fun toast(text: String) { events.tryEmit(text) }

    // ---------------------------------------- send / stop / newChat ----------------------------------------

    fun send(text: String) {
        val t = text.trim()
        if (busy) return
        if (t.isEmpty()) return
        if (prefs.apiKey.isBlank() || prefs.model.isBlank()) {
            msgs.add(Msg(Kind.ERROR, "Укажи API-ключ и модель в настройках."))
            return
        }
        msgs.add(Msg(Kind.USER, t))
        busy = true
        var workspace = prefs.workspace
        if (workspace.isBlank()) workspace = defaultWorkspace
        val ws = File(workspace)

        // --- additive: chat bookkeeping + memory block (both null/no-ops when the modules are off)
        val gen = generation
        val ranAgent = agent
        val chatId = beginTurn(t, msgs.size - 1)
        val memoryPrompt: MemoryPrompt? = if (chatId != null) prepareMemory(chatId, msgs.size - 1) else null
        skipMemoryOnce = false

        job = viewModelScope.launch {
            try {
                try {
                    val llm = Llm(prefs.baseUrl, prefs.apiKey, prefs.model)
                    if (memoryPrompt != null) llm.messageTransform = { src -> withMemoryBlock(src, memoryPrompt.block) }
                    ranAgent.run(llm, Tools(ws), t) { record(chatId, gen, it) }
                    if (gen == generation) busy = false
                } catch (e: CancellationException) {
                    record(chatId, gen, Msg(Kind.ERROR, "Остановлено."))
                    throw e
                }
            } catch (th: Throwable) {
                if (gen == generation) busy = false
                throw th
            } finally {
                endTurn(chatId, ranAgent)
            }
        }
    }

    fun stop() { job?.cancel() }

    fun newChat() {
        job?.cancel()
        if (features.chats) resetSession() else agent.reset()      // 0.1 path when the module is off
        msgs.clear()
    }

    /** Detaches the UI from the current chat: fresh Agent (a stale run keeps its own), no active chat. */
    private fun resetSession() {
        generation++
        agent = Agent()
        busy = false
        persistedCount = 0
        activeChatId = null
        features.lastChatId = null
        memoryUses.clear()
        skipMemoryOnce = false
    }

    // ---------------------------------------- persistence of a turn ----------------------------------------

    /** Creates the chat on first use, stores everything in `msgs` that is not stored yet (including the new USER message). */
    private fun beginTurn(text: String, userIndex: Int): String? {
        if (!features.chats) return null
        var id = activeChatId
        if (id == null) {
            val now = System.currentTimeMillis()
            val meta = ChatMeta(newId(), ChatText.titleFrom(text), now, now, now, model = prefs.model)
            id = meta.id
            activeChatId = id
            features.lastChatId = id
            chatList = listOf(meta) + chatList
            io.execute { repo.create(meta) }
        }
        for (i in persistedCount..userIndex) enqueueAppend(id, msgs[i])
        persistedCount = userIndex + 1
        return id
    }

    private fun enqueueAppend(chatId: String, m: Msg) {
        val now = System.currentTimeMillis()
        io.execute { try { repo.appendMessage(chatId, m, now) } catch (_: Exception) { /* chat deleted meanwhile */ } }
    }

    /** Emit callback of the agent: UI first (exactly as in 0.1), storage second. A stale run never writes into another chat's UI. */
    private fun record(chatId: String?, gen: Int, m: Msg) {
        if (gen == generation) { msgs.add(m); if (chatId != null) persistedCount++ }
        if (chatId != null) enqueueAppend(chatId, m)
    }

    private fun endTurn(chatId: String?, ran: Agent) {
        if (chatId == null) return
        val snapshot = ran.historyJson()
        io.execute { try { repo.saveAgentHistory(chatId, snapshot) } catch (_: Exception) {} }
        viewModelScope.launch {
            chatList = withContext(ioDispatcher) { repo.list() }
            if (features.memoryModule && features.memoryEnabled) {
                val rec = withContext(ioDispatcher) { repo.get(chatId) }
                if (rec != null) {
                    // LLM summaries may take seconds: never on the storage thread
                    withContext(Dispatchers.IO) {
                        memory.useSummarizer(
                            if (features.memoryLlmSummaries && prefs.apiKey.isNotBlank())
                                LlmSummarizer(Llm(prefs.baseUrl, prefs.apiKey, prefs.model)) else HeuristicSummarizer)
                        memory.summarize(rec)
                    }
                    refreshMemory()
                }
            }
        }
    }

    // ---------------------------------------- memory ----------------------------------------

    private fun prepareMemory(chatId: String, userIndex: Int): MemoryPrompt? {
        if (!(features.memoryModule && features.memoryEnabled) || skipMemoryOnce) return null
        if (activeMeta?.memoryEnabled == false) return null
        val p = memory.prepare(chatId) ?: return null
        memoryUses[userIndex] = p.use
        io.execute { try { repo.appendMemoryUse(chatId, userIndex, p.use) } catch (_: Exception) {} }
        return p
    }

    /** Appends the block to a *copy* of the first (system) message; the stored history is never modified. */
    private fun withMemoryBlock(src: org.json.JSONArray, block: String): org.json.JSONArray {
        val copy = org.json.JSONArray(src.toString())
        val sys = copy.optJSONObject(0)
        if (sys != null && sys.optString("role") == "system") sys.put("content", sys.optString("content") + "\n\n" + block)
        return copy
    }

    suspend fun refreshMemory() {
        val (entries, stats) = withContext(ioDispatcher) { memory.entries() to memory.stats(activeChatId) }
        memoryEntries = entries
        memoryStats = stats
    }

    fun setMemoryEnabled(on: Boolean) {
        features.memoryEnabled = on; memoryOn = features.memoryEnabled
        viewModelScope.launch { refreshMemory() }
    }
    fun consentToMemory() { features.memoryConsented = true }
    val memoryConsented: Boolean get() = features.memoryConsented

    fun updateMemoryLlm(on: Boolean) { features.memoryLlmSummaries = on; memoryLlm = on }

    fun setChatMemory(id: String, on: Boolean) = updateMeta(id) { it.copy(memoryEnabled = if (on) null else false) }

    fun setSourceEnabled(chatId: String, on: Boolean) = memoryOp { memory.setEnabled(chatId, on) }
    fun editSource(chatId: String, text: String) = memoryOp { memory.updateSummary(chatId, text) }
    fun removeSource(chatId: String) = memoryOp { memory.remove(chatId) }
    fun clearMemory() { memoryOp { memory.clear() }; toast("Память очищена") }

    /** Builds summaries for chats that already exist (used right after the first opt-in). */
    fun rebuildMemory() {
        viewModelScope.launch {
            val n = withContext(Dispatchers.IO) {
                memory.useSummarizer(HeuristicSummarizer)
                repo.list(includeArchived = true).count { m -> repo.get(m.id)?.let { memory.summarize(it) } != null }
            }
            refreshMemory(); toast("Добавлено в память: $n")
        }
    }

    fun exportMemory(): String = memory.exportJson()

    private fun memoryOp(block: () -> Unit) {
        viewModelScope.launch { withContext(ioDispatcher) { block() }; refreshMemory() }
    }

    // ---------------------------------------- chat list actions ----------------------------------------

    fun openChat(id: String) {
        if (!features.chats || id == activeChatId) return
        job?.cancel()
        val gen = ++generation
        busy = false
        viewModelScope.launch {
            val loaded = withContext(ioDispatcher) { repo.get(id)?.let { it to repo.loadAgentHistory(id) } }
            if (gen != generation) return@launch             // the user already moved on
            if (loaded == null) { toast("Чат не найден"); chatList = withContext(ioDispatcher) { repo.list() }; return@launch }
            val (rec, hist) = loaded
            msgs.clear(); msgs.addAll(rec.messages)
            memoryUses.clear(); memoryUses.putAll(rec.memoryUses)
            persistedCount = rec.messages.size
            agent = Agent().also { it.loadHistory(hist ?: ChatText.rebuildHistoryJson(rec.messages)) }
            activeChatId = id
            features.lastChatId = id
            skipMemoryOnce = false
            refreshMemory()
        }
    }

    private fun updateMeta(id: String, change: (ChatMeta) -> ChatMeta) {
        val cur = chatList.firstOrNull { it.id == id } ?: return
        val next = change(cur)
        chatList = chatList.map { if (it.id == id) next else it }
        io.execute { try { repo.update(next) } catch (_: Exception) {} }
        if (id == activeChatId) viewModelScope.launch { refreshMemory() }
    }

    fun renameChat(id: String, title: String) {
        val t = ChatText.oneLine(title, 80)
        if (t.isNotEmpty()) updateMeta(id) { it.copy(title = t) }
    }
    fun pinChat(id: String, pinned: Boolean) = updateMeta(id) { it.copy(pinned = pinned) }
    fun archiveChat(id: String) { updateMeta(id) { it.copy(archived = true) }; chatList = chatList.filterNot { it.id == id }; if (id == activeChatId) newChat() }

    fun deleteChat(id: String) {
        if (id == activeChatId) newChat()
        chatList = chatList.filterNot { it.id == id }
        viewModelScope.launch {
            withContext(ioDispatcher) { repo.delete(id); memory.remove(id) }
            refreshMemory(); toast("Чат удалён")
        }
    }

    fun duplicateChat(id: String) {
        viewModelScope.launch {
            val copy = withContext(ioDispatcher) { repo.duplicate(id, newId(), System.currentTimeMillis()) }
            chatList = withContext(ioDispatcher) { repo.list() }
            if (copy != null) toast("Создана копия")
        }
    }

    /** format: "md" | "json". Returns null if the chat vanished. */
    suspend fun exportChat(id: String, format: String): String? = withContext(ioDispatcher) {
        repo.get(id)?.let { if (format == "json") ChatText.toJson(it) else ChatText.toMarkdown(it) }
    }

    suspend fun searchChats(query: String): List<ChatMeta> = withContext(ioDispatcher) { repo.search(query) }

    // ---------------------------------------- module switches / theme ----------------------------------------

    fun setChatsEnabled(on: Boolean) {
        features.chats = on; chatsOn = features.chats
        if (!on) { job?.cancel(); resetSession(); msgs.clear() } else viewModelScope.launch { chatList = withContext(ioDispatcher) { repo.list() }; chatListLoading = false }
    }
    fun setMemoryModule(on: Boolean) { features.memoryModule = on; memoryModuleOn = features.memoryModule; memoryOn = features.memoryEnabled }
    fun setTheme(mode: String) { features.theme = mode; themeMode = mode }
}
