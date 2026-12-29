package com.virdim.zikir.importer

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.virdim.zikir.data.BackupManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.jsoup.Jsoup
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset

data class FileContent(val title: String, val sections: List<DraftSection>)

class FileImporter(private val context: Context) {

    suspend fun readText(uri: Uri): String = withContext(Dispatchers.IO) { decode(readBytes(uri)) }

    suspend fun writeText(uri: Uri, text: String) = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openOutputStream(uri, "wt")
            ?: throw ImportException("Dosya yazılamadı.")
        stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }

    suspend fun import(uri: Uri): FileContent = withContext(Dispatchers.IO) {
        val name = displayName(uri)
        val title = name.substringBeforeLast('.').ifBlank { "İçe aktarılan" }
        val text = decode(readBytes(uri)).removePrefix("\uFEFF")
        val start = text.trimStart()
        val extension = name.substringAfterLast('.', "").lowercase()

        val content = when {
            extension == "json" || start.startsWith("{") -> parseJson(text, title)
            extension == "html" || extension == "htm" || start.startsWith("<") -> {
                val page = HtmlExtractor.extract(Jsoup.parse(text), "")
                FileContent(title, page.sections)
            }
            else -> FileContent(title, TextBlockParser.parse(text, title))
        }
        if (content.sections.isEmpty()) throw ImportException("Dosyada içe aktarılacak metin bulunamadı.")
        content
    }

    /**
     * Basit biçim: {"title": "...", "sections": [{"title": "...", "items": [
     *   {"arabic": "...", "transliteration": "...", "translation": "...", "repeat": 33}]}]}
     */
    private fun parseJson(text: String, fallbackTitle: String): FileContent {
        try {
            val root = JSONObject(text)
            if (root.optString("app") == BackupManager.APP_ID) {
                throw ImportException("Bu bir yedek dosyası. Ana sayfadaki \"Yedeği geri yükle\" seçeneğini kullanın.")
            }
            val title = root.optString("title").ifBlank { fallbackTitle }
            val sections = root.optJSONArray("sections")
                ?: JSONArray().put(JSONObject().put("title", title).put("items", root.getJSONArray("items")))
            val drafts = List(sections.length()) { s ->
                val section = sections.getJSONObject(s)
                val items = section.getJSONArray("items")
                val blocks = List(items.length()) { i ->
                    val item = items.getJSONObject(i)
                    DraftBlock(
                        arabic = item.optString("arabic", item.optString("arabicText")),
                        transliteration = item.optString("transliteration"),
                        translation = item.optString("translation"),
                        repeatCount = item.optInt("repeat", item.optInt("repeatCount", 1)).coerceAtLeast(1)
                    )
                }.filterNot { it.isEmpty }
                DraftSection(section.optString("title").ifBlank { "Bölüm ${s + 1}" }, blocks)
            }.filter { it.blocks.isNotEmpty() }
            return FileContent(title, drafts)
        } catch (e: JSONException) {
            throw ImportException("JSON biçimi okunamadı. Beklenen alanlar: title, sections, items.")
        }
    }

    private fun readBytes(uri: Uri): ByteArray {
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: throw ImportException("Dosya açılamadı.")
            stream.use { input ->
                val output = ByteArrayOutputStream()
                val chunk = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(chunk)
                    if (read < 0) break
                    output.write(chunk, 0, read)
                    if (output.size() > MAX_BYTES) throw ImportException("Dosya çok büyük (20 MB üstü).")
                }
                return output.toByteArray()
            }
        } catch (e: IOException) {
            throw ImportException("Dosya okunamadı.")
        }
    }

    /** UTF-8 değilse Türkçe Windows kodlaması denenir. */
    private fun decode(bytes: ByteArray): String = try {
        Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
    } catch (e: CharacterCodingException) {
        String(bytes, Charset.forName("windows-1254"))
    }

    private fun displayName(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) return it.getString(0).orEmpty()
        }
        return uri.lastPathSegment.orEmpty()
    }

    private companion object {
        const val MAX_BYTES = 20 * 1024 * 1024
    }
}
