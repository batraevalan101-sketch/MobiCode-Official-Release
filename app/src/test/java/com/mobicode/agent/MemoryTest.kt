package com.mobicode.agent

import com.mobicode.agent.chats.ChatMeta
import com.mobicode.agent.chats.ChatRecord
import com.mobicode.agent.features.Features
import com.mobicode.agent.features.MapSettingsStore
import com.mobicode.agent.memory.*
import org.junit.Assert.*
import org.junit.Test

class MemoryServiceTest {
    private var t = 1000L
    private fun svc(store: MemoryStore = InMemoryMemoryStore(), maxChats: Int = 5, maxChars: Int = 1600) =
        MemoryService(store, HeuristicSummarizer, maxChats, maxChars, 320) { t++ }
    private fun rec(id: String, title: String, vararg m: Msg) = ChatRecord(ChatMeta(id, title, 1, 1, 1), m.toList())
    private val convo = arrayOf(
        Msg(Kind.USER, "Добавь в проект логирование"), Msg(Kind.TOOL, "write_file {\"path\":\"src/Log.kt\",\"content\":\"…\"}"),
        Msg(Kind.TOOL, "→ Wrote 10 bytes to src/Log.kt"), Msg(Kind.TOOL, "edit_file {\"path\":\"src/Main.kt\",\"old_string\":\"a\"}"),
        Msg(Kind.ASSISTANT, "Добавил Log.kt и подключил в Main.kt"))

    @Test fun heuristicSummaryHasTopicOutcomeAndFiles() {
        val s = HeuristicSummarizer.summarize("t", convo.toList())!!
        assertEquals("Тема: Добавь в проект логирование. Итог: Добавил Log.kt и подключил в Main.kt. Файлы: src/Log.kt, src/Main.kt.", s)
        assertNull(HeuristicSummarizer.summarize("t", listOf(Msg(Kind.ASSISTANT, "x"))))
    }

    @Test fun chatNeedsBothSidesBeforeItIsRemembered() {
        val m = svc()
        assertNull(m.summarize(rec("a", "A", Msg(Kind.USER, "hi"))))
        assertTrue(m.entries().isEmpty())
        assertNotNull(m.summarize(rec("a", "A", *convo)))
    }

    @Test fun promptBlockHasTheSpecifiedShape() {
        val m = svc(); m.summarize(rec("a", "Логи", *convo))
        val p = m.prepare("current")!!
        assertEquals("<memory_context>\nИз прошлых диалогов известно:\n- Тема: Добавь в проект логирование. " +
            "Итог: Добавил Log.kt и подключил в Main.kt. Файлы: src/Log.kt, src/Main.kt.\n</memory_context>", p.block)
        assertEquals(MemoryUse(1, listOf("Логи"), MemoryService.estimateTokens(p.block)), p.use)
    }

    @Test fun nothingToInjectMeansNull() {
        assertNull(svc().prepare(null))
        val m = svc(); m.summarize(rec("a", "A", *convo))
        assertNull(m.prepare("a"))                                                  // the current chat is never its own memory
        m.setEnabled("a", false); assertNull(m.prepare("zzz"))                      // disabled source is skipped
    }

    @Test fun onlyTheLastNChatsNewestFirstAndCharBudgetIsRespected() {
        val m = svc(maxChats = 3)
        (1..6).forEach { m.summarize(rec("c$it", "Чат $it", Msg(Kind.USER, "вопрос $it"), Msg(Kind.ASSISTANT, "ответ $it"))) }
        assertEquals(listOf("Чат 6", "Чат 5", "Чат 4"), m.prepare(null)!!.use.titles)
        val tiny = svc(maxChars = 60)
        (1..4).forEach { tiny.summarize(rec("c$it", "Чат $it", Msg(Kind.USER, "вопрос $it"), Msg(Kind.ASSISTANT, "ответ $it"))) }
        assertEquals(1, tiny.prepare(null)!!.use.count)                             // always at least one, never more than the budget allows
        val long = svc(); long.summarize(rec("x", "X", Msg(Kind.USER, "я".repeat(2000)), Msg(Kind.ASSISTANT, "ю".repeat(2000))))
        assertTrue(long.prepare(null)!!.block.length < 700)
    }

    @Test fun reSummarizingKeepsToggleAndUpdatesInPlace() {
        val m = svc(); m.summarize(rec("a", "A", *convo)); m.setEnabled("a", false)
        m.summarize(rec("a", "A2", *convo))
        val e = m.entries().single(); assertFalse(e.enabled); assertEquals("A2", e.title)
    }

    @Test fun editRemoveClearAndExport() {
        val m = svc(); m.summarize(rec("a", "A", *convo)); m.summarize(rec("b", "B", *convo))
        m.updateSummary("a", "  Вручную исправлено  ")
        assertEquals("Вручную исправлено", m.entries().first { it.chatId == "a" }.summary)
        assertEquals(2, org.json.JSONArray(m.exportJson()).length())
        m.remove("a"); assertEquals(listOf("b"), m.entries().map { it.chatId })
        m.clear(); assertTrue(m.entries().isEmpty()); assertNull(m.prepare(null))
    }

    @Test fun fileStorePersistsEntries() {
        val f = tempDir("mem").resolve("memory/memory.json")
        svc(FileMemoryStore(f)).summarize(rec("a", "A", *convo))
        val e = FileMemoryStore(f).load().single(); assertEquals("a", e.chatId); assertTrue(e.enabled)
        f.writeText("garbage"); assertTrue(FileMemoryStore(f).load().isEmpty())
    }

    @Test fun llmSummarizerFallsBackToHeuristicWhenTheModelFails() {
        FakeOpenAi().use { srv ->
            srv.replyRaw(500, "down")
            val s = LlmSummarizer(Llm(srv.baseUrl, "k", "m")).summarize("t", convo.toList())
            assertEquals(HeuristicSummarizer.summarize("t", convo.toList()), s)
            srv.replyText("  Проект использует Kotlin; пользователь любит краткость.  ")
            assertEquals("Проект использует Kotlin; пользователь любит краткость.", LlmSummarizer(Llm(srv.baseUrl, "k", "m")).summarize("t", convo.toList()))
            assertFalse(srv.requests.last().has("tools"))                           // summaries are tool-less
        }
    }
}

class FeaturesTest {
    @Test fun memoryIsOffByDefaultAndChatsAreOn() {
        val f = Features(MapSettingsStore())
        assertTrue(f.chats); assertTrue(f.memoryModule); assertFalse(f.memoryEnabled); assertFalse(f.memoryConsented); assertFalse(f.memoryLlmSummaries)
        assertEquals("system", f.theme); assertNull(f.lastChatId)
    }

    @Test fun buildFlagsOverrideRuntimeSwitches() {
        val s = MapSettingsStore(); val f = Features(s, buildChats = false, buildMemory = false)
        f.chats = true; f.memoryEnabled = true
        assertFalse(f.chats); assertFalse(f.memoryModule); assertFalse(f.memoryEnabled)
    }

    @Test fun userSwitchesPersist() {
        val s = MapSettingsStore(); Features(s).apply { memoryEnabled = true; chats = false; theme = "dark"; lastChatId = "x" }
        val f = Features(s); assertTrue(f.memoryEnabled); assertFalse(f.chats); assertEquals("dark", f.theme); assertEquals("x", f.lastChatId)
        f.memoryModule = false; assertFalse(f.memoryEnabled)                         // module off => opt-in ignored
    }
}
