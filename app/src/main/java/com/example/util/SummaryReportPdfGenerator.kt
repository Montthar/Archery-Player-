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
import com.example.data.BowType
import com.example.data.PlayerProfile
import com.example.data.TargetFaceType
import com.example.data.WeatherCondition
import com.example.data.parseHitTriple
import com.example.data.tokenToPoints
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object SummaryReportPdfGenerator {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 30f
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
        rounds: List<ArcheryRound>,
        players: List<PlayerProfile> = emptyList(),
        includePlayerPhoto: Boolean = true,
        contentMode: PdfContentMode = PdfContentMode.BOTH
    ): File {
        val pdfDir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
        pdfDir.listFiles()?.forEach { file ->
            if (file.lastModified() < cutoff) file.delete()
        }

        val now = System.currentTimeMillis()
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(now))
        val outFile = File(pdfDir, "archery_full_report_${stamp}.pdf")

        val arabicRegular = runCatching {
            ResourcesCompat.getFont(context, R.font.cairo)
        }.getOrNull() ?: Typeface.DEFAULT
        val arabicBold = Typeface.create(arabicRegular, Typeface.BOLD)
        val numericRegular = runCatching {
            ResourcesCompat.getFont(context, R.font.barlow_condensed)
        }.getOrNull() ?: Typeface.DEFAULT_BOLD
        val numericBold = Typeface.create(numericRegular, Typeface.BOLD)

        val dateFormatted = SimpleDateFormat("dd/MM/yyyy  HH:mm", Locale.US).format(Date(now))
        val roundDateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US)

        val playersById = players.associateBy { it.id }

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
                canvas.drawLine(MARGIN, PAGE_HEIGHT - 36f, PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 36f, strokePaint)
                val pPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_MUTED
                    textSize = 9.5f
                    typeface = numericRegular
                    textAlign = Paint.Align.LEFT
                }
                canvas.drawText("Page $pageNumber  •  $dateFormatted", MARGIN, PAGE_HEIGHT - 20f, pPaint)
                drawRtlText(
                    canvas,
                    "تقرير الإرسالات الكامل — Archery Player",
                    MARGIN,
                    PAGE_HEIGHT - 30f,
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
                canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 44f, bgPaint)
                bgPaint.color = COLOR_GOLD
                canvas.drawRect(0f, 44f, PAGE_WIDTH.toFloat(), 47f, bgPaint)
                drawRtlText(
                    canvas,
                    "$title — تابع تفاصيل اللاعبين والإرسالات",
                    MARGIN,
                    12f,
                    CONTENT_WIDTH,
                    12.5f,
                    COLOR_WHITE,
                    arabicBold,
                    Layout.Alignment.ALIGN_NORMAL
                )
                return 62f
            }

            // Hero Header
            bgPaint.color = COLOR_NAVY
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 98f, bgPaint)
            bgPaint.color = COLOR_GOLD
            canvas.drawRect(0f, 98f, PAGE_WIDTH.toFloat(), 102f, bgPaint)

            val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_GOLD
                textSize = 14f
                typeface = numericBold
                textAlign = Paint.Align.LEFT
            }
            canvas.drawText("ARCHERY PLAYER", MARGIN, 34f, brandPaint)
            val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_LIGHT_TEXT
                textSize = 9.5f
                typeface = numericRegular
                textAlign = Paint.Align.LEFT
            }
            canvas.drawText(dateFormatted, MARGIN, 50f, datePaint)

            drawRtlText(
                canvas,
                title,
                MARGIN + 128f,
                20f,
                CONTENT_WIDTH - 128f,
                18f,
                COLOR_WHITE,
                arabicBold,
                Layout.Alignment.ALIGN_NORMAL
            )
            val subtitle = buildString {
                if (playerName.isNotBlank()) append("اللاعب: $playerName   •   ")
                append("الجولات: $totalRounds   •   الإرسالات: $totalEnds   •   السهام: $totalArrows")
            }
            drawRtlText(
                canvas,
                subtitle,
                MARGIN,
                58f,
                CONTENT_WIDTH,
                11.5f,
                COLOR_GOLD,
                arabicBold,
                Layout.Alignment.ALIGN_NORMAL
            )

            var cursorY = 118f

            // Overall KPI Card
            val cardRect = RectF(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cursorY + 96f)
            bgPaint.color = COLOR_NAVY_CARD
            canvas.drawRoundRect(cardRect, 14f, 14f, bgPaint)

            val kpis = listOf(
                Triple("الجولات", "$totalRounds", Color.WHITE),
                Triple("الإرسالات", "$totalEnds", Color.parseColor("#38BDF8")),
                Triple("السهام", "$totalArrows", Color.parseColor("#4ADE80")),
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
                val cy = cursorY + 10f + row * 41f
                drawRtlText(canvas, label, cx, cy, cellW - 4f, 9f, COLOR_LIGHT_TEXT, arabicRegular, Layout.Alignment.ALIGN_CENTER)
                val vPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = color
                    textSize = if (idx == 7) 12f else 15f
                    typeface = numericBold
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(value, cx + (cellW - 4f) / 2f, cy + 29f, vPaint)
            }
            cursorY += 114f

            if (rounds.isEmpty()) {
                drawRtlText(
                    canvas,
                    "لا توجد جولات مسجلة ضمن هذا التقرير بعد.",
                    MARGIN,
                    cursorY + 12f,
                    CONTENT_WIDTH,
                    12f,
                    COLOR_MUTED,
                    arabicRegular,
                    Layout.Alignment.ALIGN_CENTER
                )
            } else {
                // Group rounds by player so every player's photo, description, rounds, AND every single end are included!
                val grouped = rounds.groupBy { it.playerId.ifBlank { "__unassigned__" } }
                grouped.forEach { (playerIdKey, playerRounds) ->
                    val profile = playersById[playerIdKey]
                    val displayName = profile?.name?.ifBlank { null }
                        ?: playerRounds.firstOrNull { it.playerName.isNotBlank() }?.playerName
                        ?: playerName.ifBlank { "بدون لاعب محدد" }

                    val hasPhoto = includePlayerPhoto && !profile?.photoPath.isNullOrBlank()
                    val headerHeight = if (hasPhoto) 66f else if (!profile?.description.isNullOrBlank()) 56f else 44f
                    if (cursorY + headerHeight + 60f > PAGE_HEIGHT - 46f) {
                        cursorY = nextPage()
                    }

                    // Player Header Card
                    val pRect = RectF(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cursorY + headerHeight)
                    bgPaint.color = Color.parseColor("#EEF2FF")
                    canvas.drawRoundRect(pRect, 10f, 10f, bgPaint)
                    strokePaint.color = COLOR_BLUE_ACCENT
                    strokePaint.strokeWidth = 1f
                    canvas.drawRoundRect(pRect, 10f, 10f, strokePaint)

                    var textRightInset = 12f
                    if (hasPhoto && profile != null) {
                        val bmp = PlayerPhotoHelper.loadCircularBitmap(profile.photoPath, 96)
                        if (bmp != null) {
                            val d = 46f
                            val left = PAGE_WIDTH - MARGIN - 12f - d
                            val top = cursorY + (headerHeight - d) / 2f
                            canvas.drawBitmap(bmp, null, RectF(left, top, left + d, top + d), null)
                            strokePaint.color = COLOR_GOLD
                            strokePaint.strokeWidth = 2f
                            canvas.drawCircle(left + d / 2f, top + d / 2f, d / 2f, strokePaint)
                            bmp.recycle()
                            textRightInset = 68f
                        }
                    }

                    val pTotalArrows = playerRounds.sumOf { it.arrowsCount }
                    val pTotalEnds = playerRounds.sumOf { it.endsCount }
                    val pTotalPoints = playerRounds.sumOf { it.totalScore }
                    val pAvg = if (pTotalArrows > 0) pTotalPoints.toDouble() / pTotalArrows.toDouble() else 0.0

                    val textWidth = CONTENT_WIDTH - textRightInset - 120f
                    drawRtlText(
                        canvas,
                        displayName,
                        MARGIN + 112f,
                        cursorY + 8f,
                        textWidth,
                        13.5f,
                        COLOR_NAVY,
                        arabicBold,
                        Layout.Alignment.ALIGN_NORMAL
                    )
                    val metaText = buildList {
                        profile?.let {
                            add(BowType.safeFrom(it.bowType).labelAr)
                            if (it.clubOrNote.isNotBlank()) add(it.clubOrNote)
                        }
                        add("${playerRounds.size} جولة • $pTotalEnds إرسال • $pTotalArrows سهم")
                    }.joinToString("  •  ")
                    drawRtlText(
                        canvas,
                        metaText,
                        MARGIN + 112f,
                        cursorY + 26f,
                        textWidth,
                        9f,
                        COLOR_SLATE,
                        arabicRegular,
                        Layout.Alignment.ALIGN_NORMAL
                    )
                    if (!profile?.description.isNullOrBlank()) {
                        drawRtlText(
                            canvas,
                            profile!!.description.take(80),
                            MARGIN + 112f,
                            cursorY + 41f,
                            textWidth,
                            8.5f,
                            COLOR_MUTED,
                            arabicRegular,
                            Layout.Alignment.ALIGN_NORMAL
                        )
                    }

                    // Player Totals Badge on left
                    val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = COLOR_BLUE_ACCENT
                        textSize = 14f
                        typeface = numericBold
                        textAlign = Paint.Align.CENTER
                    }
                    canvas.drawText("$pTotalPoints", MARGIN + 54f, cursorY + headerHeight / 2f + 1f, badgePaint)
                    val avgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = COLOR_SLATE
                        textSize = 9.5f
                        typeface = numericRegular
                        textAlign = Paint.Align.CENTER
                    }
                    canvas.drawText("avg ${String.format(Locale.US, "%.2f", pAvg)}", MARGIN + 54f, cursorY + headerHeight / 2f + 15f, avgPaint)

                    cursorY += headerHeight + 8f

                    // Render EVERY round + EVERY end (E1, E2, ...)
                    playerRounds.forEach { round ->
                        if (cursorY + 62f > PAGE_HEIGHT - 46f) {
                            cursorY = nextPage()
                        }

                        val rDate = if (round.createdAtMillis > 0L) roundDateFormat.format(Date(round.createdAtMillis)) else ""
                        val rWeather = WeatherCondition.safeFrom(round.weather).labelAr
                        val rHeaderH = 26f
                        bgPaint.color = COLOR_NAVY
                        canvas.drawRoundRect(RectF(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cursorY + rHeaderH), 5f, 5f, bgPaint)

                        drawRtlText(
                            canvas,
                            "${round.title}  •  ${round.distanceMeters}م  •  $rWeather${if (rDate.isNotBlank()) "  •  $rDate" else ""}",
                            MARGIN + 110f,
                            cursorY + 5f,
                            CONTENT_WIDTH - 118f,
                            9.5f,
                            COLOR_WHITE,
                            arabicBold,
                            Layout.Alignment.ALIGN_NORMAL
                        )
                        val rScorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = COLOR_GOLD
                            textSize = 11f
                            typeface = numericBold
                            textAlign = Paint.Align.LEFT
                        }
                        canvas.drawText(
                            "${round.totalScore} pts (${String.format(Locale.US, "%.2f", round.averageArrow)})",
                            MARGIN + 8f,
                            cursorY + 17f,
                            rScorePaint
                        )
                        cursorY += rHeaderH + 2f

                        val endsList = round.parsedEnds.filter { it.isNotEmpty() }
                        val showTarget = contentMode == PdfContentMode.TARGET_ONLY || contentMode == PdfContentMode.BOTH
                        val showTable = contentMode == PdfContentMode.SCORES_ONLY || contentMode == PdfContentMode.BOTH

                        if (showTarget) {
                            val faceType = TargetFaceType.safeFrom(round.targetFace)
                            val rawDots = round.arrowHits.mapNotNull { parseHitTriple(it) }
                            val (resolvedDots, isEstimated) = ScorePdfExporter.resolveTargetDots(faceType, rawDots, endsList)
                            if (resolvedDots.isNotEmpty()) {
                                val boxH = if (contentMode == PdfContentMode.TARGET_ONLY) 190f else 128f
                                if (cursorY + boxH > PAGE_HEIGHT - 46f) {
                                    cursorY = nextPage()
                                }
                                val boxRect = RectF(MARGIN, cursorY + 2f, PAGE_WIDTH - MARGIN, cursorY + boxH)
                                bgPaint.color = COLOR_ROW_ALT
                                canvas.drawRoundRect(boxRect, 8f, 8f, bgPaint)
                                strokePaint.color = COLOR_BORDER
                                strokePaint.strokeWidth = 0.6f
                                canvas.drawRoundRect(boxRect, 8f, 8f, strokePaint)

                                val targetRadius = if (contentMode == PdfContentMode.TARGET_ONLY) 74f else 50f
                                val targetCx = if (contentMode == PdfContentMode.TARGET_ONLY) MARGIN + 100f else MARGIN + 72f
                                val targetCy = cursorY + boxH / 2f + 1f
                                ScorePdfExporter.drawTargetFaceOnPdf(
                                    canvas = canvas,
                                    cx = targetCx,
                                    cy = targetCy,
                                    radius = targetRadius,
                                    faceType = faceType,
                                    dots = resolvedDots,
                                    showLarge = contentMode == PdfContentMode.TARGET_ONLY
                                )

                                val textX = if (contentMode == PdfContentMode.TARGET_ONLY) MARGIN + 196f else MARGIN + 140f
                                val textW = PAGE_WIDTH - MARGIN - textX - 10f
                                drawRtlText(
                                    canvas,
                                    "توزيع السهام على لوح الهدف (${resolvedDots.size} سهم)",
                                    textX,
                                    cursorY + if (contentMode == PdfContentMode.TARGET_ONLY) 38f else 22f,
                                    textW,
                                    10.5f,
                                    COLOR_NAVY,
                                    arabicBold,
                                    Layout.Alignment.ALIGN_NORMAL
                                )
                                drawRtlText(
                                    canvas,
                                    "X: ${round.xCount}  •  10+: ${round.tenCount}  •  M: ${round.missCount}  •  الإرسالات: ${round.endsCount}",
                                    textX,
                                    cursorY + if (contentMode == PdfContentMode.TARGET_ONLY) 66f else 48f,
                                    textW,
                                    9.5f,
                                    COLOR_BLUE_ACCENT,
                                    arabicBold,
                                    Layout.Alignment.ALIGN_NORMAL
                                )
                                drawRtlText(
                                    canvas,
                                    if (isEstimated) "مواقع تقريبية داخل كل حلقة (سُجلت من لوحة الأرقام)" else "مواقع الإصابة الفعلية على لوح الهدف",
                                    textX,
                                    cursorY + if (contentMode == PdfContentMode.TARGET_ONLY) 92f else 72f,
                                    textW,
                                    8.5f,
                                    COLOR_MUTED,
                                    arabicRegular,
                                    Layout.Alignment.ALIGN_NORMAL
                                )
                                cursorY += boxH + 4f
                            }
                        }

                        if (showTable) {
                            var running = 0
                            val rowH = 24f
                            endsList.forEachIndexed { eIdx, tokens ->
                                if (cursorY + rowH > PAGE_HEIGHT - 46f) {
                                    cursorY = nextPage()
                                }
                                val endSum = tokens.sumOf { tokenToPoints(it) }
                                running += endSum

                                if (eIdx % 2 == 1) {
                                    bgPaint.color = COLOR_ROW_ALT
                                    canvas.drawRect(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cursorY + rowH, bgPaint)
                                }
                                strokePaint.color = Color.parseColor("#E2E8F0")
                                strokePaint.strokeWidth = 0.5f
                                canvas.drawLine(MARGIN, cursorY + rowH, PAGE_WIDTH - MARGIN, cursorY + rowH, strokePaint)

                                val baseY = cursorY + rowH / 2f + 3.5f
                                val idxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = COLOR_NAVY
                                    textSize = 10.5f
                                    typeface = numericBold
                                    textAlign = Paint.Align.CENTER
                                }
                                canvas.drawText("E${eIdx + 1}", PAGE_WIDTH - MARGIN - 22f, baseY, idxPaint)

                                // Compact color-coded arrow badges
                                drawCompactBadges(
                                    canvas = canvas,
                                    tokens = tokens,
                                    areaLeft = MARGIN + 106f,
                                    areaRight = PAGE_WIDTH - MARGIN - 46f,
                                    centerY = cursorY + rowH / 2f,
                                    numericBold = numericBold
                                )

                                val endPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = COLOR_SLATE
                                    textSize = 10.5f
                                    typeface = numericBold
                                    textAlign = Paint.Align.CENTER
                                }
                                canvas.drawText("$endSum", MARGIN + 74f, baseY, endPaint)

                                val cumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = COLOR_BLUE_ACCENT
                                    textSize = 10.5f
                                    typeface = numericBold
                                    textAlign = Paint.Align.CENTER
                                }
                                canvas.drawText("($running)", MARGIN + 30f, baseY, cumPaint)

                                cursorY += rowH

                                val endNoteText = round.noteForEnd(eIdx).trim()
                                if (endNoteText.isNotBlank()) {
                                    val noteH = 16f
                                    if (cursorY + noteH > PAGE_HEIGHT - 46f) {
                                        cursorY = nextPage()
                                    }
                                    bgPaint.color = Color.parseColor("#FEF9C3")
                                    canvas.drawRect(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cursorY + noteH, bgPaint)
                                    drawRtlText(
                                        canvas,
                                        "ملاحظة E${eIdx + 1}: $endNoteText",
                                        MARGIN + 10f,
                                        cursorY + 3f,
                                        CONTENT_WIDTH - 20f,
                                        8.2f,
                                        Color.parseColor("#92400E"),
                                        arabicRegular,
                                        Layout.Alignment.ALIGN_NORMAL
                                    )
                                    cursorY += noteH
                                }
                            }
                        }

                        if (round.notes.isNotBlank()) {
                            if (cursorY + 20f > PAGE_HEIGHT - 46f) cursorY = nextPage()
                            drawRtlText(
                                canvas,
                                "ملاحظة: ${round.notes}",
                                MARGIN + 8f,
                                cursorY + 3f,
                                CONTENT_WIDTH - 16f,
                                8.5f,
                                COLOR_MUTED,
                                arabicRegular,
                                Layout.Alignment.ALIGN_NORMAL
                            )
                            cursorY += 16f
                        }

                        cursorY += 8f
                    }
                    cursorY += 6f
                }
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

    private fun drawCompactBadges(
        canvas: Canvas,
        tokens: List<String>,
        areaLeft: Float,
        areaRight: Float,
        centerY: Float,
        numericBold: Typeface
    ) {
        if (tokens.isEmpty()) return
        val availableW = areaRight - areaLeft
        val step = (availableW / tokens.size.coerceAtLeast(1)).coerceAtMost(22f)
        val r = (step * 0.42f).coerceIn(6.5f, 8.8f)
        val span = step * tokens.size
        val startX = areaLeft + (availableW - span) / 2f + step / 2f

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.6f
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = numericBold
            textAlign = Paint.Align.CENTER
            textSize = (r * 1.15f).coerceIn(7f, 9.5f)
        }
        tokens.forEachIndexed { i, tok ->
            val cx = startX + i * step
            val (bg, fg) = badgeColors(tok)
            fillPaint.color = bg
            canvas.drawCircle(cx, centerY, r, fillPaint)
            strokePaint.color = if (bg == Color.WHITE) COLOR_MUTED else Color.argb(60, 0, 0, 0)
            canvas.drawCircle(cx, centerY, r, strokePaint)
            textPaint.color = fg
            val offset = (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText(tok.uppercase(), cx, centerY - offset, textPaint)
        }
    }

    private fun badgeColors(token: String): Pair<Int, Int> = when (token.uppercase()) {
        "X", "10", "9" -> Color.parseColor("#FACC15") to Color.parseColor("#0F172A")
        "8", "7" -> Color.parseColor("#EF4444") to Color.WHITE
        "6", "5" -> Color.parseColor("#0284C7") to Color.WHITE
        "4", "3" -> Color.parseColor("#1E293B") to Color.WHITE
        "2", "1" -> Color.WHITE to Color.parseColor("#0F172A")
        else -> Color.parseColor("#94A3B8") to Color.parseColor("#0F172A")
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
