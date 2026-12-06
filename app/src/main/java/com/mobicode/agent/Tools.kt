package com.mobicode.agent

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/** Recovered 1:1 from app-debug.apk. Tool names, schemas, limits and result strings are part of the LLM contract. */
class Tools(private val root: File) {
    companion object { const val MAX = 60000 }

    init { root.mkdirs() }

    val schemas: JSONArray = JSONArray().apply {
        put(fn("list_dir", "List a directory. Paths are relative to the workspace.",
            """{"path":{"type":"string","description":"Directory, default ."}}""", emptyList()))
        put(fn("read_file", "Read a text file.",
            """{"path":{"type":"string"}}""", listOf("path")))
        put(fn("write_file", "Create or overwrite a file (parent folders are created).",
            """{"path":{"type":"string"},"content":{"type":"string"}}""", listOf("path", "content")))
        put(fn("edit_file", "Replace exactly one occurrence of old_string with new_string in a file.",
            """{"path":{"type":"string"},"old_string":{"type":"string"},"new_string":{"type":"string"}}""",
            listOf("path", "old_string", "new_string")))
        put(fn("grep", "Search files with a regex. Returns path:line: text.",
            """{"pattern":{"type":"string"},"path":{"type":"string","description":"Directory or file, default ."}}""", listOf("pattern")))
        put(fn("bash", "Run a shell command with Android sh in the workspace (60 s timeout).",
            """{"command":{"type":"string"}}""", listOf("command")))
    }

    fun run(name: String, a: JSONObject): String = try {
        when (name) {
            "list_dir" -> {
                val d = resolve(a.optString("path", ""))
                if (!d.isDirectory) "Not a directory"
                else d.listFiles().orEmpty().sortedBy { it.name }
                    .joinToString("\n") { if (it.isDirectory) it.name + "/" else it.name }
                    .ifEmpty { "(empty)" }
            }
            "read_file" -> {
                val f = resolve(a.getString("path"))
                if (!f.isFile) "No such file"
                else f.readText().let { if (it.length > MAX) it.take(MAX) + "\n...[truncated]" else it }
            }
            "write_file" -> {
                val f = resolve(a.getString("path"))
                f.parentFile?.mkdirs()
                f.writeText(a.getString("content"))
                "Wrote ${f.length()} bytes to ${f.relativeTo(root).path}"
            }
            "edit_file" -> {
                val f = resolve(a.getString("path"))
                val old = a.getString("old_string")
                val repl = a.getString("new_string")
                if (!f.isFile) "No such file"
                else {
                    val text = f.readText()
                    val n = if (old.isEmpty()) 0 else text.split(old).size - 1
                    when (n) {
                        0 -> "old_string not found"
                        1 -> { f.writeText(text.replace(old, repl)); "Edited ${f.relativeTo(root).path}" }
                        else -> "old_string matches $n places; add more context"
                    }
                }
            }
            "grep" -> {
                val re = Regex(a.getString("pattern"))
                val base = resolve(a.optString("path", ""))
                val out = StringBuilder()
                var count = 0
                base.walkTopDown().filter { it.isFile && it.length() < 1_000_000 }.forEach { f ->
                    if (count < 200) {
                        f.useLines { lines ->
                            lines.forEachIndexed { i, line ->
                                if (count < 200 && re.containsMatchIn(line)) {
                                    out.append(f.relativeTo(root).path).append(':').append(i + 1).append(": ")
                                        .append(line.take(300)).append('\n')
                                    count++
                                }
                            }
                        }
                    }
                }
                out.toString().ifEmpty { "No matches" }
            }
            "bash" -> {
                val p = ProcessBuilder("sh", "-c", a.getString("command"))
                    .directory(root).redirectErrorStream(true).start()
                val out = StringBuffer()
                val reader = Thread {
                    p.inputStream.bufferedReader().use { r ->
                        val buf = CharArray(4096)
                        while (true) {
                            val n = r.read(buf)
                            if (n < 0) break
                            if (out.length < MAX) out.append(buf, 0, n)
                        }
                    }
                }
                reader.start()
                val done = p.waitFor(60, TimeUnit.SECONDS)
                if (!done) p.destroyForcibly()
                reader.join(2000)
                out.toString().take(MAX) + if (done) "\n[exit ${p.exitValue()}]" else "\n[timeout, killed]"
            }
            else -> "Unknown tool: $name"
        }
    } catch (e: Exception) {
        "Error: ${e.message ?: e.toString()}"
    }

    /** Workspace sandbox: anything resolving outside the root is rejected. */
    private fun resolve(p: String): File {
        val rootPath = root.canonicalPath
        val f = File(root, p.ifBlank { "." }).canonicalFile
        require(f.path == rootPath || f.path.startsWith(rootPath + File.separator)) { "Path escapes workspace: $p" }
        return f
    }

    private fun fn(name: String, desc: String, props: String, required: List<String>) = JSONObject().apply {
        put("type", "function")
        put("function", JSONObject().apply {
            put("name", name)
            put("description", desc)
            put("parameters", JSONObject().apply {
                put("type", "object")
                put("properties", JSONObject(props))
                put("required", JSONArray(required))
            })
        })
    }
}
