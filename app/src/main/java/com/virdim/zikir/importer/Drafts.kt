package com.virdim.zikir.importer

import java.util.concurrent.atomic.AtomicLong

private val draftIds = AtomicLong(1)

fun nextDraftId(): Long = draftIds.getAndIncrement()

data class DraftBlock(
    val arabic: String = "",
    val transliteration: String = "",
    val translation: String = "",
    val repeatCount: Int = 1,
    val id: Long = nextDraftId()
) {
    val isEmpty get() = arabic.isBlank() && transliteration.isBlank() && translation.isBlank()

    fun mergedWith(next: DraftBlock): DraftBlock {
        fun join(a: String, b: String) = listOf(a, b).filter { it.isNotBlank() }.joinToString("\n")
        return copy(
            arabic = join(arabic, next.arabic),
            transliteration = join(transliteration, next.transliteration),
            translation = join(translation, next.translation),
            repeatCount = maxOf(repeatCount, next.repeatCount)
        )
    }
}

data class DraftSection(
    val title: String,
    val blocks: List<DraftBlock>,
    /** null: yeni başlık oluştur. */
    val targetGroupId: Long? = null,
    /** null: yeni bölüm oluştur. */
    val targetSectionId: Long? = null,
    val id: Long = nextDraftId()
)

class ImportException(message: String) : Exception(message)
