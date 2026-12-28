package com.myreeldiary.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.myreeldiary.app.data.CastMember
import com.myreeldiary.app.data.MovieItem
import com.myreeldiary.app.data.MovieRecord
import com.myreeldiary.app.data.StreamingProvider
import com.myreeldiary.app.ui.MainViewModel
import com.myreeldiary.app.ui.components.HalfStarRatingPicker
import com.myreeldiary.app.ui.components.SmallMetaTag
import com.myreeldiary.app.ui.components.TicketStubShareHelper
import com.myreeldiary.app.ui.components.rememberPosterDominantColor
import com.myreeldiary.app.ui.theme.LocalReelColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditMovieSheet(
    viewModel: MainViewModel,
    editingItem: MovieItem?,
    onDismiss: () -> Unit,
    serialNumber: String = "#0001"
) {
    val c = LocalReelColors.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val existing = editingItem?.record
    var title by remember(editingItem) { mutableStateOf(existing?.title.orEmpty()) }
    var yearStr by remember(editingItem) { mutableStateOf(existing?.year?.toString().orEmpty()) }
    var director by remember(editingItem) { mutableStateOf(existing?.director.orEmpty()) }
    var genreStr by remember(editingItem) { mutableStateOf(existing?.genre?.joinToString(", ").orEmpty()) }
    var poster by remember(editingItem) { mutableStateOf(existing?.poster.orEmpty()) }
    var backdrop by remember(editingItem) { mutableStateOf(existing?.backdrop) }
    var tagsStr by remember(editingItem) { mutableStateOf(existing?.tags?.joinToString(", ").orEmpty()) }
    var notes by remember(editingItem) { mutableStateOf(existing?.notes.orEmpty()) }
    var watchedOn by remember(editingItem) { mutableStateOf(existing?.watchedOn.orEmpty()) }
    var watchDate by remember(editingItem) {
        mutableStateOf(existing?.watchDate ?: LocalDate.now().toString())
    }
    var status by remember(editingItem) { mutableStateOf(existing?.status?.ifBlank { "watched" } ?: "watched") }
    var myRating by remember(editingItem) { mutableDoubleStateOf(existing?.myRating ?: 7.0) }
    var favorite by remember(editingItem) { mutableStateOf(existing?.favorite ?: false) }

    var imdbID by remember(editingItem) { mutableStateOf(existing?.imdbID) }
    var imdbRating by remember(editingItem) { mutableStateOf(existing?.imdbRating) }
    var rtRating by remember(editingItem) { mutableStateOf(existing?.rtRating) }
    var mcRating by remember(editingItem) { mutableStateOf(existing?.metacriticRating) }
    var runtime by remember(editingItem) { mutableStateOf(existing?.runtime) }
    var language by remember(editingItem) { mutableStateOf(existing?.language) }
    var country by remember(editingItem) { mutableStateOf(existing?.country) }
    var industry by remember(editingItem) { mutableStateOf(existing?.industry) }
    var trailerKey by remember(editingItem) { mutableStateOf(existing?.trailerKey) }
    var tmdbId by remember(editingItem) { mutableStateOf(existing?.tmdbId) }
    var cast by remember(editingItem) { mutableStateOf<List<CastMember>>(existing?.cast.orEmpty()) }
    var providers by remember(editingItem) { mutableStateOf<List<StreamingProvider>>(existing?.providers.orEmpty()) }
    var posterOptions by remember(editingItem) { mutableStateOf<List<String>>(emptyList()) }

    var skipAutoSearch by remember(editingItem) { mutableStateOf(editingItem != null) }
    var fetchingDetails by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var duplicateWarning by remember { mutableStateOf<MovieItem?>(null) }

    val tmdbResults by viewModel.tmdbResults.collectAsState()
    val tmdbSearching by viewModel.tmdbSearching.collectAsState()
    val recommendations by viewModel.tmdbRecommendations.collectAsState()
    val actorTitle by viewModel.actorSheetTitle.collectAsState()
    val actorMovies by viewModel.actorMovies.collectAsState()

    fun applyTmdbId(id: Int) {
        scope.launch {
            fetchingDetails = true
            viewModel.clearTmdbResults()
            val d = viewModel.fetchTmdbDetails(id)
            if (d != null) {
                skipAutoSearch = true
                title = d.title
                yearStr = d.year?.toString().orEmpty()
                director = d.director
                genreStr = d.genres.joinToString(", ")
                poster = d.posterUrl
                backdrop = d.backdropUrl
                runtime = d.runtime
                language = d.language
                country = d.country
                industry = d.industry
                trailerKey = d.trailerKey
                imdbID = d.imdbId
                imdbRating = d.imdbRating
                rtRating = d.rtRating
                mcRating = d.metacriticRating
                tmdbId = d.tmdbId
                cast = d.cast
                providers = d.providers
                posterOptions = d.posterOptions
            }
            fetchingDetails = false
        }
    }

    LaunchedEffect(title) {
        if (skipAutoSearch) {
            skipAutoSearch = false
            return@LaunchedEffect
        }
        val q = title.trim()
        if (q.length < 3) {
            viewModel.clearTmdbResults()
            return@LaunchedEffect
        }
        delay(380)
        viewModel.searchTmdb(q)
    }

    val tfColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = c.brass,
        unfocusedBorderColor = c.border,
        focusedTextColor = c.textPrimary,
        unfocusedTextColor = c.textPrimary,
        focusedLabelColor = c.brassLight,
        unfocusedLabelColor = c.textDim,
        cursorColor = c.brass,
        focusedContainerColor = c.bgBottom,
        unfocusedContainerColor = c.bgBottom
    )

    fun doSave() {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) {
            viewModel.toast("Enter a movie title")
            return
        }
        val record = MovieRecord(
            title = cleanTitle,
            year = yearStr.toIntOrNull(),
            director = director.trim(),
            genre = genreStr.split(",").map { it.trim() }.filter { it.isNotEmpty() },
            tags = tagsStr.split(",").map { it.trim() }.filter { it.isNotEmpty() },
            poster = poster.trim(),
            backdrop = backdrop,
            status = status,
            myRating = if (status == "watched") myRating else null,
            watchDate = if (status == "watched") watchDate.trim().ifBlank { null } else null,
            watchedOn = if (status == "watched") watchedOn.trim().ifBlank { null } else null,
            notes = notes.trim(),
            favorite = favorite,
            imdbID = imdbID,
            imdbRating = imdbRating,
            rtRating = rtRating,
            metacriticRating = mcRating,
            runtime = runtime,
            language = language,
            country = country,
            industry = industry,
            trailerKey = trailerKey,
            tmdbId = tmdbId,
            cast = cast,
            providers = providers
        )
        viewModel.saveMovie(editingItem?.id, record)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.cardTop,
        contentColor = c.textPrimary,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 10.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(c.brass)
            )
        }
    ) {
        val headerGlow = rememberPosterDominantColor(poster, c.brass)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0f to headerGlow.copy(alpha = if (c.isLight) 0.16f else 0.28f),
                        0.28f to Color.Transparent
                    )
                )
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!backdrop.isNullOrBlank() || poster.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, c.border, RoundedCornerShape(14.dp))
                ) {
                    if (!backdrop.isNullOrBlank()) {
                        AsyncImage(
                            model = backdrop,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Brush.linearGradient(listOf(headerGlow.copy(alpha = 0.45f), c.cardBottom)))
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    1f to c.cardTop.copy(alpha = 0.92f)
                                )
                            )
                    )
                    if (poster.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(10.dp),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AsyncImage(
                                model = poster,
                                contentDescription = title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .width(56.dp)
                                    .aspectRatio(2f / 3f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(1.dp, c.brassLight.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                            )
                            Column(modifier = Modifier.padding(bottom = 4.dp)) {
                                if (editingItem != null) {
                                    Text(
                                        "STUB $serialNumber",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 9.sp,
                                        letterSpacing = 1.sp,
                                        color = c.brassLight
                                    )
                                }
                                Text(
                                    text = title.ifBlank { "New Movie" },
                                    color = c.textPrimary,
                                    fontFamily = FontFamily.Serif,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editingItem == null) "Add Movie" else "Edit Movie",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    color = c.brassLight
                )
                if (fetchingDetails) {
                    CircularProgressIndicator(color = c.brass, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                }
            }

            // Title + TMDb search
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title (type to search TMDb)") },
                singleLine = true,
                colors = tfColors,
                modifier = Modifier.fillMaxWidth()
            )

            if (tmdbSearching) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(color = c.brass, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text("Searching TMDb…", color = c.textDim, fontSize = 12.sp)
                }
            }

            if (tmdbResults.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.bgBottom)
                        .border(1.dp, c.border, RoundedCornerShape(12.dp))
                ) {
                    tmdbResults.take(8).forEach { r ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { applyTmdbId(r.id) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 36.dp, height = 52.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(c.surface),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!r.posterUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = r.posterUrl,
                                        contentDescription = r.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Text("?", color = c.textDim)
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(r.title, color = c.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(r.year.ifBlank { "Unknown year" }, color = c.textDim, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
            }

            // Status picker
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("watched" to "Watched", "watching" to "Watching", "want" to "Want").forEach { (key, lbl) ->
                    val sel = status == key
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (sel) Brush.verticalGradient(listOf(c.brass, c.brassDark)) else Brush.verticalGradient(listOf(c.surface, c.cardBottom)))
                            .border(1.dp, if (sel) c.brassLight else c.border, RoundedCornerShape(12.dp))
                            .clickable { status = key }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = lbl,
                            color = if (sel) c.inkOnBrass else c.textDim,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.SemiBold,
                            fontSize = 12.5.sp
                        )
                    }
                }
            }

            // Half-star rating picker
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.bgBottom.copy(alpha = 0.7f))
                    .border(1.dp, c.border, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (status == "watched") "YOUR RATING" else "RATE IT (AUTO-MARKS WATCHED)",
                    color = c.textDim,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp
                )
                Spacer(Modifier.height(6.dp))
                HalfStarRatingPicker(
                    rating = myRating,
                    onRatingChange = {
                        myRating = it
                        if (status != "watched") status = "watched"
                    }
                )
                if (!imdbRating.isNullOrBlank() || !rtRating.isNullOrBlank() || !mcRating.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!imdbRating.isNullOrBlank()) {
                            SmallMetaTag("IMDb $imdbRating/10", c.imdbGold.copy(alpha = 0.2f), c.imdbGold, c.imdbGold)
                        }
                        if (!rtRating.isNullOrBlank()) {
                            SmallMetaTag("🍅 $rtRating", c.surface, c.border, c.textPrimary)
                        }
                        if (!mcRating.isNullOrBlank()) {
                            SmallMetaTag("MC $mcRating", c.surface, c.border, c.textPrimary)
                        }
                    }
                }
            }

            // Favorite toggle + industry badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (favorite) c.brassDark.copy(alpha = 0.35f) else c.surface)
                        .border(1.dp, if (favorite) c.brassLight else c.border, RoundedCornerShape(12.dp))
                        .clickable { favorite = !favorite }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        if (favorite) Icons.Default.Star else Icons.Outlined.StarOutline,
                        contentDescription = null,
                        tint = if (favorite) c.brassLight else c.textDim,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        if (favorite) "Favorite" else "Mark Favorite",
                        color = if (favorite) c.brassLight else c.textDim,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                }
                if (!industry.isNullOrBlank()) {
                    SmallMetaTag(industry!!, c.brassDark.copy(alpha = 0.35f), c.brass, c.brassLight)
                }
            }

            // Runtime / language / country + links
            val infoBits = listOfNotNull(
                runtime?.let { "$it min" },
                language?.takeIf { it.isNotBlank() },
                country?.takeIf { it.isNotBlank() }
            )
            if (infoBits.isNotEmpty() || !trailerKey.isNullOrBlank() || !imdbID.isNullOrBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    infoBits.forEach { SmallMetaTag(it, c.surface, c.border, c.textDim) }
                    if (!trailerKey.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(c.velvetRed)
                                .clickable {
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$trailerKey")))
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Text("Trailer", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (!imdbID.isNullOrBlank()) {
                        Text(
                            text = "IMDb ↗",
                            color = Color.Black,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(c.imdbGold)
                                .clickable {
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.imdb.com/title/$imdbID/")))
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Streaming providers (India)
            if (providers.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    providers.forEach { p ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(c.surface)
                                .border(1.dp, c.border, RoundedCornerShape(10.dp))
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (!p.logo.isNullOrBlank()) {
                                AsyncImage(
                                    model = p.logo,
                                    contentDescription = p.name,
                                    modifier = Modifier.size(18.dp).clip(RoundedCornerShape(4.dp))
                                )
                            }
                            Text("${p.name} (${p.type})", color = c.textPrimary, fontSize = 11.sp)
                        }
                    }
                }
            }

            // Cast carousel
            if (cast.isNotEmpty()) {
                Text("CAST", color = c.textDim, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    cast.forEach { member ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(64.dp)
                                .clickable(enabled = member.id != null) {
                                    member.id?.let { viewModel.openActorFilmography(it, member.name) }
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(c.surface)
                                    .border(1.dp, c.border, RoundedCornerShape(16.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!member.profile.isNullOrBlank()) {
                                    AsyncImage(
                                        model = member.profile,
                                        contentDescription = member.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Text(member.name.firstOrNull()?.toString() ?: "?", color = c.textDim)
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                member.name,
                                color = c.textDim,
                                fontSize = 10.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Alternate poster picker
            if (posterOptions.size > 1) {
                Text("CHOOSE POSTER", color = c.textDim, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    posterOptions.forEach { url ->
                        AsyncImage(
                            model = url,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(56.dp)
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(8.dp))
                                .border(
                                    width = if (url == poster) 2.dp else 1.dp,
                                    color = if (url == poster) c.brassLight else c.border,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { poster = url }
                        )
                    }
                }
            }

            // Recommendations
            if (recommendations.isNotEmpty()) {
                Text("YOU MIGHT ALSO LIKE", color = c.textDim, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    recommendations.forEach { rec ->
                        Column(
                            modifier = Modifier
                                .width(72.dp)
                                .clickable { applyTmdbId(rec.id) }
                        ) {
                            AsyncImage(
                                model = rec.posterUrl,
                                contentDescription = rec.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(2f / 3f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(1.dp, c.border, RoundedCornerShape(8.dp))
                            )
                            Text(
                                rec.title,
                                color = c.textDim,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 3.dp)
                            )
                        }
                    }
                }
            }

            // Editable fields
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = yearStr,
                    onValueChange = { yearStr = it.filter { ch -> ch.isDigit() }.take(4) },
                    label = { Text("Year") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = tfColors,
                    modifier = Modifier.weight(0.35f)
                )
                OutlinedTextField(
                    value = director,
                    onValueChange = { director = it },
                    label = { Text("Director") },
                    singleLine = true,
                    colors = tfColors,
                    modifier = Modifier.weight(0.65f)
                )
            }

            OutlinedTextField(
                value = genreStr,
                onValueChange = { genreStr = it },
                label = { Text("Genre (comma separated)") },
                singleLine = true,
                colors = tfColors,
                modifier = Modifier.fillMaxWidth()
            )

            if (status == "watched") {
                OutlinedTextField(
                    value = watchDate,
                    onValueChange = { watchDate = it },
                    label = { Text("Watch Date (YYYY-MM-DD)") },
                    singleLine = true,
                    colors = tfColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = watchedOn,
                    onValueChange = { watchedOn = it },
                    label = { Text("Watched On (Netflix, Theater, TV…)") },
                    singleLine = true,
                    colors = tfColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = tagsStr,
                onValueChange = { tagsStr = it },
                label = { Text("Tags / Collections (comma separated)") },
                singleLine = true,
                colors = tfColors,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes / Review") },
                minLines = 2,
                colors = tfColors,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = poster,
                onValueChange = { poster = it },
                label = { Text("Poster URL") },
                singleLine = true,
                colors = tfColors,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(4.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (editingItem != null) {
                    OutlinedButton(
                        onClick = { confirmDelete = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = c.danger),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Delete", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                runCatching {
                                    TicketStubShareHelper.shareMovieTicket(ctx, editingItem, serialNumber)
                                }.onFailure {
                                    viewModel.toast("Could not create ticket image")
                                }
                            }
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = c.brassLight),
                        modifier = Modifier.weight(1.25f)
                    ) {
                        Text("Share Ticket", maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = onDismiss,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = c.textDim),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel", maxLines = 1)
                }
            }

            Button(
                onClick = {
                    if (editingItem == null) {
                        val dup = viewModel.findDuplicate(title, yearStr.toIntOrNull(), null)
                        if (dup != null) {
                            duplicateWarning = dup
                            return@Button
                        }
                    }
                    doSave()
                },
                colors = ButtonDefaults.buttonColors(containerColor = c.brass, contentColor = c.inkOnBrass),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text("Save to Ledger", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }

    if (confirmDelete && editingItem != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = c.cardTop,
            title = { Text("Delete Movie", color = c.brassLight, fontFamily = FontFamily.Serif) },
            text = { Text("Delete \"${editingItem.record.title}\" from your ledger?", color = c.textPrimary) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.deleteMovie(editingItem)
                }) { Text("Delete", color = c.danger, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = c.textDim) }
            }
        )
    }

    if (duplicateWarning != null) {
        val dup = duplicateWarning!!
        AlertDialog(
            onDismissRequest = { duplicateWarning = null },
            containerColor = c.cardTop,
            title = { Text("Possible Duplicate", color = c.brassLight, fontFamily = FontFamily.Serif) },
            text = {
                Text(
                    "Looks similar to \"${dup.record.title}\"${dup.record.year?.let { " ($it)" } ?: ""}. Add it anyway?",
                    color = c.textPrimary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    duplicateWarning = null
                    doSave()
                }) { Text("Add Anyway", color = c.brassLight, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { duplicateWarning = null }) { Text("Cancel", color = c.textDim) }
            }
        )
    }

    if (actorTitle != null) {
        AlertDialog(
            onDismissRequest = { viewModel.closeActorSheet() },
            containerColor = c.cardTop,
            title = { Text(actorTitle!!, color = c.brassLight, fontFamily = FontFamily.Serif) },
            text = {
                Column(
                    modifier = Modifier.height(320.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (actorMovies.isEmpty()) {
                        Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = c.brass, modifier = Modifier.size(24.dp))
                        }
                    } else {
                        actorMovies.forEach { m ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(c.bgBottom)
                                    .clickable {
                                        viewModel.closeActorSheet()
                                        applyTmdbId(m.id)
                                    }
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier.size(width = 34.dp, height = 50.dp).clip(RoundedCornerShape(4.dp)).background(c.surface)
                                ) {
                                    if (!m.posterUrl.isNullOrBlank()) {
                                        AsyncImage(model = m.posterUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(m.title, color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(m.year, color = c.textDim, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.closeActorSheet() }) { Text("Close", color = c.brassLight) }
            }
        )
    }
}
