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
import kotlin.math.roundToInt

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
                prefs.dataImports = prefs.dataImports + 1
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
        prefs.csvExports = prefs.csvExports + 1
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

    fun computeAchievements(
        all: List<MovieRecord>,
        challenges: Map<String, ChallengeRecord> = store.challenges.value
    ): List<AchievementInfo> {
        val watched = all.filter { (it.status.ifBlank { "watched" }) == "watched" }
        val n = watched.size
        val genreCounts = mutableMapOf<String, Int>()
        watched.forEach { m -> m.genre.forEach { g -> if (g.isNotBlank()) genreCounts[g] = (genreCounts[g] ?: 0) + 1 } }
        val dirCounts = mutableMapOf<String, Int>()
        watched.forEach { m -> if (m.director.isNotBlank()) dirCounts[m.director] = (dirCounts[m.director] ?: 0) + 1 }
        val actorCounts = mutableMapOf<String, Int>()
        watched.forEach { m -> m.cast.forEach { c -> if (c.name.isNotBlank()) actorCounts[c.name] = (actorCounts[c.name] ?: 0) + 1 } }

        val uniqueGenres = genreCounts.size
        val uniqueDirectors = dirCounts.size
        val uniqueActors = actorCounts.size
        val maxDir = dirCounts.values.maxOrNull() ?: 0
        val maxActor = actorCounts.values.maxOrNull() ?: 0
        val maxGenre = genreCounts.values.maxOrNull() ?: 0

        val rated = watched.filter { (it.myRating ?: 0.0) > 0.0 }
        val withImdb = rated.filter { it.imdbRating?.toDoubleOrNull() != null }
        val avgRating = if (rated.isNotEmpty()) rated.sumOf { it.myRating ?: 0.0 } / rated.size else 0.0
        val perfectTens = rated.count { (it.myRating ?: 0.0) == 10.0 }
        val wholeRatingsUsed = rated.mapNotNull { it.myRating?.roundToInt()?.takeIf { r -> r in 1..10 } }.toSet().size

        fun rtScore(m: MovieRecord): Double? = m.rtRating?.replace("%", "")?.trim()?.toDoubleOrNull()
        fun metaScore(m: MovieRecord): Double? = m.metacriticRating?.substringBefore("/")?.trim()?.toDoubleOrNull()
        fun imdbScore(m: MovieRecord): Double? = m.imdbRating?.trim()?.toDoubleOrNull()
        fun g(name: String): Int = genreCounts[name] ?: 0
        fun industry(name: String): Int = watched.count { it.industry == name }
        fun onWord(word: String): Int = watched.count { it.watchedOn.orEmpty().lowercase().contains(word) }
        val tvRegex = Regex("\\btv\\b", RegexOption.IGNORE_CASE)
        val ukRegex = Regex("united kingdom|\\buk\\b", RegexOption.IGNORE_CASE)
        val usRegex = Regex("united states|\\busa?\\b", RegexOption.IGNORE_CASE)

        val favs = all.count { it.favorite }
        val wantCount = all.count { it.status == "want" }
        val watchingCount = all.count { it.status == "watching" }
        val countries = watched.mapNotNull { it.country?.takeIf(String::isNotBlank) }.toSet().size
        val langs = watched.mapNotNull { it.language?.takeIf(String::isNotBlank) }.toSet().size
        val nonEnglish = watched.count { !it.language.isNullOrBlank() && !it.language.equals("english", ignoreCase = true) }
        val indianIndustries = listOf("Mollywood", "Kollywood", "Tollywood", "Bollywood", "Sandalwood")
            .count { industry(it) > 0 }
        val monthly = computeMonthlyCount(watched)
        val tagged = all.count { it.tags.isNotEmpty() }
        val uniqueTags = all.flatMap { it.tags }.toSet().size
        val noted = all.count { it.notes.trim().isNotEmpty() }
        val longNotes = all.count { it.notes.trim().length >= 300 }
        val platforms = watched.mapNotNull { it.watchedOn?.trim()?.lowercase()?.takeIf(String::isNotBlank) }.toSet().size

        // Date-based stats
        val dated = watched.mapNotNull { m ->
            val d = m.watchDate?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            if (d != null) m to d else null
        }
        val perDay = mutableMapOf<LocalDate, Int>()
        val perMonth = mutableMapOf<String, Int>()
        val perYearMonths = mutableMapOf<Int, MutableSet<Int>>()
        val genresByMonth = mutableMapOf<String, MutableSet<String>>()
        dated.forEach { (m, d) ->
            val ym = "${d.year}-${d.monthValue.toString().padStart(2, '0')}"
            perDay[d] = (perDay[d] ?: 0) + 1
            perMonth[ym] = (perMonth[ym] ?: 0) + 1
            perYearMonths.getOrPut(d.year) { mutableSetOf() }.add(d.monthValue)
            genresByMonth.getOrPut(ym) { mutableSetOf() }.addAll(m.genre)
        }
        val dayKeys = perDay.keys.sorted()
        val maxPerDay = perDay.values.maxOrNull() ?: 0
        val maxPerMonth = perMonth.values.maxOrNull() ?: 0
        val bestYearMonths = perYearMonths.values.maxOfOrNull { it.size } ?: 0
        val yearsActive = dayKeys.map { it.year }.toSet().size
        val daysOfWeek = dayKeys.map { it.dayOfWeek }.toSet().size
        val maxGenresInMonth = genresByMonth.values.maxOfOrNull { it.size } ?: 0
        val bestDayStreak = computeDailyStreak(watched).best

        // Consecutive Monday-based weeks
        val weekKeys = dayKeys.map { Math.floorDiv(it.toEpochDay() + 3L, 7L) }.toSet().sorted()
        var bestWeekStreak = 0
        var run = 0
        var prevWeek: Long? = null
        weekKeys.forEach { w ->
            val p = prevWeek
            run = if (p != null && w - p == 1L) run + 1 else 1
            if (run > bestWeekStreak) bestWeekStreak = run
            prevWeek = w
        }
        val weekendWatches = perDay.entries.sumOf { (d, cnt) ->
            val dow = d.dayOfWeek.value
            if (dow == 6 || dow == 7) cnt else 0
        }
        fun onDate(mm: Int, dd: Int): Int = if (dayKeys.any { it.monthValue == mm && it.dayOfMonth == dd }) 1 else 0
        val summerCount = dated.count { it.second.monthValue in 6..8 }
        val winterCount = dated.count { it.second.monthValue == 12 || it.second.monthValue <= 2 }
        val spookySeason = if (dated.any { it.second.monthValue == 10 && it.first.genre.contains("Horror") }) 1 else 0
        val valentineWatch = if (dated.any { it.second.monthValue == 2 && it.second.dayOfMonth == 14 && it.first.genre.contains("Romance") }) 1 else 0

        // Eras & runtime
        val decades = watched.mapNotNull { it.year }.map { (it / 10) * 10 }.toSet().size
        val centuries = watched.mapNotNull { it.year }.map { (it - 1) / 100 }.toSet().size
        val totalHours = (watched.sumOf { it.runtime ?: 0 } / 60.0).toInt()
        val freshRelease = dated.count { (m, d) -> m.year != null && m.year == d.year }

        // Director + actor duo counts
        val duoCounts = mutableMapOf<String, Int>()
        watched.forEach { m ->
            if (m.director.isBlank()) return@forEach
            m.cast.map { it.name }.filter { it.isNotBlank() }.toSet().forEach { actor ->
                val key = "${m.director}||$actor"
                duoCounts[key] = (duoCounts[key] ?: 0) + 1
            }
        }
        val maxDuo = duoCounts.values.maxOrNull() ?: 0

        val challengeCount = challenges.size
        val ukCount = watched.count { ukRegex.containsMatchIn(it.country.orEmpty()) }
        val usCount = watched.count { usRegex.containsMatchIn(it.country.orEmpty()) }
        val tvCount = watched.count { tvRegex.containsMatchIn(it.watchedOn.orEmpty()) }

        fun a(icon: String, label: String, cur: Int, target: Int) =
            AchievementInfo(icon, label, min(cur, target), target, cur >= target)

        val defs = listOf(
            // Base (15)
            a("🎬", "First Watch", n, 1),
            a("🍿", "10 Movies", n, 10),
            a("🏆", "50 Movies", n, 50),
            a("💯", "100 Movies", n, 100),
            a("👑", "250 Movies", n, 250),
            a("🎭", "5 Genres", uniqueGenres, 5),
            a("🌈", "10 Genres", uniqueGenres, 10),
            a("🎥", "10 Directors", uniqueDirectors, 10),
            a("⭐", "20 Actors Seen", uniqueActors, 20),
            a("🔟", "Five Perfect 10s", perfectTens, 5),
            a("❤️", "5 Favorites", favs, 5),
            a("🌍", "5 Countries", countries, 5),
            a("🗣️", "3 Languages", langs, 3),
            a("🔥", "4-Week Streak", monthly, 4),
            a("🏷️", "Tag 10 Movies", tagged, 10),

            // Volume & Collection (13)
            a("🌱", "5 Movies", n, 5),
            a("🎞️", "25 Movies", n, 25),
            a("📼", "75 Movies", n, 75),
            a("🚀", "150 Movies", n, 150),
            a("🌠", "200 Movies", n, 200),
            a("📆", "A Movie a Day", n, 365),
            a("💎", "500 Movies", n, 500),
            a("🏛️", "1000 Movies", n, 1000),
            a("📝", "Watchlist Starter", wantCount, 5),
            a("📚", "Watchlist Hoarder", wantCount, 25),
            a("📋", "Watchlist Curator", wantCount, 50),
            a("⛰️", "Backlog Boss", wantCount, 100),
            a("📺", "Now Playing", watchingCount, 1),

            // Time & Habits (26)
            a("🛋️", "Weekend Warrior", weekendWatches, 10),
            a("🎟️", "Double Feature", maxPerDay, 2),
            a("🎪", "Triple Feature", maxPerDay, 3),
            a("🏃", "Marathon Day", maxPerDay, 5),
            a("🔥", "3-Day Streak", bestDayStreak, 3),
            a("📅", "7-Day Streak", bestDayStreak, 7),
            a("🔆", "14-Day Streak", bestDayStreak, 14),
            a("☄️", "30-Day Streak", bestDayStreak, 30),
            a("🌠", "60-Day Streak", bestDayStreak, 60),
            a("🪐", "100-Day Streak", bestDayStreak, 100),
            a("🌞", "365-Day Streak", bestDayStreak, 365),
            a("🗓️", "8-Week Streak", bestWeekStreak, 8),
            a("🗓️", "Full Week", daysOfWeek, 7),
            a("📈", "Busy Month", maxPerMonth, 10),
            a("🌋", "Binge Month", maxPerMonth, 20),
            a("🔄", "All 12 Months", bestYearMonths, 12),
            a("🌤️", "50 Watch Days", dayKeys.size, 50),
            a("🌗", "100 Watch Days", dayKeys.size, 100),
            a("☀️", "Summer Blockbuster", summerCount, 5),
            a("❄️", "Winter Cozy", winterCount, 5),
            a("🎃", "Spooky Season", spookySeason, 1),
            a("💝", "Valentine Watch", valentineWatch, 1),
            a("🎆", "New Year Opener", onDate(1, 1), 1),
            a("🎄", "Christmas Cinema", onDate(12, 25), 1),
            a("⌚", "Two Years Strong", yearsActive, 2),
            a("⏳", "Three Years Strong", yearsActive, 3),

            // Ratings & Taste (18)
            a("✍️", "Critic", rated.size, 25),
            a("🧐", "Seasoned Critic", rated.size, 100),
            a("🏅", "Master Critic", rated.size, 200),
            a("😤", "Harsh Critic", rated.count { (it.myRating ?: 0.0) <= 3.0 }, 5),
            a("🤗", "Generous Soul", if (rated.size >= 20 && avgRating >= 8.0) 1 else 0, 1),
            a("🤨", "Picky Viewer", if (rated.size >= 20 && avgRating <= 6.0) 1 else 0, 1),
            a("🔟", "Ten Perfect 10s", perfectTens, 10),
            a("💠", "Top Shelf", rated.count { (it.myRating ?: 0.0) >= 9.0 }, 25),
            a("🎨", "Full Spectrum", wholeRatingsUsed, 8),
            a("🌟", "IMDb Darling", watched.count { (imdbScore(it) ?: -1.0) >= 8.0 }, 15),
            a("📉", "Tough Crowd", withImdb.count { (imdbScore(it) ?: 0.0) >= 7.5 && (it.myRating ?: 10.0) <= 5.0 }, 5),
            a("🕵️", "Hidden Gem Hunter", withImdb.count { (imdbScore(it) ?: 10.0) < 6.0 && (it.myRating ?: 0.0) >= 8.0 }, 5),
            a("🙃", "Against the Grain", withImdb.count { abs((it.myRating ?: 0.0) - (imdbScore(it) ?: 0.0)) >= 2.0 }, 5),
            a("🎯", "Spot On", withImdb.count { abs((it.myRating ?: 0.0) - (imdbScore(it) ?: 0.0)) <= 0.5 }, 10),
            a("🍅", "Certified Fresh", watched.count { (rtScore(it) ?: -1.0) >= 90.0 }, 10),
            a("🛡️", "Rotten Defender", rated.count { val r = rtScore(it); r != null && r < 50.0 && (it.myRating ?: 0.0) >= 7.0 }, 3),
            a("🥇", "Gold Standard", watched.count { (metaScore(it) ?: -1.0) >= 80.0 }, 10),
            a("📜", "Critical Consensus", rated.count { val m = metaScore(it); m != null && m >= 80.0 && (it.myRating ?: 0.0) >= 8.0 }, 3),

            // Genres (23)
            a("🧟", "Horror Hound", g("Horror"), 10),
            a("😂", "Laugh Track", g("Comedy"), 10),
            a("🎭", "Drama Devotee", g("Drama"), 10),
            a("😰", "Thrill Seeker", g("Thriller"), 10),
            a("💥", "Action Hero", g("Action"), 10),
            a("🚀", "Sci-Fi Explorer", g("Science Fiction") + g("Sci-Fi"), 10),
            a("💘", "Romantic at Heart", g("Romance"), 10),
            a("🧸", "Animation Fan", g("Animation"), 10),
            a("🎙️", "Documentary Buff", g("Documentary"), 5),
            a("🔫", "Crime Scene", g("Crime"), 10),
            a("🔍", "Mystery Solver", g("Mystery"), 10),
            a("🐉", "Fantasy Wanderer", g("Fantasy"), 10),
            a("⚔️", "War Chronicler", g("War"), 5),
            a("📜", "History Buff", g("History"), 5),
            a("🗺️", "Adventure Seeker", g("Adventure"), 5),
            a("👪", "Family Night", g("Family"), 5),
            a("🎵", "Music Lover", g("Music"), 3),
            a("🤠", "Western Drifter", g("Western"), 3),
            a("🔀", "Multi-Genre Mix", watched.count { it.genre.size >= 3 }, 10),
            a("👑", "Genre Purist", maxGenre, 25),
            a("🌐", "15 Genres", uniqueGenres, 15),
            a("⚖️", "Genre Balance", genreCounts.values.count { it >= 5 }, 5),
            a("🦘", "Genre Hopper", maxGenresInMonth, 5),

            // People (12)
            a("🤝", "Loyal Fan", maxDir, 3),
            a("🎬", "Director's Cut", maxDir, 5),
            a("🧵", "Auteur Devotee", maxDir, 10),
            a("🎥", "25 Directors", uniqueDirectors, 25),
            a("🎬", "50 Directors", uniqueDirectors, 50),
            a("🏛️", "100 Directors", uniqueDirectors, 100),
            a("🌟", "50 Actors Seen", uniqueActors, 50),
            a("✨", "100 Actors Seen", uniqueActors, 100),
            a("✨", "200 Actors Seen", uniqueActors, 200),
            a("🎤", "Actor Loyalist", maxActor, 5),
            a("📣", "Superfan", maxActor, 10),
            a("🤜", "Dynamic Duo", maxDuo, 3),

            // World Cinema (16)
            a("🧭", "10 Countries", countries, 10),
            a("🌏", "20 Countries", countries, 20),
            a("🗺️", "5 Languages", langs, 5),
            a("💬", "10 Languages", langs, 10),
            a("🗣️", "Polyglot", langs, 15),
            a("🥥", "Mollywood Fan", industry("Mollywood"), 10),
            a("🎺", "Kollywood Fan", industry("Kollywood"), 10),
            a("🌶️", "Tollywood Fan", industry("Tollywood"), 10),
            a("💃", "Bollywood Fan", industry("Bollywood"), 10),
            a("🌻", "Sandalwood Fan", industry("Sandalwood"), 5),
            a("🛕", "Indian Cinema Tour", indianIndustries, 4),
            a("🇮🇳", "All 5 Indian Woods", indianIndustries, 5),
            a("🇬🇧", "British Cinema", ukCount, 5),
            a("🇺🇸", "Hollywood Regular", usCount, 25),
            a("🔤", "Subtitle Reader", nonEnglish, 10),
            a("💬", "Subtitle Devotee", nonEnglish, 50),

            // Eras & Runtime (17)
            a("🎩", "Classic Cinema", watched.count { (it.year ?: 9999) < 1980 }, 10),
            a("🕰️", "Golden Age", watched.count { (it.year ?: 9999) < 1960 }, 5),
            a("🔇", "Silent Era", watched.count { (it.year ?: 9999) < 1930 }, 1),
            a("🧬", "Decade Hopper", decades, 5),
            a("🌐", "Century Club", centuries, 2),
            a("📼", "80s Throwback", watched.count { it.year in 1980..1989 }, 5),
            a("📟", "90s Kid", watched.count { it.year in 1990..1999 }, 10),
            a("💿", "2000s Nostalgia", watched.count { it.year in 2000..2009 }, 10),
            a("📱", "2010s Decade", watched.count { it.year in 2010..2019 }, 20),
            a("🔮", "2020s Modern", watched.count { it.year in 2020..2029 }, 25),
            a("🆕", "Fresh Release", freshRelease, 10),
            a("🏔️", "Long Haul", watched.count { (it.runtime ?: 0) >= 180 }, 5),
            a("🐘", "Epic Endurance", watched.count { (it.runtime ?: 0) >= 240 }, 1),
            a("⚡", "Short & Sweet", watched.count { val r = it.runtime ?: 0; r in 1..90 }, 10),
            a("⌛", "100 Hours Watched", totalHours, 100),
            a("🌌", "500 Hours Watched", totalHours, 500),
            a("⏱️", "1000 Hours Watched", totalHours, 1000),

            // Platforms, Notes & Organizing (14)
            a("🎦", "Theater Goer", onWord("theat"), 10),
            a("🏟️", "Big Screen Regular", onWord("theat"), 25),
            a("🔴", "Netflix Regular", onWord("netflix"), 25),
            a("🔵", "Prime Regular", onWord("prime"), 25),
            a("📺", "TV Couch Potato", tvCount, 10),
            a("🔀", "Platform Hopper", platforms, 5),
            a("🗒️", "Note Taker", noted, 10),
            a("📓", "Diary Dedicated", noted, 50),
            a("🖋️", "Wordsmith", longNotes, 5),
            a("📂", "Tag Master", tagged, 25),
            a("🏷️", "Tag Collector", uniqueTags, 10),
            a("🗃️", "Curator", uniqueTags, 5),
            a("💖", "10 Favorites", favs, 10),
            a("💝", "25 Favorites", favs, 25),

            // App Usage (4 — web-only wrap-up & collage excluded on Android)
            a("📥", "Data Migrator", prefs.dataImports, 1),
            a("💾", "Backup Keeper", prefs.csvExports, 1),
            a("🏁", "Challenger", challengeCount, 1),
            a("🥇", "Challenge Collector", challengeCount, 5)
        )

        // Sticky unlocked badges stay unlocked even if data later changes
        val everSet = prefs.unlockedAchievements.toMutableSet()
        var changed = false
        val out = defs.map { d ->
            val now = d.current >= d.target
            val sticky = d.label in everSet
            val unlocked = now || sticky
            if (unlocked && everSet.add(d.label)) changed = true
            if (sticky && !now) d.copy(current = d.target, unlocked = true) else d.copy(unlocked = unlocked)
        }
        if (changed) prefs.unlockedAchievements = everSet
        return out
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
