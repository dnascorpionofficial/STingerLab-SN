package scorpion.stingerlab.sn

import java.util.regex.Pattern

enum class Language {
    PLAIN,
    HTML,
    CSS,
    JS,
    JSON,
    SHELL,
    CONFIG,
    PROPERTIES,
    MARKDOWN;

    companion object {
        fun forName(name: String): Language = when (name.substringAfterLast('.', "").lowercase()) {
            "html", "htm", "xml", "svg" -> HTML
            "css" -> CSS
            "js", "mjs", "cjs", "ts", "jsx", "tsx" -> JS
            "json" -> JSON
            "md", "markdown" -> MARKDOWN
            "sh", "bash", "zsh", "ksh" -> SHELL
            "prop", "properties", "env" -> PROPERTIES
            "conf", "cfg", "ini", "toml", "yaml", "yml", "rule" -> CONFIG
            else -> PLAIN
        }
    }
}

enum class TokenKind {
    COMMENT,
    STRING,
    KEYWORD,
    NUMBER,
    TAG,
    ATTRIBUTE,
    PROPERTY,
    META,
    FUNCTION
}

class Token(val start: Int, val end: Int, val kind: TokenKind)

object SyntaxHighlighter {
    private val jsPattern = Pattern.compile(
        """(?<comment>//[^\n]*|/\*.*?\*/)|(?<string>"(?:\\.|[^"\\\n])*"|'(?:\\.|[^'\\\n])*'|`(?:\\.|[^`\\])*`)|(?<number>\b(?:0[xX][0-9a-fA-F]+|\d+(?:\.\d+)?(?:[eE][+-]?\d+)?)\b)|(?<keyword>\b(?:var|let|const|function|return|if|else|for|while|do|switch|case|break|continue|new|delete|typeof|instanceof|in|of|this|class|extends|super|import|export|from|default|async|await|try|catch|finally|throw|null|undefined|true|false|void|yield|static)\b)|(?<function>\b[A-Za-z_$][\w$]*(?=\s*\())""",
        Pattern.DOTALL
    )
    private val jsGroups = listOf(
        "comment" to TokenKind.COMMENT,
        "string" to TokenKind.STRING,
        "number" to TokenKind.NUMBER,
        "keyword" to TokenKind.KEYWORD,
        "function" to TokenKind.FUNCTION
    )

    private val cssPattern = Pattern.compile(
        """(?<comment>/\*.*?\*/)|(?<string>"(?:\\.|[^"\\\n])*"|'(?:\\.|[^'\\\n])*')|(?<atrule>@[a-zA-Z-]+)|(?<number>#[0-9a-fA-F]{3,8}\b|-?\b\d+(?:\.\d+)?(?:px|em|rem|%|vh|vw|vmin|vmax|ms|s|deg|fr|ch|pt|cm|mm)?)|(?<property>[a-zA-Z-]+(?=\s*:))|(?<function>[a-zA-Z-]+(?=\())""",
        Pattern.DOTALL
    )
    private val cssGroups = listOf(
        "comment" to TokenKind.COMMENT,
        "string" to TokenKind.STRING,
        "atrule" to TokenKind.META,
        "number" to TokenKind.NUMBER,
        "property" to TokenKind.PROPERTY,
        "function" to TokenKind.FUNCTION
    )

    private val jsonPattern = Pattern.compile(
        """(?<property>"(?:\\.|[^"\\\n])*"(?=\s*:))|(?<string>"(?:\\.|[^"\\\n])*")|(?<number>-?\b\d+(?:\.\d+)?(?:[eE][+-]?\d+)?\b)|(?<keyword>\b(?:true|false|null)\b)"""
    )
    private val jsonGroups = listOf(
        "property" to TokenKind.PROPERTY,
        "string" to TokenKind.STRING,
        "number" to TokenKind.NUMBER,
        "keyword" to TokenKind.KEYWORD
    )

    private val shellPattern = Pattern.compile(
        """(?<comment>(?<![^\s])#[^\n]*)|(?<string>"(?:\\.|[^"\\\n])*"|'[^'\n]*')|(?<variable>[$]\{?)|(?<number>\b\d+\b)|(?<keyword>\b(?:if|then|else|elif|fi|for|while|until|do|done|case|esac|in|function|return|exit|local|export|readonly|break|continue|shift|set|unset|source|echo|eval|exec|trap|cd|true|false)\b)|(?<function>\b[A-Za-z_][\w-]*(?=[ \t]*\([ \t]*\)))"""
    )
    private val shellGroups = listOf(
        "comment" to TokenKind.COMMENT,
        "string" to TokenKind.STRING,
        "variable" to TokenKind.KEYWORD,
        "number" to TokenKind.NUMBER,
        "keyword" to TokenKind.KEYWORD,
        "function" to TokenKind.FUNCTION
    )

    private val configPattern = Pattern.compile(
        """(?<comment>^[ \t]*[#;][^\n]*)|(?<section>^[ \t]*\[[^\]\n]*])|(?<property>^[ \t]*[\w.\-]+(?=[ \t]*[=:]))|(?<string>"(?:\\.|[^"\\\n])*"|'[^'\n]*')|(?<number>\b\d+(?:\.\d+)?\b)|(?<keyword>\b(?:true|false|null)\b)""",
        Pattern.MULTILINE
    )
    private val configGroups = listOf(
        "comment" to TokenKind.COMMENT,
        "section" to TokenKind.KEYWORD,
        "property" to TokenKind.PROPERTY,
        "string" to TokenKind.STRING,
        "number" to TokenKind.NUMBER,
        "keyword" to TokenKind.KEYWORD
    )

    private val propertiesPattern = Pattern.compile(
        """(?<comment>^[ \t]*[#;][^\n]*)|(?<key>^[ \t]*[\w.\-]+[ \t]*=)(?<value>[^\n]*)""",
        Pattern.MULTILINE
    )
    private val propertiesGroups = listOf(
        "comment" to TokenKind.COMMENT,
        "key" to TokenKind.PROPERTY,
        "value" to TokenKind.STRING
    )

    private val shellVariable = Pattern.compile(
        """(?<open>[$]\{?)(?:(?<=\{)[^}\n]*\}|(?<=[$])(?:\w+|[@#?!*$-])?)"""
    )
    private val templateExpression = Pattern.compile("""(?<open>[$]\{)[^}\n]*(?<close>\})""")

    private class Interpolation(val quote: Char, val pattern: Pattern, val groups: List<String>)

    private val shellInterpolation = Interpolation('"', shellVariable, listOf("open"))
    private val templateInterpolation = Interpolation('`', templateExpression, listOf("open", "close"))

    private val markdownPattern = Pattern.compile(
        """(?<fence>^```.*?(?:^```[^\n]*|\z))|(?<comment><!--.*?-->|^>[^\n]*|^[ \t]*(?:-{3,}|\*{3,}|_{3,})[ \t]*$)|(?<heading>^#{1,6}[ \t][^\n]*)|(?<list>^[ \t]*(?:[-*+]|\d+[.)])(?=[ \t]))|(?<code>`[^`\n]+`)|(?<link>!?\[[^\]\n]*]\([^)\n]*\))|(?<emphasis>\*\*[^*\n]+\*\*|(?<!\w)__[^_\n]+__(?!\w)|\*[^*\s][^*\n]*\*|(?<!\w)_[^_\s][^_\n]*_(?!\w))""",
        Pattern.MULTILINE or Pattern.DOTALL
    )
    private val markdownGroups = listOf(
        "fence" to TokenKind.STRING,
        "comment" to TokenKind.COMMENT,
        "heading" to TokenKind.TAG,
        "list" to TokenKind.NUMBER,
        "code" to TokenKind.STRING,
        "link" to TokenKind.META,
        "emphasis" to TokenKind.KEYWORD
    )

    fun tokenize(text: String, language: Language): List<Token> {
        val out = ArrayList<Token>()
        tokenizeInto(text, language, 0, out)
        return out
    }

    private fun tokenizeInto(text: String, language: Language, offset: Int, out: MutableList<Token>) {
        when (language) {
            Language.JS -> scan(text, jsPattern, jsGroups, offset, out, templateInterpolation)
            Language.CSS -> scan(text, cssPattern, cssGroups, offset, out)
            Language.JSON -> scan(text, jsonPattern, jsonGroups, offset, out)
            Language.SHELL -> scan(text, shellPattern, shellGroups, offset, out, shellInterpolation)
            Language.CONFIG -> scan(text, configPattern, configGroups, offset, out)
            Language.PROPERTIES -> scan(text, propertiesPattern, propertiesGroups, offset, out)
            Language.MARKDOWN -> scan(text, markdownPattern, markdownGroups, offset, out)
            Language.HTML -> html(text, offset, out)
            Language.PLAIN -> Unit
        }
    }

    private fun scan(
        text: String,
        pattern: Pattern,
        groups: List<Pair<String, TokenKind>>,
        offset: Int,
        out: MutableList<Token>,
        interpolation: Interpolation? = null
    ) {
        val matcher = pattern.matcher(text)
        while (matcher.find()) {
            for ((name, kind) in groups) {
                val start = matcher.start(name)
                val end = matcher.end(name)
                if (start < 0 || end <= start) continue
                if (kind == TokenKind.STRING && interpolation != null && text[start] == interpolation.quote) {
                    interpolate(text, start, end, offset, interpolation, out)
                } else {
                    out.add(Token(offset + start, offset + end, kind))
                }
            }
        }
    }

    private fun interpolate(text: String, start: Int, end: Int, offset: Int, interpolation: Interpolation, out: MutableList<Token>) {
        val matcher = interpolation.pattern.matcher(text).region(start, end)
        var cursor = start
        while (matcher.find()) {
            if (matcher.start() > cursor) out.add(Token(offset + cursor, offset + matcher.start(), TokenKind.STRING))
            for (name in interpolation.groups) {
                if (matcher.start(name) >= 0) out.add(Token(offset + matcher.start(name), offset + matcher.end(name), TokenKind.KEYWORD))
            }
            cursor = matcher.end()
        }
        if (cursor < end) out.add(Token(offset + cursor, offset + end, TokenKind.STRING))
    }

    private fun html(text: String, offset: Int, out: MutableList<Token>) {
        val n = text.length
        var i = 0
        while (i < n) {
            val lt = text.indexOf('<', i)
            if (lt < 0 || lt + 1 >= n) break
            if (text.startsWith("<!--", lt)) {
                val close = text.indexOf("-->", lt + 4)
                val end = if (close < 0) n else close + 3
                out.add(Token(offset + lt, offset + end, TokenKind.COMMENT))
                i = end
                continue
            }
            val next = text[lt + 1]
            if (!(next.isLetter() || next == '/' || next == '!' || next == '?')) {
                i = lt + 1
                continue
            }
            var j = lt + 1
            if (next == '/' || next == '!' || next == '?') j++
            val nameStart = j
            while (j < n && (text[j].isLetterOrDigit() || text[j] == '-' || text[j] == ':' || text[j] == '_')) j++
            val name = text.substring(nameStart, j).lowercase()
            val closing = next == '/'
            val tagKind = if (next == '!') TokenKind.META else TokenKind.TAG
            out.add(Token(offset + lt, offset + j, tagKind))
            while (j < n && text[j] != '>') {
                val c = text[j]
                if (c == '"' || c == '\'') {
                    val close = text.indexOf(c, j + 1)
                    val end = if (close < 0) n else close + 1
                    out.add(Token(offset + j, offset + end, TokenKind.STRING))
                    j = end
                } else if (c.isLetter() || c == '_' || c == ':' || c == '@') {
                    val start = j
                    while (j < n && (text[j].isLetterOrDigit() || text[j] == '-' || text[j] == '_' || text[j] == ':' || text[j] == '.' || text[j] == '@')) j++
                    out.add(Token(offset + start, offset + j, TokenKind.ATTRIBUTE))
                } else {
                    j++
                }
            }
            var selfClosing = false
            if (j < n) {
                selfClosing = j > 0 && text[j - 1] == '/'
                out.add(Token(offset + j, offset + j + 1, tagKind))
                j++
            }
            i = j
            if (!closing && !selfClosing && (name == "script" || name == "style")) {
                val close = text.indexOf("</$name", i, ignoreCase = true)
                val end = if (close < 0) n else close
                if (end > i) {
                    val inner = if (name == "script") Language.JS else Language.CSS
                    tokenizeInto(text.substring(i, end), inner, offset + i, out)
                }
                i = end
            }
        }
    }
}
