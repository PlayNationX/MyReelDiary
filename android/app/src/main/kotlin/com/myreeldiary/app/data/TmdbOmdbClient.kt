package com.myreeldiary.app.data

import com.myreeldiary.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class TmdbOmdbClient {
    private val json = Json { ignoreUnknownKeys = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val imgBase = "https://image.tmdb.org/t/p/w342"
    private val industryMap = mapOf(
        "ml" to "Mollywood",
        "ta" to "Kollywood",
        "te" to "Tollywood",
        "hi" to "Bollywood",
        "kn" to "Sandalwood",
        "pa" to "Pollywood",
        "bn" to "Tollywood (Bengali)"
    )

    private fun tmdbGet(url: String): JsonObject? {
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${BuildConfig.TMDB_READ_TOKEN}")
            .header("accept", "application/json")
            .build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) null
                else json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
            }
        }.getOrNull()
    }

    suspend fun searchMovies(rawQuery: String): List<TmdbSearchResult> = withContext(Dispatchers.IO) {
        val q = rawQuery.trim()
        if (q.length < 2) return@withContext emptyList()
        val yearRegex = Regex("""[,\s]+(\d{4})\s*$""")
        val yearMatch = yearRegex.find(q)
        val query = if (yearMatch != null) q.removeRange(yearMatch.range).trim() else q
        val yearParam = if (yearMatch != null) "&year=${yearMatch.groupValues[1]}" else ""
        val encoded = URLEncoder.encode(query, "UTF-8")
        val obj = tmdbGet("https://api.themoviedb.org/3/search/movie?query=$encoded&include_adult=false$yearParam")
            ?: return@withContext emptyList()
        val results = obj["results"]?.jsonArray.orEmpty()
        results.take(25).mapNotNull { elem ->
            val r = elem.jsonObject
            val id = r["id"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
            val title = r["title"]?.jsonPrimitive?.content.orEmpty()
            val year = r["release_date"]?.jsonPrimitive?.content.orEmpty().take(4)
            val poster = r["poster_path"]?.jsonPrimitive?.content?.takeIf { it != "null" && it.isNotBlank() }
                ?.let { imgBase + it }
            TmdbSearchResult(id = id, title = title, year = year, posterUrl = poster)
        }
    }

    suspend fun getMovieDetails(tmdbId: Int): TmdbMovieDetails? = withContext(Dispatchers.IO) {
        val d = tmdbGet(
            "https://api.themoviedb.org/3/movie/$tmdbId?append_to_response=credits,external_ids,videos,images&include_image_language=en,null,hi,ml,ta,te"
        ) ?: return@withContext null

        val director = d["credits"]?.jsonObject?.get("crew")?.jsonArray
            ?.firstOrNull { it.jsonObject["job"]?.jsonPrimitive?.content == "Director" }
            ?.jsonObject?.get("name")?.jsonPrimitive?.content.orEmpty()

        val cast = d["credits"]?.jsonObject?.get("cast")?.jsonArray.orEmpty().take(10).mapNotNull {
            val c = it.jsonObject
            val name = c["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
            CastMember(
                id = c["id"]?.jsonPrimitive?.intOrNull,
                name = name,
                profile = c["profile_path"]?.jsonPrimitive?.content?.takeIf { p -> p != "null" && p.isNotBlank() }
                    ?.let { p -> imgBase + p }
            )
        }

        val genres = d["genres"]?.jsonArray.orEmpty().mapNotNull {
            it.jsonObject["name"]?.jsonPrimitive?.content
        }

        val videos = d["videos"]?.jsonObject?.get("results")?.jsonArray.orEmpty()
        val trailer = videos.firstOrNull {
            val v = it.jsonObject
            v["site"]?.jsonPrimitive?.content == "YouTube" && v["type"]?.jsonPrimitive?.content == "Trailer"
        } ?: videos.firstOrNull { it.jsonObject["site"]?.jsonPrimitive?.content == "YouTube" }
        val trailerKey = trailer?.jsonObject?.get("key")?.jsonPrimitive?.content

        val posterOptions = d["images"]?.jsonObject?.get("posters")?.jsonArray.orEmpty()
            .sortedByDescending { it.jsonObject["vote_average"]?.jsonPrimitive?.doubleOrNull ?: 0.0 }
            .take(8)
            .mapNotNull {
                it.jsonObject["file_path"]?.jsonPrimitive?.content?.takeIf { p -> p != "null" && p.isNotBlank() }
                    ?.let { p -> imgBase + p }
            }

        val imdbId = d["external_ids"]?.jsonObject?.get("imdb_id")?.jsonPrimitive?.content
            ?.takeIf { it != "null" && it.isNotBlank() }

        val origLang = d["original_language"]?.jsonPrimitive?.content
        val posterPath = d["poster_path"]?.jsonPrimitive?.content?.takeIf { it != "null" && it.isNotBlank() }
        val backdropPath = d["backdrop_path"]?.jsonPrimitive?.content?.takeIf { it != "null" && it.isNotBlank() }

        val base = TmdbMovieDetails(
            tmdbId = tmdbId,
            title = d["title"]?.jsonPrimitive?.content.orEmpty(),
            year = d["release_date"]?.jsonPrimitive?.content?.take(4)?.toIntOrNull(),
            director = director,
            genres = genres,
            posterUrl = posterPath?.let { imgBase + it }.orEmpty(),
            backdropUrl = backdropPath?.let { imgBase + it },
            runtime = d["runtime"]?.jsonPrimitive?.intOrNull?.takeIf { it > 0 },
            language = d["spoken_languages"]?.jsonArray?.firstOrNull()?.jsonObject?.get("english_name")?.jsonPrimitive?.content,
            country = d["production_countries"]?.jsonArray?.firstOrNull()?.jsonObject?.get("name")?.jsonPrimitive?.content,
            industry = industryMap[origLang],
            trailerKey = trailerKey,
            imdbId = imdbId,
            cast = cast,
            posterOptions = posterOptions
        )

        // OMDb enrichment
        val omdb = imdbId?.let { fetchOmdb(it) }
        // Streaming providers (India)
        val providers = fetchProviders(tmdbId)

        base.copy(
            imdbRating = omdb?.first,
            rtRating = omdb?.second,
            metacriticRating = omdb?.third,
            providers = providers
        )
    }

    private fun fetchOmdb(imdbId: String): Triple<String?, String?, String?>? {
        val req = Request.Builder()
            .url("https://www.omdbapi.com/?i=$imdbId&apikey=${BuildConfig.OMDB_API_KEY}")
            .build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val obj = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                if (obj["Response"]?.jsonPrimitive?.content == "False") return@use null
                val imdb = obj["imdbRating"]?.jsonPrimitive?.content?.takeIf { it != "N/A" && it.isNotBlank() }
                val ratings = obj["Ratings"]?.jsonArray.orEmpty()
                val rt = ratings.firstOrNull { it.jsonObject["Source"]?.jsonPrimitive?.content == "Rotten Tomatoes" }
                    ?.jsonObject?.get("Value")?.jsonPrimitive?.content
                val mc = ratings.firstOrNull { it.jsonObject["Source"]?.jsonPrimitive?.content == "Metacritic" }
                    ?.jsonObject?.get("Value")?.jsonPrimitive?.content
                Triple(imdb, rt, mc)
            }
        }.getOrNull()
    }

    private fun fetchProviders(tmdbId: Int): List<StreamingProvider> {
        val obj = tmdbGet("https://api.themoviedb.org/3/movie/$tmdbId/watch/providers") ?: return emptyList()
        val inData = obj["results"]?.jsonObject?.get("IN")?.jsonObject ?: return emptyList()
        val seen = mutableSetOf<String>()
        val out = mutableListOf<StreamingProvider>()
        listOf("flatrate", "rent", "buy").forEach { type ->
            inData[type]?.jsonArray.orEmpty().forEach { elem ->
                val p = elem.jsonObject
                val name = p["provider_name"]?.jsonPrimitive?.content ?: return@forEach
                val key = "$name:$type"
                if (!seen.add(key)) return@forEach
                val logo = p["logo_path"]?.jsonPrimitive?.content?.takeIf { it != "null" && it.isNotBlank() }
                    ?.let { imgBase + it }
                out.add(StreamingProvider(name = name, logo = logo, type = if (type == "flatrate") "subscription" else type))
            }
        }
        return out.take(8)
    }

    suspend fun getRecommendations(tmdbId: Int): List<TmdbRecommendation> = withContext(Dispatchers.IO) {
        val obj = tmdbGet("https://api.themoviedb.org/3/movie/$tmdbId/recommendations") ?: return@withContext emptyList()
        obj["results"]?.jsonArray.orEmpty().mapNotNull { elem ->
            val r = elem.jsonObject
            val poster = r["poster_path"]?.jsonPrimitive?.content?.takeIf { it != "null" && it.isNotBlank() }
                ?: return@mapNotNull null
            val id = r["id"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
            TmdbRecommendation(
                id = id,
                title = r["title"]?.jsonPrimitive?.content.orEmpty(),
                posterUrl = imgBase + poster
            )
        }.take(12)
    }

    suspend fun getActorFilmography(personId: Int): List<TmdbSearchResult> = withContext(Dispatchers.IO) {
        val obj = tmdbGet("https://api.themoviedb.org/3/person/$personId/movie_credits") ?: return@withContext emptyList()
        obj["cast"]?.jsonArray.orEmpty()
            .filter {
                val m = it.jsonObject
                val poster = m["poster_path"]?.jsonPrimitive?.content
                val date = m["release_date"]?.jsonPrimitive?.content
                (!poster.isNullOrBlank() && poster != "null") || !date.isNullOrBlank()
            }
            .sortedByDescending { it.jsonObject["release_date"]?.jsonPrimitive?.content.orEmpty() }
            .take(25)
            .mapNotNull { elem ->
                val m = elem.jsonObject
                val id = m["id"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                val poster = m["poster_path"]?.jsonPrimitive?.content?.takeIf { it != "null" && it.isNotBlank() }
                    ?.let { imgBase + it }
                TmdbSearchResult(
                    id = id,
                    title = m["title"]?.jsonPrimitive?.content.orEmpty(),
                    year = m["release_date"]?.jsonPrimitive?.content.orEmpty().take(4),
                    posterUrl = poster
                )
            }
    }
}
