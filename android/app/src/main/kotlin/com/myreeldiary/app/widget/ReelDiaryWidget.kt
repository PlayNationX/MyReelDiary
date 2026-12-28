package com.myreeldiary.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.myreeldiary.app.MainActivity
import com.myreeldiary.app.R
import com.myreeldiary.app.data.MovieRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class WidgetStats(
    val currentStreak: Int,
    val bestStreak: Int,
    val watchedToday: Boolean,
    val monthlyCount: Int
)

private object WidgetColors {
    val brassLight = ColorProvider(Color(0xFFE8C84A))
    val textPrimary = ColorProvider(Color(0xFFF5E6D3))
    val textDim = ColorProvider(Color(0xFFB8A894))
    val inkOnBrass = ColorProvider(Color(0xFF1C1208))
}

class ReelDiaryWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val stats = withContext(Dispatchers.IO) { loadWidgetStats(context) }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        val logMovieIntent = Intent(context, MainActivity::class.java).apply {
            action = MainActivity.ACTION_OPEN_ADD_MOVIE
            putExtra(MainActivity.EXTRA_OPEN_ADD_MOVIE, true)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        provideContent {
            ReelDiaryWidgetContent(
                stats = stats,
                openAppIntent = openAppIntent,
                logMovieIntent = logMovieIntent
            )
        }
    }

    companion object {
        suspend fun updateAllWidgets(context: Context) {
            runCatching {
                ReelDiaryWidget().updateAll(context.applicationContext)
            }
        }
    }
}

@Composable
private fun ReelDiaryWidgetContent(
    stats: WidgetStats,
    openAppIntent: Intent,
    logMovieIntent: Intent
) {
    val size = LocalSize.current
    val isCompact = size.width < 200.dp

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_bg_leather))
            .clickable(actionStartActivity(openAppIntent))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        // Header row
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            Text(
                text = if (isCompact) "REEL DIARY" else "MY REEL DIARY",
                style = TextStyle(
                    color = WidgetColors.brassLight,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Box(
                modifier = GlanceModifier
                    .size(8.dp)
                    .background(
                        ImageProvider(
                            if (stats.watchedToday) R.drawable.widget_dot_safe
                            else R.drawable.widget_dot_idle
                        )
                    )
            ) {}
        }

        Spacer(modifier = GlanceModifier.height(7.dp))

        // Stats row: Streak + This Month
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            WidgetStatCard(
                value = "${if (stats.currentStreak > 0) "🔥" else "💤"} ${stats.currentStreak}",
                label = "DAY STREAK",
                subLabel = if (!isCompact) "Best ${stats.bestStreak}" else null,
                modifier = GlanceModifier.defaultWeight()
            )
            Spacer(modifier = GlanceModifier.width(8.dp))
            WidgetStatCard(
                value = "${stats.monthlyCount}",
                label = "THIS MONTH",
                subLabel = if (!isCompact) {
                    if (stats.watchedToday) "Logged today" else "Log today"
                } else null,
                modifier = GlanceModifier.defaultWeight()
            )
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        // + Log Movie brass shortcut button
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(34.dp)
                .background(ImageProvider(R.drawable.widget_btn_brass))
                .clickable(actionStartActivity(logMovieIntent)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "+ Log Movie",
                style = TextStyle(
                    color = WidgetColors.inkOnBrass,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun WidgetStatCard(
    value: String,
    label: String,
    subLabel: String?,
    modifier: GlanceModifier = GlanceModifier
) {
    Column(
        modifier = modifier
            .background(ImageProvider(R.drawable.widget_stat_bg))
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.Horizontal.CenterHorizontally
    ) {
        Text(
            text = value,
            style = TextStyle(
                color = WidgetColors.brassLight,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
        Text(
            text = label,
            style = TextStyle(
                color = WidgetColors.textDim,
                fontSize = 8.sp,
                fontWeight = FontWeight.Medium
            ),
            maxLines = 1
        )
        if (subLabel != null) {
            Text(
                text = subLabel,
                style = TextStyle(
                    color = WidgetColors.textPrimary,
                    fontSize = 8.sp
                ),
                maxLines = 1
            )
        }
    }
}

class ReelDiaryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ReelDiaryWidget()
}

private fun loadWidgetStats(context: Context): WidgetStats {
    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }
    val moviesFile = File(context.filesDir, "movies.json")
    val rawText = runCatching {
        if (moviesFile.exists()) moviesFile.readText(Charsets.UTF_8)
        else context.assets.open("movies_seed.json").bufferedReader().use { it.readText() }
    }.getOrNull()

    val movies: Map<String, MovieRecord> = if (rawText.isNullOrBlank() || rawText.trim() == "null") {
        emptyMap()
    } else {
        runCatching { json.decodeFromString<Map<String, MovieRecord>>(rawText) }.getOrDefault(emptyMap())
    }

    val watched = movies.values.filter { (it.status.ifBlank { "watched" }) == "watched" }
    val today = LocalDate.now()
    val dates = watched.mapNotNull { m ->
        m.watchDate?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    }.toSet()

    val watchedToday = today in dates
    var current = 0
    var cursor = if (watchedToday) today else today.minusDays(1)
    while (cursor in dates) {
        current++
        cursor = cursor.minusDays(1)
    }

    var best = 0
    var run = 0
    var prev: LocalDate? = null
    dates.sorted().forEach { d ->
        run = if (prev != null && ChronoUnit.DAYS.between(prev, d) == 1L) run + 1 else 1
        if (run > best) best = run
        prev = d
    }

    val monthly = watched.count { m ->
        val d = m.watchDate?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        d != null && d.year == today.year && d.month == today.month
    }

    return WidgetStats(
        currentStreak = current,
        bestStreak = best,
        watchedToday = watchedToday,
        monthlyCount = monthly
    )
}
