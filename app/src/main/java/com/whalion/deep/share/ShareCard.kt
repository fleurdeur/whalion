package com.whalion.deep.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import com.whalion.deep.data.Schedule
import java.io.File
import java.io.FileOutputStream
import kotlin.random.Random

object ShareCard {
    fun render(context: Context, depth: Int, perfect: Boolean, streak: Int): File? = runCatching {
        val w = 1080
        val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val bg = Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, h.toFloat(), intArrayOf(
                Color.parseColor("#06121F"), Color.parseColor("#0B3A4A"), Color.parseColor("#03101A")
            ), null, Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bg)
        val rng = Random(depth + 7)
        val bubble = Paint().apply { color = Color.parseColor("#1F4A5A") }
        repeat(60) {
            val x = rng.nextFloat() * w
            val y = rng.nextFloat() * h
            val r = 2f + rng.nextFloat() * 9f
            bubble.alpha = 40 + rng.nextInt(90)
            c.drawCircle(x, y, r, bubble)
        }
        val whale = Paint().apply { color = Color.parseColor("#4FE3D0") }
        val dark = Paint().apply { color = Color.parseColor("#03101A") }
        val gold = Paint().apply { color = Color.parseColor("#E8C46A") }
        val whalePath = android.graphics.Path()
        val px = 18
        val originX = 150
        val originY = 265
        whalePath.apply {
            reset()
            moveTo((originX + 4 * px).toFloat(), (originY + 2 * px).toFloat())
            lineTo((originX + 10 * px).toFloat(), (originY - 2 * px).toFloat())
            lineTo((originX + 10 * px).toFloat(), (originY + 6 * px).toFloat())
            close()
        }
        c.drawPath(whalePath, whale)
        whalePath.reset()
        whalePath.addRoundRect(
            (originX - 8 * px).toFloat(), (originY - 2 * px).toFloat(),
            (originX + 8 * px).toFloat(), (originY + 6 * px).toFloat(), 26f, 26f, android.graphics.Path.Direction.CW
        )
        c.drawPath(whalePath, whale)
        c.drawRect((originX + px).toFloat(), (originY + 6 * px).toFloat(), (originX + 3 * px).toFloat(), (originY + 8 * px).toFloat(), whale)
        c.drawRect((originX - 3 * px).toFloat(), (originY + 6 * px).toFloat(), (originX - px).toFloat(), (originY + 8 * px).toFloat(), whale)
        c.drawRect((originX + 9 * px).toFloat(), (originY + 1 * px).toFloat(), (originX + 10 * px).toFloat(), (originY + 2 * px).toFloat(), gold)
        c.drawRect((originX + 3 * px).toFloat(), (originY + 1 * px).toFloat(), (originX + 4 * px).toFloat(), (originY + 2 * px).toFloat(), dark)
        val title = Paint().apply {
            color = Color.parseColor("#F2E8D5")
            textSize = 52f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        c.drawText("WHALION", 150f, 160f, title)
        val sub = Paint().apply {
            color = Color.parseColor("#9FC6CE")
            textSize = 30f
            typeface = Typeface.MONOSPACE
        }
        c.drawText(Schedule.dateFor(Schedule.todayIndex()).toString() + "  ·  DAILY DIVE", 150f, 205f, sub)
        val big = Paint().apply {
            color = Color.parseColor("#4FE3D0")
            textSize = 190f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        c.drawText(depth.toString(), 150f, 720f, big)
        val unit = Paint().apply {
            color = Color.parseColor("#E8C46A")
            textSize = 64f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        c.drawText("METERS", 150f, 790f, unit)
        val line = Paint().apply {
            color = Color.parseColor("#E8C46A")
            strokeWidth = 4f
        }
        c.drawLine(150f, 845f, 930f, 845f, line)
        val stats = Paint().apply {
            color = Color.parseColor("#F2E8D5")
            textSize = 40f
            typeface = Typeface.MONOSPACE
        }
        c.drawText(if (perfect) "PERFECT DIVE · 7 / 7" else "THREE STRIKES · KEEP DESCENDING", 150f, 930f, stats)
        c.drawText(streak.toString() + " DAY STREAK", 150f, 995f, stats)
        val footer = Paint().apply {
            color = Color.parseColor("#9FC6CE")
            textSize = 32f
            typeface = Typeface.MONOSPACE
        }
        c.drawText("A daily reverse-trivia dive. Most obscure answer wins.", 150f, 1220f, footer)
        c.drawText("#Whalion", 150f, 1275f, footer)
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "whalion-" + System.currentTimeMillis() + ".png")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        file
    }.getOrNull()

    fun share(context: Context, file: File) {
        val uri: Uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "How deep did you get today? #Whalion")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Share your dive").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}