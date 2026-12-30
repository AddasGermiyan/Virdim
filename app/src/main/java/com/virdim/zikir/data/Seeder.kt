package com.virdim.zikir.data

import android.content.Context
import com.virdim.zikir.importer.DraftBlock
import com.virdim.zikir.importer.DraftSection
import org.json.JSONObject

/** Uygulamayla birlikte gelen içeriği bir kez kütüphaneye ekler; silinirse tekrar eklemez. */
class Seeder(private val context: Context, private val repository: ZikirRepository) {

    suspend fun run() {
        val prefs = context.getSharedPreferences("seed", Context.MODE_PRIVATE)
        for (file in FILES) {
            if (prefs.getBoolean(file, false)) continue
            val text = context.assets.open("library/$file").bufferedReader().use { it.readText() }
            val root = JSONObject(text)
            val drafts = drafts(root)
            repository.saveDrafts(root.getString("title"), "", drafts)
            prefs.edit().putBoolean(file, true).apply()
        }
        if (!prefs.getBoolean(PATCH_27, false)) {
            patchDelail()
            prefs.edit().putBoolean(PATCH_27, true).apply()
        }
        if (!prefs.getBoolean(EXTRA_SECTIONS, false)) {
            addExtraSections()
            prefs.edit().putBoolean(EXTRA_SECTIONS, true).apply()
        }
    }

    private fun drafts(root: JSONObject): List<DraftSection> {
        val sections = root.getJSONArray("sections")
        return List(sections.length()) { s ->
            val section = sections.getJSONObject(s)
            val items = section.getJSONArray("items")
            DraftSection(
                title = section.getString("title"),
                blocks = List(items.length()) { i ->
                    val item = items.getJSONObject(i)
                    DraftBlock(
                        arabic = item.getString("arabic"),
                        translation = item.optString("translation"),
                        repeatCount = item.optInt("repeat", 1)
                    )
                }
            )
        }
    }

    /** Günlerden önceki ve sonraki bölümleri mevcut kurulumlara ekler. */
    private suspend fun addExtraSections() {
        val text = context.assets.open("library/delail.json").bufferedReader().use { it.readText() }
        val all = drafts(JSONObject(text))
        val monday = all.indexOfFirst { it.title == "Pazartesi" }
        val sunday = all.indexOfFirst { it.title == "Pazar" }
        if (monday < 0 || sunday < 0) return
        repository.addBuiltInSections(
            // İlk blok yalnızca Besmele olduğu için tanımada kullanılmaz.
            anchors = all[monday].blocks.drop(1).take(5).map { it.arabic },
            front = all.take(monday),
            back = all.drop(sunday + 1)
        )
    }

    private suspend fun patchDelail() {
        val text = context.assets.open("library/delail.json").bufferedReader().use { it.readText() }
        val sections = JSONObject(text).getJSONArray("sections")
        val blocks = (0 until sections.length()).flatMap { s ->
            val items = sections.getJSONObject(s).getJSONArray("items")
            (0 until items.length()).map { items.getJSONObject(it).getString("arabic") }
        }
        // Her günde bir "26" ve "27" vardır; Cuma'nınki yer tutucudan tanınır.
        val at = blocks.indexOfFirst { it.startsWith("• 26\n") && "(kendi ve babanızın adı)" in it }
        if (at >= 0) repository.patchDelail(blocks[at], blocks[at + 1])
    }

    private companion object {
        const val EXTRA_SECTIONS = "delail-ek"
        const val PATCH_27 = "delail-27-cuma"
        val FILES = listOf("delail.json", "sabah-aksam.json")
    }
}
