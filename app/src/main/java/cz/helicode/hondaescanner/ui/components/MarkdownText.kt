package cz.helicode.hondaescanner.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.helicode.hondaescanner.ui.theme.HondaTheme

@Composable
fun GitHubMarkdownText(markdown: String) {
    val colors = HondaTheme.colors
    val lines = remember(markdown) { markdown.replace("\r\n", "\n").lines() }

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        lines.forEachIndexed { index, rawLine ->
            val trimmed = rawLine.trim()
            when {
                trimmed.isEmpty() -> {
                    if (index > 0 && index < lines.lastIndex) {
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                }
                trimmed == "---" || trimmed == "***" -> {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = colors.navDivider,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
                trimmed.startsWith("# ") || trimmed.startsWith("## ") -> {
                    val headingText = trimmed.removePrefix("## ").removePrefix("# ").trim()
                    if (index > 0) Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = parseInlineMarkdown(
                            text = headingText,
                            boldColor = colors.textPrimary,
                            codeBg = colors.highlight,
                            codeColor = colors.accent,
                            linkColor = colors.accent
                        ),
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 19.sp
                    )
                }
                trimmed.startsWith("### ") -> {
                    val subheadingText = trimmed.removePrefix("### ").trim()
                    if (index > 0) Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = parseInlineMarkdown(
                            text = subheadingText,
                            boldColor = colors.textPrimary,
                            codeBg = colors.highlight,
                            codeColor = colors.accent,
                            linkColor = colors.accent
                        ),
                        color = colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 18.sp
                    )
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    val bulletBody = trimmed.substring(2).trim()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "•",
                            color = colors.accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 17.sp
                        )
                        Text(
                            text = parseInlineMarkdown(
                                text = bulletBody,
                                boldColor = colors.textPrimary,
                                codeBg = colors.highlight,
                                codeColor = colors.accent,
                                linkColor = colors.accent
                            ),
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                else -> {
                    Text(
                        text = parseInlineMarkdown(
                            text = trimmed,
                            boldColor = colors.textPrimary,
                            codeBg = colors.highlight,
                            codeColor = colors.accent,
                            linkColor = colors.accent
                        ),
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            }
        }
    }
}

private fun parseInlineMarkdown(
    text: String,
    boldColor: Color,
    codeBg: Color,
    codeColor: Color,
    linkColor: Color
): AnnotatedString = buildAnnotatedString {
    appendInlineMarkdown(
        text = text,
        boldColor = boldColor,
        codeBg = codeBg,
        codeColor = codeColor,
        linkColor = linkColor
    )
}

private fun AnnotatedString.Builder.appendInlineMarkdown(
    text: String,
    boldColor: Color,
    codeBg: Color,
    codeColor: Color,
    linkColor: Color
) {
    var i = 0
    val n = text.length
    while (i < n) {
        // Bold: **...** (supports nested `code` and *italic*)
        if (i + 1 < n && text[i] == '*' && text[i + 1] == '*') {
            val end = text.indexOf("**", startIndex = i + 2)
            if (end > i + 2) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = boldColor)) {
                    appendInlineMarkdown(
                        text = text.substring(i + 2, end),
                        boldColor = boldColor,
                        codeBg = codeBg,
                        codeColor = codeColor,
                        linkColor = linkColor
                    )
                }
                i = end + 2
                continue
            }
        }
        // Inline code: `...`
        if (text[i] == '`') {
            val end = text.indexOf('`', startIndex = i + 1)
            if (end > i + 1) {
                withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        color = codeColor,
                        background = codeBg
                    )
                ) {
                    append(text.substring(i + 1, end))
                }
                i = end + 1
                continue
            }
        }
        // Italic: *...*
        if (text[i] == '*' && (i + 1 < n && text[i + 1] != '*' && !text[i + 1].isWhitespace())) {
            val end = findClosingSingleAsterisk(text, i + 1)
            if (end > i + 1) {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    appendInlineMarkdown(
                        text = text.substring(i + 1, end),
                        boldColor = boldColor,
                        codeBg = codeBg,
                        codeColor = codeColor,
                        linkColor = linkColor
                    )
                }
                i = end + 1
                continue
            }
        }
        // Markdown link: [label](url)
        if (text[i] == '[') {
            val closeBracket = text.indexOf(']', startIndex = i + 1)
            if (closeBracket > i + 1 && closeBracket + 1 < n && text[closeBracket + 1] == '(') {
                val closeParen = text.indexOf(')', startIndex = closeBracket + 2)
                if (closeParen > closeBracket + 2) {
                    withStyle(SpanStyle(color = linkColor, fontWeight = FontWeight.Medium)) {
                        append(text.substring(i + 1, closeBracket))
                    }
                    i = closeParen + 1
                    continue
                }
            }
        }
        append(text[i])
        i++
    }
}

private fun findClosingSingleAsterisk(text: String, start: Int): Int {
    var j = start
    val n = text.length
    while (j < n) {
        if (text[j] == '*') {
            if (j + 1 < n && text[j + 1] == '*') {
                j += 2
                continue
            }
            if (!text[j - 1].isWhitespace()) {
                return j
            }
        }
        j++
    }
    return -1
}
