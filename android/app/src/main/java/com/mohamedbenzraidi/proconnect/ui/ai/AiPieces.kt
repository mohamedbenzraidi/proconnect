package com.mohamedbenzraidi.proconnect.ui.ai

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

/** Attente d'une réponse de Gemini, qui peut être longue. */
@Composable
fun AiWaiting(text: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 12.dp))
    }
}

private val heading = Regex("^#{1,6}\\s+(.*)$")
private val bullet = Regex("^(\\s*)[*+-]\\s+(.*)$")
private val rule = Regex("^\\s*([-*_])(\\s*\\1){2,}\\s*$")
private val emphasis = Regex("\\*{2,3}(.+?)\\*{2,3}|`([^`]+)`|(?<![*\\w])\\*(?!\\s)([^*]+?)\\*(?![*\\w])")

/** Gemini répond souvent en Markdown : titres, listes et gras sont mis en forme, le reste est affiché tel quel. */
fun formatAnswer(text: String): AnnotatedString = buildAnnotatedString {
    text.trim().lines().filterNot { rule.matches(it) }.forEachIndexed { index, line ->
        if (index > 0) append('\n')
        val title = heading.find(line)
        val item = bullet.find(line)
        when {
            title != null -> withStyle(SpanStyle(fontWeight = FontWeight(600))) { appendEmphasis(title.groupValues[1]) }
            item != null -> {
                append(item.groupValues[1] + "• ")
                appendEmphasis(item.groupValues[2])
            }
            else -> appendEmphasis(line)
        }
    }
}

private fun AnnotatedString.Builder.appendEmphasis(line: String) {
    var position = 0
    emphasis.findAll(line).forEach { match ->
        append(line.substring(position, match.range.first))
        val (bold, code, light) = match.destructured
        if (bold.isNotEmpty()) withStyle(SpanStyle(fontWeight = FontWeight(600))) { append(bold.replace("`", "")) } else append(code + light)
        position = match.range.last + 1
    }
    append(line.substring(position))
}
