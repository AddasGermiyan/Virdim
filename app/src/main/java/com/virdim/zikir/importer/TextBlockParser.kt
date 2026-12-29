package com.virdim.zikir.importer

/**
 * Düz metni zikir bloklarına ayırır.
 *
 * - "---" satırı varsa bloklar onunla, yoksa boş satırlarla ayrılır.
 * - "# Başlık" satırı yeni bir bölüm başlatır.
 * - Arap harfli satırlar Arapça metne gider.
 * - "Okunuş:" ve "Anlam:" önekleri katmanı belirler; öneksiz Latin satırlar anlama gider.
 * - "x33", "33 defa" veya "Tekrar: 33" satırı tekrar sayısını belirler.
 */
object TextBlockParser {

    private val separator = Regex("^\\s*-{3,}\\s*$")
    private val heading = Regex("^\\s*#+\\s+(.+)$")
    private val translitPrefix = Regex("^\\s*(okunuş|okunuşu|okunus)\\s*:\\s*(.*)$", RegexOption.IGNORE_CASE)
    private val meaningPrefix = Regex("^\\s*(anlam|anlamı|meal|açıklama)\\s*:\\s*(.*)$", RegexOption.IGNORE_CASE)
    private val repeatLine = Regex(
        "^\\s*(?:tekrar\\s*[:=]\\s*(\\d+)|\\(?\\s*[x×]\\s*(\\d+)\\s*\\)?|\\(?\\s*(\\d+)\\s*(?:defa|kere|kez)\\s*\\)?)\\s*$",
        RegexOption.IGNORE_CASE
    )

    fun isArabic(text: String): Boolean {
        var letters = 0
        var arabic = 0
        for (c in text) {
            if (!c.isLetter()) continue
            letters++
            val code = c.code
            if (code in 0x0600..0x06FF || code in 0x0750..0x077F || code in 0x08A0..0x08FF ||
                code in 0xFB50..0xFDFF || code in 0xFE70..0xFEFF
            ) arabic++
        }
        return letters > 0 && arabic * 2 > letters
    }

    fun parse(text: String, defaultTitle: String): List<DraftSection> {
        val lines = text.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n').split('\n')
        val useSeparator = lines.any { separator.matches(it) }

        val sections = mutableListOf<DraftSection>()
        var title = defaultTitle
        var blocks = mutableListOf<DraftBlock>()
        val buffer = mutableListOf<String>()

        fun flushBlock() {
            parseBlock(buffer)?.let { blocks.add(it) }
            buffer.clear()
        }

        fun flushSection() {
            flushBlock()
            if (blocks.isNotEmpty()) sections.add(DraftSection(title, blocks))
            blocks = mutableListOf()
        }

        for (line in lines) {
            val head = heading.matchEntire(line)
            when {
                head != null -> {
                    flushSection()
                    title = head.groupValues[1].trim()
                }
                separator.matches(line) -> flushBlock()
                line.isBlank() && !useSeparator -> flushBlock()
                else -> buffer.add(line)
            }
        }
        flushSection()
        return sections
    }

    private enum class Layer { ARABIC, TRANSLIT, MEANING }

    private fun parseBlock(lines: List<String>): DraftBlock? {
        val parts = Layer.entries.associateWith { StringBuilder() }
        var repeat = 1
        var marked: Layer? = null
        var last = Layer.MEANING

        fun add(layer: Layer, value: String) {
            last = layer
            if (value.isBlank()) return
            val target = parts.getValue(layer)
            if (target.isNotEmpty()) target.append('\n')
            target.append(value.trim())
        }

        for (line in lines) {
            val count = repeatLine.matchEntire(line)
            val translit = translitPrefix.matchEntire(line)
            val meaning = meaningPrefix.matchEntire(line)
            when {
                count != null -> repeat = count.groupValues.drop(1)
                    .firstOrNull { it.isNotEmpty() }?.toIntOrNull()?.coerceIn(1, 100_000) ?: 1
                translit != null -> {
                    marked = Layer.TRANSLIT
                    add(Layer.TRANSLIT, translit.groupValues[2])
                }
                meaning != null -> {
                    marked = Layer.MEANING
                    add(Layer.MEANING, meaning.groupValues[2])
                }
                isArabic(line) -> add(Layer.ARABIC, line)
                line.none { it.isLetter() } -> add(last, line)
                else -> add(marked ?: Layer.MEANING, line)
            }
        }

        val block = DraftBlock(
            arabic = parts.getValue(Layer.ARABIC).toString(),
            transliteration = parts.getValue(Layer.TRANSLIT).toString(),
            translation = parts.getValue(Layer.MEANING).toString(),
            repeatCount = repeat
        )
        return block.takeUnless { it.isEmpty }
    }
}
