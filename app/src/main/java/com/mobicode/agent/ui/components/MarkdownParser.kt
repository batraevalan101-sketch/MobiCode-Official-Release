package com.mobicode.agent.ui.components

/** Block-level model of the small Markdown subset used by assistants. Pure Kotlin – unit-tested without Android. */
sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Para(val text: String) : MdBlock
    data class Code(val lang: String, val code: String) : MdBlock
    data class Bullet(val depth: Int, val text: String) : MdBlock
    data class Numbered(val depth: Int, val n: Int, val text: String) : MdBlock
    data class Quote(val text: String) : MdBlock
    object Rule : MdBlock
}

enum class InlineStyle { PLAIN, BOLD, ITALIC, CODE, LINK }
data class Span(val text: String, val style: InlineStyle, val url: String? = null)

private val headingRe = Regex("^(#{1,6})\\s+(.*)$")
private val bulletRe = Regex("^(\\s*)[-*+]\\s+(.*)$")
private val numberedRe = Regex("^(\\s*)(\\d+)[.)]\\s+(.*)$")
private val ruleRe = Regex("^\\s*([-*_])(\\s*\\1){2,}\\s*$")

/** Tolerant by design: an unterminated ``` fence (reply cut off) is still rendered as code. */
fun parseMarkdown(src: String): List<MdBlock> {
    val out = ArrayList<MdBlock>()
    val para = ArrayList<String>()
    val quote = ArrayList<String>()
    fun flushPara() { if (para.isNotEmpty()) { out.add(MdBlock.Para(para.joinToString("\n"))); para.clear() } }
    fun flushQuote() { if (quote.isNotEmpty()) { out.add(MdBlock.Quote(quote.joinToString("\n"))); quote.clear() } }

    val lines = src.replace("\r\n", "\n").split("\n")
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val t = line.trim()
        if (t.startsWith("```")) {
            flushPara(); flushQuote()
            val lang = t.removePrefix("```").trim()
            val code = ArrayList<String>()
            i++
            while (i < lines.size && !lines[i].trim().startsWith("```")) { code.add(lines[i]); i++ }
            out.add(MdBlock.Code(lang, code.joinToString("\n")))
            i++                                   // skip the closing fence (or run past the end)
            continue
        }
        val h = headingRe.matchEntire(t)
        val b = bulletRe.matchEntire(line)
        val n = numberedRe.matchEntire(line)
        when {
            t.isEmpty() -> { flushPara(); flushQuote() }
            ruleRe.matches(t) && !bulletRe.matches(line) -> { flushPara(); flushQuote(); out.add(MdBlock.Rule) }
            h != null -> { flushPara(); flushQuote(); out.add(MdBlock.Heading(h.groupValues[1].length, h.groupValues[2].trim())) }
            t.startsWith(">") -> { flushPara(); quote.add(t.removePrefix(">").removePrefix(" ")) }
            b != null -> { flushPara(); flushQuote(); out.add(MdBlock.Bullet(b.groupValues[1].length / 2, b.groupValues[2])) }
            n != null -> { flushPara(); flushQuote(); out.add(MdBlock.Numbered(n.groupValues[1].length / 2, n.groupValues[2].toInt(), n.groupValues[3])) }
            else -> { flushQuote(); para.add(line) }
        }
        i++
    }
    flushPara(); flushQuote()
    return out
}

/** `code`, **bold**, *italic*, [text](url). Anything unmatched stays literal text. */
fun parseInline(s: String): List<Span> {
    val out = ArrayList<Span>()
    val plain = StringBuilder()
    fun flush() { if (plain.isNotEmpty()) { out.add(Span(plain.toString(), InlineStyle.PLAIN)); plain.clear() } }
    var i = 0
    while (i < s.length) {
        val c = s[i]
        if (c == '`') {
            val end = s.indexOf('`', i + 1)
            if (end > i + 1) { flush(); out.add(Span(s.substring(i + 1, end), InlineStyle.CODE)); i = end + 1; continue }
        } else if (c == '*' && s.startsWith("**", i)) {
            val end = s.indexOf("**", i + 2)
            if (end > i + 2) { flush(); out.add(Span(s.substring(i + 2, end), InlineStyle.BOLD)); i = end + 2; continue }
        } else if (c == '*' && i + 1 < s.length && !s[i + 1].isWhitespace()) {
            val end = s.indexOf('*', i + 1)
            if (end > i + 1 && !s[end - 1].isWhitespace()) { flush(); out.add(Span(s.substring(i + 1, end), InlineStyle.ITALIC)); i = end + 1; continue }
        } else if (c == '[') {
            val mid = s.indexOf("](", i + 1)
            val end = if (mid > 0) s.indexOf(')', mid + 2) else -1
            if (mid > i + 1 && end > mid + 2) {
                flush(); out.add(Span(s.substring(i + 1, mid), InlineStyle.LINK, s.substring(mid + 2, end))); i = end + 1; continue
            }
        }
        plain.append(c); i++
    }
    flush()
    return out
}
