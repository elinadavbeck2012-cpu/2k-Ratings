package com.ratings2k.tracker.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.ratings2k.tracker.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** A newer app version published as a GitHub Release (tag v1.0.N, N = versionCode). */
data class AppRelease(val versionName: String, val versionCode: Int, val apkUrl: String, val size: Long)

/** Self-update: the app is not in the Play Store, so it checks the repository's latest
 *  release, downloads the APK and hands it to Android's installer (one tap to confirm). */
object AppUpdater {
    private val api = "https://api.github.com/repos/${BuildConfig.DATA_REPO}/releases/latest"

    suspend fun latest(): AppRelease? = withContext(Dispatchers.IO) {
        val conn = (URL(api).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000; readTimeout = 20_000
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        try {
            if (conn.responseCode != 200) return@withContext null
            val o = Json.parseToJsonElement(conn.inputStream.use { it.readBytes().decodeToString() }).jsonObject
            val tag = o["tag_name"]?.jsonPrimitive?.content?.removePrefix("v") ?: return@withContext null
            val code = tag.substringAfterLast('.').toIntOrNull() ?: return@withContext null
            val asset = o["assets"]?.jsonArray?.map { it.jsonObject }
                ?.firstOrNull { it.str("name").endsWith(".apk") } ?: return@withContext null
            AppRelease(tag, code, asset.str("browser_download_url"), asset.str("size").toLongOrNull() ?: 0)
        } finally {
            conn.disconnect()
        }
    }

    suspend fun newer(): AppRelease? = runCatching { latest() }.getOrNull()?.takeIf { it.versionCode > BuildConfig.VERSION_CODE }

    suspend fun download(context: Context, r: AppRelease, progress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val out = File(dir, "2K-Ratings-${r.versionName}.apk")
        val conn = (URL(r.apkUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000; readTimeout = 60_000; instanceFollowRedirects = true
        }
        try {
            if (conn.responseCode !in 200..299) throw java.io.IOException("HTTP ${conn.responseCode}")
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: r.size
            conn.inputStream.use { input ->
                out.outputStream().use { o ->
                    val buf = ByteArray(64 * 1024); var done = 0L
                    while (true) {
                        val n = input.read(buf); if (n < 0) break
                        o.write(buf, 0, n); done += n
                        if (total > 0) progress((done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
        out
    }

    /** False when Android first needs the "allow from this source" permission (opens that screen). */
    fun install(context: Context, apk: File): Boolean {
        if (!context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }

    private fun JsonObject.str(k: String) = this[k]?.jsonPrimitive?.content ?: ""
}
