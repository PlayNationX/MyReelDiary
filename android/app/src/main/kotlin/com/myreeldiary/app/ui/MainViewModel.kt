package com.myreeldiary.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.myreeldiary.app.data.AchievementInfo
import com.myreeldiary.app.data.AppTab
import com.myreeldiary.app.data.AppThemeMode
import com.myreeldiary.app.data.ChallengeRecord
import com.myreeldiary.app.data.DailyStreakInfo
import com.myreeldiary.app.data.FilterState
import com.myreeldiary.app.data.GitHubDbClient
import com.myreeldiary.app.data.GitHubReleaseInfo
import com.myreeldiary.app.data.GitHubUpdateManager
import com.myreeldiary.app.data.LocalStore
import com.myreeldiary.app.data.MovieItem
import com.myreeldiary.app.data.MovieRecord
import com.myreeldiary.app.data.RatingDisplayMode
import com.myreeldiary.app.data.SecurePrefs
import com.myreeldiary.app.data.SortMode
import com.myreeldiary.app.data.SyncState
import com.myreeldiary.app.data.SyncStatusType
import com.myreeldiary.app.data.TmdbMovieDetails
import com.myreeldiary.app.data.TmdbOmdbClient
import com.myreeldiary.app.data.TmdbRecommendation
import com.myreeldiary.app.data.TmdbSearchResult
import com.myreeldiary.app.data.ViewMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.math.abs
import kotlin.math.min

class MainViewModel(application: Application) : AndroidViewModel(application) {
    val prefs = SecurePrefs(application)
    private val store = LocalStore(application)
    private val githubDb = GitHubDbClient(prefs, store.json)
    val updateManager = GitHubUpdateManager(application, prefs)
    private val tmdbClient = TmdbOmdbClient()

    val moviesMap: StateFlow<Map<String, MovieRecord>> = store.movies
    val challengesMap: StateFlow<Map<String, ChallengeRecord>> = store.challenges

    private val _selectedTab = MutableStateFlow(AppTab.WATCHED)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortMode = MutableStateFlow(SortMode.DATE_DESC)
    val sortMode: StateFlow<SortMode> = _sortMode.asStateFlow()

    private val _viewMode = MutableStateFlow(prefs.viewMode)
    val viewMode: StateFlow<ViewMode> = _viewMode.asStateFlow()

    private val _themeMode = MutableStateFlow(prefs.themeMode)
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    private val _ratingDisplay = MutableStateFlow(prefs.ratingDisplayMode)
    val ratingDisplay: StateFlow<RatingDisplayMode> = _ratingDisplay.asStateFlow()

    private val _activeTag = MutableStateFlow<String?>(null)
    val activeTag: StateFlow<String?> = _activeTag.asStateFlow()

    private val _filters = MutableStateFlow(FilterState())
    val filters: StateFlow<FilterState> = _filters.asStateFlow()

    private val _syncState = MutableStateFlow(SyncState(SyncStatusType.CONNECTING, "loading…"))
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _message = MutableStateFlow<Pair<String, (() -> Unit)?>?>(null)
    val message: StateFlow<Pair<String, (() -> Unit)?>?> = _message.asStateFlow()

    private val _isLocked = MutableStateFlow(prefs.lockEnabled && prefs.pinHash.isNotEmpty())
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    // Update checker state
    private val _availableUpdate = MutableStateFlow<GitHubReleaseInfo?>(null)
    val availableUpdate: StateFlow<GitHubReleaseInfo?> = _availableUpdate.asStateFlow()

    private val _updateStatus = MutableStateFlow("")
    val updateStatus: StateFlow<String> = _updateStatus.asStateFlow()

    private val _downloadProgress = MutableStateFlow<Float?>(null)
    val downloadProgress: StateFlow<Float?> = _downloadProgress.asStateFlow()

    // Add/Edit sheet state
    private val _editingItem = MutableStateFlow<MovieItem?>(null)
    val editingItem: StateFlow<MovieItem?> = _editingItem.asStateFlow()

    private val _showAddEditSheet = MutableStateFlow(false)
    val showAddEditSheet: StateFlow<Boolean> = _showAddEditSheet.asStateFlow()

    private val _showSettingsSheet = MutableStateFlow(false)
    val showSettingsSheet: StateFlow<Boolean> = _showSettingsSheet.asStateFlow()

    private val _showFilterSheet = MutableStateFlow(false)
    val showFilterSheet: StateFlow<Boolean> = _showFilterSheet.asStateFlow()

    private val _tmdbResults = MutableStateFlow<List<TmdbSearchResult>>(emptyList())
    val tmdbResults: StateFlow<List<TmdbSearchResult>> = _tmdbResults.asStateFlow()

    private val _tmdbSearching = MutableStateFlow(false)
    val tmdbSearching: StateFlow<Boolean> = _tmdbSearching.asStateFlow()

    private val _tmdbRecommendations = MutableStateFlow<List<TmdbRecommendation>>(emptyList())
    val tmdbRecommendations: StateFlow<List<TmdbRecommendation>> = _tmdbRecommendations.asStateFlow()

    private val _actorSheetTitle = MutableStateFlow<String?>(null)
    val actorSheetTitle: StateFlow<String?> = _actorSheetTitle.asStateFlow()

    private val _actorMovies = MutableStateFlow<List<TmdbSearchResult>>(emptyList())
    val actorMovies: StateFlow<List<TmdbSearchResult>> = _actorMovies.asStateFlow()

    val filteredMovies: StateFlow<List<MovieItem>> = combine(
        store.movies,
        _selectedTab,
        _searchQuery,
        _sortMode,
        combine(_activeTag, _filters) { t, f -> t to f }
    ) { map, tab, query, sort, (tag, f) ->
        if (tab == AppTab.STATS) return@combine emptyList()
        val q = query.trim().lowercase()
        val base = map.entries
            .map { (id, rec) -> MovieItem(id, rec) }
            .filter { (it.record.status.ifBlank { "watched" }) == tab.statusKey }
            .filter { item ->
                val m = item.record
                if (q.isNotEmpty()) {
                    val hit = m.title.lowercase().contains(q) ||
                        m.director.lowercase().contains(q) ||
                        m.genre.any { it.lowercase().contains(q) } ||
                        m.tags.any { it.lowercase().contains(q) }
                    if (!hit) return@filter false
                }
                if (tag != null && !m.tags.contains(tag)) return@filter false
                if (f.genres.isNotEmpty() && m.genre.none { it in f.genres }) return@filter false
                if (f.decades.isNotEmpty() && (m.year == null || (m.year / 10) * 10 !in f.decades)) return@filter false
                if (f.yearMin != null && (m.year == null || m.year < f.yearMin)) return@filter false
                if (f.yearMax != null && (m.year == null || m.year > f.yearMax)) return@filter false
                if (f.ratingMin != null && (m.myRating == null || m.myRating < f.ratingMin)) return@filter false
                if (f.ratingMax != null && (m.myRating == null || m.myRating > f.ratingMax)) return@filter false
                if (f.language.isNotBlank() && m.language != f.language) return@filter false
                if (f.country.isNotBlank() && m.country != f.country) return@filter false
                if (f.unratedOnly && m.myRating != null) return@filter false
                true
            }

        base.sortedWith { a, b ->
            val ma = a.record
            val mb = b.record
            if (sort == SortMode.OVERDUE) {
                return@sortedWith ma.createdAt.compareTo(mb.createdAt)
            }
            if (ma.favorite != mb.favorite) {
                return@sortedWith if (ma.favorite) -1 else 1
            }
            if (ma.favorite && mb.favorite && (ma.favOrder ?: 0) != (mb.favOrder ?: 0)) {
                return@sortedWith (ma.favOrder ?: 0).compareTo(mb.favOrder ?: 0)
            }
            when (sort) {
                SortMode.RATING_DESC -> (mb.myRating ?: 0.0).compareTo(ma.myRating ?: 0.0)
                SortMode.RATING_ASC -> (ma.myRating ?: 0.0).compareTo(mb.myRating ?: 0.0)
                SortMode.YEAR_DESC -> (mb.year ?: 0).compareTo(ma.year ?: 0)
                SortMode.TITLE_ASC -> ma.title.compareTo(mb.title, ignoreCase = true)
                SortMode.DATE_DESC -> mb.updatedAt.compareTo(ma.updatedAt)
                SortMode.OVERDUE -> ma.createdAt.compareTo(mb.createdAt)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        viewModelScope.launch {
            store.loadInitial()
            _syncState.value = SyncState(
                if (prefs.githubToken.isNotBlank()) SyncStatusType.SYNCED else SyncStatusType.READ_ONLY,
                if (prefs.githubToken.isNotBlank()) "local · ${store.movies.value.size} movies"
                else "local cache (${store.movies.value.size})"
            )
            if (prefs.autoSyncEnabled) {
                syncFromGitHub(silent = true)
            }
            if (prefs.autoCheckUpdates) {
                checkForUpdates(silent = true)
            }
        }
    }

    fun selectTab(tab: AppTab) { _selectedTab.value = tab }
    fun setSearchQuery(q: String) { _searchQuery.value = q }
    fun setSortMode(mode: SortMode) { _sortMode.value = mode }
    fun cycleViewMode() {
        val all = ViewMode.entries
        val next = all[(all.indexOf(_viewMode.value) + 1) % all.size]
        _viewMode.value = next
        prefs.viewMode = next
    }
    fun setThemeMode(mode: AppThemeMode) {
        _themeMode.value = mode
        prefs.themeMode = mode
    }
    fun setRatingDisplay(mode: RatingDisplayMode) {
        _ratingDisplay.value = mode
        prefs.ratingDisplayMode = mode
    }
    fun setActiveTag(tag: String?) { _activeTag.value = tag }
    fun applyFilters(state: FilterState) {
        _filters.value = state
        _showFilterSheet.value = false
    }
    fun filterByWholeRating(rating: Int) {
        _filters.value = FilterState(
            ratingMin = (rating - 0.5).coerceAtLeast(1.0),
            ratingMax = (rating + 0.4).coerceAtMost(10.0)
        )
        _selectedTab.value = AppTab.WATCHED
        toast("Showing $rating-star movies")
    }

    fun openAdd() {
        _editingItem.value = null
        _tmdbResults.value = emptyList()
        _tmdbRecommendations.value = emptyList()
        _showAddEditSheet.value = true
    }

    fun openEdit(item: MovieItem) {
        _editingItem.value = item
        _tmdbResults.value = emptyList()
        _tmdbRecommendations.value = emptyList()
        _showAddEditSheet.value = true
        item.record.tmdbId?.let { loadRecommendations(it) }
    }

    fun closeAddEdit() {
        _showAddEditSheet.value = false
        _tmdbResults.value = emptyList()
    }

    fun openSettings(show: Boolean) { _showSettingsSheet.value = show }
    fun openFilters(show: Boolean) { _showFilterSheet.value = show }
    fun unlock() { _isLocked.value = false }
    fun clearMessage() { _message.value = null }
    fun toast(msg: String, undo: (() -> Unit)? = null) { _message.value = msg to undo }

    fun findDuplicate(title: String, year: Int?, excludeId: String?): MovieItem? {
        var best: MovieItem? = null
        var bestScore = 0.0
        store.movies.value.forEach { (id, m) ->
            if (id == excludeId) return@forEach
            val score = titleSimilarity(title, m.title)
            val yearClose = year == null || m.year == null || abs(year - m.year) <= 1
            if (score > bestScore && score >= 0.82 && yearClose) {
                bestScore = score
                best = MovieItem(id, m)
            }
        }
        return best
    }

    fun saveMovie(existingId: String?, rawRecord: MovieRecord) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val id = existingId ?: ("m_" + now.toString(36) + "_" + UUID.randomUUID().toString().take(6))
            val prev = existingId?.let { store.movies.value[it] }
            val record = rawRecord.copy(
                createdAt = prev?.createdAt?.takeIf { it > 0L } ?: rawRecord.createdAt.takeIf { it > 0L } ?: now,
                updatedAt = now
            )
            val updated = store.upsertMovie(id, record)
            _showAddEditSheet.value = false
            toast(if (existingId == null) "Saved \"${record.title}\"" else "Updated \"${record.title}\"")
            pushMoviesIfConfigured(updated, "${if (existingId == null) "Add" else "Update"} movie: ${record.title}")
        }
    }

    fun deleteMovie(item: MovieItem) {
        viewModelScope.launch {
            val updated = store.deleteMovie(item.id)
            _showAddEditSheet.value = false
            toast("Deleted \"${item.record.title}\"") {
                viewModelScope.launch {
                    val restored = store.upsertMovie(item.id, item.record)
                    pushMoviesIfConfigured(restored, "Restore movie: ${item.record.title}")
                }
            }
            pushMoviesIfConfigured(updated, "Delete movie: ${item.record.title}")
        }
    }

    fun clearCurrentTabList() {
        val tab = _selectedTab.value
        if (tab == AppTab.STATS) return
        viewModelScope.launch {
            val (count, updated) = store.deleteByStatus(tab.statusKey)
            if (count > 0) {
                toast("Cleared $count movie(s) from ${tab.label}")
                pushMoviesIfConfigured(updated, "Clear ${tab.label} list ($count movies)")
            } else {
                toast("This list is already empty")
            }
        }
    }

    fun addChallenge(label: String, type: String, value: String, target: Int) {
        viewModelScope.launch {
            val id = "ch_" + System.currentTimeMillis().toString(36)
            val cleanVal = if (type == "decade" && !value.endsWith("s")) {
                value.filter { it.isDigit() } + "s"
            } else value.trim()
            val rec = ChallengeRecord(
                label = label.trim(),
                type = type,
                value = cleanVal,
                target = target.coerceAtLeast(1),
                startDate = LocalDate.now().toString(),
                createdAt = System.currentTimeMillis()
            )
            val updated = store.upsertChallenge(id, rec)
            pushChallengesIfConfigured(updated, "Add challenge: ${rec.label}")
        }
    }

    fun deleteChallenge(id: String) {
        viewModelScope.launch {
            val updated = store.deleteChallenge(id)
            pushChallengesIfConfigured(updated, "Remove challenge: $id")
        }
    }

    fun searchTmdb(query: String) {
        if (query.trim().length < 2) {
            _tmdbResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            _tmdbSearching.value = true
            _tmdbResults.value = tmdbClient.searchMovies(query)
            _tmdbSearching.value = false
        }
    }

    fun clearTmdbResults() { _tmdbResults.value = emptyList() }

    suspend fun fetchTmdbDetails(tmdbId: Int): TmdbMovieDetails? {
        val details = tmdbClient.getMovieDetails(tmdbId)
        if (details != null) {
            loadRecommendations(tmdbId)
        }
        return details
    }

    private fun loadRecommendations(tmdbId: Int) {
        viewModelScope.launch {
            _tmdbRecommendations.value = tmdbClient.getRecommendations(tmdbId)
        }
    }

    fun openActorFilmography(personId: Int, name: String) {
        _actorSheetTitle.value = name
        _actorMovies.value = emptyList()
        viewModelScope.launch {
            _actorMovies.value = tmdbClient.getActorFilmography(personId)
        }
    }

    fun closeActorSheet() { _actorSheetTitle.value = null }

    // GitHub Sync
    fun syncFromGitHub(silent: Boolean = false) {
        viewModelScope.launch {
            _isRefreshing.value = true
            _syncState.value = SyncState(SyncStatusType.CONNECTING, "syncing GitHub…")
            try {
                val moviesRes = githubDb.fetchMovies()
                store.replaceMovies(moviesRes.data)
                runCatching {
                    val chRes = githubDb.fetchChallenges()
                    store.replaceChallenges(chRes.data)
                }
                prefs.lastSyncTs = System.currentTimeMillis()
                prefs.pendingPush = false
                _syncState.value = SyncState(
                    if (prefs.githubToken.isNotBlank()) SyncStatusType.SYNCED else SyncStatusType.READ_ONLY,
                    if (prefs.githubToken.isNotBlank()) "synced (GitHub)" else "GitHub read-only"
                )
                if (!silent) toast("Loaded ${moviesRes.data.size} movies from GitHub")
            } catch (e: Exception) {
                val count = store.movies.value.size
                _syncState.value = SyncState(
                    if (count > 0) SyncStatusType.OFFLINE else SyncStatusType.ERROR,
                    if (count > 0) "offline · $count cached" else "GitHub unreachable"
                )
                if (!silent) toast(e.message ?: "GitHub sync failed")
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun pushAllToGitHub() {
        viewModelScope.launch {
            if (prefs.githubToken.isBlank()) {
                toast("Add a GitHub token in Settings first")
                return@launch
            }
            _syncState.value = SyncState(SyncStatusType.CONNECTING, "pushing to GitHub…")
            try {
                githubDb.pushMovies(store.encodeMovies(), "Sync ${store.movies.value.size} movies from Android")
                githubDb.pushChallenges(store.encodeChallenges(), "Sync challenges from Android")
                prefs.lastSyncTs = System.currentTimeMillis()
                prefs.pendingPush = false
                _syncState.value = SyncState(SyncStatusType.SYNCED, "synced (GitHub)")
                toast("Pushed ${store.movies.value.size} movies to GitHub")
            } catch (e: Exception) {
                _syncState.value = SyncState(SyncStatusType.ERROR, "push failed")
                toast(e.message ?: "Push failed")
            }
        }
    }

    private suspend fun pushMoviesIfConfigured(map: Map<String, MovieRecord>, message: String) {
        if (prefs.githubToken.isBlank()) {
            _syncState.value = SyncState(SyncStatusType.READ_ONLY, "local only (no token)")
            return
        }
        _syncState.value = SyncState(SyncStatusType.CONNECTING, "saving to GitHub…")
        try {
            githubDb.pushMovies(store.encodeMovies(map), message)
            prefs.lastSyncTs = System.currentTimeMillis()
            prefs.pendingPush = false
            _syncState.value = SyncState(SyncStatusType.SYNCED, "synced (GitHub)")
        } catch (e: Exception) {
            prefs.pendingPush = true
            _syncState.value = SyncState(SyncStatusType.OFFLINE, "saved locally (sync pending)")
            toast("Saved locally — GitHub sync failed: ${e.message}")
        }
    }

    private suspend fun pushChallengesIfConfigured(map: Map<String, ChallengeRecord>, message: String) {
        if (prefs.githubToken.isBlank()) return
        runCatching {
            githubDb.pushChallenges(store.encodeChallenges(map), message)
            prefs.lastSyncTs = System.currentTimeMillis()
        }
    }

    fun importFromFirebase() {
        viewModelScope.launch {
            _syncState.value = SyncState(SyncStatusType.CONNECTING, "importing from Firebase…")
            try {
                val imported = githubDb.importFromFirebase()
                if (imported.isEmpty()) {
                    toast("No movies found in Firebase")
                    return@launch
                }
                store.replaceMovies(imported)
                toast("Imported ${imported.size} movies from Firebase")
                pushMoviesIfConfigured(imported, "Import ${imported.size} movies from Firebase")
            } catch (e: Exception) {
                _syncState.value = SyncState(SyncStatusType.ERROR, "import failed")
                toast(e.message ?: "Firebase import failed")
            }
        }
    }

    // CSV Export
    fun exportCsvFile(): File {
        val headers = listOf("title", "year", "director", "genre", "status", "myRating", "imdbRating", "watchDate", "tags", "notes")
        val sb = StringBuilder()
        sb.appendLine(headers.joinToString(","))
        store.movies.value.values.forEach { m ->
            val values = listOf(
                m.title,
                m.year?.toString().orEmpty(),
                m.director,
                m.genre.joinToString("; "),
                m.status,
                m.myRating?.toString().orEmpty(),
                m.imdbRating.orEmpty(),
                m.watchDate.orEmpty(),
                m.tags.joinToString("; "),
                m.notes
            )
            sb.appendLine(values.joinToString(",") { v ->
                if (v.contains(',') || v.contains('"') || v.contains('\n')) {
                    "\"${v.replace("\"", "\"\"")}\""
                } else v
            })
        }
        val dir = File(getApplication<Application>().cacheDir, "exports").apply { mkdirs() }
        return File(dir, "my-reel-diary-export.csv").apply { writeText(sb.toString(), Charsets.UTF_8) }
    }

    // GitHub Auto-Update
    fun checkForUpdates(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) _updateStatus.value = "Checking GitHub Releases…"
            try {
                val latest = updateManager.checkLatestRelease()
                if (latest == null) {
                    if (!silent) _updateStatus.value = "No releases published yet."
                    return@launch
                }
                if (updateManager.isNewerVersion(latest.versionName)) {
                    _availableUpdate.value = latest
                    _updateStatus.value = "Update available: ${latest.tagName}"
                } else {
                    _availableUpdate.value = null
                    if (!silent) _updateStatus.value = "You're up to date (${latest.tagName})."
                }
            } catch (e: Exception) {
                if (!silent) _updateStatus.value = "Check failed: ${e.message}"
            }
        }
    }

    fun dismissUpdateDialog() { _availableUpdate.value = null }

    fun downloadAndInstallUpdate(release: GitHubReleaseInfo) {
        val url = release.apkUrl ?: run {
            toast("No APK asset attached to ${release.tagName}")
            return
        }
        viewModelScope.launch {
            _downloadProgress.value = 0f
            _updateStatus.value = "Downloading ${release.tagName}…"
            try {
                val file = updateManager.downloadApk(
                    url = url,
                    fileName = release.apkFileName ?: "MyReelDiary-${release.versionName}.apk",
                    onProgress = { _downloadProgress.value = it }
                )
                _updateStatus.value = "Downloaded. Launching installer…"
                val launched = updateManager.installApk(file)
                if (!launched) {
                    toast("Allow installing unknown apps for MyReelDiary, then tap Install again.")
                }
            } catch (e: Exception) {
                _updateStatus.value = "Download failed: ${e.message}"
                toast("Update download failed: ${e.message}")
            } finally {
                _downloadProgress.value = null
            }
        }
    }

    // Analytics / Stats helpers
    fun computeDailyStreak(watched: List<MovieRecord>): DailyStreakInfo {
        val fmt = DateTimeFormatter.ISO_LOCAL_DATE
        val dates = watched.mapNotNull {
            it.watchDate?.takeIf { d -> d.length >= 10 }?.take(10)?.let { s ->
                runCatching { LocalDate.parse(s, fmt) }.getOrNull()
            }
        }.toSet()
        val today = LocalDate.now()
        val watchedToday = today in dates
        var current = 0
        var cursor = if (watchedToday) today else today.minusDays(1)
        while (cursor in dates) {
            current++
            cursor = cursor.minusDays(1)
        }
        val sorted = dates.sorted()
        var best = 0
        var run = 0
        var prev: LocalDate? = null
        sorted.forEach { d ->
            run = if (prev != null && ChronoUnit.DAYS.between(prev, d) == 1L) run + 1 else 1
            if (run > best) best = run
            prev = d
        }
        val weekDots = (6 downTo 0).map { offset -> today.minusDays(offset.toLong()) in dates }
        return DailyStreakInfo(current, best, watchedToday, weekDots)
    }

    fun computeMonthlyCount(watched: List<MovieRecord>): Int {
        val now = LocalDate.now()
        return watched.count { m ->
            val d = m.watchDate?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            d != null && d.year == now.year && d.month == now.month
        }
    }

    fun computeAchievements(all: List<MovieRecord>): List<AchievementInfo> {
        val watched = all.filter { (it.status.ifBlank { "watched" }) == "watched" }
        val genres = watched.flatMap { it.genre }.toSet().size
        val directors = watched.map { it.director }.filter { it.isNotBlank() }.toSet().size
        val actors = watched.flatMap { it.cast }.map { it.name }.filter { it.isNotBlank() }.toSet().size
        val perfect = watched.count { (it.myRating ?: 0.0) >= 10.0 }
        val favs = all.count { it.favorite }
        val countries = watched.mapNotNull { it.country?.takeIf(String::isNotBlank) }.toSet().size
        val langs = watched.mapNotNull { it.language?.takeIf(String::isNotBlank) }.toSet().size
        val monthly = computeMonthlyCount(watched)
        val tagged = all.count { it.tags.isNotEmpty() }

        fun a(icon: String, label: String, cur: Int, target: Int) =
            AchievementInfo(icon, label, min(cur, target), target, cur >= target)

        return listOf(
            a("🎬", "First Watch", watched.size, 1),
            a("🍿", "10 Movies", watched.size, 10),
            a("🏆", "50 Movies", watched.size, 50),
            a("💯", "100 Movies", watched.size, 100),
            a("👑", "250 Movies", watched.size, 250),
            a("🎭", "5 Genres", genres, 5),
            a("🌈", "10 Genres", genres, 10),
            a("🎥", "10 Directors", directors, 10),
            a("⭐", "20 Actors", actors, 20),
            a("🔟", "Five 10s", perfect, 5),
            a("❤️", "5 Favorites", favs, 5),
            a("🌍", "5 Countries", countries, 5),
            a("🗣️", "3 Languages", langs, 3),
            a("🔥", "4 This Month", monthly, 4),
            a("🏷️", "10 Tagged", tagged, 10)
        )
    }

    private fun normalizeTitle(s: String): String =
        s.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()

    private fun titleSimilarity(a: String, b: String): Double {
        val na = normalizeTitle(a)
        val nb = normalizeTitle(b)
        if (na.isEmpty() || nb.isEmpty()) return 0.0
        val prev = IntArray(nb.length + 1) { it }
        for (i in 1..na.length) {
            var diag = prev[0]
            prev[0] = i
            for (j in 1..nb.length) {
                val temp = prev[j]
                val cost = if (na[i - 1] == nb[j - 1]) 0 else 1
                prev[j] = minOf(prev[j] + 1, prev[j - 1] + 1, diag + cost)
                diag = temp
            }
        }
        return 1.0 - prev[nb.length].toDouble() / maxOf(na.length, nb.length).toDouble()
    }
}
