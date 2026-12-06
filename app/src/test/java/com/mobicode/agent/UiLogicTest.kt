package com.mobicode.agent

import com.mobicode.agent.chats.UiItem
import com.mobicode.agent.chats.toolPreview
import com.mobicode.agent.ui.S
import com.mobicode.agent.ui.components.*
import org.junit.Assert.*
import org.junit.Test

class MarkdownParserTest {
    @Test fun blocksAreRecognised() {
        val md = "# Заголовок\n\nТекст в\nдве строки\n\n- пункт\n  - вложенный\n1. первый\n> цитата\n---\n```kotlin\nval a = 1\n\nval b = 2\n```\nконец"
        val b = parseMarkdown(md)
        assertEquals(MdBlock.Heading(1, "Заголовок"), b[0])
        assertEquals(MdBlock.Para("Текст в\nдве строки"), b[1])
        assertEquals(MdBlock.Bullet(0, "пункт"), b[2]); assertEquals(MdBlock.Bullet(1, "вложенный"), b[3])
        assertEquals(MdBlock.Numbered(0, 1, "первый"), b[4]); assertEquals(MdBlock.Quote("цитата"), b[5])
        assertEquals(MdBlock.Rule, b[6])
        assertEquals(MdBlock.Code("kotlin", "val a = 1\n\nval b = 2"), b[7])      // blank line inside a fence is kept
        assertEquals(MdBlock.Para("конец"), b[8])
    }

    @Test fun unterminatedFenceStillRendersAsCode() {
        assertEquals(listOf(MdBlock.Code("", "a\nb")), parseMarkdown("```\na\nb"))
    }

    @Test fun emptyAndWhitespaceInput() {
        assertTrue(parseMarkdown("").isEmpty()); assertTrue(parseMarkdown("  \n\n ").isEmpty())
    }

    @Test fun inlineStyles() {
        val s = parseInline("Запусти `ls -la`, это **важно** и *вот так*, см. [доки](https://x.dev/a)")
        assertEquals(listOf(InlineStyle.PLAIN, InlineStyle.CODE, InlineStyle.PLAIN, InlineStyle.BOLD, InlineStyle.PLAIN, InlineStyle.ITALIC, InlineStyle.PLAIN, InlineStyle.LINK), s.map { it.style })
        assertEquals("ls -la", s[1].text); assertEquals("доки", s.last().text); assertEquals("https://x.dev/a", s.last().url)
    }

    @Test fun unmatchedMarkersStayLiteral() {
        assertEquals(listOf(Span("2 * 3 = 6 и `незакрытый", InlineStyle.PLAIN)), parseInline("2 * 3 = 6 и `незакрытый"))
        assertEquals(listOf(Span("snake_case_name и a*b", InlineStyle.PLAIN)), parseInline("snake_case_name и a*b"))
    }
}

class StringsTest {
    @Test fun russianPlurals() {
        assertEquals(listOf("1 источник", "2 источника", "5 источников", "11 источников", "12 источников", "21 источник", "22 источника", "100 источников"),
            listOf(1, 2, 5, 11, 12, 21, 22, 100).map { S.sources(it) })
        assertEquals("3 чата", S.chats(3)); assertEquals("0 чатов", S.chats(0))
        assertEquals("использована память: 3 источника", S.memoryBadge(3))
        assertEquals("Память: 3 чата, ~420 токенов", S.memoryStatus(3, 420))
    }

    @Test fun stringsKeptFromVersion01AreVerbatim() {
        assertEquals("Задача для агента", S.TASK_HINT); assertEquals("Выдать доступ ко всем файлам", S.GRANT_FILES)
        assertEquals("Base URL (OpenAI-совместимый)", S.BASE_URL)
    }
}

class ToolPreviewTest {
    @Test fun picksTheMostInformativeArgument() {
        assertEquals("ls -la", toolPreview("""{"command":"ls -la"}"""))
        assertEquals("src/Main.kt", toolPreview("""{"path":"src/Main.kt","content":"x"}"""))
        assertEquals("TODO", toolPreview("""{"pattern":"TODO"}"""))
    }
    @Test fun survivesTruncatedOrEmptyJson() {
        assertEquals("""{"path":"a/b""", toolPreview("""{"path":"a/b"""))
        assertEquals("{}", toolPreview("{}")); assertEquals("", toolPreview(""))
        assertEquals("bash", UiItem.Tool(0, "bash {\"command\":\"ls\"}", null).name)
        assertEquals("ls", UiItem.Tool(0, "bash {\"command\":\"ls\"}", null).preview)
    }
}
