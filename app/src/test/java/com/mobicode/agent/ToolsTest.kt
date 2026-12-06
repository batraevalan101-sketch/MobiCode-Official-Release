package com.mobicode.agent

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class ToolsTest {
    private val root = tempDir()
    private val tools = Tools(root)
    private fun run(name: String, json: String) = tools.run(name, JSONObject(json))

    @Test fun schemasListSixToolsInOriginalOrder() {
        val names = (0 until tools.schemas.length()).map { tools.schemas.getJSONObject(it).getJSONObject("function").getString("name") }
        assertEquals(listOf("list_dir", "read_file", "write_file", "edit_file", "grep", "bash"), names)
        val edit = tools.schemas.getJSONObject(3).getJSONObject("function").getJSONObject("parameters")
        assertEquals(listOf("path", "old_string", "new_string"), (0 until 3).map { edit.getJSONArray("required").getString(it) })
    }

    @Test fun writeReadEditRoundTrip() {
        assertEquals("Wrote 5 bytes to a/b.txt", run("write_file", """{"path":"a/b.txt","content":"hello"}"""))
        assertEquals("hello", run("read_file", """{"path":"a/b.txt"}"""))
        assertEquals("Edited a/b.txt", run("edit_file", """{"path":"a/b.txt","old_string":"ell","new_string":"ipp"}"""))
        assertEquals("hippo", run("read_file", """{"path":"a/b.txt"}"""))
    }

    @Test fun editRejectsMissingAndAmbiguous() {
        run("write_file", """{"path":"x.txt","content":"aa aa"}""")
        assertEquals("old_string not found", run("edit_file", """{"path":"x.txt","old_string":"zz","new_string":"y"}"""))
        assertEquals("old_string matches 2 places; add more context", run("edit_file", """{"path":"x.txt","old_string":"aa","new_string":"y"}"""))
        assertEquals("No such file", run("edit_file", """{"path":"nope","old_string":"a","new_string":"b"}"""))
    }

    @Test fun pathsCannotEscapeWorkspace() {
        assertTrue(run("read_file", """{"path":"../etc/passwd"}""").startsWith("Error: Path escapes workspace"))
        assertTrue(run("write_file", """{"path":"a/../../evil","content":"x"}""").startsWith("Error: Path escapes workspace"))
        assertFalse(File(root.parentFile, "evil").exists())
        // java.io.File(root, "/abs") re-roots absolute paths inside the workspace (same as 0.1): nothing outside is touched
        assertEquals("Wrote 1 bytes to etc/evil", run("write_file", """{"path":"/etc/evil","content":"x"}"""))
        assertTrue(File(root, "etc/evil").isFile); assertFalse(File("/etc/evil").exists())
    }

    @Test fun listDirSortsAndMarksDirectories() {
        assertEquals("(empty)", run("list_dir", "{}"))
        run("write_file", """{"path":"b.txt","content":"1"}"""); run("write_file", """{"path":"a/c.txt","content":"1"}""")
        assertEquals("a/\nb.txt", run("list_dir", "{}"))
        assertEquals("Not a directory", run("list_dir", """{"path":"b.txt"}"""))
    }

    @Test fun grepFindsLinesWithRelativePaths() {
        run("write_file", """{"path":"s/m.kt","content":"fun a()\nval TODO = 1\nfun b()"}""")
        assertEquals("s/m.kt:2: val TODO = 1\n", run("grep", """{"pattern":"TODO"}"""))
        assertEquals("No matches", run("grep", """{"pattern":"nothing-here"}"""))
    }

    @Test fun readTruncatesAtLimit() {
        File(root, "big.txt").writeText("x".repeat(Tools.MAX + 10))
        val r = run("read_file", """{"path":"big.txt"}""")
        assertTrue(r.endsWith("\n...[truncated]")); assertEquals(Tools.MAX + "\n...[truncated]".length, r.length)
    }

    @Test fun bashReportsExitCodeAndRunsInWorkspace() {
        val r = run("bash", """{"command":"pwd"}""")
        assertTrue(r, r.startsWith(root.canonicalPath)); assertTrue(r.endsWith("\n[exit 0]"))
        assertTrue(run("bash", """{"command":"exit 3"}""").endsWith("[exit 3]"))
    }

    @Test fun unknownToolAndBadArguments() {
        assertEquals("Unknown tool: rm", run("rm", "{}"))
        assertTrue(run("read_file", "{}").startsWith("Error: "))
    }
}
