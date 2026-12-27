package com.myreeldiary.app.data

import kotlinx.serialization.Serializable

@Serializable
data class CastMember(
    val id: Int? = null,
    val name: String = "",
    val profile: String? = null
)

@Serializable
data class StreamingProvider(
    val name: String = "",
    val logo: String? = null,
    val type: String = ""
)

@Serializable
data class MovieRecord(
    val title: String = "",
    val year: Int? = null,
    val director: String = "",
    val genre: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val poster: String = "",
    val backdrop: String? = null,
    val status: String = "watched",
    val myRating: Double? = null,
    val watchDate: String? = null,
    val watchedOn: String? = null,
    val notes: String = "",
    val favorite: Boolean = false,
    val favOrder: Int? = null,
    val imdbID: String? = null,
    val imdbRating: String? = null,
    val rtRating: String? = null,
    val metacriticRating: String? = null,
    val runtime: Int? = null,
    val language: String? = null,
    val country: String? = null,
    val industry: String? = null,
    val trailerKey: String? = null,
    val tmdbId: Int? = null,
    val cast: List<CastMember> = emptyList(),
    val providers: List<StreamingProvider> = emptyList(),
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

@Serializable
data class ChallengeRecord(
    val label: String = "",
    val type: String = "genre", // genre | tag | decade
    val value: String = "",
    val target: Int = 5,
    val startDate: String = "",
    val createdAt: Long = 0L
)

data class MovieItem(
    val id: String,
    val record: MovieRecord
)

data class TmdbSearchResult(
    val id: Int,
    val title: String,
    val year: String,
    val posterUrl: String?
)

data class TmdbMovieDetails(
    val tmdbId: Int,
    val title: String,
    val year: Int?,
    val director: String,
    val genres: List<String>,
    val posterUrl: String,
    val backdropUrl: String?,
    val runtime: Int?,
    val language: String?,
    val country: String?,
    val industry: String?,
    val trailerKey: String?,
    val imdbId: String?,
    val cast: List<CastMember>,
    val posterOptions: List<String>,
    val imdbRating: String? = null,
    val rtRating: String? = null,
    val metacriticRating: String? = null,
    val providers: List<StreamingProvider> = emptyList()
)

data class TmdbRecommendation(
    val id: Int,
    val title: String,
    val posterUrl: String
)

data class GitHubReleaseInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val body: String,
    val apkUrl: String?,
    val apkFileName: String?,
    val htmlUrl: String
)

enum class AppTab(val statusKey: String, val label: String) {
    WATCHED("watched", "Watched"),
    WATCHING("watching", "Watching"),
    WANT("want", "Want"),
    STATS("stats", "Stats")
}

enum class ViewMode { LIST, GRID, TIMELINE }

enum class SortMode(val label: String) {
    DATE_DESC("Newest logged"),
    RATING_DESC("Highest rated"),
    RATING_ASC("Lowest rated"),
    YEAR_DESC("Year (new→old)"),
    TITLE_ASC("Title A–Z"),
    OVERDUE("Most overdue")
}

enum class AppThemeMode(val key: String, val label: String) {
    DARK("dark", "Leather"),
    OLED("oled", "OLED"),
    INDIGO("indigo", "Indigo"),
    LIGHT("light", "Paper")
}

enum class RatingDisplayMode(val key: String, val label: String) {
    NUMBER("number", "Number"),
    BARS("bars", "10-Bar")
}

data class FilterState(
    val genres: Set<String> = emptySet(),
    val decades: Set<Int> = emptySet(),
    val yearMin: Int? = null,
    val yearMax: Int? = null,
    val ratingMin: Double? = null,
    val ratingMax: Double? = null,
    val language: String = "",
    val country: String = "",
    val unratedOnly: Boolean = false
) {
    fun activeCount(): Int {
        var n = 0
        if (genres.isNotEmpty()) n++
        if (decades.isNotEmpty()) n++
        if (yearMin != null || yearMax != null) n++
        if (ratingMin != null || ratingMax != null) n++
        if (language.isNotBlank()) n++
        if (country.isNotBlank()) n++
        if (unratedOnly) n++
        return n
    }
}

enum class SyncStatusType { CONNECTING, SYNCED, READ_ONLY, OFFLINE, ERROR }

data class SyncState(
    val type: SyncStatusType = SyncStatusType.CONNECTING,
    val message: String = "loading…"
)

data class DailyStreakInfo(
    val current: Int,
    val best: Int,
    val watchedToday: Boolean,
    val weekDots: List<Boolean>
)

data class AchievementInfo(
    val icon: String,
    val label: String,
    val current: Int,
    val target: Int,
    val unlocked: Boolean
)
