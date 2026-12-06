package com.mobicode.agent

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private val http = OkHttpClient.Builder()
    .connectTimeout(30, TimeUnit.SECONDS)
    .readTimeout(300, TimeUnit.SECONDS)
    .build()

/** OpenAI-compatible chat client. Request format is unchanged from 0.1 (POST {baseUrl}/chat/completions, non-streaming). */
class Llm(private val baseUrl: String, private val apiKey: String, private val model: String) {

    /**
     * ADDITIVE (0.2): optional view over `messages` applied just before the request is serialised.
     * Used by the memory module to append a <memory_context> block to the system message without touching
     * the stored history. null (default) => the request body is byte-identical to 0.1.
     */
    var messageTransform: ((JSONArray) -> JSONArray)? = null

    fun chat(messages: JSONArray, tools: JSONArray): JSONObject {
        val body = JSONObject()
            .put("model", model)
            .put("messages", messageTransform?.invoke(messages) ?: messages)
            .put("tools", tools)
        return post(body)
    }

    /** ADDITIVE (0.2): tool-less completion, used only by the optional LLM memory summariser. */
    fun complete(messages: JSONArray): String {
        val msg = post(JSONObject().put("model", model).put("messages", messages))
        return if (msg.isNull("content")) "" else msg.getString("content")
    }

    private fun post(body: JSONObject): JSONObject {
        val req = Request.Builder()
            .url(baseUrl.trimEnd('/') + "/chat/completions")
            .header("Authorization", "Bearer $apiKey")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
        http.newCall(req).execute().use { r ->
            val text = r.body?.string() ?: ""
            if (!r.isSuccessful) throw RuntimeException("HTTP ${r.code}: ${text.take(500)}")
            return JSONObject(text).getJSONArray("choices").getJSONObject(0).getJSONObject("message")
        }
    }
}
