package com.virdim.zikir.importer

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.io.ByteArrayInputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

class WebPageFetcher {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun fetch(input: String): PageContent = withContext(Dispatchers.IO) {
        val url = normalizeUrl(input)
        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android) Virdim/1.0")
                .header("Accept-Language", "tr-TR,tr;q=0.9,en;q=0.5")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw ImportException(
                        "Sunucu hata döndürdü (${response.code}). \"Tarayıcıda aç\" seçeneğini deneyin."
                    )
                }
                val body = response.body
                val type = body.contentType()
                if (type != null && type.type != "text" && !type.subtype.contains("html")) {
                    throw ImportException("Bu adres bir web sayfası değil (${type.type}/${type.subtype}).")
                }
                val source = body.source()
                if (source.request(MAX_BYTES + 1)) throw ImportException("Sayfa çok büyük (5 MB üstü).")
                val bytes = source.buffer.readByteArray()
                val finalUrl = response.request.url.toString()
                val document = Jsoup.parse(ByteArrayInputStream(bytes), type?.charset()?.name(), finalUrl)
                HtmlExtractor.extract(document, finalUrl)
            }
        } catch (e: IOException) {
            throw ImportException("Sayfa alınamadı. İnternet bağlantınızı ve adresi kontrol edin.")
        } catch (e: IllegalArgumentException) {
            throw ImportException("Geçersiz adres.")
        }
    }

    companion object {
        const val DEFAULT_URL = "https://www.dalailalkhayrat.com/tr/"
        private const val MAX_BYTES = 5L * 1024 * 1024

        fun normalizeUrl(input: String): String {
            val value = input.trim()
            return when {
                value.startsWith("https://", ignoreCase = true) -> value
                value.startsWith("http://", ignoreCase = true) -> "https://" + value.substring(7)
                else -> "https://$value"
            }
        }
    }
}
