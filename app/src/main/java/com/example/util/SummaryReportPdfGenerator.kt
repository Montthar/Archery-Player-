package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.ArcheryRound
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object SummaryReportPdfGenerator {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 32f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2

    private val COLOR_NAVY = Color.parseColor("#0F172A")
    private val COLOR_NAVY_CARD = Color.parseColor("#1E293B")
    private val COLOR_GOLD = Color.parseColor("#F5C400")
    private val COLOR_SLATE = Color.parseColor("#475569")
    private val COLOR_MUTED = Color.parseColor("#64748B")
    private val COLOR_BORDER = Color.parseColor("#CBD5E1")
    private val COLOR_ROW_ALT = Color.parseColor("#F8FAFC")
    private val COLOR_BLUE_ACCENT = Color.parseColor("#0284C7")
    private val COLOR_GREEN_ACCENT = Color.parseColor("#16A34A")
    private val COLOR_WHITE = Color.WHITE
    private val COLOR_LIGHT_TEXT = Color.parseColor("#CBD5E1")

    fun generate(
        context: Context,
        title: String,
        playerName: String,
        rounds: List<ArcheryRound>
    ): File {
        val pdfDir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
        pdfDir.listFiles()?.forEach { file ->
            if (file.lastModified() < cutoff) file.delete()
        }

        val now = System.currentTimeMillis()
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(now))
        val outFile = File(pdfDir, "archery_summary_${stamp}.pdf")

        val arabicRegular = runCatching {
            ResourcesCompat.getFont(context, R.font.cairo)
        }.getOrNull() ?: Typeface.DEFAULT
        val arabicBold = Typeface.create(arabicRegular, Typeface.BOLD)
        val numericRegular = runCatching {
            ResourcesCompat.getFont(context, R.font.barlow_condensed)
        }.getOrNull() ?: Typeface.DEFAULT_BOLD
        val numericBold = Typeface.create(numericRegular, Typeface.BOLD)

        val dateFormatted = SimpleDateFormat("dd/MM/yyyy  HH:mm", Locale.US).format(Date(now))
        val rowDateFormat = SimpleDateFormat("dd/MM/yy", Locale.US)

        val totalRounds = rounds.size
        val totalEnds = rounds.sumOf { it.endsCount }
        val totalArrows = rounds.sumOf { it.arrowsCount }
        val totalPoints = rounds.sumOf { it.totalScore }
        val bestScore = rounds.maxOfOrNull { it.totalScore } ?: 0L
        val bestAvg = rounds.maxOfOrNull { it.averageArrow } ?: 0.0
        val overallAvg = if (totalArrows > 0) totalPoints.toDouble() / totalArrows.toDouble() else 0.0
        val totalXs = rounds.sumOf { it.xCount }
        val totalTens = rounds.sumOf { it.tenCount }
        val totalMisses = rounds.sumOf { it.missCount }

        val document = PdfDocument()
        try {
            var pageNumber = 1
            var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            var page = document.startPage(pageInfo)
            var canvas = page.canvas

            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

            fun finishPage() {
                strokePaint.color = COLOR_BORDER
                strokePaint.strokeWidth = 0.7f
                canvas.drawLine(MARGIN, PAGE_HEIGHT - 38f, PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 38f, strokePaint)
                val pPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_MUTED
                    textSize = 9.5f
                    typeface = numericRegular
                    textAlign = Paint.Align.LEFT
                }
                canvas.drawText("Page $pageNumber  •  $dateFormatted", MARGIN, PAGE_HEIGHT - 22f, pPaint)
                drawRtlText(
                    canvas,
                    "تقرير شامل تم إنشاؤه بواسطة Archery Player",
                    MARGIN,
                    PAGE_HEIGHT - 32f,
                    CONTENT_WIDTH,
                    9.5f,
                    COLOR_MUTED,
                    arabicRegular,
                    Layout.Alignment.ALIGN_NORMAL
                )
                document.finishPage(page)
            }

            fun nextPage(): Float {
                finishPage()
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                page = document.startPage(pageInfo)
                canvas = page.canvas
                bgPaint.color = COLOR_NAVY
                canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 46f, bgPaint)
                bgPaint.color = COLOR_GOLD
                canvas.drawRect(0f, 46f, PAGE_WIDTH.toFloat(), 49f, bgPaint)
                drawRtlText(
                    canvas,
                    "$title — تابع سجل الجولات",
                    MARGIN,
                    13f,
                    CONTENT_WIDTH,
                    13f,
                    COLOR_WHITE,
                    arabicBold,
                    Layout.Alignment.ALIGN_NORMAL
                )
                return 66f
            }

            // Hero Header
            bgPaint.color = COLOR_NAVY
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 104f, bgPaint)
            bgPaint.color = COLOR_GOLD
            canvas.drawRect(0f, 104f, PAGE_WIDTH.toFloat(), 108f, bgPaint)

            val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_GOLD
                textSize = 14f
                typeface = numericBold
                textAlign = Paint.Align.LEFT
            }
            canvas.drawText("ARCHERY PLAYER", MARGIN, 34f, brandPaint)
            val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_LIGHT_TEXT
                textSize = 10f
                typeface = numericRegular
                textAlign = Paint.Align.LEFT
            }
            canvas.drawText(dateFormatted, MARGIN, 52f, datePaint)

            drawRtlText(
                canvas,
                title,
                MARGIN + 130f,
                22f,
                CONTENT_WIDTH - 130f,
                19f,
                COLOR_WHITE,
                arabicBold,
                Layout.Alignment.ALIGN_NORMAL
            )
            val subtitle = buildString {
                if (playerName.isNotBlank()) append("اللاعب: $playerName   •   ")
                append("عدد الجولات: $totalRounds")
            }
            drawRtlText(
                canvas,
                subtitle,
                MARGIN,
                60f,
                CONTENT_WIDTH,
                12f,
                COLOR_GOLD,
                arabicBold,
                Layout.Alignment.ALIGN_NORMAL
            )

            var cursorY = 126f

            // Overall KPI Card (2 rows x 4 cols)
            val cardRect = RectF(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cursorY + 104f)
            bgPaint.color = COLOR_NAVY_CARD
            canvas.drawRoundRect(cardRect, 14f, 14f, bgPaint)

            val kpis = listOf(
                Triple("إجمالي الجولات", "$totalRounds", Color.WHITE),
                Triple("إجمالي الإرسالات", "$totalEnds", Color.parseColor("#38BDF8")),
                Triple("إجمالي السهام", "$totalArrows", Color.parseColor("#4ADE80")),
                Triple("مجموع النقاط", "$totalPoints", COLOR_GOLD),
                Triple("أعلى مجموع", "$bestScore", COLOR_GOLD),
                Triple("أعلى معدل", String.format(Locale.US, "%.2f", bestAvg), Color.parseColor("#4ADE80")),
                Triple("المعدل العام", String.format(Locale.US, "%.2f", overallAvg), Color.WHITE),
                Triple("X / 10+ / M", "$totalXs / $totalTens / $totalMisses", Color.parseColor("#FDE047"))
            )
            val cellW = (CONTENT_WIDTH - 16f) / 4f
            kpis.forEachIndexed { idx, (label, value, color) ->
                val row = idx / 4
                val col = 3 - (idx % 4)
                val cx = MARGIN + 8f + col * cellW
                val cy = cursorY + 12f + row * 44f
                drawRtlText(
                    canvas,
                    label,
                    cx,
                    cy,
                    cellW - 4f,
                    9.5f,
                    COLOR_LIGHT_TEXT,
                    arabicRegular,
                    Layout.Alignment.ALIGN_CENTER
                )
                val vPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = color
                    textSize = if (idx == 7) 12.5f else 15.5f
                    typeface = numericBold
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(value, cx + (cellW - 4f) / 2f, cy + 31f, vPaint)
            }

            cursorY += 124f

            // Table section title
            drawRtlText(
                canvas,
                "تفاصيل الجولات المسجلة",
                MARGIN,
                cursorY,
                CONTENT_WIDTH,
                13.5f,
                COLOR_NAVY,
                arabicBold,
                Layout.Alignment.ALIGN_NORMAL
            )
            cursorY += 26f

            // Columns RTL: Title/Player | Date | Distance | Ends | Arrows | Avg | X/10+ | Score
            val colScore = 54f
            val colX10 = 56f
            val colAvg = 50f
            val colArrows = 44f
            val colEnds = 44f
            val colDist = 42f
            val colDate = 56f
            val colTitle = CONTENT_WIDTH - colScore - colX10 - colAvg - colArrows - colEnds - colDist - colDate

            fun drawTableHeader(y: Float): Float {
                val h = 28f
                bgPaint.color = COLOR_NAVY
                canvas.drawRoundRect(RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + h), 6f, 6f, bgPaint)
                var rx = PAGE_WIDTH - MARGIN
                rx -= colTitle; drawRtlText(canvas, "الجولة / اللاعب", rx, y + 6f, colTitle, 9.5f, COLOR_WHITE, arabicBold, Layout.Alignment.ALIGN_CENTER)
                rx -= colDate; drawRtlText(canvas, "التاريخ", rx, y + 6f, colDate, 9.5f, COLOR_WHITE, arabicBold, Layout.Alignment.ALIGN_CENTER)
                rx -= colDist; drawRtlText(canvas, "المسافة", rx, y + 6f, colDist, 9.5f, COLOR_WHITE, arabicBold, Layout.Alignment.ALIGN_CENTER)
                rx -= colEnds; drawRtlText(canvas, "إرسال", rx, y + 6f, colEnds, 9.5f, COLOR_WHITE, arabicBold, Layout.Alignment.ALIGN_CENTER)
                rx -= colArrows; drawRtlText(canvas, "سهم", rx, y + 6f, colArrows, 9.5f, COLOR_WHITE, arabicBold, Layout.Alignment.ALIGN_CENTER)
                rx -= colAvg; drawRtlText(canvas, "المعدل", rx, y + 6f, colAvg, 9.5f, COLOR_WHITE, arabicBold, Layout.Alignment.ALIGN_CENTER)
                rx -= colX10; drawRtlText(canvas, "X/10+", rx, y + 6f, colX10, 9.5f, COLOR_WHITE, arabicBold, Layout.Alignment.ALIGN_CENTER)
                rx -= colScore; drawRtlText(canvas, "المجموع", rx, y + 6f, colScore, 9.5f, COLOR_GOLD, arabicBold, Layout.Alignment.ALIGN_CENTER)
                return y + h + 2f
            }

            if (rounds.isEmpty()) {
                drawRtlText(
                    canvas,
                    "لا توجد جولات محفوظة ضمن هذا التقرير بعد.",
                    MARGIN,
                    cursorY + 12f,
                    CONTENT_WIDTH,
                    11.5f,
                    COLOR_MUTED,
                    arabicRegular,
                    Layout.Alignment.ALIGN_CENTER
                )
            } else {
                cursorY = drawTableHeader(cursorY)
                val rowHeight = 32f
                rounds.forEachIndexed { idx, round ->
                    if (cursorY + rowHeight > PAGE_HEIGHT - 54f) {
                        cursorY = nextPage()
                        cursorY = drawTableHeader(cursorY)
                    }
                    if (idx % 2 == 1) {
                        bgPaint.color = COLOR_ROW_ALT
                        canvas.drawRect(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cursorY + rowHeight, bgPaint)
                    }
                    strokePaint.color = Color.parseColor("#E2E8F0")
                    strokePaint.strokeWidth = 0.6f
                    canvas.drawLine(MARGIN, cursorY + rowHeight, PAGE_WIDTH - MARGIN, cursorY + rowHeight, strokePaint)

                    val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = COLOR_SLATE
                        textSize = 10.5f
                        typeface = numericBold
                        textAlign = Paint.Align.CENTER
                    }
                    val baseY = cursorY + rowHeight / 2f + 4f

                    var rx = PAGE_WIDTH - MARGIN
                    rx -= colTitle
                    val label = if (round.playerName.isNotBlank() && playerName.isBlank()) {
                        "${round.title} (${round.playerName})"
                    } else round.title
                    drawRtlText(
                        canvas,
                        label.take(28),
                        rx + 4f,
                        cursorY + 7f,
                        colTitle - 8f,
                        9.5f,
                        COLOR_NAVY,
                        arabicBold,
                        Layout.Alignment.ALIGN_NORMAL
                    )

                    rx -= colDate
                    val dStr = if (round.createdAtMillis > 0L) rowDateFormat.format(Date(round.createdAtMillis)) else "-"
                    canvas.drawText(dStr, rx + colDate / 2f, baseY, numPaint)

                    rx -= colDist
                    canvas.drawText("${round.distanceMeters}m", rx + colDist / 2f, baseY, numPaint)

                    rx -= colEnds
                    canvas.drawText("${round.endsCount}", rx + colEnds / 2f, baseY, numPaint)

                    rx -= colArrows
                    canvas.drawText("${round.arrowsCount}", rx + colArrows / 2f, baseY, numPaint)

                    rx -= colAvg
                    canvas.drawText(String.format(Locale.US, "%.2f", round.averageArrow), rx + colAvg / 2f, baseY, numPaint)

                    rx -= colX10
                    canvas.drawText("${round.xCount}/${round.tenCount}", rx + colX10 / 2f, baseY, numPaint)

                    rx -= colScore
                    numPaint.color = COLOR_BLUE_ACCENT
                    numPaint.textSize = 12f
                    canvas.drawText("${round.totalScore}", rx + colScore / 2f, baseY, numPaint)

                    cursorY += rowHeight
                }

                // Grand Total Footer Strip
                if (cursorY + 38f > PAGE_HEIGHT - 54f) {
                    cursorY = nextPage()
                }
                bgPaint.color = Color.parseColor("#EEF2FF")
                canvas.drawRoundRect(RectF(MARGIN, cursorY + 6f, PAGE_WIDTH - MARGIN, cursorY + 36f), 6f, 6f, bgPaint)
                strokePaint.color = COLOR_BLUE_ACCENT
                strokePaint.strokeWidth = 1f
                canvas.drawRoundRect(RectF(MARGIN, cursorY + 6f, PAGE_WIDTH - MARGIN, cursorY + 36f), 6f, 6f, strokePaint)

                drawRtlText(
                    canvas,
                    "الإجمالي الكلي: $totalRounds جولة • $totalEnds إرسال • $totalArrows سهم • معدل ${String.format(Locale.US, "%.2f", overallAvg)}",
                    MARGIN + colScore + 10f,
                    cursorY + 13f,
                    CONTENT_WIDTH - colScore - 20f,
                    10.5f,
                    COLOR_NAVY,
                    arabicBold,
                    Layout.Alignment.ALIGN_NORMAL
                )
                val finalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_GREEN_ACCENT
                    textSize = 13f
                    typeface = numericBold
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("$totalPoints", MARGIN + colScore / 2f, cursorY + 25f, finalPaint)
            }

            finishPage()
            FileOutputStream(outFile).use { stream ->
                document.writeTo(stream)
            }
        } finally {
            document.close()
        }
        return outFile
    }

    private fun drawRtlText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        width: Float,
        textSize: Float,
        color: Int,
        typeface: Typeface,
        align: Layout.Alignment
    ) {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.textSize = textSize
            this.color = color
            this.typeface = typeface
        }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(10))
            .setAlignment(align)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }
}
