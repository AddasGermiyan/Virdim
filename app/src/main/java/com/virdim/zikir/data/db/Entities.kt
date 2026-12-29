package com.virdim.zikir.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "zikir_group")
data class ZikirGroup(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val sourceUrl: String = "",
    val sortOrder: Int = 0,
    val accentColor: Long = 0xFF1F6F5B,
    val createdAt: Long = System.currentTimeMillis()
) {
    /** Sayılı zikir başlığı: bölümleri sayaç ekranıyla açılır. İşaret sourceUrl alanında tutulur. */
    val isCounted get() = sourceUrl == COUNTED

    companion object {
        const val COUNTED = "sayili"
    }
}

@Entity(
    tableName = "zikir_section",
    foreignKeys = [
        ForeignKey(
            entity = ZikirGroup::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("groupId")]
)
data class ZikirSection(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val groupId: Long,
    val title: String,
    val sortOrder: Int = 0,
    val targetCount: Int = 0,
    val currentCount: Int = 0,
    /** currentCount değerinin ait olduğu gün (yyyy-MM-dd). */
    val countDate: String = "",
    /** En son "okundu" işaretlenen gün (yyyy-MM-dd). */
    val lastReadDate: String? = null,
    val scrollIndex: Int = 0,
    val scrollOffset: Int = 0
) {
    fun isReadOn(day: String) = lastReadDate == day
    fun countOn(day: String) = if (countDate == day) currentCount else 0
}

@Entity(
    tableName = "zikir_item",
    foreignKeys = [
        ForeignKey(
            entity = ZikirSection::class,
            parentColumns = ["id"],
            childColumns = ["sectionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("sectionId")]
)
data class ZikirItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sectionId: Long,
    val arabicText: String = "",
    val transliteration: String = "",
    val translation: String = "",
    val repeatCount: Int = 1,
    val sortOrder: Int = 0
)

/** Geçmiş okuma kaydı. Bölüm silinse bile kayıt kalsın diye başlıklar burada da tutulur. */
@Entity(tableName = "read_log", primaryKeys = ["date", "sectionId"])
data class ReadLog(
    val date: String,
    val sectionId: Long,
    val groupTitle: String,
    val sectionTitle: String
)

data class GroupWithProgress(
    @Embedded val group: ZikirGroup,
    val sectionCount: Int,
    val readCount: Int
)
