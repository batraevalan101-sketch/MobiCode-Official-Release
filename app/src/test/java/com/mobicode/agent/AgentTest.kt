package com.mobicode.agent

import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class AgentTest {
    private val server = FakeOpenAi()
    private val root = tempDir()
    private val agent = Agent()
    private val out = ArrayList<Msg>()
    private fun llm() = Llm(server.baseUrl, "sk-test", "test-model")
    private fun run(text: String, l: Llm = llm()) = runBlocking { agent.run(l, Tools(root), text) { out.add(it) } }
    private fun historyRoles() = JSONArray(agent.historyJson()).let { a -> (0 until a.length()).map { a.getJSONObject(it).getString("role") } }
    @After fun stop() = server.close()

    @Test fun plainAnswerEndsTurn() {
        server.replyText("Привет!")
        run("hi")
        assertEquals(listOf(Msg(Kind.ASSISTANT, "Привет!")), out)
        assertEquals(listOf("system", "user", "assistant"), historyRoles())
    }

    @Test fun requestMatchesOriginalWireFormat() {
        server.replyText("ok"); run("hi")
        val req = server.requests.single()
        assertEquals("Bearer sk-test", req.getString("_auth"))
        assertEquals("test-model", req.getString("model"))
        assertEquals(Agent.SYSTEM_PROMPT, req.getJSONArray("messages").getJSONObject(0).getString("content"))
        assertEquals(6, req.getJSONArray("tools").length())
        assertEquals(setOf("model", "messages", "tools", "_auth"), req.keys().asSequence().toSet())
    }

    @Test fun toolCallRoundTrip() {
        server.replyToolCall("call_1", "write_file", """{"path":"hello.txt","content":"hey"}""")
        server.replyText("Готово")
        run("create file")
        assertEquals("hey", File(root, "hello.txt").readText())
        assertEquals(listOf(
            Msg(Kind.TOOL, "write_file {\"path\":\"hello.txt\",\"content\":\"hey\"}"),
            Msg(Kind.TOOL, "→ Wrote 3 bytes to hello.txt"),
            Msg(Kind.ASSISTANT, "Готово")), out)
        val second = server.requests[1].getJSONArray("messages")
        assertEquals(listOf("system", "user", "assistant", "tool"), (0 until second.length()).map { second.getJSONObject(it).getString("role") })
        assertTrue(second.getJSONObject(2).isNull("content"))                    // empty content + tool_calls => null
        assertEquals("call_1", second.getJSONObject(3).getString("tool_call_id"))
    }

    @Test fun emptyToolCallsArrayEndsTurnLikeMissingOne() {
        server.replyRaw(200, """{"choices":[{"message":{"role":"assistant","content":"done","tool_calls":[]}}]}""")
        run("x")
        assertEquals(1, server.requests.size)
        assertEquals(listOf(Msg(Kind.ASSISTANT, "done")), out)
    }

    @Test fun httpErrorRollsHistoryBackToAfterUserMessage() {
        server.replyToolCall("c1", "list_dir", "{}")
        server.replyRaw(500, "boom")
        run("go")
        assertEquals(Kind.ERROR, out.last().kind)
        assertEquals("HTTP 500: boom", out.last().text)
        assertEquals(listOf("system", "user"), historyRoles())                  // assistant/tool partials removed, user kept
    }

    @Test fun stepLimitStopsAfterFortyRequests() {
        repeat(45) { server.replyToolCall("c$it", "list_dir", "{}") }
        run("loop")
        assertEquals(40, server.requests.size)
        assertEquals(Msg(Kind.ERROR, "Достигнут лимит в 40 шагов. Напиши «продолжай», чтобы идти дальше."), out.last())
    }

    @Test fun badToolArgumentsBecomeEmptyObject() {
        server.replyToolCall("c1", "list_dir", "not json"); server.replyText("ok")
        run("x")
        assertEquals("list_dir {}", out.first().text)
    }

    @Test fun cancellationRollsBackAndRethrows() = runBlocking {
        server.delayMs = 400; server.replyText("late")
        val job = launch { agent.run(llm(), Tools(root), "slow") { out.add(it) } }
        delay(100); job.cancelAndJoin()
        assertTrue(job.isCancelled); assertTrue(out.isEmpty())
        assertEquals(listOf("system", "user"), historyRoles())
    }

    @Test fun messageTransformOnlyAffectsTheRequestNotTheHistory() {
        server.replyText("ok")
        val l = llm().also { it.messageTransform = { src ->
            JSONArray(src.toString()).also { c -> c.getJSONObject(0).put("content", c.getJSONObject(0).getString("content") + "\n\nEXTRA") } } }
        run("hi", l)
        assertTrue(server.requests.single().getJSONArray("messages").getJSONObject(0).getString("content").endsWith("\n\nEXTRA"))
        assertFalse(agent.historyJson().contains("EXTRA"))
    }

    @Test fun historySnapshotRestoresConversation() {
        server.replyText("a1"); run("q1")
        val snap = agent.historyJson()
        val other = Agent().also { it.loadHistory(snap) }
        assertEquals(snap, other.historyJson())
        other.loadHistory("garbage")
        assertEquals(listOf("system"), JSONArray(other.historyJson()).let { a -> (0 until a.length()).map { a.getJSONObject(it).getString("role") } })
        agent.reset()
        assertEquals(listOf("system"), historyRoles())
    }
}
