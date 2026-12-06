package com.mobicode.agent
// SANDBOX-ONLY double of app/src/main/.../Llm.kt: same public API and request body, HttpURLConnection instead of OkHttp.
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class Llm(private val baseUrl: String, private val apiKey: String, private val model: String) {
    var messageTransform: ((JSONArray) -> JSONArray)? = null
    fun chat(messages: JSONArray, tools: JSONArray): JSONObject =
        post(JSONObject().put("model", model).put("messages", messageTransform?.invoke(messages) ?: messages).put("tools", tools))
    fun complete(messages: JSONArray): String {
        val msg = post(JSONObject().put("model", model).put("messages", messages))
        return if (msg.isNull("content")) "" else msg.getString("content")
    }
    private fun post(body: JSONObject): JSONObject {
        val c = URL(baseUrl.trimEnd('/') + "/chat/completions").openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true
        c.setRequestProperty("Authorization", "Bearer $apiKey"); c.setRequestProperty("Content-Type", "application/json")
        c.outputStream.use { it.write(body.toString().toByteArray()) }
        val code = c.responseCode
        val text = (if (code < 400) c.inputStream else c.errorStream)?.readBytes()?.toString(Charsets.UTF_8) ?: ""
        if (code !in 200..299) throw RuntimeException("HTTP $code: ${text.take(500)}")
        return JSONObject(text).getJSONArray("choices").getJSONObject(0).getJSONObject("message")
    }
}
