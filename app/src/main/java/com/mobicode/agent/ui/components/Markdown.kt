package com.mobicode.agent.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mobicode.agent.ui.theme.Mobi
import com.mobicode.agent.ui.theme.Mono
import com.mobicode.agent.ui.theme.Radius
import com.mobicode.agent.ui.theme.hairline

/**
 * Lightweight Markdown view for assistant messages: headings, paragraphs, lists, quotes, fenced code with a copy button,
 * inline code / bold / italic / links. No syntax highlighting (no Shiki/rehype on Android) – code is monospace on a tinted block.
 */
@Composable
fun Markdown(text: String, onCopyCode: (String) -> Unit, modifier: Modifier = Modifier) {
    val blocks = remember(text) { parseMarkdown(text) }
    val c = Mobi.colors
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        blocks.forEach { b ->
            when (b) {
                is MdBlock.Heading -> Text(
                    styled(b.text, c.text), color = c.text, fontWeight = FontWeight.SemiBold,
                    fontSize = when (b.level) { 1 -> 24.sp; 2 -> 20.sp; 3 -> 18.sp; else -> 16.sp },
                    lineHeight = when (b.level) { 1 -> 32.sp; 2 -> 28.sp; 3 -> 25.sp; else -> 24.sp },
                )
                is MdBlock.Para -> Text(styled(b.text, c.text), style = MaterialTheme.typography.bodyLarge, color = c.text)
                is MdBlock.Bullet -> Row(Modifier.padding(start = (b.depth * 16).dp)) {
                    Text("•", style = MaterialTheme.typography.bodyLarge, color = c.textMuted, modifier = Modifier.width(18.dp))
                    Text(styled(b.text, c.text), style = MaterialTheme.typography.bodyLarge, color = c.text)
                }
                is MdBlock.Numbered -> Row(Modifier.padding(start = (b.depth * 16).dp)) {
                    Text("${b.n}.", style = MaterialTheme.typography.bodyLarge, color = c.textMuted, modifier = Modifier.width(26.dp))
                    Text(styled(b.text, c.text), style = MaterialTheme.typography.bodyLarge, color = c.text)
                }
                is MdBlock.Quote -> Text(
                    styled(b.text, c.textMuted), style = MaterialTheme.typography.bodyLarge, color = c.textMuted,
                    modifier = Modifier.drawBehind { drawLine(c.border.copy(alpha = 0.4f), Offset(1.5f, 0f), Offset(1.5f, size.height), 3.dp.toPx()) }
                        .padding(start = 14.dp),
                )
                MdBlock.Rule -> HorizontalDivider(color = c.border)
                is MdBlock.Code -> CodeBlock(b.lang, b.code, onCopyCode)
            }
        }
    }
}

@Composable
private fun CodeBlock(lang: String, code: String, onCopy: (String) -> Unit) {
    val c = Mobi.colors
    Column(Modifier.fillMaxWidth().clip(Radius.r12).background(c.surfaceAlt).hairline(Radius.r12)) {
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(lang.ifEmpty { "code" }, style = MaterialTheme.typography.labelSmall, color = c.textMuted, fontFamily = Mono, modifier = Modifier.weight(1f))
            IconAction(Glyphs.Copy, com.mobicode.agent.ui.S.COPY, { onCopy(code) })
        }
        HorizontalDivider(color = c.border)
        SelectionContainer {
            Box(Modifier.horizontalScroll(rememberScrollState()).padding(12.dp)) {
                Text(code, fontFamily = Mono, fontSize = 13.sp, lineHeight = 19.sp, color = c.text, softWrap = false)
            }
        }
    }
}

@Composable
private fun styled(s: String, base: Color): AnnotatedString {
    val c = Mobi.colors
    return remember(s, base, c) {
        buildAnnotatedString {
            parseInline(s).forEach { sp ->
                when (sp.style) {
                    InlineStyle.PLAIN -> append(sp.text)
                    InlineStyle.BOLD -> withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(sp.text) }
                    InlineStyle.ITALIC -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(sp.text) }
                    InlineStyle.CODE -> withStyle(SpanStyle(fontFamily = Mono, fontSize = 14.sp, background = c.surfaceAlt)) { append(sp.text) }
                    InlineStyle.LINK -> withStyle(SpanStyle(color = c.accent, textDecoration = TextDecoration.Underline)) {
                        withLink(LinkAnnotation.Url(sp.url ?: "")) { append(sp.text) }
                    }
                }
            }
        }
    }
}
