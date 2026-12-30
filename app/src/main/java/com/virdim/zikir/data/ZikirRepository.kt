package com.virdim.zikir.data

import androidx.room.withTransaction
import com.virdim.zikir.data.db.AppDatabase
import com.virdim.zikir.data.db.ReadLog
import com.virdim.zikir.data.db.ZikirGroup
import com.virdim.zikir.data.db.ZikirItem
import com.virdim.zikir.data.db.ZikirSection
import com.virdim.zikir.importer.DraftSection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class ZikirRepository(
    private val db: AppDatabase,
    private val appScope: CoroutineScope
) {
    private val dao = db.dao()

    private val _today = MutableStateFlow(LocalDate.now().toString())
    val today: StateFlow<String> = _today.asStateFlow()

    val groupsWithProgress = today.flatMapLatest { dao.observeGroupsWithProgress(it) }
    val groups = dao.observeGroups()
    val allSections = dao.observeAllSections()
    val logs = dao.observeLogs()

    fun group(id: Long) = dao.observeGroup(id)
    fun groupOfSection(sectionId: Long) = dao.observeGroupOfSection(sectionId)
    fun sections(groupId: Long) = dao.observeSections(groupId)
    fun section(id: Long) = dao.observeSection(id)
    fun items(sectionId: Long) = dao.observeItems(sectionId)

    /** Yerel tarihe göre günü tazeler ve eski günlük sayaçları sıfırlar. */
    fun refreshDay() {
        val now = LocalDate.now().toString()
        _today.value = now
        appScope.launch { dao.resetOldCounts(now) }
    }

    // Başlıklar
    suspend fun saveGroup(id: Long?, title: String, description: String, color: Long, counted: Boolean = false) {
        db.withTransaction {
            val old = id?.let { dao.group(it) }
            if (old == null) {
                dao.insertGroup(
                    ZikirGroup(
                        title = title,
                        description = description,
                        accentColor = color,
                        sourceUrl = if (counted) ZikirGroup.COUNTED else "",
                        sortOrder = dao.nextGroupOrder()
                    )
                )
            } else {
                dao.updateGroup(old.copy(title = title, description = description, accentColor = color))
            }
        }
    }

    suspend fun deleteGroup(id: Long) = dao.deleteGroup(id)

    suspend fun moveGroup(id: Long, delta: Int) = db.withTransaction {
        reorder(dao.groups().map { it.id }, id, delta) { item, order -> dao.setGroupOrder(item, order) }
    }

    // Bölümler
    suspend fun saveSection(groupId: Long, id: Long?, title: String, target: Int) {
        db.withTransaction {
            if (id == null) {
                dao.insertSection(
                    ZikirSection(
                        groupId = groupId,
                        title = title,
                        targetCount = target,
                        sortOrder = dao.nextSectionOrder(groupId)
                    )
                )
            } else {
                dao.updateSection(id, title, target)
            }
        }
    }

    suspend fun deleteSection(id: Long) = dao.deleteSection(id)

    suspend fun moveSection(groupId: Long, id: Long, delta: Int) = db.withTransaction {
        reorder(dao.sections(groupId).map { it.id }, id, delta) { item, order ->
            dao.setSectionOrder(item, order)
        }
    }

    suspend fun setRead(sectionId: Long, read: Boolean) {
        db.withTransaction {
            val section = dao.section(sectionId) ?: return@withTransaction
            val group = dao.group(section.groupId) ?: return@withTransaction
            val day = LocalDate.now().toString()
            if (read) {
                dao.setReadDate(sectionId, day)
                dao.insertLog(ReadLog(day, sectionId, group.title, section.title))
            } else {
                dao.setReadDate(sectionId, null)
                dao.deleteLog(day, sectionId)
            }
        }
    }

    suspend fun increment(sectionId: Long) = dao.incrementCount(sectionId, LocalDate.now().toString())

    suspend fun resetCount(sectionId: Long) = dao.resetCount(sectionId, LocalDate.now().toString())

    /** Ekran kapanırken de tamamlansın diye uygulama kapsamında yazılır. */
    fun saveScroll(sectionId: Long, index: Int, offset: Int) {
        appScope.launch { dao.saveScroll(sectionId, index, offset) }
    }

    // Metin blokları
    suspend fun saveItem(item: ZikirItem) {
        db.withTransaction {
            if (item.id == 0L) {
                dao.insertItem(item.copy(sortOrder = dao.nextItemOrder(item.sectionId)))
            } else {
                dao.updateItem(item)
            }
        }
    }

    suspend fun addItems(sectionId: Long, items: List<ZikirItem>) {
        db.withTransaction {
            var order = dao.nextItemOrder(sectionId)
            items.forEach { dao.insertItem(it.copy(id = 0, sectionId = sectionId, sortOrder = order++)) }
        }
    }

    /**
     * Gömülü Delâil'in önceden kurulmuş kopyasını düzeltir: 26. salavattaki şahıs adını yer tutucuyla
     * değiştirir ve eksik 27. salavatı ekler. Yalnızca metni yeni haliyle (parantez içi hariç)
     * birebir aynı olan bloklara dokunur; elle düzenlenmiş metinler korunur.
     */
    suspend fun patchDelail(text26: String, text27: String) = db.withTransaction {
        val parentheses = Regex("\\([^()]*\\)")
        fun key(text: String) = text.replace(parentheses, "()")
        for (item in dao.itemsStartingWith("• 26\n")) {
            if (key(item.arabicText) != key(text26)) continue
            dao.updateItem(item.copy(arabicText = text26))
            val items = dao.items(item.sectionId)
            if (items.any { it.arabicText.startsWith("• 27\n") }) continue
            val ids = items.map { it.id }.toMutableList()
            val newId = dao.insertItem(ZikirItem(sectionId = item.sectionId, arabicText = text27))
            ids.add(ids.indexOf(item.id) + 1, newId)
            ids.forEachIndexed { order, id -> dao.setItemOrder(id, order) }
        }
    }

    /**
     * Önceden kurulmuş gömülü Delâil'e sonradan gelen bölümleri ekler. Başlık, [anchors] metinlerinden
     * biriyle bulunur; bulunamazsa (kullanıcı silmişse) hiçbir şey eklenmez.
     * [front] mevcut bölümlerin önüne, [back] sonuna gelir.
     */
    suspend fun addBuiltInSections(
        anchors: List<String>,
        front: List<DraftSection>,
        back: List<DraftSection>
    ) = db.withTransaction {
        val anchor = anchors.firstNotNullOfOrNull { dao.itemsStartingWith(it).firstOrNull() }
        val groupId = anchor?.let { dao.section(it.sectionId) }?.groupId ?: return@withTransaction
        val existing = dao.sections(groupId)
        val titles = existing.map { it.title }.toSet()

        suspend fun add(drafts: List<DraftSection>): List<Long> =
            drafts.filter { it.title !in titles }.map { draft ->
                val sectionId = dao.insertSection(ZikirSection(groupId = groupId, title = draft.title))
                draft.blocks.forEachIndexed { order, block ->
                    dao.insertItem(ZikirItem(sectionId = sectionId, arabicText = block.arabic, sortOrder = order))
                }
                sectionId
            }

        val first = add(front)
        val last = add(back)
        if (first.isEmpty() && last.isEmpty()) return@withTransaction
        (first + existing.map { it.id } + last).forEachIndexed { order, id -> dao.setSectionOrder(id, order) }
    }

    suspend fun deleteItem(id: Long) = dao.deleteItem(id)

    suspend fun moveItem(sectionId: Long, id: Long, delta: Int) = db.withTransaction {
        reorder(dao.items(sectionId).map { it.id }, id, delta) { item, order ->
            dao.setItemOrder(item, order)
        }
    }

    /** Önizlemede onaylanan taslakları tek işlemde kaydeder. Kaydedilen blok sayısını döndürür. */
    suspend fun saveDrafts(newGroupTitle: String, sourceUrl: String, drafts: List<DraftSection>): Int =
        db.withTransaction {
            var newGroupId: Long? = null
            var saved = 0
            for (draft in drafts) {
                if (draft.blocks.isEmpty()) continue
                val existingGroup = draft.targetGroupId?.let { dao.group(it) }
                val groupId = existingGroup?.id ?: newGroupId ?: dao.insertGroup(
                    ZikirGroup(
                        title = newGroupTitle.ifBlank { "İçe aktarılan" },
                        sourceUrl = sourceUrl,
                        sortOrder = dao.nextGroupOrder()
                    )
                ).also { newGroupId = it }

                val existingSection = draft.targetSectionId
                    ?.let { dao.section(it) }
                    ?.takeIf { it.groupId == groupId }
                val sectionId = existingSection?.id ?: dao.insertSection(
                    ZikirSection(
                        groupId = groupId,
                        title = draft.title.ifBlank { "Bölüm" },
                        sortOrder = dao.nextSectionOrder(groupId)
                    )
                )

                var order = dao.nextItemOrder(sectionId)
                for (block in draft.blocks) {
                    dao.insertItem(
                        ZikirItem(
                            sectionId = sectionId,
                            arabicText = block.arabic,
                            transliteration = block.transliteration,
                            translation = block.translation,
                            repeatCount = block.repeatCount,
                            sortOrder = order++
                        )
                    )
                    saved++
                }
            }
            saved
        }

    private suspend fun reorder(
        ids: List<Long>,
        id: Long,
        delta: Int,
        write: suspend (Long, Int) -> Unit
    ) {
        val from = ids.indexOf(id)
        val to = from + delta
        if (from < 0 || to !in ids.indices) return
        val list = ids.toMutableList()
        list.add(to, list.removeAt(from))
        list.forEachIndexed { order, item -> write(item, order) }
    }
}
