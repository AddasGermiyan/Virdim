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
            val sections = root.getJSONArray("sections")
            val drafts = List(sections.length()) { s ->
                val section = sections.getJSONObject(s)
                val items = section.getJSONArray("items")
                DraftSection(
                    title = section.getString("title"),
                    blocks = List(items.length()) { i ->
                        DraftBlock(arabic = items.getJSONObject(i).getString("arabic"))
                    }
                )
            }
            repository.saveDrafts(root.getString("title"), "", drafts)
            prefs.edit().putBoolean(file, true).apply()
        }
    }

    private companion object {
        val FILES = listOf("delail.json")
    }
}
