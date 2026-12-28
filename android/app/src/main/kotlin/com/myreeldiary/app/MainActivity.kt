package com.myreeldiary.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.myreeldiary.app.data.AppTab
import com.myreeldiary.app.data.SortMode
import com.myreeldiary.app.data.ViewMode
import com.myreeldiary.app.ui.MainViewModel
import com.myreeldiary.app.ui.components.EmptyMoviesState
import com.myreeldiary.app.ui.components.MoviePosterGridCard
import com.myreeldiary.app.ui.components.MovieTicketStubCard
import com.myreeldiary.app.ui.components.MovieTimelineRow
import com.myreeldiary.app.ui.components.PinLockOverlay
import com.myreeldiary.app.ui.components.ProjectorReelIndicator
import com.myreeldiary.app.ui.components.SectionDividerLabel
import com.myreeldiary.app.ui.components.SyncStatusDot
import com.myreeldiary.app.ui.screens.AddEditMovieSheet
import com.myreeldiary.app.ui.screens.FilterSheet
import com.myreeldiary.app.ui.screens.SettingsSheet
import com.myreeldiary.app.ui.screens.StatsScreen
import com.myreeldiary.app.ui.theme.LocalReelColors
import com.myreeldiary.app.ui.theme.MyReelDiaryTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class MainActivity : AppCompatActivity() {
    private val viewModel: MainViewModel by viewModels()
    private val pendingOpenAdd = mutableStateOf(false)

    companion object {
        const val ACTION_OPEN_ADD_MOVIE = "com.myreeldiary.app.ACTION_OPEN_ADD_MOVIE"
        const val EXTRA_OPEN_ADD_MOVIE = "com.myreeldiary.app.OPEN_ADD_MOVIE"
    }

    private fun handleShortcutIntent(intent: Intent?) {
        val shouldOpen = intent?.action == ACTION_OPEN_ADD_MOVIE ||
            intent?.getBooleanExtra(EXTRA_OPEN_ADD_MOVIE, false) == true
        if (shouldOpen) {
            pendingOpenAdd.value = true
            intent?.action = Intent.ACTION_MAIN
            intent?.removeExtra(EXTRA_OPEN_ADD_MOVIE)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShortcutIntent(intent)
    }

    private fun canUseBiometric(): Boolean {
        val mgr = BiometricManager.from(this)
        return mgr.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }

    private fun promptBiometric(onSuccess: () -> Unit) {
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock MyReelDiary")
            .setSubtitle("Verify your identity to open your movie ledger")
            .setNegativeButtonText("Use PIN")
            .build()
        prompt.authenticate(info)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleShortcutIntent(intent)
        setContent {
            val themeMode by viewModel.themeMode.collectAsState()
            val isLocked by viewModel.isLocked.collectAsState()
            val shouldOpenAdd by pendingOpenAdd
            var settingUpPin by remember { mutableStateOf(false) }

            LaunchedEffect(isLocked, shouldOpenAdd) {
                if (!isLocked && shouldOpenAdd) {
                    pendingOpenAdd.value = false
                    viewModel.openAdd()
                }
            }

            Crossfade(
                targetState = themeMode,
                animationSpec = tween(durationMillis = 420),
                label = "themeCrossfade"
            ) { currentTheme ->
            MyReelDiaryTheme(mode = currentTheme) {
                if (settingUpPin) {
                    PinLockOverlay(
                        mode = "setup",
                        biometricAvailable = false,
                        onVerifyPin = { false },
                        onPinSetupComplete = { pin ->
                            viewModel.prefs.setPin(pin)
                            settingUpPin = false
                            viewModel.toast("PIN lock enabled")
                        },
                        onBiometricClick = {},
                        onCancelSetup = { settingUpPin = false }
                    )
                } else if (isLocked) {
                    val bioReady = remember { canUseBiometric() && viewModel.prefs.biometricEnabled }
                    LaunchedEffect(Unit) {
                        if (bioReady) promptBiometric { viewModel.unlock() }
                    }
                    PinLockOverlay(
                        mode = "unlock",
                        biometricAvailable = bioReady,
                        onVerifyPin = { pin ->
                            val ok = viewModel.prefs.verifyPin(pin)
                            if (ok) viewModel.unlock()
                            ok
                        },
                        onPinSetupComplete = {},
                        onBiometricClick = { promptBiometric { viewModel.unlock() } }
                    )
                } else {
                    MyReelDiaryApp(
                        viewModel = viewModel,
                        biometricAvailable = canUseBiometric(),
                        onSetupPin = { settingUpPin = true }
                    )
                }
            }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MyReelDiaryApp(
    viewModel: MainViewModel,
    biometricAvailable: Boolean,
    onSetupPin: () -> Unit
) {
    val c = LocalReelColors.current
    val snackbarHostState = remember { SnackbarHostState() }

    val selectedTab by viewModel.selectedTab.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val sortMode by viewModel.sortMode.collectAsState()
    val viewMode by viewModel.viewMode.collectAsState()
    val ratingDisplay by viewModel.ratingDisplay.collectAsState()
    val activeTag by viewModel.activeTag.collectAsState()
    val filters by viewModel.filters.collectAsState()
    val syncState by viewModel.syncState.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val moviesMap by viewModel.moviesMap.collectAsState()
    val filteredMovies by viewModel.filteredMovies.collectAsState()
    val message by viewModel.message.collectAsState()

    val showAddEdit by viewModel.showAddEditSheet.collectAsState()
    val editingItem by viewModel.editingItem.collectAsState()
    val showSettings by viewModel.showSettingsSheet.collectAsState()
    val showFilters by viewModel.showFilterSheet.collectAsState()
    val availableUpdate by viewModel.availableUpdate.collectAsState()
    val downloadProgress by viewModel.downloadProgress.collectAsState()

    var showSortMenu by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    val allTags = remember(moviesMap) {
        moviesMap.values.flatMap { it.tags }.toSortedSet()
    }
    val serialMap = remember(moviesMap) {
        moviesMap.entries
            .sortedWith(compareBy<Map.Entry<String, com.myreeldiary.app.data.MovieRecord>> { it.value.createdAt }.thenBy { it.key })
            .mapIndexed { idx, entry -> entry.key to "#${(idx + 1).toString().padStart(4, '0')}" }
            .toMap()
    }

    LaunchedEffect(message) {
        val pair = message ?: return@LaunchedEffect
        val (text, undo) = pair
        val res = snackbarHostState.showSnackbar(
            message = text,
            actionLabel = if (undo != null) "UNDO" else null,
            duration = SnackbarDuration.Short
        )
        if (res == SnackbarResult.ActionPerformed && undo != null) {
            undo()
        }
        viewModel.clearMessage()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(c.bgTop, c.bgBottom)))
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                ReelBottomBar(
                    selected = selectedTab,
                    onSelect = { viewModel.selectTab(it) },
                    onAdd = { viewModel.openAdd() }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(bottom = innerPadding.calculateBottomPadding())
            ) {
                // Marquee header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "MY REEL DIARY",
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 25.sp,
                            letterSpacing = 1.sp,
                            color = c.brassLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            SyncStatusDot(syncState.type)
                            Text(
                                text = syncState.message.uppercase(),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = c.textDim,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HeaderIconBtn(Icons.Default.Sync, "Sync GitHub") {
                            viewModel.syncFromGitHub(silent = false)
                        }
                        Box {
                            HeaderIconBtn(Icons.Default.Settings, "Settings") {
                                viewModel.openSettings(true)
                            }
                            if (availableUpdate != null) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(c.cinemaGreen)
                                        .border(1.dp, c.bgTop, CircleShape)
                                )
                            }
                        }
                    }
                }

                // Controls (shown on movie list tabs)
                if (selectedTab != AppTab.STATS) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { viewModel.setSearchQuery(it) },
                        placeholder = { Text("Search your log…", color = c.textDim.copy(alpha = 0.6f), fontSize = 14.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, null, tint = c.textDim, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                Icon(
                                    Icons.Default.Clear,
                                    "Clear",
                                    tint = c.textDim,
                                    modifier = Modifier.size(18.dp).clickable { viewModel.setSearchQuery("") }
                                )
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = c.brass,
                            unfocusedBorderColor = c.border,
                            focusedTextColor = c.textPrimary,
                            unfocusedTextColor = c.textPrimary,
                            focusedContainerColor = c.bgBottom,
                            unfocusedContainerColor = c.bgBottom,
                            cursorColor = c.brass
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    )

                    Spacer(Modifier.height(8.dp))

                    // Toolbar: Sort / View / Filter / Clear
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.surface)
                                    .border(1.dp, c.border, RoundedCornerShape(10.dp))
                                    .clickable { showSortMenu = true }
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(sortMode.label, color = c.textDim, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                                SortMode.entries.forEach { m ->
                                    DropdownMenuItem(
                                        text = { Text(m.label) },
                                        onClick = {
                                            viewModel.setSortMode(m)
                                            showSortMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        val viewIcon = when (viewMode) {
                            ViewMode.LIST -> Icons.Default.GridView
                            ViewMode.GRID -> Icons.Default.Timeline
                            ViewMode.TIMELINE -> Icons.Default.ViewAgenda
                        }
                        HeaderIconBtn(viewIcon, "Toggle view") { viewModel.cycleViewMode() }

                        val filterCount = filters.activeCount()
                        Box {
                            HeaderIconBtn(Icons.Default.FilterList, "Filters", tint = if (filterCount > 0) c.brassLight else c.textDim) {
                                viewModel.openFilters(true)
                            }
                            if (filterCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(c.brass),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(filterCount.toString(), color = c.inkOnBrass, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        HeaderIconBtn(Icons.Default.DeleteSweep, "Clear list", tint = c.textDim) {
                            confirmClear = true
                        }
                    }

                    // Tag chips
                    if (allTags.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TagChip("All", activeTag == null) { viewModel.setActiveTag(null) }
                            allTags.forEach { t ->
                                TagChip("#$t", activeTag == t) { viewModel.setActiveTag(t) }
                            }
                        }
                    } else {
                        Spacer(Modifier.height(10.dp))
                    }

                    // Content list with Projector-Reel Pull-to-refresh (#20) & Film-Gate entrance (#16)
                    val pullState = rememberPullToRefreshState()
                    PullToRefreshBox(
                        isRefreshing = isRefreshing,
                        state = pullState,
                        onRefresh = { viewModel.syncFromGitHub(silent = false) },
                        indicator = {
                            if (isRefreshing || pullState.distanceFraction > 0.05f) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(top = 8.dp)
                                ) {
                                    ProjectorReelIndicator(
                                        isRefreshing = isRefreshing,
                                        pullFraction = pullState.distanceFraction
                                    )
                                }
                            }
                        },
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        AnimatedContent(
                            targetState = Triple(selectedTab, viewMode, filteredMovies.isEmpty()),
                            transitionSpec = {
                                (fadeIn(tween(240)) + slideInVertically(tween(260)) { it / 18 }) togetherWith fadeOut(tween(150))
                            },
                            label = "filmGate"
                        ) { (_, mode, isEmpty) ->
                        if (isEmpty) {
                            LazyColumn(modifier = Modifier.fillMaxSize()) {
                                item { EmptyMoviesState("Tap the + button to log a movie.") }
                            }
                        } else {
                            when (mode) {
                                ViewMode.LIST -> LazyColumn(
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(filteredMovies, key = { it.id }) { item ->
                                        MovieTicketStubCard(
                                            item = item,
                                            ratingDisplay = ratingDisplay,
                                            serialNumber = serialMap[item.id].orEmpty(),
                                            onClick = { viewModel.openEdit(item) },
                                            onSwipeDelete = { viewModel.deleteMovie(item) },
                                            modifier = Modifier.animateItem()
                                        )
                                    }
                                }

                                ViewMode.GRID -> LazyVerticalGrid(
                                    columns = GridCells.Fixed(3),
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(filteredMovies, key = { it.id }) { item ->
                                        MoviePosterGridCard(item = item) { viewModel.openEdit(item) }
                                    }
                                }

                                ViewMode.TIMELINE -> {
                                    val fmt = DateTimeFormatter.ofPattern("MMMM yyyy")
                                    val grouped = remember(filteredMovies) {
                                        filteredMovies.sortedByDescending {
                                            it.record.watchDate ?: Instant.ofEpochMilli(it.record.createdAt)
                                                .atZone(ZoneId.systemDefault()).toLocalDate().toString()
                                        }.groupBy { item ->
                                            val d = item.record.watchDate?.take(10)?.let {
                                                runCatching { LocalDate.parse(it) }.getOrNull()
                                            } ?: if (item.record.createdAt > 0L) {
                                                Instant.ofEpochMilli(item.record.createdAt).atZone(ZoneId.systemDefault()).toLocalDate()
                                            } else null
                                            d?.format(fmt) ?: "No Date"
                                        }
                                    }
                                    LazyColumn(
                                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        grouped.forEach { (monthLabel, items) ->
                                            item(key = "hdr_$monthLabel") { SectionDividerLabel(monthLabel) }
                                            items(items, key = { it.id }) { item ->
                                                MovieTimelineRow(item = item) { viewModel.openEdit(item) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        }
                    }
                } else {
                    StatsScreen(viewModel = viewModel, modifier = Modifier.weight(1f).fillMaxWidth())
                }
            }
        }
    }

    if (showAddEdit) {
        AddEditMovieSheet(
            viewModel = viewModel,
            editingItem = editingItem,
            serialNumber = editingItem?.let { serialMap[it.id] } ?: "#${(moviesMap.size + 1).toString().padStart(4, '0')}",
            onDismiss = { viewModel.closeAddEdit() }
        )
    }

    if (showSettings) {
        SettingsSheet(
            viewModel = viewModel,
            biometricAvailable = biometricAvailable,
            onSetupPin = onSetupPin,
            onDismiss = { viewModel.openSettings(false) }
        )
    }

    if (showFilters) {
        FilterSheet(viewModel = viewModel, onDismiss = { viewModel.openFilters(false) })
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = c.cardTop,
            title = { Text("Clear ${selectedTab.label}", color = c.brassLight, fontFamily = FontFamily.Serif) },
            text = { Text("Delete all movies in \"${selectedTab.label}\"? This can't be undone.", color = c.textPrimary) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    viewModel.clearCurrentTabList()
                }) { Text("Delete All", color = c.danger, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancel", color = c.textDim) }
            }
        )
    }

    if (availableUpdate != null && !showSettings) {
        val rel = availableUpdate!!
        AlertDialog(
            onDismissRequest = { viewModel.dismissUpdateDialog() },
            containerColor = c.cardTop,
            title = { Text("Update Available: ${rel.tagName}", color = c.brassLight, fontFamily = FontFamily.Serif) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(rel.title, color = c.textPrimary, fontWeight = FontWeight.SemiBold)
                    if (rel.body.isNotBlank()) {
                        Text(rel.body.take(400), color = c.textDim, fontSize = 12.5.sp)
                    }
                    if (downloadProgress != null) {
                        LinearProgressIndicator(
                            progress = { downloadProgress ?: 0f },
                            color = c.brassLight,
                            trackColor = c.bgBottom,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.downloadAndInstallUpdate(rel) },
                    enabled = downloadProgress == null,
                    colors = ButtonDefaults.buttonColors(containerColor = c.brass, contentColor = c.inkOnBrass)
                ) { Text(if (downloadProgress != null) "Downloading…" else "Update Now") }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissUpdateDialog() }) { Text("Later", color = c.textDim) }
            }
        )
    }
}

@Composable
private fun HeaderIconBtn(
    icon: ImageVector,
    description: String,
    tint: Color? = null,
    onClick: () -> Unit
) {
    val c = LocalReelColors.current
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.verticalGradient(listOf(c.surface, c.cardBottom)))
            .border(1.dp, c.border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = tint ?: c.brass, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun TagChip(text: String, active: Boolean, onClick: () -> Unit) {
    val c = LocalReelColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (active) c.brass else c.surface)
            .border(1.dp, if (active) c.brassLight else c.border, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            color = if (active) c.inkOnBrass else c.textDim,
            fontSize = 12.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun ReelBottomBar(
    selected: AppTab,
    onSelect: (AppTab) -> Unit,
    onAdd: () -> Unit
) {
    val c = LocalReelColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(c.cardTop, c.bgTop)))
            .border(width = 1.dp, color = c.border)
            .navigationBarsPadding()
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavItem(AppTab.WATCHED, Icons.Default.Movie, selected == AppTab.WATCHED, Modifier.weight(1f)) { onSelect(AppTab.WATCHED) }
        NavItem(AppTab.WATCHING, Icons.Default.Schedule, selected == AppTab.WATCHING, Modifier.weight(1f)) { onSelect(AppTab.WATCHING) }

        // Center Brass Add button
        Column(
            modifier = Modifier.weight(1f).clickable(onClick = onAdd),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(c.brassLight, c.brass, c.brassDark)))
                    .border(1.5.dp, c.brassLight, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Movie", tint = c.inkOnBrass, modifier = Modifier.size(24.dp))
            }
        }

        NavItem(AppTab.WANT, Icons.Default.Star, selected == AppTab.WANT, Modifier.weight(1f)) { onSelect(AppTab.WANT) }
        NavItem(AppTab.STATS, Icons.Default.BarChart, selected == AppTab.STATS, Modifier.weight(1f)) { onSelect(AppTab.STATS) }
    }
}

@Composable
private fun NavItem(
    tab: AppTab,
    icon: ImageVector,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val c = LocalReelColors.current
    Column(
        modifier = modifier.clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = tab.label, tint = if (active) c.brassLight else c.textDim, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(2.dp))
        Text(
            text = tab.label,
            color = if (active) c.brassLight else c.textDim,
            fontSize = 10.5.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
        )
    }
}
