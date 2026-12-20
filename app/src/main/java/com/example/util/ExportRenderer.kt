package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.example.data.local.EventFixtureEntity
import com.example.model.EventStage
import com.example.model.StandingRow
import java.io.File
import java.io.FileOutputStream

object ExportRenderer {

    private val bgObsidian = Color.parseColor("#070B10")
    private val cardSlate = Color.parseColor("#161F2C")
    private val borderSlate = Color.parseColor("#263447")
    private val lime = Color.parseColor("#C8FF00")
    private val cyan = Color.parseColor("#00D4FF")
    private val amber = Color.parseColor("#FFB020")
    private val white = Color.parseColor("#F4F7FB")
    private val muted = Color.parseColor("#8EA0B5")

    fun shareStandingsPng(
        context: Context,
        title: String,
        subtitle: String,
        standings: List<StandingRow>,
        isSocialPoints: Boolean,
        roomCode: String? = null
    ) {
        val width = 1080
        val rowHeight = 86
        val headerHeight = 260
        val footerHeight = 110
        val rows = standings.take(16)
        val height = (headerHeight + 68 + (rows.size.coerceAtLeast(1) * rowHeight) + footerHeight).coerceAtLeast(720)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawBackground(canvas, width.toFloat(), height.toFloat())

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = white
            textSize = 58f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lime
            textSize = 24f
            letterSpacing = 0.14f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = 28f
        }
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = white
            textSize = 28f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = borderSlate
            strokeWidth = 2f
        }
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardSlate }

        canvas.drawText("COURTPULSE STANDINGS", 64f, 90f, labelPaint)
        canvas.drawText(title.take(28), 64f, 162f, titlePaint)
        val subText = if (!roomCode.isNullOrBlank()) "$subtitle  ·  LIVE CODE: $roomCode" else subtitle
        canvas.drawText(subText, 64f, 212f, subPaint)

        // Column header
        val headY = headerHeight + 24f
        val colPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = 22f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("#", 80f, headY, colPaint)
        canvas.drawText("PLAYER / TEAM", 150f, headY, colPaint)
        canvas.drawText("P", 650f, headY, colPaint)
        canvas.drawText("W-D-L", 720f, headY, colPaint)
        canvas.drawText("DIFF", 855f, headY, colPaint)
        canvas.drawText(if (isSocialPoints) "PTS" else "TB", 965f, headY, colPaint)

        var y = headerHeight + 48f
        rows.forEachIndexed { idx, row ->
            val rect = RectF(52f, y, width - 52f, y + 72f)
            canvas.drawRoundRect(rect, 18f, 18f, cardPaint)
            if (idx == 0) {
                val winBorder = Paint(borderPaint).apply { color = lime; strokeWidth = 3f }
                canvas.drawRoundRect(rect, 18f, 18f, winBorder)
            } else {
                canvas.drawRoundRect(rect, 18f, 18f, borderPaint)
            }

            val rankPaint = Paint(monoPaint).apply {
                color = when (row.rank) {
                    1 -> lime
                    2 -> cyan
                    3 -> amber
                    else -> muted
                }
            }
            val textY = y + 46f
            canvas.drawText("${row.rank}", 78f, textY, rankPaint)

            val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = white
                textSize = 28f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(row.label.take(22), 150f, textY, namePaint)
            canvas.drawText("${row.played}", 650f, textY, monoPaint)
            canvas.drawText("${row.wins}-${row.draws}-${row.losses}", 715f, textY, monoPaint)
            val diffStr = if (row.diff > 0) "+${row.diff}" else "${row.diff}"
            canvas.drawText(diffStr, 855f, textY, monoPaint)

            val scorePaint = Paint(monoPaint).apply { color = if (idx == 0) lime else cyan }
            canvas.drawText("${if (isSocialPoints) row.totalScore else row.tablePoints}", 965f, textY, scorePaint)
            y += rowHeight
        }

        drawFooter(canvas, width.toFloat(), height.toFloat(), "Generated offline with CourtPulse")
        shareBitmap(context, bitmap, "standings_${System.currentTimeMillis()}.png", "Share Standings")
    }

    fun shareBracketPng(
        context: Context,
        title: String,
        subtitle: String,
        fixtures: List<EventFixtureEntity>,
        roomCode: String? = null
    ) {
        val koFixtures = fixtures.filter { it.stage in listOf("QF", "SF", "FINAL", "THIRD_PLACE") }
        val rounds = koFixtures.filter { it.stage != "THIRD_PLACE" }.groupBy { it.roundNumber }.toSortedMap()
        val numCols = rounds.size.coerceAtLeast(1)
        val width = (numCols * 420 + 120).coerceAtLeast(1080)
        val maxInCol = rounds.values.maxOfOrNull { it.size } ?: 1
        val height = (280 + maxInCol * 190 + 140).coerceAtLeast(760)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawBackground(canvas, width.toFloat(), height.toFloat())

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cyan
            textSize = 24f
            letterSpacing = 0.14f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = white
            textSize = 54f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = muted; textSize = 26f }

        canvas.drawText("COURTPULSE BRACKET", 60f, 88f, labelPaint)
        canvas.drawText(title.take(30), 60f, 156f, titlePaint)
        val subText = if (!roomCode.isNullOrBlank()) "$subtitle  ·  LIVE CODE: $roomCode" else subtitle
        canvas.drawText(subText, 60f, 202f, subPaint)

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardSlate }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = borderSlate
            strokeWidth = 2f
        }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = white
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val scorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lime
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        val colW = (width - 120f) / numCols
        val usableH = height - 380f

        rounds.entries.forEachIndexed { colIdx, (_, colFixes) ->
            val x = 60f + colIdx * colW
            val stageLabel = colFixes.firstOrNull()?.stage?.let {
                runCatching { EventStage.valueOf(it).label.uppercase() }.getOrDefault(it)
            }.orEmpty()
            canvas.drawText(stageLabel, x + 12f, 260f, labelPaint)

            val slotH = usableH / colFixes.size.coerceAtLeast(1)
            colFixes.sortedBy { it.bracketSlot }.forEachIndexed { rowIdx, fix ->
                val top = 285f + rowIdx * slotH + (slotH - 126f) / 2f
                val rect = RectF(x + 8f, top, x + colW - 28f, top + 126f)
                canvas.drawRoundRect(rect, 18f, 18f, cardPaint)
                val bPaint = if (fix.stage == "FINAL") Paint(borderPaint).apply { color = amber; strokeWidth = 3f } else borderPaint
                canvas.drawRoundRect(rect, 18f, 18f, bPaint)

                val pA = if (fix.winnerSide == "TEAM_A") Paint(namePaint).apply { color = lime } else namePaint
                val pB = if (fix.winnerSide == "TEAM_B") Paint(namePaint).apply { color = cyan } else namePaint
                canvas.drawText(fix.sideALabel.take(18), rect.left + 18f, rect.top + 48f, pA)
                canvas.drawText(fix.scoreA?.toString() ?: "-", rect.right - 46f, rect.top + 48f, scorePaint)

                val divPaint = Paint().apply { color = borderSlate; strokeWidth = 2f }
                canvas.drawLine(rect.left + 16f, rect.centerY(), rect.right - 16f, rect.centerY(), divPaint)

                canvas.drawText(fix.sideBLabel.take(18), rect.left + 18f, rect.bottom - 28f, pB)
                canvas.drawText(fix.scoreB?.toString() ?: "-", rect.right - 46f, rect.bottom - 28f, scorePaint)
            }
        }

        drawFooter(canvas, width.toFloat(), height.toFloat(), "Generated offline with CourtPulse")
        shareBitmap(context, bitmap, "bracket_${System.currentTimeMillis()}.png", "Share Bracket")
    }

    private fun drawBackground(canvas: Canvas, w: Float, h: Float) {
        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, w, h,
                bgObsidian, Color.parseColor("#0D1622"), Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, bgPaint)
    }

    private fun drawFooter(canvas: Canvas, w: Float, h: Float, text: String) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = 22f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        canvas.drawText(text, 64f, h - 44f, paint)
    }

    private fun shareBitmap(context: Context, bitmap: Bitmap, filename: String, chooserTitle: String) {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, filename)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}
