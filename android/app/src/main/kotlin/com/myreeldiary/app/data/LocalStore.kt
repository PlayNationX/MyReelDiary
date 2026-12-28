package com.myreeldiary.app.data

import android.content.Context
import com.myreeldiary.app.widget.ReelDiaryWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class LocalStore(private val context: Context) {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        prettyPrint = true
        isLenient = true
        coerceInputValues = true
    }

    private val moviesFile = File(context.filesDir, "movies.json")
    private val challengesFile = File(context.filesDir, "challenges.json")

    private val _movies = MutableStateFlow<Map<String, MovieRecord>>(emptyMap())
    val movies: StateFlow<Map<String, MovieRecord>> = _movies.asStateFlow()

    private val _challenges = MutableStateFlow<Map<String, ChallengeRecord>>(emptyMap())
    val challenges: StateFlow<Map<String, ChallengeRecord>> = _challenges.asStateFlow()

    suspend fun loadInitial() = withContext(Dispatchers.IO) {
        if (!moviesFile.exists()) {
            seedFromAssets()
        }
        _movies.value = readMap(moviesFile)
        _challenges.value = readMap(challengesFile)
        ReelDiaryWidget.updateAllWidgets(context)
    }

    private fun seedFromAssets() {
        runCatching {
            val text = context.assets.open("movies_seed.json").bufferedReader().use { it.readText() }
            if (text.isNotBlank()) writeAtomic(moviesFile, text)
        }
        runCatching {
            val text = context.assets.open("challenges_seed.json").bufferedReader().use { it.readText() }
            if (text.isNotBlank()) writeAtomic(challengesFile, text)
        }
    }

    private inline fun <reified T> readMap(file: File): Map<String, T> {
        if (!file.exists()) return emptyMap()
        return runCatching {
            val text = file.readText()
            if (text.isBlank() || text.trim() == "null") emptyMap()
            else json.decodeFromString<Map<String, T>>(text)
        }.getOrDefault(emptyMap())
    }

    private fun writeAtomic(target: File, content: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(content, Charsets.UTF_8)
            tmp.delete()
        }
    }

    suspend fun replaceMovies(newMap: Map<String, MovieRecord>) = withContext(Dispatchers.IO) {
        _movies.value = newMap
        writeAtomic(moviesFile, json.encodeToString(newMap))
        ReelDiaryWidget.updateAllWidgets(context)
    }

    suspend fun upsertMovie(id: String, record: MovieRecord): Map<String, MovieRecord> =
        withContext(Dispatchers.IO) {
            val updated = _movies.value.toMutableMap().apply { put(id, record) }
            _movies.value = updated
            writeAtomic(moviesFile, json.encodeToString(updated))
            ReelDiaryWidget.updateAllWidgets(context)
            updated
        }

    suspend fun deleteMovie(id: String): Map<String, MovieRecord> = withContext(Dispatchers.IO) {
        val updated = _movies.value.toMutableMap().apply { remove(id) }
        _movies.value = updated
        writeAtomic(moviesFile, json.encodeToString(updated))
        ReelDiaryWidget.updateAllWidgets(context)
        updated
    }

    suspend fun deleteByStatus(status: String): Pair<Int, Map<String, MovieRecord>> =
        withContext(Dispatchers.IO) {
            val current = _movies.value
            val toRemove = current.filterValues { (it.status.ifBlank { "watched" }) == status }.keys
            val updated = current.toMutableMap().apply { toRemove.forEach(::remove) }
            _movies.value = updated
            writeAtomic(moviesFile, json.encodeToString(updated))
            ReelDiaryWidget.updateAllWidgets(context)
            toRemove.size to updated
        }

    suspend fun replaceChallenges(newMap: Map<String, ChallengeRecord>) = withContext(Dispatchers.IO) {
        _challenges.value = newMap
        writeAtomic(challengesFile, json.encodeToString(newMap))
    }

    suspend fun upsertChallenge(id: String, record: ChallengeRecord): Map<String, ChallengeRecord> =
        withContext(Dispatchers.IO) {
            val updated = _challenges.value.toMutableMap().apply { put(id, record) }
            _challenges.value = updated
            writeAtomic(challengesFile, json.encodeToString(updated))
            updated
        }

    suspend fun deleteChallenge(id: String): Map<String, ChallengeRecord> = withContext(Dispatchers.IO) {
        val updated = _challenges.value.toMutableMap().apply { remove(id) }
        _challenges.value = updated
        writeAtomic(challengesFile, json.encodeToString(updated))
        updated
    }

    fun encodeMovies(map: Map<String, MovieRecord> = _movies.value): String =
        json.encodeToString(map)

    fun encodeChallenges(map: Map<String, ChallengeRecord> = _challenges.value): String =
        json.encodeToString(map)
}
