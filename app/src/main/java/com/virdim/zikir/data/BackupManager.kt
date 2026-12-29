package com.virdim.zikir.data

import androidx.room.withTransaction
import com.virdim.zikir.data.db.AppDatabase
import com.virdim.zikir.data.db.ReadLog
import com.virdim.zikir.data.db.ZikirGroup
import com.virdim.zikir.data.db.ZikirItem
import com.virdim.zikir.data.db.ZikirSection
import org.json.JSONArray
import org.json.JSONObject

class BackupManager(private val db: AppDatabase) {
    private val dao = db.dao()

    suspend fun export(): String = db.withTransaction {
        val groups = JSONArray()
        for (g in dao.groups()) {
            val sections = JSONArray()
            for (s in dao.sections(g.id)) {
                val items = JSONArray()
                for (i in dao.items(s.id)) {
                    items.put(
                        JSONObject()
                            .put("arabicText", i.arabicText)
                            .put("transliteration", i.transliteration)
                            .put("translation", i.translation)
                            .put("repeatCount", i.repeatCount)
                    )
                }
                sections.put(
                    JSONObject()
                        .put("id", s.id)
                        .put("title", s.title)
                        .put("targetCount", s.targetCount)
                        .put("currentCount", s.currentCount)
                        .put("countDate", s.countDate)
                        .put("lastReadDate", s.lastReadDate ?: "")
                        .put("scrollIndex", s.scrollIndex)
                        .put("scrollOffset", s.scrollOffset)
                        .put("items", items)
                )
            }
            groups.put(
                JSONObject()
                    .put("title", g.title)
                    .put("description", g.description)
                    .put("sourceUrl", g.sourceUrl)
                    .put("accentColor", g.accentColor)
                    .put("createdAt", g.createdAt)
                    .put("sections", sections)
            )
        }
        val history = JSONArray()
        for (log in dao.logs()) {
            history.put(
                JSONObject()
                    .put("date", log.date)
                    .put("sectionId", log.sectionId)
                    .put("groupTitle", log.groupTitle)
                    .put("sectionTitle", log.sectionTitle)
            )
        }
        JSONObject()
            .put("app", APP_ID)
            .put("version", 1)
            .put("groups", groups)
            .put("history", history)
            .toString(2)
    }

    /**
     * Yedeği geri yükler. [replace] true ise mevcut kütüphane silinir.
     * Dosya bozuksa istisna fırlatılır ve işlem geri alındığı için veri kaybı olmaz.
     */
    suspend fun restore(json: String, replace: Boolean): Int {
        val root = JSONObject(json)
        require(root.optString("app") == APP_ID) { "Bu dosya bir Virdim yedeği değil." }
        require(root.optInt("version") == 1) { "Yedek sürümü desteklenmiyor." }
        val groups = root.getJSONArray("groups")
        val history = root.optJSONArray("history") ?: JSONArray()

        return db.withTransaction {
            if (replace) {
                dao.deleteAllGroups()
                dao.deleteAllLogs()
            }
            val sectionIds = HashMap<Long, Long>()
            var order = dao.nextGroupOrder()
            for (g in groups.objects()) {
                val groupId = dao.insertGroup(
                    ZikirGroup(
                        title = g.getString("title"),
                        description = g.optString("description"),
                        sourceUrl = g.optString("sourceUrl"),
                        accentColor = g.optLong("accentColor", 0xFF1F6F5B),
                        createdAt = g.optLong("createdAt", System.currentTimeMillis()),
                        sortOrder = order++
                    )
                )
                g.getJSONArray("sections").objects().forEachIndexed { sIndex, s ->
                    val sectionId = dao.insertSection(
                        ZikirSection(
                            groupId = groupId,
                            title = s.getString("title"),
                            sortOrder = sIndex,
                            targetCount = s.optInt("targetCount"),
                            currentCount = s.optInt("currentCount"),
                            countDate = s.optString("countDate"),
                            lastReadDate = s.optString("lastReadDate").ifBlank { null },
                            scrollIndex = s.optInt("scrollIndex"),
                            scrollOffset = s.optInt("scrollOffset")
                        )
                    )
                    sectionIds[s.optLong("id")] = sectionId
                    s.getJSONArray("items").objects().forEachIndexed { iIndex, i ->
                        dao.insertItem(
                            ZikirItem(
                                sectionId = sectionId,
                                arabicText = i.optString("arabicText"),
                                transliteration = i.optString("transliteration"),
                                translation = i.optString("translation"),
                                repeatCount = i.optInt("repeatCount", 1),
                                sortOrder = iIndex
                            )
                        )
                    }
                }
            }
            for (h in history.objects()) {
                val oldId = h.getLong("sectionId")
                dao.insertLog(
                    ReadLog(
                        date = h.getString("date"),
                        // Silinmiş bölümlerin geçmişi, yeni kimliklerle çakışmasın diye negatif tutulur.
                        sectionId = sectionIds[oldId] ?: -kotlin.math.abs(oldId),
                        groupTitle = h.optString("groupTitle"),
                        sectionTitle = h.optString("sectionTitle")
                    )
                )
            }
            groups.length()
        }
    }

    private fun JSONArray.objects(): List<JSONObject> = List(length()) { getJSONObject(it) }

    companion object {
        const val APP_ID = "virdim"
    }
}
