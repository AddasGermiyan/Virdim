package com.virdim.zikir.importer

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import org.jsoup.select.NodeTraversor
import org.jsoup.select.NodeVisitor
import java.net.URI

data class PageLink(val title: String, val url: String)

data class PageContent(
    val title: String,
    val url: String,
    val sections: List<DraftSection>,
    val links: List<PageLink>
)

/** Siteye özel sınıf adlarına dayanmadan, standart HTML etiketleriyle metin ve bağlantı çıkarır. */
object HtmlExtractor {

    private const val NOISE =
        "script, style, noscript, template, nav, header, footer, aside, input, textarea, label, iframe, svg, button, " +
            "select, [role=navigation], [role=banner], [role=contentinfo], [aria-hidden=true], [hidden]"

    private val blockTags = setOf(
        "address", "article", "blockquote", "body", "dd", "div", "dl", "dt", "figcaption", "figure",
        "li", "main", "ol", "p", "pre", "section", "table", "tbody", "td", "th", "thead", "tr", "ul", "hr"
    )
    private val headingTags = setOf("h1", "h2", "h3", "h4", "h5", "h6")

    fun extract(document: Document, url: String): PageContent {
        val pageTitle = document.title().trim().ifEmpty { "İçe aktarılan sayfa" }
        // Gün sayfaları çoğu zaman menüde durur; bağlantılar temizlikten önce toplanır.
        val allLinks = links(document, url)

        val body = document.body().clone()
        body.select(NOISE).remove()
        val contentUrls = body.select("a[href]").map { it.absUrl("href").substringBefore('#') }.toSet()
        val ordered = allLinks.sortedBy { if (it.url in contentUrls) 0 else 1 }

        return PageContent(pageTitle, url, sections(body, pageTitle), ordered)
    }

    private fun links(document: Document, pageUrl: String): List<PageLink> {
        val host = host(pageUrl)
        val current = pageUrl.substringBefore('#')
        return document.select("a[href]").mapNotNull { a ->
            val target = a.absUrl("href").substringBefore('#')
            if (!target.startsWith("http") || target == current || host(target) != host) return@mapNotNull null
            val label = a.text().trim()
                .ifEmpty { a.attr("title").trim() }
                .ifEmpty { target.trimEnd('/').substringAfterLast('/') }
            PageLink(label, target)
        }.distinctBy { it.url }.take(200)
    }

    private fun host(url: String): String =
        runCatching { URI(url).host.orEmpty().removePrefix("www.") }.getOrDefault("")

    private fun sections(body: Element, defaultTitle: String): List<DraftSection> {
        val result = mutableListOf<DraftSection>()
        var title = defaultTitle
        var blocks = mutableListOf<DraftBlock>()
        val text = StringBuilder()
        var linkChars = 0

        fun flushBlock() {
            val value = text.toString()
                .lines().map { it.replace(Regex("[ \\t\\u00A0]+"), " ").trim() }
                .filter { it.isNotEmpty() }
                .joinToString("\n")
            // Neredeyse tamamı bağlantı olan kısa parçalar menü kalıntısıdır.
            val menuLike = value.length < 80 && value.isNotEmpty() && linkChars >= value.length
            if (value.isNotEmpty() && !menuLike) {
                blocks.addAll(TextBlockParser.parse(value.replace(Regex("(?m)^#+\\s*"), ""), title)
                    .flatMap { it.blocks })
            }
            text.clear()
            linkChars = 0
        }

        fun flushSection() {
            flushBlock()
            if (blocks.isNotEmpty()) result.add(DraftSection(title, blocks))
            blocks = mutableListOf()
        }

        var headingDepth = -1
        val heading = StringBuilder()

        NodeTraversor.traverse(object : NodeVisitor {
            override fun head(node: Node, depth: Int) {
                if (node is TextNode) {
                    if (headingDepth >= 0) {
                        heading.append(node.text())
                    } else {
                        // pre içinde satır sonları korunur, diğer yerlerde boşluğa çevrilir.
                        val pre = (node.parent() as? Element)?.tagName() == "pre"
                        text.append(if (pre) node.wholeText else node.text())
                    }
                } else if (node is Element) {
                    val tag = node.tagName()
                    when {
                        tag in headingTags && headingDepth < 0 -> {
                            flushBlock()
                            headingDepth = depth
                            heading.clear()
                        }
                        tag == "br" -> text.append('\n')
                        tag == "a" -> linkChars += node.text().trim().length
                        tag in blockTags -> flushBlock()
                    }
                }
            }

            override fun tail(node: Node, depth: Int) {
                if (node !is Element) return
                if (depth == headingDepth && node.tagName() in headingTags) {
                    headingDepth = -1
                    val value = heading.toString().trim()
                    if (value.isNotEmpty()) {
                        flushSection()
                        title = value.take(120)
                    }
                } else if (node.tagName() in blockTags) {
                    flushBlock()
                }
            }
        }, body)

        flushSection()
        return result
    }
}
