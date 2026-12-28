package com.myreeldiary.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.myreeldiary.app.data.MovieItem
import com.myreeldiary.app.data.RatingDisplayMode
import com.myreeldiary.app.data.SyncStatusType
import com.myreeldiary.app.ui.theme.LocalReelColors
import com.myreeldiary.app.ui.theme.ratingAccentColor
import kotlin.math.roundToInt

@Composable
fun SyncStatusDot(type: SyncStatusType) {
    val c = LocalReelColors.current
    val color = when (type) {
        SyncStatusType.SYNCED -> c.cinemaGreen
        SyncStatusType.READ_ONLY -> c.brass
        SyncStatusType.CONNECTING -> c.textDim
        SyncStatusType.OFFLINE, SyncStatusType.ERROR -> c.danger
    }
    Box(
        modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
fun MovieTicketStubCard(
    item: MovieItem,
    ratingDisplay: RatingDisplayMode,
    onClick: () -> Unit,
    onSwipeDelete: () -> Unit,
    modifier: Modifier = Modifier,
    serialNumber: String = "",
    posterModifier: Modifier = Modifier
) {
    val c = LocalReelColors.current
    val m = item.record
    val ambientGlow = rememberPosterDominantColor(m.poster, c.brass)
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onSwipeDelete()
                false // Undo snackbar handles actual removal cleanly
            } else false
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 2.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.danger)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.White, modifier = Modifier.size(18.dp))
                    Text("DELETE", color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        },
        modifier = modifier
    ) {
        val showStubTear = m.status == "watched" && m.myRating != null
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(c.cardTop, c.cardBottom)))
                .background(
                    Brush.horizontalGradient(
                        0f to ambientGlow.copy(alpha = if (c.isLight) 0.14f else 0.24f),
                        0.55f to Color.Transparent
                    )
                )
                .border(1.dp, if (m.favorite) c.brass else c.border, RoundedCornerShape(14.dp))
                .drawWithContent {
                    drawContent()
                    if (showStubTear) {
                        val tearX = size.width - 82.dp.toPx()
                        val notchR = 6.dp.toPx()
                        drawLine(
                            color = c.brass.copy(alpha = 0.42f),
                            start = Offset(tearX, notchR + 4.dp.toPx()),
                            end = Offset(tearX, size.height - notchR - 4.dp.toPx()),
                            strokeWidth = 1.4.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 7f), 0f)
                        )
                        drawCircle(color = c.bgBottom, radius = notchR, center = Offset(tearX, 0f))
                        drawCircle(color = c.bgBottom, radius = notchR, center = Offset(tearX, size.height))
                    }
                }
                .clickable(onClick = onClick)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Poster thumbnail
                Box(
                    modifier = posterModifier
                        .width(70.dp)
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.surface)
                        .border(1.dp, c.border, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (m.poster.isNotBlank()) {
                        AsyncImage(
                            model = m.poster,
                            contentDescription = m.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = m.title.firstOrNull()?.uppercase() ?: "?",
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                            color = c.textDim
                        )
                    }
                    if (m.favorite) {
                        Icon(
                            Icons.Default.Star,
                            contentDescription = "Favorite",
                            tint = c.brassLight,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(15.dp)
                                .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                                .padding(1.dp)
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                // Body
                Column(modifier = Modifier.weight(1f)) {
                    if (m.status == "watching" || m.status == "want") {
                        val isWatching = m.status == "watching"
                        Box(
                            modifier = Modifier
                                .padding(bottom = 4.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (isWatching) c.cinemaGreen else c.surface)
                                .border(1.dp, if (isWatching) c.cinemaGreen else c.border, RoundedCornerShape(20.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (isWatching) "WATCHING" else "WANT",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                                color = if (isWatching) Color(0xFFD4E8D8) else c.textDim
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (m.status == "watched") {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = c.cinemaGreen,
                                    modifier = Modifier.size(14.dp).padding(end = 2.dp)
                                )
                            }
                            Text(
                                text = m.title,
                                color = c.textPrimary,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (m.year != null) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = m.year.toString(),
                                color = c.textDim,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Spacer(Modifier.height(5.dp))

                    // Chips row
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!m.industry.isNullOrBlank()) {
                            SmallMetaTag(m.industry, bg = c.brassDark.copy(alpha = 0.35f), border = c.brass.copy(alpha = 0.6f), textColor = c.brassLight)
                        }
                        m.genre.take(2).forEach { g ->
                            SmallMetaTag(g, bg = c.surface, border = c.border, textColor = c.textDim)
                        }
                        m.tags.take(1).forEach { t ->
                            SmallMetaTag("#$t", bg = c.velvetRed, border = c.velvetRedBorder, textColor = c.velvetText)
                        }
                    }

                    if (m.director.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = m.director,
                            color = c.textDim,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (m.notes.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "“${m.notes}”",
                            color = c.textDim.copy(alpha = 0.85f),
                            fontSize = 11.5.sp,
                            fontStyle = FontStyle.Italic,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (serialNumber.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        val datePart = m.watchDate?.take(10)?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""
                        Text(
                            text = "STUB $serialNumber$datePart",
                            color = c.brass.copy(alpha = 0.72f),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 8.5.sp,
                            letterSpacing = 0.8.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Ticket rating stub on right
                if (showStubTear && m.myRating != null) {
                    Spacer(Modifier.width(18.dp))
                    TicketRatingBadge(
                        rating = m.myRating,
                        imdbRating = m.imdbRating,
                        mode = ratingDisplay
                    )
                }
            }
        }
    }
}

@Composable
fun SmallMetaTag(text: String, bg: Color, border: Color, textColor: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .border(0.75.dp, border, RoundedCornerShape(20.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun TicketRatingBadge(
    rating: Double,
    imdbRating: String?,
    mode: RatingDisplayMode
) {
    val c = LocalReelColors.current
    Column(
        modifier = Modifier
            .width(62.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.verticalGradient(listOf(c.brass, c.brassDark)))
            .border(1.dp, c.brassLight.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (mode == RatingDisplayMode.BARS) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(1.5.dp),
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.height(22.dp)
            ) {
                val filled = rating.roundToInt()
                for (i in 1..10) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .fillMaxHeight((0.3f + 0.07f * i).coerceAtMost(1f))
                            .clip(RoundedCornerShape(1.dp))
                            .background(if (i <= filled) c.inkOnBrass else c.inkOnBrass.copy(alpha = 0.25f))
                    )
                }
            }
        } else {
            Text(
                text = "%.1f".format(rating),
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 20.sp,
                color = c.inkOnBrass
            )
            Text(
                text = "/ 10",
                fontFamily = FontFamily.Monospace,
                fontSize = 8.5.sp,
                color = c.inkOnBrass.copy(alpha = 0.7f)
            )
        }
        if (!imdbRating.isNullOrBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = "IMDb $imdbRating",
                fontFamily = FontFamily.Monospace,
                fontSize = 7.5.sp,
                fontWeight = FontWeight.Bold,
                color = c.inkOnBrass.copy(alpha = 0.88f),
                maxLines = 1
            )
        }
    }
}

@Composable
fun MoviePosterGridCard(item: MovieItem, onClick: () -> Unit) {
    val c = LocalReelColors.current
    val m = item.record
    Box(
        modifier = Modifier
            .aspectRatio(2f / 3f)
            .clip(RoundedCornerShape(12.dp))
            .background(c.surface)
            .border(1.dp, if (m.favorite) c.brass else c.border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        if (m.poster.isNotBlank()) {
            AsyncImage(
                model = m.poster,
                contentDescription = m.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = m.title.firstOrNull()?.uppercase() ?: "?",
                fontFamily = FontFamily.Serif,
                fontSize = 28.sp,
                color = c.textDim,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // Bottom title gradient
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                .padding(6.dp)
        ) {
            Text(
                text = m.title,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (m.favorite) {
            Text(
                text = "★",
                color = c.brassLight,
                fontSize = 14.sp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(5.dp)
            )
        }

        if (m.status == "watched" && m.myRating != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(ratingAccentColor(m.myRating))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "%.1f".format(m.myRating),
                    color = Color.Black,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun MovieTimelineRow(item: MovieItem, onClick: () -> Unit) {
    val c = LocalReelColors.current
    val m = item.record
    val day = m.watchDate?.takeIf { it.length >= 10 }?.substring(8, 10)?.toIntOrNull()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.horizontalGradient(listOf(c.cardTop, c.cardBottom)))
            .border(1.dp, c.border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(width = 40.dp, height = 58.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(c.surface)
        ) {
            if (m.poster.isNotBlank()) {
                AsyncImage(
                    model = m.poster,
                    contentDescription = m.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = (if (m.favorite) "★ " else "") + m.title + (m.year?.let { " ($it)" } ?: ""),
                color = c.textPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = listOfNotNull(day?.let { "Day $it" }, m.director.takeIf { it.isNotBlank() }).joinToString(" · "),
                color = c.textDim,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (m.myRating != null) {
            Text(
                text = "%.1f".format(m.myRating),
                color = ratingAccentColor(m.myRating),
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        }
    }
}

@Composable
fun SectionDividerLabel(text: String, modifier: Modifier = Modifier) {
    val c = LocalReelColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 18.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text.uppercase(),
            color = c.brass,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            letterSpacing = 1.5.sp
        )
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(c.border)
        )
    }
}

@Composable
fun HalfStarRatingPicker(
    rating: Double,
    onRatingChange: (Double) -> Unit
) {
    val c = LocalReelColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(74.dp)) {
            Icon(
                Icons.Default.Star,
                contentDescription = null,
                tint = c.brass,
                modifier = Modifier.fillMaxSize()
            )
            Text(
                text = if (rating % 1.0 == 0.0) rating.toInt().toString() else "%.1f".format(rating),
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 21.sp,
                color = c.inkOnBrass
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (i in 1..10) {
                val fill = (rating - (i - 1)).coerceIn(0.0, 1.0).toFloat()
                Box(
                    modifier = Modifier
                        .size(29.dp)
                        .pointerInput(i) {
                            detectTapGestures { offset ->
                                val rightHalf = offset.x > size.width / 2f
                                val next = (i - 1) + if (rightHalf) 1.0 else 0.5
                                onRatingChange(next.coerceIn(1.0, 10.0))
                            }
                        }
                ) {
                    Icon(
                        Icons.Outlined.StarOutline,
                        contentDescription = "Star $i",
                        tint = c.surface,
                        modifier = Modifier.fillMaxSize()
                    )
                    Icon(
                        Icons.Default.Star,
                        contentDescription = null,
                        tint = c.brass,
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithContent {
                                clipRect(right = size.width * fill) {
                                    this@drawWithContent.drawContent()
                                }
                            }
                    )
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            "Tap left/right half of a star for 0.5 precision",
            color = c.textDim,
            fontSize = 10.5.sp
        )
    }
}

@Composable
fun EmptyMoviesState(message: String) {
    val c = LocalReelColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 64.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            Icons.Default.Movie,
            contentDescription = null,
            tint = c.brass.copy(alpha = 0.65f),
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Nothing here yet",
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            color = c.textPrimary
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = message,
            color = c.textDim,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun PinLockOverlay(
    mode: String, // "unlock" | "setup"
    biometricAvailable: Boolean,
    onVerifyPin: (String) -> Boolean,
    onPinSetupComplete: (String) -> Unit,
    onBiometricClick: () -> Unit,
    onCancelSetup: (() -> Unit)? = null
) {
    val c = LocalReelColors.current
    var buffer by remember { mutableStateOf("") }
    var firstEntry by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf(if (mode == "setup") "Choose a 4-digit PIN" else "") }
    var confirming by remember { mutableStateOf(false) }

    fun handleComplete(pin: String) {
        if (mode == "unlock") {
            if (onVerifyPin(pin)) {
                buffer = ""
                errorText = ""
            } else {
                errorText = "Incorrect PIN"
                buffer = ""
            }
        } else {
            if (!confirming) {
                firstEntry = pin
                buffer = ""
                confirming = true
                errorText = "Confirm your new PIN"
            } else {
                if (pin == firstEntry) {
                    onPinSetupComplete(pin)
                } else {
                    errorText = "PINs didn't match — try again"
                    buffer = ""
                    confirming = false
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(c.bgTop, c.bgBottom))),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
            Text("🎬", fontSize = 40.sp)
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (mode == "setup") "Set App Lock PIN" else "MyReelDiary Locked",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = c.brassLight
            )
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(4) { idx ->
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (idx < buffer.length) c.brass else Color.Transparent)
                            .border(1.5.dp, c.brass, CircleShape)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = errorText,
                color = if (errorText.contains("Incorrect") || errorText.contains("match")) c.danger else c.textDim,
                fontSize = 12.5.sp,
                modifier = Modifier.height(20.dp)
            )
            Spacer(Modifier.height(16.dp))

            val keys = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("bio", "0", "back")
            )
            keys.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                    row.forEach { key ->
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(if (key == "bio" && !(mode == "unlock" && biometricAvailable)) Color.Transparent else c.cardTop)
                                .border(
                                    1.dp,
                                    if (key == "bio" && !(mode == "unlock" && biometricAvailable)) Color.Transparent else c.border,
                                    CircleShape
                                )
                                .clickable(enabled = key != "bio" || (mode == "unlock" && biometricAvailable)) {
                                    when (key) {
                                        "bio" -> onBiometricClick()
                                        "back" -> if (buffer.isNotEmpty()) buffer = buffer.dropLast(1)
                                        else -> {
                                            if (buffer.length < 4) {
                                                buffer += key
                                                if (buffer.length == 4) handleComplete(buffer)
                                            }
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            when (key) {
                                "bio" -> if (mode == "unlock" && biometricAvailable) {
                                    Icon(Icons.Default.Fingerprint, contentDescription = "Biometric", tint = c.brassLight, modifier = Modifier.size(28.dp))
                                }
                                "back" -> Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Backspace", tint = c.textDim, modifier = Modifier.size(22.dp))
                                else -> Text(key, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                            }
                        }
                    }
                }
            }
            if (onCancelSetup != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "Cancel",
                    color = c.textDim,
                    fontSize = 13.sp,
                    modifier = Modifier.clickable(onClick = onCancelSetup).padding(10.dp)
                )
            }
        }
    }
}
