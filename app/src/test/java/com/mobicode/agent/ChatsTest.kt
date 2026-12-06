package com.mobicode.agent

import com.mobicode.agent.chats.*
import com.mobicode.agent.memory.MemoryUse
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class FileChatRepositoryTest {
    private val dir = tempDir("chats")
    private val repo = FileChatRepository(dir)
    private fun meta(id: String, t: Long = 1000, title: String = "t-$id") = ChatMeta(id, title, t, t, t, model = "m")

    @Test fun createAppendGetRoundTrip() {
        repo.create(meta("a"))
        repo.appendMessage("a", Msg(Kind.USER, "Привет\nмир"), 2000)
        repo.appendMessage("a", Msg(Kind.TOOL, "bash {\"command\":\"ls\"}"), 2100)
        repo.appendMessage("a", Msg(Kind.ASSISTANT, "Готово: \"ok\""), 2200)
        val rec = repo.get("a")!!
        assertEquals(listOf(Kind.USER, Kind.TOOL, Kind.ASSISTANT), rec.messages.map { it.kind })
        assertEquals("Привет\nмир", rec.messages[0].text)
        assertEquals(3, rec.meta.messageCount); assertEquals(2200L, rec.meta.lastMessageAt)
        assertEquals("Готово: \"ok\"", rec.meta.preview)                          // tool lines never become the preview
    }

    @Test fun survivesRestart() {
        repo.create(meta("a")); repo.appendMessage("a", Msg(Kind.USER, "x"), 5)
        repo.saveAgentHistory("a", """[{"role":"system","content":"s"}]""")
        val again = FileChatRepository(dir)
        assertEquals(1, again.get("a")!!.messages.size)
        assertEquals("""[{"role":"system","content":"s"}]""", again.loadAgentHistory("a"))
    }

    @Test fun listIsNewestFirstAndHidesArchived() {
        repo.create(meta("old", 1)); repo.create(meta("new", 9)); repo.create(meta("arc", 5).copy(archived = true))
        assertEquals(listOf("new", "old"), repo.list().map { it.id })
        assertEquals(listOf("new", "arc", "old"), repo.list(includeArchived = true).map { it.id })
    }

    @Test fun updateRenamePinMemoryFlag() {
        repo.create(meta("a"))
        repo.update(repo.get("a")!!.meta.copy(title = "Новое имя", pinned = true, memoryEnabled = false))
        val m = FileChatRepository(dir).get("a")!!.meta
        assertEquals("Новое имя", m.title); assertTrue(m.pinned); assertEquals(false, m.memoryEnabled)
    }

    @Test fun deleteRemovesAllFiles() {
        repo.create(meta("a")); repo.appendMessage("a", Msg(Kind.USER, "x"), 1); repo.saveAgentHistory("a", "[]")
        repo.delete("a")
        assertNull(repo.get("a")); assertTrue(repo.list().isEmpty())
        assertEquals(listOf("index.json"), dir.list()!!.sorted())
    }

    @Test fun duplicateCopiesMessagesAndHistory() {
        repo.create(meta("a", title = "Исходный")); repo.appendMessage("a", Msg(Kind.USER, "q"), 3); repo.saveAgentHistory("a", "[1]")
        val c = repo.duplicate("a", "b", 10)!!
        assertEquals("Исходный (копия)", c.title)
        assertEquals("q", repo.get("b")!!.messages.single().text); assertEquals("[1]", repo.loadAgentHistory("b"))
        repo.appendMessage("b", Msg(Kind.USER, "only in copy"), 11)
        assertEquals(1, repo.get("a")!!.messages.size)
    }

    @Test fun searchMatchesTitleAndMessageBodies() {
        repo.create(meta("a", title = "Рефакторинг")); repo.create(meta("b", title = "Другое"))
        repo.appendMessage("b", Msg(Kind.ASSISTANT, "Исправил NullPointerException в Parser"), 3)
        assertEquals(listOf("a"), repo.search("рефакт").map { it.id })
        assertEquals(listOf("b"), repo.search("nullpointer").map { it.id })
        assertEquals(2, repo.search("").size); assertTrue(repo.search("zzz").isEmpty())
    }

    @Test fun memoryUseIsStoredNextToMessages() {
        repo.create(meta("a")); repo.appendMessage("a", Msg(Kind.USER, "q"), 1)
        repo.appendMemoryUse("a", 0, MemoryUse(2, listOf("x", "y"), 77))
        val rec = repo.get("a")!!
        assertEquals(1, rec.messages.size); assertEquals(MemoryUse(2, listOf("x", "y"), 77), rec.memoryUses[0])
    }

    @Test fun corruptIndexIsRebuiltFromMessageFiles() {
        repo.create(meta("a")); repo.appendMessage("a", Msg(Kind.USER, "Сделай README для проекта"), 1); repo.appendMessage("a", Msg(Kind.ASSISTANT, "Готово"), 2)
        File(dir, "index.json").writeText("{not json")
        val m = FileChatRepository(dir).list().single()
        assertEquals("a", m.id); assertEquals("Сделай README для проекта", m.title); assertEquals(2, m.messageCount)
    }

    @Test fun tornLastLineAfterCrashIsIgnored() {
        repo.create(meta("a")); repo.appendMessage("a", Msg(Kind.USER, "ok"), 1)
        File(dir, "a.jsonl").appendText("{\"k\":\"ASSIST")
        assertEquals(1, FileChatRepository(dir).get("a")!!.messages.size)
    }

    @Test fun appendToUnknownChatFails() {
        try { repo.appendMessage("ghost", Msg(Kind.USER, "x"), 1); fail() } catch (_: IllegalArgumentException) {}
    }
}

class ChatGroupingTest {
    private val zone: ZoneId = ZoneOffset.UTC
    private val now = LocalDateTime.of(2026, 12, 5, 15, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
    private fun at(days: Long, hour: Int = 10) = LocalDateTime.of(2026, 12, 5, hour, 0).minusDays(days).toInstant(ZoneOffset.UTC).toEpochMilli()
    private fun c(id: String, t: Long, pinned: Boolean = false) = ChatMeta(id, id, t, t, t, pinned = pinned)

    @Test fun groupsByCalendarDayWithPinnedFirst() {
        val g = groupChats(listOf(c("today", at(0)), c("yest", at(1, 23)), c("w", at(6)), c("old", at(7)), c("pin", at(30), true), c("late", at(0, 23))), now, zone)
        assertEquals(listOf(DateGroup.PINNED, DateGroup.TODAY, DateGroup.YESTERDAY, DateGroup.WEEK, DateGroup.OLDER), g.map { it.first })
        assertEquals(listOf("late", "today"), g[1].second.map { it.id })          // newest first inside a group
    }

    @Test fun emptyGroupsAreDroppedAndFutureCountsAsToday() {
        assertEquals(listOf(DateGroup.TODAY), groupChats(listOf(c("f", now + 3_600_000)), now, zone).map { it.first })
        assertTrue(groupChats(emptyList(), now, zone).isEmpty())
    }
}

class ChatTextTest {
    @Test fun titleIsFirst40CharsOneLine() {
        assertEquals("Привет мир", ChatText.titleFrom("  Привет\n\n мир "))
        val t = ChatText.titleFrom("a".repeat(100)); assertEquals(40, t.length); assertTrue(t.endsWith("…"))
        assertEquals(ChatText.DEFAULT_TITLE, ChatText.titleFrom("   "))
    }

    @Test fun markdownAndJsonExport() {
        val rec = ChatRecord(ChatMeta("a", "Заголовок", 1, 1, 1), listOf(Msg(Kind.USER, "q"), Msg(Kind.TOOL, "bash {}"), Msg(Kind.ASSISTANT, "a"), Msg(Kind.ERROR, "bad")))
        val md = ChatText.toMarkdown(rec)
        assertTrue(md.startsWith("# Заголовок\n")); assertTrue("**Вы:**\n\nq" in md); assertTrue("`bash {}`" in md); assertTrue("> ⚠ bad" in md)
        val js = org.json.JSONObject(ChatText.toJson(rec))
        assertEquals(4, js.getJSONArray("messages").length()); assertEquals("a", js.getJSONObject("chat").getString("id"))
    }

    @Test fun rebuiltHistoryKeepsOnlyConversationText() {
        val a = org.json.JSONArray(ChatText.rebuildHistoryJson(listOf(Msg(Kind.USER, "q"), Msg(Kind.TOOL, "x"), Msg(Kind.ASSISTANT, "a"), Msg(Kind.ERROR, "e"))))
        assertEquals(listOf("system", "user", "assistant"), (0 until a.length()).map { a.getJSONObject(it).getString("role") })
        assertEquals(Agent.SYSTEM_PROMPT, a.getJSONObject(0).getString("content"))
    }
}

class UiItemsTest {
    @Test fun toolCallAndResultArePaired() {
        val items = buildUiItems(listOf(Msg(Kind.USER, "q"), Msg(Kind.TOOL, "bash {\"command\":\"ls\"}"), Msg(Kind.TOOL, "→ a.txt\n[exit 0]"), Msg(Kind.ASSISTANT, "ok")))
        assertEquals(3, items.size)
        val tool = items[1] as UiItem.Tool
        assertEquals("bash", tool.name); assertEquals("{\"command\":\"ls\"}", tool.args); assertEquals("a.txt\n[exit 0]", tool.result)
    }

    @Test fun runningToolHasNoResultYetAndOrphanResultSurvives() {
        assertNull((buildUiItems(listOf(Msg(Kind.TOOL, "grep {}"))).single() as UiItem.Tool).result)
        assertEquals("x", (buildUiItems(listOf(Msg(Kind.TOOL, "→ x"))).single() as UiItem.Tool).result)
    }

    @Test fun memoryBadgeGoesToFirstAssistantReplyOfThatRequest() {
        val use = MemoryUse(1, listOf("t"), 10)
        val items = buildUiItems(listOf(Msg(Kind.USER, "q1"), Msg(Kind.ASSISTANT, "a1"), Msg(Kind.USER, "q2"), Msg(Kind.TOOL, "x {}"), Msg(Kind.ASSISTANT, "a2"), Msg(Kind.ASSISTANT, "a3")), mapOf(2 to use))
        assertNull((items[1] as UiItem.Assistant).memory)
        assertEquals(use, (items[4] as UiItem.Assistant).memory); assertNull((items[5] as UiItem.Assistant).memory)
    }

    @Test fun keysAreUnique() {
        val items = buildUiItems(List(20) { Msg(if (it % 2 == 0) Kind.USER else Kind.ASSISTANT, "m$it") })
        assertEquals(items.size, items.map { it.key }.toSet().size)
    }
}
