package com.myreeldiary.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.myreeldiary.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

class GitHubUpdateManager(
    private val context: Context,
    private val prefs: SecurePrefs
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun checkLatestRelease(): GitHubReleaseInfo? = withContext(Dispatchers.IO) {
        val repo = prefs.githubRepo
        val url = "https://api.github.com/repos/$repo/releases/latest"
        val reqBuilder = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "MyReelDiary-Android/${BuildConfig.VERSION_NAME}")
        if (prefs.githubToken.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer ${prefs.githubToken}")
        }
        client.newCall(reqBuilder.build()).execute().use { resp ->
            if (resp.code == 404) return@withContext null
            if (!resp.isSuccessful) throw IOException("GitHub Releases HTTP ${resp.code}")
            val obj = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
            val tag = obj["tag_name"]?.jsonPrimitive?.content.orEmpty()
            val cleanVersion = tag.removePrefix("v").removePrefix("V")
            val name = obj["name"]?.jsonPrimitive?.content.orEmpty().ifBlank { tag }
            val body = obj["body"]?.jsonPrimitive?.content.orEmpty()
            val htmlUrl = obj["html_url"]?.jsonPrimitive?.content.orEmpty()
            val assets = obj["assets"]?.jsonArray.orEmpty()
            val apkAsset = assets.firstOrNull {
                val n = it.jsonObject["name"]?.jsonPrimitive?.content.orEmpty()
                n.endsWith(".apk", ignoreCase = true)
            }?.jsonObject
            GitHubReleaseInfo(
                tagName = tag,
                versionName = cleanVersion,
                title = name,
                body = body,
                apkUrl = apkAsset?.get("browser_download_url")?.jsonPrimitive?.content,
                apkFileName = apkAsset?.get("name")?.jsonPrimitive?.content,
                htmlUrl = htmlUrl
            )
        }
    }

    fun isNewerVersion(remote: String, current: String = BuildConfig.VERSION_NAME): Boolean {
        val rParts = remote.split(".", "-", "_").mapNotNull { it.toIntOrNull() }
        val cParts = current.split(".", "-", "_").mapNotNull { it.toIntOrNull() }
        val max = maxOf(rParts.size, cParts.size)
        for (i in 0 until max) {
            val rv = rParts.getOrElse(i) { 0 }
            val cv = cParts.getOrElse(i) { 0 }
            if (rv != cv) return rv > cv
        }
        return false
    }

    suspend fun downloadApk(
        url: String,
        fileName: String,
        onProgress: (Float) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        updatesDir.listFiles()?.forEach { it.delete() }
        val outFile = File(updatesDir, fileName.ifBlank { "MyReelDiary-update.apk" })

        val reqBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", "MyReelDiary-Android/${BuildConfig.VERSION_NAME}")
        if (prefs.githubToken.isNotBlank() && url.contains("api.github.com")) {
            reqBuilder.header("Authorization", "Bearer ${prefs.githubToken}")
            reqBuilder.header("Accept", "application/octet-stream")
        }

        client.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("APK download failed (HTTP ${resp.code})")
            val body = resp.body ?: throw IOException("Empty APK response")
            val total = body.contentLength()
            body.byteStream().use { input ->
                outFile.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    var read: Int
                    var downloaded = 0L
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (total > 0) {
                            onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }
            }
        }
        onProgress(1f)
        outFile
    }

    fun installApk(apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(permIntent)
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return true
    }
}
