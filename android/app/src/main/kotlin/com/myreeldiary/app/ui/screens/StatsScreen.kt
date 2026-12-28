package com.myreeldiary.app.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.myreeldiary.app.data.AchievementInfo
import com.myreeldiary.app.data.AppTab
import com.myreeldiary.app.ui.MainViewModel
import com.myreeldiary.app.ui.components.AchievementMarqueeBanner
import com.myreeldiary.app.ui.components.FlipCounterFloat
import com.myreeldiary.app.ui.components.FlipCounterInt
import com.myreeldiary.app.ui.components.GoldenConfettiOverlay
import com.myreeldiary.app.ui.components.SectionDividerLabel
import com.myreeldiary.app.ui.components.foilShimmer
import com.myreeldiary.app.ui.theme.LocalReelColors
import kotlinx.coroutines.delay
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun StatsScreen(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    val c = LocalReelColors.current
    val ctx = LocalContext.current
    val moviesMap by viewModel.moviesMap.collectAsState()
    val challengesMap by viewModel.challengesMap.collectAsState()
    var showNewChallenge by remember { mutableStateOf(false) }
    var showEditGoal by remember { mutableStateOf(false) }
    var achFilter by remember { mutableStateOf("all") }
    var exportTick by remember { mutableStateOf(0) }
    var marqueeBadges by remember { mutableStateOf<List<AchievementInfo>>(emptyList()) }
    var confettiTrigger by remember { mutableIntStateOf(0) }

    val all = remember(moviesMap) { moviesMap.values.toList() }
    val watched = remember(all) { all.filter { (it.status.ifBlank { "watched" }) == "watched" } }
    val thisYear = LocalDate.now().year
    var annualGoal by remember(thisYear) { mutableIntStateOf(viewModel.prefs.getAnnualWatchGoal(thisYear)) }
    val watchedThisYear = remember(watched) { watched.count { it.watchDate?.startsWith(thisYear.toString()) == true } }
    val avgRating = remember(watched) {
        val rated = watched.mapNotNull { it.myRating }
        if (rated.isNotEmpty()) rated.average() else 0.0
    }
    val watchlistCount = remember(all) { all.count { it.status == "want" } }
    val monthly = remember(watched) { viewModel.computeMonthlyCount(watched) }
    val streak = remember(watched) { viewModel.computeDailyStreak(watched) }
    val achievements = remember(all, challengesMap, exportTick) { viewModel.computeAchievements(all, challengesMap) }
    val unlockedCount = remember(achievements) { achievements.count { it.unlocked } }

    LaunchedEffect(achievements) {
        val seen = viewModel.prefs.seenAchievements
        val newlyUnlocked = achievements.filter { it.unlocked && it.label !in seen }
        if (newlyUnlocked.isNotEmpty()) {
            viewModel.prefs.seenAchievements = achievements.filter { it.unlocked }.map { it.label }.toSet()
            marqueeBadges = newlyUnlocked
            confettiTrigger++
            delay(4500)
            marqueeBadges = emptyList()
        }
    }
    val filteredAchievements = remember(achievements, achFilter) {
        when (achFilter) {
            "unlocked" -> achievements.filter { it.unlocked }
            "locked" -> achievements.filter { !it.unlocked }
            else -> achievements
        }
    }

    val ratingBuckets = remember(watched) {
        val b = IntArray(11)
        watched.forEach { m ->
            val r = m.myRating?.roundToInt()?.coerceIn(1, 10)
            if (r != null) b[r]++
        }
        b
    }
    val maxBucket = (ratingBuckets.maxOrNull() ?: 1).coerceAtLeast(1)

    val topGenres = remember(watched) {
        watched.flatMap { it.genre }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.take(6)
    }
    val topDirectors = remember(watched) {
        watched.map { it.director }.filter { it.isNotBlank() }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.take(5)
    }
    val topActors = remember(watched) {
        watched.flatMap { it.cast }.map { it.name }.filter { it.isNotBlank() }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.take(5)
    }
    val perYear = remember(watched) {
        watched.mapNotNull { it.watchDate?.take(4)?.toIntOrNull() }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.key }.take(6)
    }

    Box(modifier = modifier) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Monthly + Streak Hero Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(listOf(c.velvetRed.copy(alpha = 0.55f), c.cardBottom)))
                    .border(1.dp, c.brass.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                FlipCounterInt(
                    target = monthly,
                    fontSize = 38.sp,
                    color = c.brassLight
                )
                Text(
                    text = "MOVIES WATCHED THIS MONTH",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = c.textDim
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FlipCounterInt(
                            target = streak.current,
                            prefix = if (streak.current > 0) "🔥 " else "💤 ",
                            fontSize = 20.sp,
                            fontFamily = FontFamily.SansSerif,
                            color = c.textPrimary
                        )
                        Text("Day streak", fontSize = 11.sp, color = c.textDim)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FlipCounterInt(
                            target = streak.best,
                            prefix = "🏅 ",
                            fontSize = 20.sp,
                            fontFamily = FontFamily.SansSerif,
                            color = c.textPrimary
                        )
                        Text("Best streak", fontSize = 11.sp, color = c.textDim)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    streak.weekDots.forEachIndexed { i, on ->
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(if (on) c.brassLight else c.surface)
                                .border(
                                    width = if (i == 6) 1.5.dp else 0.5.dp,
                                    color = if (i == 6) c.textPrimary else c.border,
                                    shape = CircleShape
                                )
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = when {
                        streak.watchedToday -> "You've watched today — streak is safe ✓"
                        streak.current > 0 -> "Watch something today to keep your streak!"
                        else -> "Log a movie today to start a new streak"
                    },
                    fontSize = 11.5.sp,
                    color = c.textDim
                )
            }
        }

        // 4 Stat Cards + Annual Watch Goal Ring
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StatCardFlip(watched.size, "Movies Watched", Modifier.weight(1f)) { viewModel.selectTab(AppTab.WATCHED) }
                    StatCardFlipFloat(avgRating, "Avg. Your Rating", Modifier.weight(1f)) {}
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StatCardFlip(watchedThisYear, "Watched in $thisYear", Modifier.weight(1f)) { viewModel.selectTab(AppTab.WATCHED) }
                    StatCardFlip(watchlistCount, "On Watchlist", Modifier.weight(1f)) { viewModel.selectTab(AppTab.WANT) }
                }

                // #2 Annual Watch Goal Ring
                val today = LocalDate.now()
                val daysInYear = today.lengthOfYear()
                val dayOfYear = today.dayOfYear.coerceIn(1, daysInYear)
                val daysLeft = (daysInYear - dayOfYear).coerceAtLeast(0)
                val expected = (annualGoal * dayOfYear.toDouble()) / daysInYear.toDouble()
                val diff = (watchedThisYear - expected).roundToInt()
                val remaining = (annualGoal - watchedThisYear).coerceAtLeast(0)
                val pct = (watchedThisYear.toFloat() / annualGoal.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                val paceMsg = when {
                    remaining == 0 -> "Goal complete! +${watchedThisYear - annualGoal} bonus film${if (watchedThisYear - annualGoal == 1) "" else "s"}"
                    diff > 0 -> "$diff movie${if (diff == 1) "" else "s"} ahead of schedule"
                    diff == 0 -> "Right on schedule!"
                    else -> "${abs(diff)} movie${if (abs(diff) == 1) "" else "s"} behind pace"
                }
                val paceSub = when {
                    remaining == 0 -> "You hit $annualGoal films in $thisYear"
                    daysLeft > 0 -> {
                        val every = (daysLeft.toDouble() / remaining.toDouble()).roundToInt().coerceAtLeast(1)
                        "Watch 1 every $every day${if (every == 1) "" else "s"} ($remaining left)"
                    }
                    else -> "$remaining left in $thisYear"
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(listOf(c.cardTop, c.cardBottom)))
                        .border(1.dp, c.border, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(modifier = Modifier.size(88.dp), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = 8.dp.toPx()
                            drawArc(
                                color = c.border.copy(alpha = 0.5f),
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                            drawArc(
                                brush = Brush.sweepGradient(listOf(c.brass, c.brassLight, c.brassDark, c.brass)),
                                startAngle = -90f,
                                sweepAngle = 360f * pct,
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            FlipCounterInt(target = watchedThisYear, fontSize = 18.sp, color = c.brassLight)
                            Text("of $annualGoal", fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = c.textDim)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "$thisYear WATCH GOAL · ${(pct * 100).roundToInt()}%",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            letterSpacing = 0.8.sp,
                            color = c.brass
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(paceMsg, color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(paceSub, color = c.textDim, fontSize = 11.sp)
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(c.brass.copy(alpha = 0.16f))
                                .border(1.dp, c.brass.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                                .clickable { showEditGoal = true }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("Edit Goal", color = c.brassLight, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Challenges
        item {
            SectionDividerLabel("Challenges")
            if (challengesMap.isEmpty()) {
                Text("No active challenges yet.", color = c.textDim, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp))
            } else {
                challengesMap.entries.forEach { (id, ch) ->
                    val count = watched.count { m ->
                        if (m.watchDate != null && ch.startDate.isNotBlank() && m.watchDate < ch.startDate) return@count false
                        when (ch.type) {
                            "genre" -> m.genre.any { it.equals(ch.value, ignoreCase = true) }
                            "tag" -> m.tags.any { it.equals(ch.value, ignoreCase = true) }
                            "decade" -> m.year != null && "${(m.year / 10) * 10}s" == ch.value
                            else -> false
                        }
                    }
                    val pct = (count.toFloat() / ch.target.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.cardTop)
                            .border(1.dp, c.border, RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                (if (count >= ch.target) "🏆 " else "") + ch.label,
                                color = c.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "remove",
                                color = c.danger,
                                fontSize = 11.sp,
                                modifier = Modifier.clickable { viewModel.deleteChallenge(id) }
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(c.bgBottom)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(pct)
                                    .fillMaxHeight()
                                    .background(Brush.horizontalGradient(listOf(c.brassDark, c.brassLight)))
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("$count/${ch.target} · ${ch.value}", color = c.textDim, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }
            OutlinedButton(
                onClick = { showNewChallenge = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Add, null, tint = c.brassLight, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("New Challenge", color = c.brassLight)
            }
        }

        // Achievements
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    SectionDividerLabel("Achievements")
                }
                Text(
                    "$unlockedCount / ${achievements.size} unlocked",
                    color = c.brassLight,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(
                    "all" to "All (${achievements.size})",
                    "unlocked" to "Unlocked ($unlockedCount)",
                    "locked" to "Locked (${achievements.size - unlockedCount})"
                ).forEach { (key, label) ->
                    val selected = achFilter == key
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) c.brass else c.cardTop)
                            .border(1.dp, if (selected) c.brassLight else c.border, RoundedCornerShape(999.dp))
                            .clickable { achFilter = key }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            label,
                            color = if (selected) c.inkOnBrass else c.textDim,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                filteredAchievements.chunked(3).forEach { rowItems ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        rowItems.forEach { a ->
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (a.unlocked) c.brassDark.copy(alpha = 0.25f) else c.cardTop)
                                    .border(1.dp, if (a.unlocked) c.brass else c.border, RoundedCornerShape(12.dp))
                                    .foilShimmer(a.unlocked)
                                    .padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(a.icon, fontSize = 22.sp)
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    a.label,
                                    color = if (a.unlocked) c.brassLight else c.textDim,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${a.current}/${a.target}",
                                    color = c.textDim,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.5.sp
                                )
                            }
                        }
                        repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }

        // Rating distribution
        item {
            SectionDividerLabel("Your Rating Distribution")
            for (r in 10 downTo 1) {
                BarRow(
                    label = "$r / 10",
                    count = ratingBuckets[r],
                    maxCount = maxBucket,
                    onClick = { viewModel.filterByWholeRating(r) }
                )
            }
        }

        // Top Genres
        item {
            SectionDividerLabel("Top Genres")
            val max = topGenres.firstOrNull()?.value ?: 1
            if (topGenres.isEmpty()) Text("No genres logged yet.", color = c.textDim, fontSize = 13.sp)
            else topGenres.forEach { BarRow(it.key, it.value, max) }
        }

        // Top Directors
        item {
            SectionDividerLabel("Top Directors")
            val max = topDirectors.firstOrNull()?.value ?: 1
            if (topDirectors.isEmpty()) Text("No directors logged yet.", color = c.textDim, fontSize = 13.sp)
            else topDirectors.forEach { BarRow(it.key, it.value, max) }
        }

        // Top Actors
        item {
            SectionDividerLabel("Top Actors")
            val max = topActors.firstOrNull()?.value ?: 1
            if (topActors.isEmpty()) Text("Add movies via search to populate cast data.", color = c.textDim, fontSize = 13.sp)
            else topActors.forEach { BarRow(it.key, it.value, max) }
        }

        // Movies per year
        item {
            SectionDividerLabel("Movies per Year")
            val max = perYear.maxOfOrNull { it.value } ?: 1
            if (perYear.isEmpty()) Text("No watch dates logged yet.", color = c.textDim, fontSize = 13.sp)
            else perYear.forEach { BarRow(it.key.toString(), it.value, max) }
        }

        // Data actions
        item {
            SectionDividerLabel("Your Data")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val file = viewModel.exportCsvFile()
                        exportTick++
                        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/csv"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        ctx.startActivity(Intent.createChooser(share, "Export MyReelDiary CSV"))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.FileUpload, null, tint = c.brassLight, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Export Ledger as CSV", color = c.textPrimary)
                }
                OutlinedButton(
                    onClick = { viewModel.importFromFirebase() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CloudDownload, null, tint = c.brassLight, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Import Latest from Firebase RTDB", color = c.textPrimary)
                }
            }
            Spacer(Modifier.height(100.dp))
        }
    }

    // #19 Golden confetti burst & slide-in achievement marquee banner
    GoldenConfettiOverlay(trigger = confettiTrigger)
    AnimatedVisibility(
        visible = marqueeBadges.isNotEmpty(),
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp, start = 16.dp, end = 16.dp)
    ) {
        AchievementMarqueeBanner(
            newlyUnlocked = marqueeBadges,
            onDismiss = { marqueeBadges = emptyList() }
        )
    }
    }

    if (showEditGoal) {
        var goalText by remember { mutableStateOf(annualGoal.toString()) }
        AlertDialog(
            onDismissRequest = { showEditGoal = false },
            containerColor = c.cardTop,
            title = { Text("$thisYear Watch Goal", color = c.brassLight, fontFamily = FontFamily.Serif) },
            text = {
                OutlinedTextField(
                    value = goalText,
                    onValueChange = { goalText = it.filter(Char::isDigit) },
                    label = { Text("Target movies") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = goalText.toIntOrNull()?.coerceIn(1, 2000)
                        if (parsed != null) {
                            annualGoal = parsed
                            viewModel.prefs.setAnnualWatchGoal(thisYear, parsed)
                        }
                        showEditGoal = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.brass, contentColor = c.inkOnBrass)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditGoal = false }) { Text("Cancel", color = c.textDim) }
            }
        )
    }

    if (showNewChallenge) {
        var label by remember { mutableStateOf("") }
        var value by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("genre") }
        var target by remember { mutableStateOf("5") }
        AlertDialog(
            onDismissRequest = { showNewChallenge = false },
            containerColor = c.cardTop,
            title = { Text("New Challenge", color = c.brassLight, fontFamily = FontFamily.Serif) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Challenge name") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("genre", "tag", "decade").forEach { t ->
                            val sel = type == t
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) c.brass else c.surface)
                                    .clickable { type = t }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(t.replaceFirstChar { it.uppercase() }, color = if (sel) c.inkOnBrass else c.textDim, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    OutlinedTextField(value = value, onValueChange = { value = it }, label = { Text("Value (e.g. Thriller or 1990s)") }, singleLine = true)
                    OutlinedTextField(value = target, onValueChange = { target = it.filter { ch -> ch.isDigit() } }, label = { Text("Target count") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (label.isNotBlank() && value.isNotBlank()) {
                            viewModel.addChallenge(label, type, value, target.toIntOrNull() ?: 5)
                            showNewChallenge = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.brass, contentColor = c.inkOnBrass)
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewChallenge = false }) { Text("Cancel", color = c.textDim) }
            }
        )
    }
}

@Composable
private fun StatCardFlip(value: Int, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalReelColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(c.cardTop, c.cardBottom)))
            .border(1.dp, c.border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FlipCounterInt(target = value, fontSize = 28.sp, color = c.brassLight)
        Spacer(Modifier.height(2.dp))
        Text(label.uppercase(), fontSize = 10.sp, color = c.textDim, letterSpacing = 0.5.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun StatCardFlipFloat(value: Double, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalReelColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(c.cardTop, c.cardBottom)))
            .border(1.dp, c.border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FlipCounterFloat(target = value, decimals = 1, fontSize = 28.sp, color = c.brassLight)
        Spacer(Modifier.height(2.dp))
        Text(label.uppercase(), fontSize = 10.sp, color = c.textDim, letterSpacing = 0.5.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun BarRow(label: String, count: Int, maxCount: Int, onClick: (() -> Unit)? = null) {
    val c = LocalReelColors.current
    val pct = (count.toFloat() / maxCount.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = c.textDim,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(96.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(c.bgBottom)
                .border(0.75.dp, c.border, RoundedCornerShape(5.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(pct)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(5.dp))
                    .background(Brush.horizontalGradient(listOf(c.brassDark, c.brass, c.brassLight)))
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = count.toString(),
            color = c.textDim,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.5.sp,
            modifier = Modifier.width(28.dp),
            textAlign = TextAlign.End
        )
    }
}
