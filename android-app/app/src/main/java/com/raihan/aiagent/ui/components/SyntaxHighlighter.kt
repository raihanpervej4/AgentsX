package com.raihan.aiagent.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight

/**
 * Multi-language syntax highlighter for code blocks & the integrated code editor.
 * Supports Kotlin, Java, JS/TS, HTML, CSS, XML, JSON, Python, Bash, Gradle, C#.
 */
object SyntaxHighlighter {

    private val keywords = setOf(
        "package", "import", "class", "object", "interface", "fun", "val", "var",
        "return", "if", "else", "when", "for", "while", "do", "break", "continue",
        "try", "catch", "finally", "throw", "true", "false", "null", "override",
        "private", "public", "protected", "internal", "suspend", "data", "sealed",
        "enum", "companion", "lateinit", "by", "in", "is", "as", "this", "super",
        "const", "let", "function", "async", "await", "export", "default", "from",
        "def", "lambda", "with", "yield", "elif", "pass", "and", "or", "not",
        "using", "namespace", "void", "int", "float", "double", "string", "bool",
        "plugins", "android", "dependencies", "implementation", "defaultConfig"
    )

    private val tokenRegex = Regex(
        """(//[^\n]*|#[^\n]*|/\*[\s\S]*?\*/|<!--[\s\S]*?-->|"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|`[^`]*`|@[A-Za-z_][A-Za-z0-9_]*|\b\d+(?:\.\d+)?\b|\b[A-Za-z_][A-Za-z0-9_]*\b)"""
    )

    fun highlight(code: String, isDark: Boolean = true): AnnotatedString {
        val keywordColor = if (isDark) Color(0xFF7B61FF) else Color(0xFF5A32D6)
        val stringColor = if (isDark) Color(0xFF00FFA3) else Color(0xFF0A7D4F)
        val commentColor = if (isDark) Color(0xFF6B7F9E) else Color(0xFF6E7D94)
        val numberColor = if (isDark) Color(0xFFFFB020) else Color(0xFFB36800)
        val annotationColor = if (isDark) Color(0xFFFF2EA6) else Color(0xFFC21872)
        val typeColor = if (isDark) Color(0xFF00F0FF) else Color(0xFF006D9E)
        val defaultColor = if (isDark) Color(0xFFEAF3FF) else Color(0xFF132038)

        return buildAnnotatedString {
            append(code)
            addStyle(SpanStyle(color = defaultColor), 0, code.length)

            for (match in tokenRegex.findAll(code)) {
                val token = match.value
                val start = match.range.first
                val end = match.range.last + 1
                val style = when {
                    token.startsWith("//") || token.startsWith("/*") ||
                        token.startsWith("<!--") || (token.startsWith("#") && !token.startsWith("#include")) ->
                        SpanStyle(color = commentColor)
                    token.startsWith("\"") || token.startsWith("'") || token.startsWith("`") ->
                        SpanStyle(color = stringColor)
                    token.startsWith("@") ->
                        SpanStyle(color = annotationColor, fontWeight = FontWeight.Medium)
                    token[0].isDigit() ->
                        SpanStyle(color = numberColor)
                    token in keywords ->
                        SpanStyle(color = keywordColor, fontWeight = FontWeight.SemiBold)
                    token[0].isUpperCase() ->
                        SpanStyle(color = typeColor)
                    else -> null
                }
                if (style != null) addStyle(style, start, end)
            }
        }
    }
}
