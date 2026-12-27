package com.karelisio.astre.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

internal enum class Mark { TITLE, BULLET, TEXT }

/** Un titre, une puce ou un paragraphe, encore avec ses liens et ses mots en gras. */
internal data class Block(val mark: Mark, val text: String)

/** Le peu de Markdown dont l'appli a besoin : titres, puces et paragraphes. Une ligne qui en suit une autre la prolonge. */
internal fun blocks(markdown: String): List<Block> {
    val out = ArrayList<Block>()
    var open = false
    for (raw in markdown.replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "").lines()) {
        val line = raw.trim()
        val title = Regex("#{1,6}\\s+(.+?)\\s*#*").matchEntire(line)
        val bullet = Regex("[-*+]\\s+(.+)").matchEntire(line)
        when {
            line.isEmpty() || line.all { it == '-' || it == '*' || it == '_' } -> open = false
            title != null -> {
                out += Block(Mark.TITLE, title.groupValues[1])
                open = false
            }
            bullet != null -> {
                out += Block(Mark.BULLET, bullet.groupValues[1])
                open = true
            }
            open -> out += out.removeAt(out.lastIndex).run { copy(text = "$text $line") }
            else -> {
                out += Block(Mark.TEXT, line)
                open = true
            }
        }
    }
    return out
}

private val Inline = Regex("""\[([^]]+)]\(([^)\s]*)\)|\*\*(.+?)\*\*|`([^`]+)`|\*([^*\s][^*]*)\*""")

/** Liens HTTPS et gras ; le reste des signes disparaît. */
internal fun inline(text: String, link: Color): AnnotatedString = buildAnnotatedString {
    var at = 0
    for (found in Inline.findAll(text)) {
        append(text, at, found.range.first)
        at = found.range.last + 1
        val (label, url, bold, code, slanted) = found.destructured
        if (url.startsWith("https://")) withLink(LinkAnnotation.Url(url, TextLinkStyles(SpanStyle(link, textDecoration = TextDecoration.Underline)))) { append(label) }
        else if (bold.isNotEmpty()) withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(bold) }
        else append(label + code + slanted)
    }
    append(text, at, text.length)
}

@Composable
internal fun Markdown(text: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val blocks = remember(text) { blocks(text) }
    Column(modifier, Arrangement.spacedBy(10.dp)) {
        for ((mark, words) in blocks) {
            val styled = remember(words, colors.primary) { inline(words, colors.primary) }
            when (mark) {
                Mark.TITLE -> Text(styled, Modifier.semantics { heading() }, color = colors.onSurface, style = type.titleLarge)
                Mark.TEXT -> Text(styled, color = colors.onSurfaceVariant, style = type.bodyLarge)
                Mark.BULLET -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("✦", Modifier.clearAndSetSemantics {}, color = colors.tertiary, style = type.bodyLarge)
                    Text(styled, Modifier.weight(1f), color = colors.onSurfaceVariant, style = type.bodyLarge)
                }
            }
        }
    }
}
