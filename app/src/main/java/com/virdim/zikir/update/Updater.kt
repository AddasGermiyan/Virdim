package com.virdim.zikir.update

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

data class Release(val versionCode: Long, val name: String, val assetUrl: String)

class UpdateException(message: String) : Exception(message)

/** GitHub "Releases" üzerindeki son APK'yı denetler, indirir ve Android yükleyicisine verir. */
class Updater(private val context: Context) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
    private val prefs = context.getSharedPreferences("update", Context.MODE_PRIVATE)

    /** Yalnızca gizli depo için gerekir. */
    var token: String
        get() = prefs.getString("token", "").orEmpty()
        set(value) = prefs.edit().putString("token", value.trim()).apply()

    private val installedVersion: Long
        get() {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            @Suppress("DEPRECATION")
            return if (android.os.Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
        }

    /** Yeni sürüm yoksa null döner. */
    suspend fun check(): Release? = withContext(Dispatchers.IO) {
        try {
            get(LATEST, "application/vnd.github+json").use { response ->
                val json = JSONObject(response.body.string())
                val tag = json.getString("tag_name")
                val code = tag.substringAfterLast('.').toLongOrNull() ?: return@use null
                if (code <= installedVersion) return@use null
                val assets = json.getJSONArray("assets")
                val url = (0 until assets.length())
                    .map { assets.getJSONObject(it) }
                    .firstOrNull { it.getString("name").endsWith(".apk") }
                    ?.getString("url") ?: return@use null
                Release(code, tag, url)
            }
        } catch (e: IOException) {
            throw UpdateException("Bağlantı kurulamadı. İnternetinizi kontrol edin.")
        } catch (e: org.json.JSONException) {
            throw UpdateException("GitHub yanıtı okunamadı.")
        }
    }

    suspend fun download(release: Release): File = withContext(Dispatchers.IO) {
        val folder = File(context.cacheDir, "updates").apply { mkdirs() }
        val file = File(folder, "Virdim.apk")
        try {
            get(release.assetUrl, "application/octet-stream").use { response ->
                file.outputStream().use { output -> response.body.byteStream().copyTo(output) }
            }
        } catch (e: IOException) {
            file.delete()
            throw UpdateException("İndirme yarıda kaldı. Tekrar deneyin.")
        }
        file
    }

    fun install(file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        )
    }

    private fun get(url: String, accept: String): Response {
        val request = Request.Builder()
            .url(url)
            .header("Accept", accept)
            .header("User-Agent", "Virdim")
        // OkHttp, başka sunucuya yönlendirmede Authorization başlığını kendisi kaldırır.
        if (token.isNotEmpty()) request.header("Authorization", "Bearer $token")
        val response = client.newCall(request.build()).execute()
        if (!response.isSuccessful) {
            response.close()
            throw UpdateException(
                when (response.code) {
                    401 -> "GitHub anahtarı geçersiz veya süresi dolmuş."
                    404 -> "Sürüm bulunamadı. Depo gizliyse GitHub anahtarını girin."
                    403, 429 -> "GitHub istek sınırı aşıldı. Daha sonra deneyin."
                    else -> "GitHub hata döndürdü (${response.code})."
                }
            )
        }
        return response
    }

    private companion object {
        const val LATEST = "https://api.github.com/repos/AddasGermiyan/Virdim/releases/latest"
    }
}
