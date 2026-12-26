package scorpion.stingerlab.sn

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.text.TextUtils
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import com.google.android.material.color.MaterialColors
import org.commonmark.Extension
import org.commonmark.ext.autolink.AutolinkExtension
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension
import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.ext.task.list.items.TaskListItemsExtension
import org.commonmark.node.AbstractVisitor
import org.commonmark.node.BlockQuote
import org.commonmark.node.CustomBlock
import org.commonmark.node.HardLineBreak
import org.commonmark.node.Image
import org.commonmark.node.Link
import org.commonmark.node.Node
import org.commonmark.node.Paragraph
import org.commonmark.node.SoftLineBreak
import org.commonmark.node.Text
import org.commonmark.parser.Parser
import org.commonmark.renderer.NodeRenderer
import org.commonmark.renderer.html.HtmlNodeRendererContext
import org.commonmark.renderer.html.HtmlNodeRendererFactory
import org.commonmark.renderer.html.HtmlRenderer
import kotlin.math.abs

private class AlertBlock(val kind: String) : CustomBlock()

private class AlertRenderer(private val context: HtmlNodeRendererContext) : NodeRenderer {
    private val titles = mapOf(
        "note" to "Note",
        "tip" to "Tip",
        "important" to "Important",
        "warning" to "Warning",
        "caution" to "Caution",
    )

    override fun getNodeTypes(): Set<Class<out Node>> = setOf(AlertBlock::class.java)

    override fun render(node: Node) {
        val alert = node as AlertBlock
        val html = context.writer
        html.line()
        html.tag("div", mapOf("class" to "markdown-alert markdown-alert-${alert.kind}"))
        html.line()
        html.tag("p", mapOf("class" to "markdown-alert-title"))
        html.text(titles[alert.kind] ?: alert.kind)
        html.tag("/p")
        html.line()
        var child = node.firstChild
        while (child != null) {
            val next = child.next
            context.render(child)
            child = next
        }
        html.line()
        html.tag("/div")
        html.line()
    }
}

private class Linker(private val repo: String) : AbstractVisitor() {
    override fun visit(text: Text) {
        val literal = text.literal
        val pieces = ArrayList<Node>()
        var last = 0
        for (m in INLINE.findAll(literal)) {
            val replacement = piece(m) ?: continue
            if (m.range.first > last) pieces.add(Text(literal.substring(last, m.range.first)))
            pieces.add(replacement)
            last = m.range.last + 1
        }
        if (pieces.isEmpty()) return
        if (last < literal.length) pieces.add(Text(literal.substring(last)))
        var anchor: Node = text
        for (p in pieces) {
            anchor.insertAfter(p)
            anchor = p
        }
        text.unlink()
    }

    override fun visit(link: Link) {
        val dest = link.destination
        val only = link.firstChild as? Text
        if (only != null && link.firstChild === link.lastChild && only.literal == dest) {
            shorten(dest)?.let { only.literal = it }
        }
        link.destination = resolve(dest, "blob")
    }

    override fun visit(image: Image) {
        image.destination = resolve(image.destination, "raw")
    }

    private fun piece(m: MatchResult): Node? = when {
        m.groups[1] != null -> link("https://github.com/" + m.groupValues[1], "@" + m.groupValues[1])
        m.groups[2] != null -> if (repo.isEmpty()) null else link("$repo/issues/" + m.groupValues[2], "#" + m.groupValues[2])
        else -> EMOJI[m.groupValues[3]]?.let { Text(it) }
    }

    private fun link(url: String, label: String): Link = Link(url, null).apply { appendChild(Text(label)) }

    private fun shorten(url: String): String? =
        PULL.find(url)?.let { "#" + it.groupValues[1] }
            ?: COMPARE.find(url)?.groupValues?.get(1)
            ?: COMMIT.find(url)?.let { it.groupValues[1].take(7) }

    private fun resolve(url: String, mode: String): String = when {
        url.isEmpty() || url.startsWith("#") -> url
        url.startsWith("http://") || url.startsWith("https://") || url.startsWith("mailto:") || url.startsWith("data:image/") -> url
        url.startsWith("//") -> "https:$url"
        repo.isEmpty() -> if (mode == "raw") url else "#"
        else -> "$repo/$mode/HEAD/" + url.removePrefix("./").trimStart('/')
    }

    private companion object {
        val INLINE = Regex(
            """(?<![\w/@.`])@([A-Za-z0-9][A-Za-z0-9-]{0,38})(?![\w-])""" +
                """|(?<![\w&/#])#(\d{1,7})\b""" +
                """|:([a-z0-9_+-]+):"""
        )
        val PULL = Regex("""^https://github\.com/[^/]+/[^/]+/(?:pull|issues)/(\d+)/?$""")
        val COMPARE = Regex("""^https://github\.com/[^/]+/[^/]+/compare/([^?#]+)$""")
        val COMMIT = Regex("""^https://github\.com/[^/]+/[^/]+/commit/([0-9a-f]{7,40})/?$""")
        val EMOJI = mapOf(
            "tada" to "\uD83C\uDF89", "sparkles" to "\u2728", "bug" to "\uD83D\uDC1B", "fire" to "\uD83D\uDD25",
            "rocket" to "\uD83D\uDE80", "zap" to "\u26A1", "lock" to "\uD83D\uDD12", "memo" to "\uD83D\uDCDD",
            "art" to "\uD83C\uDFA8", "wrench" to "\uD83D\uDD27", "hammer" to "\uD83D\uDD28", "white_check_mark" to "\u2705",
            "x" to "\u274C", "warning" to "\u26A0\uFE0F", "bulb" to "\uD83D\uDCA1", "books" to "\uD83D\uDCDA",
            "package" to "\uD83D\uDCE6", "recycle" to "\u267B\uFE0F", "boom" to "\uD83D\uDCA5", "lipstick" to "\uD83D\uDC84",
            "construction" to "\uD83D\uDEA7", "arrow_up" to "\u2B06\uFE0F", "arrow_down" to "\u2B07\uFE0F",
            "heavy_plus_sign" to "\u2795", "heavy_minus_sign" to "\u2796", "rotating_light" to "\uD83D\uDEA8",
            "globe_with_meridians" to "\uD83C\uDF10", "sunglasses" to "\uD83D\uDE0E", "heart" to "\u2764\uFE0F",
            "star" to "\u2B50", "pushpin" to "\uD83D\uDCCC", "link" to "\uD83D\uDD17", "gear" to "\u2699\uFE0F",
            "thumbsup" to "\uD83D\uDC4D", "+1" to "\uD83D\uDC4D", "thumbsdown" to "\uD83D\uDC4E", "-1" to "\uD83D\uDC4E",
            "eyes" to "\uD83D\uDC40", "pray" to "\uD83D\uDE4F", "raised_hands" to "\uD83D\uDE4C", "hammer_and_wrench" to "\uD83D\uDEE0\uFE0F",
            "wastebasket" to "\uD83D\uDDD1\uFE0F", "fast_forward" to "\u23E9", "mag" to "\uD83D\uDD0D", "iphone" to "\uD83D\uDCF1",
            "bookmark" to "\uD83D\uDD16", "truck" to "\uD83D\uDE9A", "pencil2" to "\u270F\uFE0F", "ok_hand" to "\uD83D\uDC4C",
            "information_source" to "\u2139\uFE0F", "question" to "\u2753", "exclamation" to "\u2757", "100" to "\uD83D\uDCAF",
        )
    }
}

object ChangelogHtml {
    private val extensions: List<Extension> = listOf(
        TablesExtension.create(),
        StrikethroughExtension.create(),
        TaskListItemsExtension.create(),
        AutolinkExtension.create(),
    )

    private val parser: Parser = Parser.builder().extensions(extensions).build()

    private val renderer: HtmlRenderer = HtmlRenderer.builder()
        .extensions(extensions)
        .escapeHtml(false)
        .nodeRendererFactory(HtmlNodeRendererFactory { context -> AlertRenderer(context) })
        .build()

    private val repoPattern = Regex("""^https://github\.com/[^/\s]+/[^/#?\s]+""", RegexOption.IGNORE_CASE)
    private val alertMarker = Regex("""^\[!(NOTE|TIP|IMPORTANT|WARNING|CAUTION)]\s*""", RegexOption.IGNORE_CASE)
    private val blocked = Regex(
        """(?is)<(script|style|iframe|object|embed|form|template|noscript)\b.*?</\1\s*>|<(?:script|style|iframe|object|embed|link|meta|base|form)\b[^>]*>"""
    )

    fun fromMarkdown(markdown: String, repoUrl: String = ""): String {
        val repo = repoPattern.find(repoUrl.trim())?.value?.removeSuffix(".git").orEmpty()
        val document = parser.parse(markdown.replace("\r\n", "\n"))
        alerts(document)
        document.accept(Linker(repo))
        return blocked.replace(renderer.render(document), "")
    }

    private fun alerts(parent: Node) {
        var child = parent.firstChild
        while (child != null) {
            val next = child.next
            val replaced = if (child is BlockQuote) asAlert(child) else null
            alerts(replaced ?: child)
            child = next
        }
    }

    private fun asAlert(quote: BlockQuote): Node? {
        val paragraph = quote.firstChild as? Paragraph ?: return null
        val leading = ArrayList<Text>()
        var node = paragraph.firstChild
        while (node is Text) {
            leading.add(node)
            node = node.next
        }
        if (leading.isEmpty()) return null
        val joined = leading.joinToString("") { it.literal }
        val match = alertMarker.find(joined) ?: return null
        val rest = joined.substring(match.range.last + 1)
        val alert = AlertBlock(match.groupValues[1].lowercase())
        val after = leading.last().next
        leading.forEach { it.unlink() }
        if (rest.isNotEmpty()) {
            paragraph.prependChild(Text(rest))
        } else if (after is SoftLineBreak || after is HardLineBreak) {
            after.unlink()
        }
        if (paragraph.firstChild == null) paragraph.unlink()
        quote.insertBefore(alert)
        var child = quote.firstChild
        while (child != null) {
            val next = child.next
            alert.appendChild(child)
            child = next
        }
        quote.unlink()
        return alert
    }
}

private fun changelogPage(body: String, title: String, textColor: Int, dark: Boolean): String {
    val heading = if (title.isBlank()) "" else "<h1>${TextUtils.htmlEncode(title)}</h1>"
    val text = String.format("#%06X", 0xFFFFFF and textColor)
    val link = if (dark) "#4493f8" else "#0969da"
    val border = if (dark) "#3d444d" else "#d1d9e0"
    val codeBg = if (dark) "rgba(101,108,118,0.2)" else "rgba(129,139,152,0.12)"
    val muted = if (dark) "#9198a1" else "#59636e"
    val tip = if (dark) "#3fb950" else "#1a7f37"
    val important = if (dark) "#ab7df8" else "#8250df"
    val warning = if (dark) "#d29922" else "#9a6700"
    val caution = if (dark) "#f85149" else "#d1242f"
    val plKeyword = if (dark) "#ff7b72" else "#cf222e"
    val plString = if (dark) "#a5d6ff" else "#0a3069"
    val plConst = if (dark) "#79c0ff" else "#0550ae"
    val plEntity = if (dark) "#d2a8ff" else "#8250df"
    val plVar = if (dark) "#ffa657" else "#953800"
    val plTag = if (dark) "#7ee787" else "#116329"
    val plAdd = if (dark) "#aff5b4" else "#1a7f37"
    val plDel = if (dark) "#ffdcd7" else "#82071e"
    return """
    <!DOCTYPE html><html><head><meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <style>
    body{margin:0;padding:0;font:14px/1.5 -apple-system,system-ui,sans-serif;color:$text;word-wrap:break-word}
    body>:first-child{margin-top:0!important} body>:last-child{margin-bottom:0!important}
    a{color:$link;text-decoration:none}
    h1,h2,h3,h4,h5,h6{margin:20px 0 10px;font-weight:600;line-height:1.25}
    h1{font-size:1.6em;padding-bottom:.3em;border-bottom:1px solid $border}
    h2{font-size:1.3em;padding-bottom:.3em;border-bottom:1px solid $border}
    h3{font-size:1.1em} h4{font-size:1em} h5,h6{font-size:.9em}
    h6{color:$muted}
    .anchor{display:none}
    p,ul,ol,blockquote,pre,table,details,dl{margin:0 0 12px}
    ul,ol{padding-left:2em} li+li{margin-top:.25em} li>p{margin-top:12px}
    ul.contains-task-list,ul.contains-task-list ul,ul.contains-task-list ol{list-style:none;padding-left:1.4em}
    .task-list-item input{margin:0 .5em .25em -1.4em;vertical-align:middle}
    code,tt,kbd,samp{font:12px ui-monospace,SFMono-Regular,Menlo,Consolas,monospace;background:$codeBg;padding:.2em .4em;border-radius:6px}
    kbd{border:1px solid $border;border-bottom-width:2px;background:none}
    pre{background:$codeBg;padding:12px;border-radius:6px;overflow:auto;line-height:1.45}
    pre code,pre tt{background:none;padding:0;font-size:12px;white-space:pre}
    blockquote{padding:0 1em;color:$muted;border-left:.25em solid $border}
    blockquote>:last-child{margin-bottom:0}
    table{border-collapse:collapse;display:block;overflow:auto;max-width:100%}
    th,td{border:1px solid $border;padding:6px 12px} th{font-weight:600}
    tr:nth-child(2n){background:$codeBg}
    img{max-width:100%;height:auto} img[align=right]{padding-left:20px} img[align=left]{padding-right:20px}
    hr{height:.25em;padding:0;margin:20px 0;background:$border;border:0}
    details>summary{font-weight:600}
    del{opacity:.8} mark{background:#bb800966;color:inherit}
    sub,sup{font-size:.75em}
    .user-mention,.issue-link,.commit-link,.team-mention{font-weight:500}
    .highlight{margin:0 0 12px} .highlight pre{margin:0}
    .pl-c{color:$muted} .pl-k{color:$plKeyword} .pl-s,.pl-pds,.pl-sr{color:$plString}
    .pl-c1,.pl-sra,.pl-smi{color:$plConst} .pl-en{color:$plEntity} .pl-v,.pl-smw{color:$plVar}
    .pl-ent{color:$plTag} .pl-mi1{color:$plAdd;background:rgba(46,160,67,.15)}
    .pl-md{color:$plDel;background:rgba(248,81,73,.15)} .pl-mi{font-style:italic}
    .markdown-alert{padding:2px 16px;margin-bottom:12px;border-left:.25em solid $border}
    .markdown-alert>:last-child{margin-bottom:0}
    .markdown-alert-title{display:flex;align-items:center;gap:6px;font-weight:600;margin:6px 0 8px!important}
    .markdown-alert-title svg{fill:currentColor}
    .markdown-alert-note{border-color:$link} .markdown-alert-note .markdown-alert-title{color:$link}
    .markdown-alert-tip{border-color:$tip} .markdown-alert-tip .markdown-alert-title{color:$tip}
    .markdown-alert-important{border-color:$important} .markdown-alert-important .markdown-alert-title{color:$important}
    .markdown-alert-warning{border-color:$warning} .markdown-alert-warning .markdown-alert-title{color:$warning}
    .markdown-alert-caution{border-color:$caution} .markdown-alert-caution .markdown-alert-title{color:$caution}
    details>summary{cursor:pointer}
    details[open]>summary{margin-bottom:8px}
    ul:has(>li>input[type=checkbox]){list-style:none;padding-left:1.4em}
    li>input[type=checkbox]{margin:0 .5em .25em -1.4em;vertical-align:middle}
    table,.markdown-alert{max-width:100%}
    pre{max-width:100%}
    </style></head><body>$heading$body</body></html>
    """
}

private class ChangelogClient(private val context: Context) : WebViewClient() {
    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val url = request.url
        if (url.toString().startsWith("https://github.com/#")) return true
        if (url.scheme == "http" || url.scheme == "https") {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: Exception) {
            }
        }
        return true
    }
}

fun changelogWebView(context: Context, height: Int, scrollable: Boolean): WebView =
    WebView(context).apply {
        setBackgroundColor(Color.TRANSPARENT)
        overScrollMode = View.OVER_SCROLL_NEVER
        isVerticalScrollBarEnabled = scrollable
        isHorizontalScrollBarEnabled = false
        isNestedScrollingEnabled = scrollable
        settings.javaScriptEnabled = false
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, height)
        webViewClient = ChangelogClient(context)
        val slop = ViewConfiguration.get(context).scaledTouchSlop
        var downX = 0f
        var downY = 0f
        setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX
                    downY = e.rawY
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = abs(e.rawY - downY)
                    if (dy > slop && dy > abs(e.rawX - downX)) {
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                        return@setOnTouchListener !scrollable
                    }
                }
            }
            false
        }
    }

fun WebView.loadChangelog(body: String, title: String = "") {
    val textColor = MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurface, Color.WHITE)
    val dark = context.isNightMode()
    loadDataWithBaseURL("https://github.com/", changelogPage(body, title, textColor, dark), "text/html", "utf-8", null)
}
