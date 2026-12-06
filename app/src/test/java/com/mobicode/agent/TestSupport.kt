package com.mobicode.agent

import com.sun.net.httpserver.HttpServer
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.concurrent.LinkedBlockingQueue

/** Minimal OpenAI-compatible mock: replies from a queue and records every request body. */
class FakeOpenAi : AutoCloseable {
    private val replies = LinkedBlockingQueue<Pair<Int, String>>()
    val requests = ArrayList<JSONObject>()
    var delayMs = 0L
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/v1/chat/completions") { ex ->
            val body = ex.requestBody.readBytes().toString(Charsets.UTF_8)
            synchronized(requests) { requests.add(JSONObject(body).put("_auth", ex.requestHeaders.getFirst("Authorization"))) }
            if (delayMs > 0) Thread.sleep(delayMs)
            val (code, text) = replies.poll() ?: (500 to "no scripted reply")
            val bytes = text.toByteArray()
            ex.sendResponseHeaders(code, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        start()
    }
    val baseUrl get() = "http://127.0.0.1:${server.address.port}/v1"

    fun replyText(content: String) = replies.add(200 to completion(JSONObject().put("role", "assistant").put("content", content)))

    fun replyToolCall(id: String, name: String, args: String, content: String? = null) {
        val msg = JSONObject().put("role", "assistant").put("content", content ?: JSONObject.NULL)
            .put("tool_calls", JSONArray().put(JSONObject().put("id", id).put("type", "function")
                .put("function", JSONObject().put("name", name).put("arguments", args))))
        replies.add(200 to completion(msg))
    }

    fun replyRaw(code: Int, text: String) = replies.add(code to text)

    private fun completion(msg: JSONObject) =
        JSONObject().put("choices", JSONArray().put(JSONObject().put("message", msg))).toString()

    override fun close() = server.stop(0)
}

fun tempDir(prefix: String = "mobicode"): File = Files.createTempDirectory(prefix).toFile().also { it.deleteOnExit() }
