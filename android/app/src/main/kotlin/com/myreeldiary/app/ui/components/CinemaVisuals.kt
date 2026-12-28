package com.myreeldiary.app.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.myreeldiary.app.data.AchievementInfo
import com.myreeldiary.app.ui.theme.LocalReelColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/* ---------- #10 Adaptive Poster-Tinted Leather Glow ---------- */

private val dominantColorCache = ConcurrentHashMap<String, Color>()

@Composable
fun rememberPosterDominantColor(posterUrl: String, fallback: Color): Color {
    val context = LocalContext.current
    var color by remember(posterUrl) {
        mutableStateOf(dominantColorCache[posterUrl] ?: fallback)
    }

    LaunchedEffect(posterUrl) {
        if (posterUrl.isBlank()) {
            color = fallback
            return@LaunchedEffect
        }
        dominantColorCache[posterUrl]?.let {
            color = it
            return@LaunchedEffect
        }
        val sampled = withContext(Dispatchers.IO) {
            runCatching {
                val req = ImageRequest.Builder(context)
                    .data(posterUrl)
                    .size(24, 36)
                    .allowHardware(false)
                    .build()
                val res = context.imageLoader.execute(req)
                if (res is SuccessResult) {
                    val bmp = res.drawable.toBitmap(12, 18, Bitmap.Config.ARGB_8888)
                    var r = 0L; var g = 0L; var b = 0L; var count = 0L
                    for (y in 0 until bmp.height) {
                        for (x in 0 until bmp.width) {
                            val px = bmp.getPixel(x, y)
                            val pr = (px shr 16) and 0xFF
                            val pg = (px shr 8) and 0xFF
                            val pb = px and 0xFF
                            val lum = pr * 0.299 + pg * 0.587 + pb * 0.114
                            if (lum in 28.0..225.0) {
                                r += pr; g += pg; b += pb; count++
                            }
                        }
                    }
                    bmp.recycle()
                    if (count > 0) {
                        Color(
                            red = (r / count).toInt().coerceIn(0, 255),
                            green = (g / count).toInt().coerceIn(0, 255),
                            blue = (b / count).toInt().coerceIn(0, 255)
                        )
                    } else null
                } else null
            }.getOrNull()
        }
        if (sampled != null) {
            dominantColorCache[posterUrl] = sampled
            color = sampled
        }
    }
    return color
}

/* ---------- #18 Vintage Flip-Counter Roll ---------- */

@Composable
fun FlipCounterInt(
    target: Int,
    fontSize: TextUnit,
    color: Color,
    modifier: Modifier = Modifier,
    fontFamily: FontFamily = FontFamily.Serif,
    fontWeight: FontWeight = FontWeight.Bold,
    prefix: String = ""
) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(target) {
        anim.snapTo(0f)
        anim.animateTo(
            targetValue = target.toFloat(),
            animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing)
        )
    }
    val shown = anim.value.toInt().coerceAtMost(target)
    val rollFraction = anim.value - anim.value.toInt()
    Text(
        text = "$prefix$shown",
        fontFamily = fontFamily,
        fontWeight = fontWeight,
        fontSize = fontSize,
        color = color,
        modifier = modifier.graphicsLayer {
            translationY = if (anim.isRunning) (1f - rollFraction) * 3f - 1.5f else 0f
        }
    )
}

@Composable
fun FlipCounterFloat(
    target: Double,
    decimals: Int = 1,
    fontSize: TextUnit,
    color: Color,
    modifier: Modifier = Modifier,
    fontFamily: FontFamily = FontFamily.Serif,
    fontWeight: FontWeight = FontWeight.Bold
) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(target) {
        anim.snapTo(0f)
        anim.animateTo(
            targetValue = target.toFloat(),
            animationSpec = tween(durationMillis = 760, easing = FastOutSlowInEasing)
        )
    }
    Text(
        text = "%.${decimals}f".format(anim.value.toDouble()),
        fontFamily = fontFamily,
        fontWeight = fontWeight,
        fontSize = fontSize,
        color = color,
        modifier = modifier
    )
}

/* ---------- #19 Foil Shimmer, Marquee Banner & Golden Confetti ---------- */

@Composable
fun Modifier.foilShimmer(enabled: Boolean): Modifier {
    if (!enabled) return this
    val transition = rememberInfiniteTransition(label = "foil")
    val progress by transition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "foilShift"
    )
    return this.drawWithContent {
        drawContent()
        val w = size.width
        val x = progress * w
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color(0x2EFFEA92),
                    Color(0x1CFFFFFF),
                    Color.Transparent
                ),
                start = Offset(x - w * 0.4f, 0f),
                end = Offset(x + w * 0.4f, size.height)
            )
        )
    }
}

@Composable
fun AchievementMarqueeBanner(
    newlyUnlocked: List<AchievementInfo>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (newlyUnlocked.isEmpty()) return
    val c = LocalReelColors.current
    val first = newlyUnlocked.first()
    val extra = if (newlyUnlocked.size > 1) " (+${newlyUnlocked.size - 1} more)" else ""

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(c.surface, c.cardBottom)))
            .border(1.5.dp, c.brassLight, RoundedCornerShape(14.dp))
            .clickable(onClick = onDismiss)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(first.icon, fontSize = 24.sp)
        Column {
            Text(
                "ACHIEVEMENT UNLOCKED",
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                letterSpacing = 1.2.sp,
                color = c.brassLight,
                fontWeight = FontWeight.Bold
            )
            Text(
                "${first.label}$extra",
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = c.textPrimary
            )
        }
    }
}

private data class ConfettiPiece(
    val xFrac: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val rotSpeed: Float,
    val color: Color
)

@Composable
fun GoldenConfettiOverlay(
    trigger: Int,
    modifier: Modifier = Modifier
) {
    if (trigger == 0) return
    val progress = remember(trigger) { Animatable(0f) }
    val pieces = remember(trigger) {
        val palette = listOf(
            Color(0xFFE8C84A),
            Color(0xFFC9A227),
            Color(0xFFF5E6D3),
            Color(0xFFD4AF37),
            Color(0xFF8B2635)
        )
        List(72) {
            ConfettiPiece(
                xFrac = 0.5f + (Random.nextFloat() - 0.5f) * 0.12f,
                vx = (Random.nextFloat() - 0.5f) * 1.1f,
                vy = -0.35f - Random.nextFloat() * 0.75f,
                size = 8f + Random.nextFloat() * 10f,
                rotSpeed = (Random.nextFloat() - 0.5f) * 720f,
                color = palette[Random.nextInt(palette.size)]
            )
        }
    }

    LaunchedEffect(trigger) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = 1600, easing = LinearEasing))
    }

    if (progress.value < 1f) {
        Canvas(modifier = modifier.fillMaxSize()) {
            val t = progress.value
            val alpha = (1f - t).coerceIn(0f, 1f)
            pieces.forEach { p ->
                val cx = size.width * (p.xFrac + p.vx * t * 0.55f)
                val cy = size.height * (0.28f + p.vy * t * 0.45f + 0.95f * t * t)
                rotate(degrees = p.rotSpeed * t, pivot = Offset(cx, cy)) {
                    drawRect(
                        color = p.color.copy(alpha = alpha),
                        topLeft = Offset(cx - p.size / 2f, cy - p.size * 0.3f),
                        size = Size(p.size, p.size * 0.6f)
                    )
                }
            }
        }
    }
}

/* ---------- #20 Projector-Reel Pull-to-Refresh Spinner ---------- */

@Composable
fun ProjectorReelIndicator(
    isRefreshing: Boolean,
    pullFraction: Float,
    modifier: Modifier = Modifier,
    reelSize: Dp = 36.dp
) {
    val c = LocalReelColors.current
    val infinite = rememberInfiniteTransition(label = "reel")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "reelSpin"
    )
    val flicker by infinite.animateFloat(
        initialValue = 0.86f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 140, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "reelFlicker"
    )
    val angle = if (isRefreshing) spin else pullFraction * 270f
    val alpha = if (isRefreshing) flicker else pullFraction.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .size(reelSize + 10.dp)
            .graphicsLayer { this.alpha = alpha }
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(c.cardTop.copy(alpha = 0.95f))
            .border(1.5.dp, c.brass, androidx.compose.foundation.shape.CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(reelSize)) {
            val r = size.minDimension / 2f - 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            rotate(degrees = angle, pivot = center) {
                drawCircle(color = c.brassLight, radius = r, center = center, style = Stroke(width = 3f))
                drawCircle(color = c.brassDark, radius = r * 0.28f, center = center)
                drawCircle(color = c.cardBottom, radius = r * 0.14f, center = center)
                for (i in 0 until 6) {
                    val rad = (i * 60.0) * PI / 180.0
                    val sx = center.x + (r * 0.62f * cos(rad)).toFloat()
                    val sy = center.y + (r * 0.62f * sin(rad)).toFloat()
                    drawCircle(color = c.bgBottom, radius = r * 0.17f, center = Offset(sx, sy))
                    drawCircle(color = c.brass.copy(alpha = 0.7f), radius = r * 0.17f, center = Offset(sx, sy), style = Stroke(width = 1.5f))
                }
            }
        }
    }
}
