package com.myreeldiary.app.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.myreeldiary.app.data.MovieItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object TicketStubShareHelper {

    suspend fun shareMovieTicket(context: Context, item: MovieItem, serialNumber: String) {
        val file = withContext(Dispatchers.IO) { renderTicketPng(context, item, serialNumber) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "${item.record.title} — logged in MyReelDiary")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Cinema Ticket Stub"))
    }

    private suspend fun renderTicketPng(context: Context, item: MovieItem, serialNumber: String): File {
        val m = item.record
        val w = 1080
        val h = 1920
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        // Deep leather background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                intArrayOf(0xFF1C1208.toInt(), 0xFF140D06.toInt(), 0xFF0D0804.toInt()),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Load poster via Coil
        val posterBmp = if (m.poster.isNotBlank()) {
            runCatching {
                val req = ImageRequest.Builder(context)
                    .data(m.poster)
                    .allowHardware(false)
                    .size(460, 690)
                    .build()
                val res = context.imageLoader.execute(req)
                if (res is SuccessResult) res.drawable.toBitmap() else null
            }.getOrNull()
        } else null

        // Sample poster ambient glow color
        var glowRgb = 0xC9A227
        if (posterBmp != null) {
            var r = 0L; var g = 0L; var b = 0L; var cnt = 0L
            val sx = (posterBmp.width / 12).coerceAtLeast(1)
            val sy = (posterBmp.height / 18).coerceAtLeast(1)
            var y = 0
            while (y < posterBmp.height) {
                var x = 0
                while (x < posterBmp.width) {
                    val px = posterBmp.getPixel(x, y)
                    r += (px shr 16) and 0xFF
                    g += (px shr 8) and 0xFF
                    b += px and 0xFF
                    cnt++
                    x += sx
                }
                y += sy
            }
            if (cnt > 0) {
                glowRgb = (((r / cnt).toInt() and 0xFF) shl 16) or
                    (((g / cnt).toInt() and 0xFF) shl 8) or
                    ((b / cnt).toInt() and 0xFF)
            }
        }

        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w / 2f, h / 2f - 60f, 760f,
                intArrayOf((0x68 shl 24) or glowRgb, 0x00000000),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), glowPaint)

        // Ticket body
        val tx = 110f
        val ty = 190f
        val tw = w - 220f
        val th = h - 380f
        val tearY = ty + 1140f
        val notchR = 36f
        val ticketRect = RectF(tx, ty, tx + tw, ty + th)

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, ty, 0f, ty + th,
                0xFF2F1D10.toInt(), 0xFF1A1008.toInt(),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(ticketRect, 44f, 44f, cardPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = 0xFFC9A227.toInt()
        }
        canvas.drawRoundRect(ticketRect, 44f, 44f, borderPaint)

        // Semicircular notches
        val notchFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF120B05.toInt() }
        val notchStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = 0xFFC9A227.toInt()
        }
        for (cx in listOf(tx, tx + tw)) {
            canvas.drawCircle(cx, tearY, notchR, notchFill)
            canvas.drawCircle(cx, tearY, notchR, notchStroke)
        }

        // Dashed tear line
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = 0x8CE8C84A.toInt()
            pathEffect = DashPathEffect(floatArrayOf(16f, 14f), 0f)
        }
        canvas.drawLine(tx + notchR + 14f, tearY, tx + tw - notchR - 14f, tearY, dashPaint)

        // Header text
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE8C84A.toInt()
            textSize = 27f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("MY REEL DIARY  ·  ADMIT ONE  ·  $serialNumber", w / 2f, ty + 78f, headerPaint)

        // Poster frame
        val pw = 460f
        val ph = 690f
        val px = (w - pw) / 2f
        val py = ty + 125f
        val posterRect = RectF(px, py, px + pw, py + ph)

        canvas.save()
        val clipPath = Path().apply { addRoundRect(posterRect, 24f, 24f, Path.Direction.CW) }
        canvas.clipPath(clipPath)
        if (posterBmp != null) {
            canvas.drawBitmap(posterBmp, Rect(0, 0, posterBmp.width, posterBmp.height), posterRect, Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            canvas.drawRect(posterRect, Paint().apply { color = 0xFF3D2617.toInt() })
            val mono = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFE8C84A.toInt()
                textSize = 140f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(m.title.firstOrNull()?.uppercase() ?: "?", w / 2f, py + ph / 2f + 45f, mono)
        }
        canvas.restore()

        val posterBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = 0xFF8B6914.toInt()
        }
        canvas.drawRoundRect(posterRect, 24f, 24f, posterBorder)

        // Title, year, director
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF5E6D3.toInt()
            textSize = 56f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(m.title.take(30), w / 2f, py + ph + 90f, titlePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFB8A894.toInt()
            textSize = 31f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
        val subLine = listOfNotNull(m.year?.toString(), m.director.takeIf(String::isNotBlank)).joinToString("  ·  ")
        if (subLine.isNotBlank()) {
            canvas.drawText(subLine.take(42), w / 2f, py + ph + 148f, subPaint)
        }

        val genreLine = m.genre.take(3).joinToString("  ·  ").uppercase()
        if (genreLine.isNotBlank()) {
            val gPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFE8C84A.toInt()
                textSize = 25f
                typeface = Typeface.MONOSPACE
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(genreLine, w / 2f, py + ph + 200f, gPaint)
        }

        // Rating stamp on lower stub
        val stubTop = tearY + 95f
        if (m.myRating != null) {
            val cy = stubTop + 65f
            canvas.drawCircle(w / 2f, cy, 86f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x28C9A227 })
            canvas.drawCircle(w / 2f, cy, 86f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 5f; color = 0xFFE8C84A.toInt()
            })
            val rNum = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFE8C84A.toInt()
                textSize = 62f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("%.1f".format(m.myRating), w / 2f, cy + 12f, rNum)
            val rLbl = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFB8A894.toInt()
                textSize = 21f
                typeface = Typeface.MONOSPACE
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("OUT OF 10", w / 2f, cy + 50f, rLbl)
        }

        val metaY = stubTop + 210f
        val watchBits = listOfNotNull(
            m.watchDate?.take(10)?.takeIf(String::isNotBlank),
            m.watchedOn?.takeIf(String::isNotBlank)
        ).joinToString("   |   ").uppercase()
        if (watchBits.isNotBlank()) {
            canvas.drawText(watchBits.take(40), w / 2f, metaY, subPaint)
        }

        if (m.notes.isNotBlank()) {
            val clean = m.notes.replace(Regex("\\s+"), " ").trim()
            val quote = "“${clean.take(96)}${if (clean.length > 96) "…" else ""}”"
            val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFF5E6D3.toInt()
                textSize = 30f
                typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
                textAlign = Paint.Align.CENTER
            }
            val words = quote.split(" ")
            var line = ""
            var y = metaY + 72f
            for (word in words) {
                if ((line.length + word.length + 1) > 36) {
                    canvas.drawText(line.trim(), w / 2f, y, notePaint)
                    line = word
                    y += 44f
                } else {
                    line += " $word"
                }
            }
            if (line.isNotBlank()) canvas.drawText(line.trim(), w / 2f, y, notePaint)
        }

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = m.title.lowercase().replace(Regex("[^a-z0-9]+"), "-").take(30).ifBlank { "movie" }
        val outFile = File(dir, "ticket-$safeName.png")
        outFile.outputStream().use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        bmp.recycle()
        return outFile
    }
}
