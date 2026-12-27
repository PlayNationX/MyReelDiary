package com.myreeldiary.app.data

import android.util.Base64
import com.myreeldiary.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

data class RemoteFileResult<T>(
    val data: T,
    val sha: String?
)

class GitHubDbClient(
    private val prefs: SecurePrefs,
    private val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        prettyPrint = true
        isLenient = true
        coerceInputValues = true
    }
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun authHeaders(builder: Request.Builder, token: String = prefs.githubToken): Request.Builder {
        builder.header("Accept", "application/vnd.github+json")
        builder.header("X-GitHub-Api-Version", "2022-11-28")
        builder.header("User-Agent", "MyReelDiary-Android/${BuildConfig.VERSION_NAME}")
        if (token.isNotBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        return builder
    }

    suspend fun fetchMovies(): RemoteFileResult<Map<String, MovieRecord>> = withContext(Dispatchers.IO) {
        val (text, sha) = fetchRepoFile("data/movies.json")
        val map = if (text.isBlank() || text.trim() == "null") emptyMap()
        else json.decodeFromString<Map<String, MovieRecord>>(text)
        prefs.moviesSha = sha
        RemoteFileResult(map, sha)
    }

    suspend fun fetchChallenges(): RemoteFileResult<Map<String, ChallengeRecord>> = withContext(Dispatchers.IO) {
        val (text, sha) = fetchRepoFile("data/challenges.json")
        val map = if (text.isBlank() || text.trim() == "null") emptyMap()
        else json.decodeFromString<Map<String, ChallengeRecord>>(text)
        prefs.challengesSha = sha
        RemoteFileResult(map, sha)
    }

    private fun fetchRepoFile(path: String): Pair<String, String?> {
        val repo = prefs.githubRepo
        val branch = prefs.githubBranch
        val apiUrl = "https://api.github.com/repos/$repo/contents/$path?ref=$branch&_=${System.currentTimeMillis()}"
        val request = authHeaders(Request.Builder().url(apiUrl)).get().build()

        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) {
                if (resp.code == 404) {
                    throw IOException("File $path not found in $repo@$branch (HTTP 404)")
                }
                throw IOException("GitHub API error HTTP ${resp.code} for $path")
            }
            val bodyStr = resp.body?.string().orEmpty()
            val obj = json.parseToJsonElement(bodyStr).jsonObject
            val sha = obj["sha"]?.jsonPrimitive?.content
            val contentB64 = obj["content"]?.jsonPrimitive?.content
            val downloadUrl = obj["download_url"]?.jsonPrimitive?.content

            val decoded = when {
                !contentB64.isNullOrBlank() -> {
                    val clean = contentB64.replace("\\n", "").replace("\n", "").replace("\r", "").trim()
                    String(Base64.decode(clean, Base64.DEFAULT), Charsets.UTF_8)
                }
                !downloadUrl.isNullOrBlank() -> {
                    val dlReq = authHeaders(Request.Builder().url(downloadUrl)).get().build()
                    client.newCall(dlReq).execute().use { dlResp ->
                        if (!dlResp.isSuccessful) throw IOException("Download failed HTTP ${dlResp.code}")
                        dlResp.body?.string().orEmpty()
                    }
                }
                else -> "{}"
            }
            return decoded to sha
        }
    }

    suspend fun pushMovies(contentJson: String, commitMessage: String): String? = withContext(Dispatchers.IO) {
        val newSha = pushRepoFile(
            path = "data/movies.json",
            content = contentJson,
            currentSha = prefs.moviesSha,
            message = commitMessage
        )
        prefs.moviesSha = newSha
        newSha
    }

    suspend fun pushChallenges(contentJson: String, commitMessage: String): String? = withContext(Dispatchers.IO) {
        val newSha = pushRepoFile(
            path = "data/challenges.json",
            content = contentJson,
            currentSha = prefs.challengesSha,
            message = commitMessage
        )
        prefs.challengesSha = newSha
        newSha
    }

    private fun pushRepoFile(
        path: String,
        content: String,
        currentSha: String?,
        message: String
    ): String? {
        val token = prefs.githubToken
        if (token.isBlank()) {
            throw IOException("Add a GitHub Personal Access Token in Settings to push changes.")
        }
        val repo = prefs.githubRepo
        val branch = prefs.githubBranch
        val apiUrl = "https://api.github.com/repos/$repo/contents/$path"
        val encoded = Base64.encodeToString(content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

        fun executePut(sha: String?): Pair<Int, String> {
            val payload = buildJsonObject {
                put("message", message)
                put("content", encoded)
                put("branch", branch)
                if (!sha.isNullOrBlank()) put("sha", sha)
            }.toString()
            val req = authHeaders(Request.Builder().url(apiUrl), token)
                .put(payload.toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                return resp.code to resp.body?.string().orEmpty()
            }
        }

        var (code, body) = executePut(currentSha)
        if (code == 409 || (code == 422 && body.contains("sha", ignoreCase = true))) {
            // Re-fetch latest SHA and retry once
            val (_, latestSha) = runCatching { fetchRepoFile(path) }.getOrDefault("" to null)
            val retry = executePut(latestSha)
            code = retry.first
            body = retry.second
        }

        if (code !in 200..299) {
            val msg = runCatching {
                json.parseToJsonElement(body).jsonObject["message"]?.jsonPrimitive?.content
            }.getOrNull() ?: body.take(140)
            throw IOException("GitHub save failed (HTTP $code): $msg")
        }

        val outObj: JsonObject = json.parseToJsonElement(body).jsonObject
        return outObj["content"]?.jsonObject?.get("sha")?.jsonPrimitive?.content
    }

    suspend fun importFromFirebase(): Map<String, MovieRecord> = withContext(Dispatchers.IO) {
        val url = "${BuildConfig.FIREBASE_RTDB_URL}/movies.json"
        val req = Request.Builder().url(url).get().build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("Firebase fetch failed (HTTP ${resp.code})")
            val text = resp.body?.string().orEmpty()
            if (text.isBlank() || text.trim() == "null") return@withContext emptyMap()
            val raw = json.decodeFromString<Map<String, MovieRecord>>(text)
            raw.mapValues { (_, m) ->
                if (m.createdAt == 0L) m.copy(createdAt = if (m.updatedAt > 0L) m.updatedAt else System.currentTimeMillis())
                else m
            }
        }
    }
}
