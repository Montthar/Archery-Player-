package com.example.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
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
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.ActiveSession
import com.example.data.ArcheryRound
import com.example.data.RoundType
import com.example.data.TargetFaceType
import com.example.data.WeatherCondition
import com.example.data.parseHitTriple
import com.example.data.tokenToPoints
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PdfRoundReport(
    val title: String,
    val playerName: String,
    val roundTypeLabel: String,
    val distanceMeters: Int,
    val targetFace: TargetFaceType,
    val weatherLabel: String,
    val bowName: String,
    val arrowsPerEnd: Int,
    val totalEndsPlanned: Int,
    val endsCount: Int,
    val arrowsCount: Int,
    val totalScore: Int,
    val maxPossibleScore: Int,
    val averageArrow: Double,
    val xCount: Int,
    val tenPlusXCount: Int,
    val missCount: Int,
    val notes: String,
    val ends: List<List<String>>,
    val hitDots: List<Triple<Float, Float, String>>,
    val dateMillis: Long,
    val playerDescription: String = "",
    val playerPhotoPath: String = "",
    val endNotes: List<String> = emptyList()
)

fun ArcheryRound.toPdfReport(player: com.example.data.PlayerProfile? = null): PdfRoundReport {
    val planned = (arrowsPerEnd * totalEnds).coerceAtLeast(arrowsCount)
    val parsed = parsedEnds.filter { it.isNotEmpty() }
    val dots = arrowHits.mapNotNull { parseHitTriple(it) }
    return PdfRoundReport(
        title = title.ifBlank { "جولة رماية" },
        playerName = player?.name?.ifBlank { playerName } ?: playerName,
        roundTypeLabel = RoundType.safeFrom(roundType).labelAr,
        distanceMeters = distanceMeters.toInt(),
        targetFace = TargetFaceType.safeFrom(targetFace),
        weatherLabel = WeatherCondition.safeFrom(weather).labelAr,
        bowName = bowName,
        arrowsPerEnd = arrowsPerEnd.toInt().coerceAtLeast(1),
        totalEndsPlanned = totalEnds.toInt().coerceAtLeast(parsed.size),
        endsCount = endsCount.toInt().coerceAtLeast(parsed.size),
        arrowsCount = arrowsCount.toInt(),
        totalScore = totalScore.toInt(),
        maxPossibleScore = (planned * 10L).toInt().coerceAtLeast(10),
        averageArrow = averageArrow,
        xCount = xCount.toInt(),
        tenPlusXCount = tenCount.toInt(),
        missCount = missCount.toInt(),
        notes = notes,
        ends = parsed,
        hitDots = dots,
        dateMillis = if (createdAtMillis > 0L) createdAtMillis else System.currentTimeMillis(),
        playerDescription = player?.description.orEmpty(),
        playerPhotoPath = player?.photoPath.orEmpty(),
        endNotes = endNotes
    )
}

fun ActiveSession.toPdfReport(player: com.example.data.PlayerProfile? = null): PdfRoundReport {
    val displayEnds = allEndsForDisplay.filter { it.isNotEmpty() }
    val dots = allRecordedArrows.mapNotNull { shot ->
        val x = shot.normX
        val y = shot.normY
        if (x != null && y != null) Triple(x, y, shot.token) else null
    }
    return PdfRoundReport(
        title = title.ifBlank { "جولة رماية" },
        playerName = player?.name?.ifBlank { playerName } ?: playerName,
        roundTypeLabel = roundType.labelAr,
        distanceMeters = distanceMeters,
        targetFace = targetFace,
        weatherLabel = weather.labelAr,
        bowName = bowName,
        arrowsPerEnd = arrowsPerEnd,
        totalEndsPlanned = totalEnds,
        endsCount = displayEnds.size,
        arrowsCount = totalArrowsRecorded,
        totalScore = totalScore,
        maxPossibleScore = maxPossibleScore.coerceAtLeast(10),
        averageArrow = averageArrow,
        xCount = xCount,
        tenPlusXCount = tenPlusXCount,
        missCount = missCount,
        notes = notes,
        ends = displayEnds.map { end -> end.map { it.token } },
        hitDots = dots,
        dateMillis = System.currentTimeMillis(),
        playerDescription = player?.description.orEmpty(),
        playerPhotoPath = player?.photoPath.orEmpty(),
        endNotes = displayEnds.indices.map { idx -> endNotes[idx].orEmpty() }
    )
}

enum class PdfContentMode(
    val labelAr: String,
    val descAr: String,
    val labelEn: String,
    val descEn: String
) {
    SCORES_ONLY(
        "السكورات فقط",
        "جدول الإرسالات والمجموع التراكمي نفس التطبيق",
        "Scores Only",
        "End-by-end scorecard table with running totals"
    ),
    TARGET_ONLY(
        "على لوح الهدف فقط",
        "تمثيل الأسهم على وجه الهدف بدون جدول",
        "Target Face Only",
        "Visual arrow plot on target face without table"
    ),
    BOTH(
        "الكل معاً",
        "جدول السكورات + التمثيل على لوح الهدف",
        "Both Combined",
        "Scorecard table plus arrow plot on target face"
    )
}

object ScorePdfExporter {
    private const val PAGE_WIDTH = 595 // A4 pt
    private const val PAGE_HEIGHT = 842 // A4 pt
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

    suspend fun createSingleRoundPdf(
        context: Context,
        report: PdfRoundReport,
        includePlayerPhoto: Boolean = true,
        contentMode: PdfContentMode = PdfContentMode.BOTH
    ): File = withContext(Dispatchers.IO) {
        generatePdfFile(context, report, includePlayerPhoto, contentMode)
    }

    suspend fun createSummaryReportPdf(
        context: Context,
        title: String,
        playerName: String,
        rounds: List<ArcheryRound>,
        players: List<com.example.data.PlayerProfile> = emptyList(),
        includePlayerPhoto: Boolean = true,
        contentMode: PdfContentMode = PdfContentMode.BOTH
    ): File = withContext(Dispatchers.IO) {
        SummaryReportPdfGenerator.generate(context, title, playerName, rounds, players, includePlayerPhoto, contentMode)
    }

    suspend fun copyPdfToUri(
        context: Context,
        pdfFile: File,
        targetUri: android.net.Uri
    ) = withContext(Dispatchers.IO) {
        val out = context.contentResolver.openOutputStream(targetUri)
            ?: throw IllegalStateException("Could not open destination URI")
        out.use { output ->
            pdfFile.inputStream().use { input ->
                input.copyTo(output)
            }
        }
    }

    fun sharePdfFile(
        context: Context,
        pdfFile: File,
        subject: String,
        message: String
    ) {
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, pdfFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, message)
            clipData = ClipData.newRawUri(pdfFile.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, context.getString(R.string.pdf_share_chooser)).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }

    suspend fun exportAndShare(
        context: Context,
        report: PdfRoundReport,
        includePlayerPhoto: Boolean = true,
        contentMode: PdfContentMode = PdfContentMode.BOTH
    ): Result<Unit> = runCatching {
        val pdfFile = createSingleRoundPdf(context, report, includePlayerPhoto, contentMode)
        sharePdfFile(
            context = context,
            pdfFile = pdfFile,
            subject = "Archery Player - ${report.title}",
            message = "ملخص جولة ${report.title}${if (report.playerName.isNotBlank()) " - اللاعب: ${report.playerName}" else ""} | المجموع: ${report.totalScore}/${report.maxPossibleScore}"
        )
    }

    internal fun generatePdfFile(
        context: Context,
        report: PdfRoundReport,
        includePlayerPhoto: Boolean = true,
        contentMode: PdfContentMode = PdfContentMode.BOTH
    ): File {
        val pdfDir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        // Remove stale generated PDFs older than 24 hours
        val cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
        pdfDir.listFiles()?.forEach { file ->
            if (file.lastModified() < cutoff) file.delete()
        }

        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(report.dateMillis))
        val outFile = File(pdfDir, "archery_scorecard_${stamp}.pdf")

        val arabicRegular = runCatching {
            ResourcesCompat.getFont(context, R.font.cairo)
        }.getOrNull() ?: Typeface.DEFAULT
        val arabicBold = Typeface.create(arabicRegular, Typeface.BOLD)
        val numericRegular = runCatching {
            ResourcesCompat.getFont(context, R.font.barlow_condensed)
        }.getOrNull() ?: Typeface.DEFAULT_BOLD
        val numericBold = Typeface.create(numericRegular, Typeface.BOLD)

        val dateFormatted = SimpleDateFormat("dd/MM/yyyy  HH:mm", Locale.US).format(Date(report.dateMillis))

        val document = PdfDocument()
        try {
            var pageNumber = 1
            var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            var page = document.startPage(pageInfo)
            var canvas = page.canvas

            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

            fun finishCurrentPage() {
                drawFooter(canvas, arabicRegular, numericRegular, pageNumber, dateFormatted)
                document.finishPage(page)
            }

            fun startNextPage(): Float {
                finishCurrentPage()
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                page = document.startPage(pageInfo)
                canvas = page.canvas
                // Compact continuation header
                bgPaint.color = COLOR_NAVY
                canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 46f, bgPaint)
                bgPaint.color = COLOR_GOLD
                canvas.drawRect(0f, 46f, PAGE_WIDTH.toFloat(), 49f, bgPaint)
                drawRtlText(
                    canvas = canvas,
                    text = "${report.title} — تابع جدول الإرسالات",
                    x = MARGIN,
                    y = 13f,
                    width = CONTENT_WIDTH,
                    textSize = 13f,
                    color = COLOR_WHITE,
                    typeface = arabicBold,
                    align = Layout.Alignment.ALIGN_NORMAL
                )
                return 66f
            }

            // 1. Hero Header Banner
            bgPaint.color = COLOR_NAVY
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 112f, bgPaint)
            bgPaint.color = COLOR_GOLD
            canvas.drawRect(0f, 112f, PAGE_WIDTH.toFloat(), 116f, bgPaint)

            // Brand tag on left (LTR)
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

            // Optional circular player photo in hero banner
            var headerPhotoInset = 0f
            if (includePlayerPhoto && report.playerPhotoPath.isNotBlank()) {
                val bmp = PlayerPhotoHelper.loadCircularBitmap(report.playerPhotoPath, 128)
                if (bmp != null) {
                    val d = 58f
                    val left = PAGE_WIDTH - MARGIN - d
                    val top = 24f
                    canvas.drawBitmap(bmp, null, RectF(left, top, left + d, top + d), null)
                    strokePaint.color = COLOR_GOLD
                    strokePaint.strokeWidth = 2.2f
                    canvas.drawCircle(left + d / 2f, top + d / 2f, d / 2f, strokePaint)
                    bmp.recycle()
                    headerPhotoInset = d + 14f
                }
            }

            // Round title & subtitle on right (RTL)
            drawRtlText(
                canvas = canvas,
                text = report.title,
                x = MARGIN + 130f,
                y = 20f,
                width = CONTENT_WIDTH - 130f - headerPhotoInset,
                textSize = 19f,
                color = COLOR_WHITE,
                typeface = arabicBold,
                align = Layout.Alignment.ALIGN_NORMAL
            )
            val subtitleParts = buildList {
                if (report.playerName.isNotBlank()) add("اللاعب: ${report.playerName}")
                add("${report.distanceMeters}م")
                add(report.roundTypeLabel)
            }.joinToString("  •  ")
            drawRtlText(
                canvas = canvas,
                text = subtitleParts,
                x = MARGIN,
                y = 54f,
                width = CONTENT_WIDTH - headerPhotoInset,
                textSize = 11.5f,
                color = COLOR_GOLD,
                typeface = arabicBold,
                align = Layout.Alignment.ALIGN_NORMAL
            )
            val metaLine = buildList {
                add("الهدف: ${report.targetFace.labelAr}")
                add("الحالة: ${report.weatherLabel}")
                if (report.bowName.isNotBlank()) add("القوس: ${report.bowName}")
                if (report.playerDescription.isNotBlank()) add(report.playerDescription.take(40))
            }.joinToString("  •  ")
            drawRtlText(
                canvas = canvas,
                text = metaLine,
                x = MARGIN,
                y = 78f,
                width = CONTENT_WIDTH - headerPhotoInset,
                textSize = 10f,
                color = COLOR_LIGHT_TEXT,
                typeface = arabicRegular,
                align = Layout.Alignment.ALIGN_NORMAL
            )

            var cursorY = 132f

            // 2. Hero Score Summary Card
            val heroCardRect = RectF(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cursorY + 94f)
            bgPaint.color = COLOR_NAVY_CARD
            canvas.drawRoundRect(heroCardRect, 14f, 14f, bgPaint)

            // Total score block on the right
            val totalBoxLeft = PAGE_WIDTH - MARGIN - 150f
            drawRtlText(
                canvas = canvas,
                text = "المجموع الكلي",
                x = totalBoxLeft,
                y = cursorY + 12f,
                width = 136f,
                textSize = 10.5f,
                color = COLOR_LIGHT_TEXT,
                typeface = arabicRegular,
                align = Layout.Alignment.ALIGN_CENTER
            )
            val scorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_GOLD
                textSize = 36f
                typeface = numericBold
                textAlign = Paint.Align.CENTER
            }
            val totalCenterX = totalBoxLeft + 68f
            canvas.drawText("${report.totalScore}", totalCenterX, cursorY + 62f, scorePaint)
            val maxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_LIGHT_TEXT
                textSize = 11f
                typeface = numericRegular
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("/ ${report.maxPossibleScore}", totalCenterX, cursorY + 79f, maxPaint)

            // Vertical divider inside hero card
            strokePaint.color = Color.parseColor("#334155")
            strokePaint.strokeWidth = 1f
            canvas.drawLine(totalBoxLeft - 6f, cursorY + 14f, totalBoxLeft - 6f, cursorY + 80f, strokePaint)

            // 6 compact metric cells (2 rows × 3 cols) on the left of the card
            val metricsLeft = MARGIN + 12f
            val metricsWidth = (totalBoxLeft - 18f) - metricsLeft
            val cellW = metricsWidth / 3f
            val metrics = listOf(
                Triple("الإرسالات", "${report.endsCount} / ${report.totalEndsPlanned}", Color.parseColor("#38BDF8")),
                Triple("السهام", "${report.arrowsCount}", Color.parseColor("#4ADE80")),
                Triple("معدل السهم", String.format(Locale.US, "%.2f", report.averageArrow), COLOR_WHITE),
                Triple("X", "${report.xCount}", COLOR_GOLD),
                Triple("10 + X", "${report.tenPlusXCount}", Color.parseColor("#FDE047")),
                Triple("M (خطأ)", "${report.missCount}", Color.parseColor("#FCA5A5"))
            )
            metrics.forEachIndexed { idx, (label, value, valueColor) ->
                val row = idx / 3
                val col = 2 - (idx % 3) // RTL order
                val cx = metricsLeft + col * cellW
                val cy = cursorY + 10f + row * 40f
                drawRtlText(
                    canvas = canvas,
                    text = label,
                    x = cx,
                    y = cy,
                    width = cellW - 4f,
                    textSize = 9.5f,
                    color = COLOR_LIGHT_TEXT,
                    typeface = arabicRegular,
                    align = Layout.Alignment.ALIGN_CENTER
                )
                val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = valueColor
                    textSize = 15f
                    typeface = numericBold
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(value, cx + (cellW - 4f) / 2f, cy + 29f, valPaint)
            }

            cursorY += 110f

            // 3. Target Face Plot (when TARGET_ONLY or BOTH)
            val showTarget = contentMode == PdfContentMode.TARGET_ONLY || contentMode == PdfContentMode.BOTH
            val showTable = contentMode == PdfContentMode.SCORES_ONLY || contentMode == PdfContentMode.BOTH

            if (showTarget) {
                val (resolvedDots, isEstimated) = resolveTargetDots(
                    faceType = report.targetFace,
                    hitDots = report.hitDots,
                    ends = report.ends
                )
                val accuracyPct = if (report.arrowsCount > 0) {
                    (report.tenPlusXCount * 100.0 / report.arrowsCount)
                } else 0.0
                val scorePct = if (report.maxPossibleScore > 0) {
                    (report.totalScore * 100.0 / report.maxPossibleScore)
                } else 0.0

                if (contentMode == PdfContentMode.TARGET_ONLY) {
                    // Large centered target face card for TARGET_ONLY mode
                    val targetSectionHeight = 365f
                    if (cursorY + targetSectionHeight > PAGE_HEIGHT - 54f) {
                        cursorY = startNextPage()
                    }
                    val cardRect = RectF(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cursorY + targetSectionHeight)
                    bgPaint.color = COLOR_ROW_ALT
                    canvas.drawRoundRect(cardRect, 14f, 14f, bgPaint)
                    strokePaint.color = COLOR_BORDER
                    strokePaint.strokeWidth = 0.9f
                    canvas.drawRoundRect(cardRect, 14f, 14f, strokePaint)

                    drawRtlText(
                        canvas = canvas,
                        text = "تمثيل السهام على لوح الهدف",
                        x = MARGIN + 16f,
                        y = cursorY + 14f,
                        width = CONTENT_WIDTH - 32f,
                        textSize = 14.5f,
                        color = COLOR_NAVY,
                        typeface = arabicBold,
                        align = Layout.Alignment.ALIGN_CENTER
                    )

                    val centerX = PAGE_WIDTH / 2f
                    val centerY = cursorY + 180f
                    val radius = 132f
                    drawTargetFaceOnPdf(canvas, centerX, centerY, radius, report.targetFace, resolvedDots, showLarge = true)

                    drawRtlText(
                        canvas = canvas,
                        text = "عدد السهام الممثلة: ${resolvedDots.size} سهم   •   نسبة 10+X: ${String.format(Locale.US, "%.1f", accuracyPct)}%   •   نسبة النقاط: ${String.format(Locale.US, "%.1f", scorePct)}%",
                        x = MARGIN + 16f,
                        y = cursorY + 324f,
                        width = CONTENT_WIDTH - 32f,
                        textSize = 10.5f,
                        color = COLOR_BLUE_ACCENT,
                        typeface = arabicBold,
                        align = Layout.Alignment.ALIGN_CENTER
                    )
                    drawRtlText(
                        canvas = canvas,
                        text = if (isEstimated) {
                            "مواقع تقريبية داخل كل حلقة (سُجلت النقاط عبر لوحة الأرقام) • ذهبي (10-9) • أحمر (8-7) • أزرق (6-5) • أسود (4-3) • أبيض (2-1)"
                        } else {
                            "مواقع الإصابة الفعلية المسجلة • ذهبي (10-9) • أحمر (8-7) • أزرق (6-5) • أسود (4-3) • أبيض (2-1)"
                        },
                        x = MARGIN + 14f,
                        y = cursorY + 344f,
                        width = CONTENT_WIDTH - 28f,
                        textSize = 8.6f,
                        color = COLOR_MUTED,
                        typeface = arabicRegular,
                        align = Layout.Alignment.ALIGN_CENTER
                    )
                    cursorY += targetSectionHeight + 16f
                } else if (resolvedDots.isNotEmpty()) {
                    val targetSectionHeight = 176f
                    val cardRect = RectF(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cursorY + targetSectionHeight)
                    bgPaint.color = COLOR_ROW_ALT
                    canvas.drawRoundRect(cardRect, 12f, 12f, bgPaint)
                    strokePaint.color = COLOR_BORDER
                    strokePaint.strokeWidth = 0.8f
                    canvas.drawRoundRect(cardRect, 12f, 12f, strokePaint)

                    val centerX = MARGIN + 96f
                    val centerY = cursorY + targetSectionHeight / 2f
                    val radius = 70f
                    drawTargetFaceOnPdf(canvas, centerX, centerY, radius, report.targetFace, resolvedDots)

                    drawRtlText(
                        canvas = canvas,
                        text = "توزيع السهام على الهدف",
                        x = MARGIN + 190f,
                        y = cursorY + 24f,
                        width = CONTENT_WIDTH - 208f,
                        textSize = 14f,
                        color = COLOR_NAVY,
                        typeface = arabicBold,
                        align = Layout.Alignment.ALIGN_NORMAL
                    )
                    drawRtlText(
                        canvas = canvas,
                        text = "عدد السهام المرسومة على الوجه: ${resolvedDots.size} سهم",
                        x = MARGIN + 190f,
                        y = cursorY + 52f,
                        width = CONTENT_WIDTH - 208f,
                        textSize = 11f,
                        color = COLOR_SLATE,
                        typeface = arabicRegular,
                        align = Layout.Alignment.ALIGN_NORMAL
                    )
                    drawRtlText(
                        canvas = canvas,
                        text = "نسبة 10+X: ${String.format(Locale.US, "%.1f", accuracyPct)}%   •   نسبة النقاط: ${String.format(Locale.US, "%.1f", scorePct)}%",
                        x = MARGIN + 190f,
                        y = cursorY + 78f,
                        width = CONTENT_WIDTH - 208f,
                        textSize = 11f,
                        color = COLOR_BLUE_ACCENT,
                        typeface = arabicBold,
                        align = Layout.Alignment.ALIGN_NORMAL
                    )
                    drawRtlText(
                        canvas = canvas,
                        text = if (isEstimated) {
                            "مواقع تقريبية داخل كل حلقة (سُجلت من لوحة الأرقام)"
                        } else {
                            "اللون الذهبي (10-9) • الأحمر (8-7) • الأزرق (6-5) • الأسود (4-3) • الأبيض (2-1)"
                        },
                        x = MARGIN + 190f,
                        y = cursorY + 110f,
                        width = CONTENT_WIDTH - 208f,
                        textSize = 9.2f,
                        color = COLOR_MUTED,
                        typeface = arabicRegular,
                        align = Layout.Alignment.ALIGN_NORMAL
                    )
                    cursorY += targetSectionHeight + 16f
                }
            }

            // 4. End-by-End Scorecard Table (when SCORES_ONLY or BOTH)
            if (showTable) {
                cursorY = drawRtlTextAndAdvance(
                    canvas = canvas,
                    text = "تفاصيل الإرسالات والمجموع التراكمي",
                    x = MARGIN,
                    y = cursorY,
                    width = CONTENT_WIDTH,
                    textSize = 13.5f,
                    color = COLOR_NAVY,
                    typeface = arabicBold,
                    align = Layout.Alignment.ALIGN_NORMAL
                ) + 6f

                val tableColCumW = 74f
                val tableColEndSumW = 68f
                val tableColEndIdxW = 50f
                val tableColArrowsW = CONTENT_WIDTH - tableColCumW - tableColEndSumW - tableColEndIdxW

                fun drawTableHeader(y: Float): Float {
                    val h = 28f
                    bgPaint.color = COLOR_NAVY
                    canvas.drawRoundRect(RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + h), 6f, 6f, bgPaint)
                    // Columns right-to-left: E# | السهام | مجموع الإرسال | التراكمي
                    val endIdxX = PAGE_WIDTH - MARGIN - tableColEndIdxW
                    val arrowsX = endIdxX - tableColArrowsW
                    val endSumX = arrowsX - tableColEndSumW
                    val cumX = MARGIN

                    drawRtlText(canvas, "الإرسال", endIdxX, y + 6f, tableColEndIdxW, 10f, COLOR_WHITE, arabicBold, Layout.Alignment.ALIGN_CENTER)
                    drawRtlText(canvas, "السهام المسجلة", arrowsX, y + 6f, tableColArrowsW, 10f, COLOR_WHITE, arabicBold, Layout.Alignment.ALIGN_CENTER)
                    drawRtlText(canvas, "المجموع", endSumX, y + 6f, tableColEndSumW, 10f, COLOR_WHITE, arabicBold, Layout.Alignment.ALIGN_CENTER)
                    drawRtlText(canvas, "التراكمي", cumX, y + 6f, tableColCumW, 10f, COLOR_GOLD, arabicBold, Layout.Alignment.ALIGN_CENTER)
                    return y + h + 2f
                }

                if (report.ends.isEmpty()) {
                    drawRtlText(
                        canvas = canvas,
                        text = "لم يتم تسجيل إرسالات بعد في هذه الجولة.",
                        x = MARGIN,
                        y = cursorY + 10f,
                        width = CONTENT_WIDTH,
                        textSize = 11f,
                        color = COLOR_MUTED,
                        typeface = arabicRegular,
                        align = Layout.Alignment.ALIGN_CENTER
                    )
                    cursorY += 36f
                } else {
                    cursorY = drawTableHeader(cursorY)
                    var runningTotal = 0
                    val rowHeight = 29f

                    report.ends.forEachIndexed { idx, tokens ->
                        if (cursorY + rowHeight > PAGE_HEIGHT - 54f) {
                            cursorY = startNextPage()
                            cursorY = drawTableHeader(cursorY)
                        }

                        val endSum = tokens.sumOf { tokenToPoints(it) }
                        runningTotal += endSum

                        if (idx % 2 == 1) {
                            bgPaint.color = COLOR_ROW_ALT
                            canvas.drawRect(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cursorY + rowHeight, bgPaint)
                        }
                        strokePaint.color = Color.parseColor("#E2E8F0")
                        strokePaint.strokeWidth = 0.6f
                        canvas.drawLine(MARGIN, cursorY + rowHeight, PAGE_WIDTH - MARGIN, cursorY + rowHeight, strokePaint)

                        val endIdxX = PAGE_WIDTH - MARGIN - tableColEndIdxW
                        val arrowsX = endIdxX - tableColArrowsW
                        val endSumX = arrowsX - tableColEndSumW
                        val cumX = MARGIN

                        val baselineY = cursorY + rowHeight / 2f + 4.5f

                        val idxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = COLOR_NAVY
                            textSize = 12f
                            typeface = numericBold
                            textAlign = Paint.Align.CENTER
                        }
                        canvas.drawText("E${idx + 1}", endIdxX + tableColEndIdxW / 2f, baselineY, idxPaint)

                        // Draw color-coded arrow badges right-to-left (or centered row)
                        drawArrowBadges(
                            canvas = canvas,
                            tokens = tokens,
                            areaLeft = arrowsX + 8f,
                            areaRight = arrowsX + tableColArrowsW - 8f,
                            centerY = cursorY + rowHeight / 2f,
                            numericBold = numericBold
                        )

                        val sumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = COLOR_SLATE
                            textSize = 12.5f
                            typeface = numericBold
                            textAlign = Paint.Align.CENTER
                        }
                        canvas.drawText("$endSum", endSumX + tableColEndSumW / 2f, baselineY, sumPaint)

                        val cumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = COLOR_BLUE_ACCENT
                            textSize = 13f
                            typeface = numericBold
                            textAlign = Paint.Align.CENTER
                        }
                        canvas.drawText("$runningTotal", cumX + tableColCumW / 2f, baselineY, cumPaint)

                        cursorY += rowHeight

                        val endNoteText = report.endNotes.getOrNull(idx).orEmpty().trim()
                        if (endNoteText.isNotBlank()) {
                            val noteLayout = createRtlLayout(
                                text = "ملاحظة E${idx + 1}: $endNoteText",
                                width = (CONTENT_WIDTH - 28f).toInt(),
                                textSize = 9.2f,
                                color = Color.parseColor("#92400E"),
                                typeface = arabicRegular,
                                align = Layout.Alignment.ALIGN_NORMAL
                            )
                            val noteH = noteLayout.height + 10f
                            if (cursorY + noteH > PAGE_HEIGHT - 54f) {
                                cursorY = startNextPage()
                                cursorY = drawTableHeader(cursorY)
                            }
                            bgPaint.color = Color.parseColor("#FEF9C3")
                            canvas.drawRect(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cursorY + noteH, bgPaint)
                            strokePaint.color = Color.parseColor("#FDE68A")
                            strokePaint.strokeWidth = 0.6f
                            canvas.drawLine(MARGIN, cursorY + noteH, PAGE_WIDTH - MARGIN, cursorY + noteH, strokePaint)
                            canvas.save()
                            canvas.translate(MARGIN + 14f, cursorY + 5f)
                            noteLayout.draw(canvas)
                            canvas.restore()
                            cursorY += noteH
                        }
                    }

                    // Final Total Row
                    if (cursorY + 34f > PAGE_HEIGHT - 54f) {
                        cursorY = startNextPage()
                    }
                    val totalRowH = 30f
                    bgPaint.color = Color.parseColor("#EEF2FF")
                    canvas.drawRoundRect(RectF(MARGIN, cursorY + 4f, PAGE_WIDTH - MARGIN, cursorY + 4f + totalRowH), 6f, 6f, bgPaint)
                    strokePaint.color = COLOR_BLUE_ACCENT
                    strokePaint.strokeWidth = 1f
                    canvas.drawRoundRect(RectF(MARGIN, cursorY + 4f, PAGE_WIDTH - MARGIN, cursorY + 4f + totalRowH), 6f, 6f, strokePaint)

                    drawRtlText(
                        canvas = canvas,
                        text = "الإجمالي النهائي (${report.arrowsCount} سهم • معدل ${String.format(Locale.US, "%.2f", report.averageArrow)})",
                        x = MARGIN + tableColCumW + 12f,
                        y = cursorY + 11f,
                        width = CONTENT_WIDTH - tableColCumW - 24f,
                        textSize = 11f,
                        color = COLOR_NAVY,
                        typeface = arabicBold,
                        align = Layout.Alignment.ALIGN_NORMAL
                    )
                    val finalTotalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = COLOR_GREEN_ACCENT
                        textSize = 15f
                        typeface = numericBold
                        textAlign = Paint.Align.CENTER
                    }
                    canvas.drawText("${report.totalScore}", MARGIN + tableColCumW / 2f, cursorY + 24f, finalTotalPaint)
                    cursorY += totalRowH + 18f
                }
            }

            // 5. Notes Box (optional)
            if (report.notes.isNotBlank()) {
                val notesLayout = createRtlLayout(
                    text = report.notes,
                    width = (CONTENT_WIDTH - 24f).toInt(),
                    textSize = 11f,
                    color = COLOR_SLATE,
                    typeface = arabicRegular,
                    align = Layout.Alignment.ALIGN_NORMAL
                )
                val boxHeight = notesLayout.height + 42f
                if (cursorY + boxHeight > PAGE_HEIGHT - 54f) {
                    cursorY = startNextPage()
                }
                val noteRect = RectF(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cursorY + boxHeight)
                bgPaint.color = COLOR_ROW_ALT
                canvas.drawRoundRect(noteRect, 10f, 10f, bgPaint)
                strokePaint.color = COLOR_BORDER
                strokePaint.strokeWidth = 0.8f
                canvas.drawRoundRect(noteRect, 10f, 10f, strokePaint)

                drawRtlText(
                    canvas = canvas,
                    text = "ملاحظات الجلسة",
                    x = MARGIN + 12f,
                    y = cursorY + 10f,
                    width = CONTENT_WIDTH - 24f,
                    textSize = 11.5f,
                    color = COLOR_NAVY,
                    typeface = arabicBold,
                    align = Layout.Alignment.ALIGN_NORMAL
                )
                canvas.save()
                canvas.translate(MARGIN + 12f, cursorY + 30f)
                notesLayout.draw(canvas)
                canvas.restore()
            }

            finishCurrentPage()
            FileOutputStream(outFile).use { stream ->
                document.writeTo(stream)
            }
        } finally {
            document.close()
        }
        return outFile
    }

    private fun drawFooter(
        canvas: Canvas,
        arabicRegular: Typeface,
        numericRegular: Typeface,
        pageNumber: Int,
        dateFormatted: String
    ) {
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            strokeWidth = 0.7f
        }
        canvas.drawLine(MARGIN, PAGE_HEIGHT - 38f, PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 38f, linePaint)

        val pagePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 9.5f
            typeface = numericRegular
            textAlign = Paint.Align.LEFT
        }
        canvas.drawText("Page $pageNumber  •  $dateFormatted", MARGIN, PAGE_HEIGHT - 22f, pagePaint)

        drawRtlText(
            canvas = canvas,
            text = "تم الإنشاء بواسطة تطبيق Archery Player",
            x = MARGIN,
            y = PAGE_HEIGHT - 32f,
            width = CONTENT_WIDTH,
            textSize = 9.5f,
            color = COLOR_MUTED,
            typeface = arabicRegular,
            align = Layout.Alignment.ALIGN_NORMAL
        )
    }

    private fun drawArrowBadges(
        canvas: Canvas,
        tokens: List<String>,
        areaLeft: Float,
        areaRight: Float,
        centerY: Float,
        numericBold: Typeface
    ) {
        if (tokens.isEmpty()) return
        val maxBadgesPerRow = tokens.size
        val availableW = areaRight - areaLeft
        val step = (availableW / maxBadgesPerRow.coerceAtLeast(1)).coerceAtMost(26f)
        val badgeRadius = (step * 0.42f).coerceIn(7f, 10.5f)
        val totalSpan = step * tokens.size
        val startX = areaLeft + (availableW - totalSpan) / 2f + step / 2f

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = numericBold
            textAlign = Paint.Align.CENTER
            textSize = (badgeRadius * 1.15f).coerceIn(8f, 11f)
        }

        tokens.forEachIndexed { i, token ->
            val cx = startX + i * step
            val (bg, fg) = pdfBadgeColors(token)
            fillPaint.color = bg
            canvas.drawCircle(cx, centerY, badgeRadius, fillPaint)
            strokePaint.color = if (bg == Color.WHITE) COLOR_MUTED else Color.argb(60, 0, 0, 0)
            canvas.drawCircle(cx, centerY, badgeRadius, strokePaint)
            textPaint.color = fg
            val textOffset = (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText(token.uppercase(), cx, centerY - textOffset, textPaint)
        }
    }

    internal fun resolveTargetDots(
        faceType: TargetFaceType,
        hitDots: List<Triple<Float, Float, String>>,
        ends: List<List<String>>
    ): Pair<List<Triple<Float, Float, String>>, Boolean> {
        if (hitDots.isNotEmpty()) return hitDots to false
        val tokens = ends.flatten()
        if (tokens.isEmpty()) return emptyList<Triple<Float, Float, String>>() to false
        val goldenAngle = 2.399963229728653
        val generated = tokens.mapIndexed { idx, raw ->
            val tok = raw.uppercase()
            val (rMin, rMax) = when (faceType) {
                TargetFaceType.FULL_10_RING -> when (tok) {
                    "X" -> 0.01f to 0.08f
                    "10" -> 0.09f to 0.18f
                    "9" -> 0.21f to 0.28f
                    "8" -> 0.31f to 0.38f
                    "7" -> 0.41f to 0.48f
                    "6" -> 0.51f to 0.58f
                    "5" -> 0.61f to 0.68f
                    "4" -> 0.71f to 0.78f
                    "3" -> 0.81f to 0.88f
                    "2" -> 0.91f to 0.95f
                    "1" -> 0.95f to 0.985f
                    else -> 1.03f to 1.08f // Miss
                }
                else -> when (tok) {
                    "X" -> 0.02f to 0.14f
                    "10" -> 0.16f to 0.32f
                    "9" -> 0.35f to 0.48f
                    "8" -> 0.51f to 0.64f
                    "7" -> 0.67f to 0.79f
                    "6" -> 0.82f to 0.96f
                    else -> 1.03f to 1.08f
                }
            }
            val t = ((idx * 37) % 100) / 100f
            val r = rMin + (rMax - rMin) * (0.25f + 0.65f * t)
            val angle = idx * goldenAngle + 0.35
            val nx = (kotlin.math.cos(angle) * r).toFloat()
            val ny = (kotlin.math.sin(angle) * r).toFloat()
            Triple(nx, ny, tok)
        }
        return generated to true
    }

    internal fun drawTargetFaceOnPdf(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        faceType: TargetFaceType,
        dots: List<Triple<Float, Float, String>>,
        showLarge: Boolean = false
    ) {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = if (showLarge) 0.9f else 0.7f
        }

        val rings = if (faceType == TargetFaceType.FULL_10_RING) {
            listOf(
                1.00f to Color.WHITE,
                0.90f to Color.WHITE,
                0.80f to Color.parseColor("#111827"),
                0.70f to Color.parseColor("#111827"),
                0.60f to Color.parseColor("#0EA5E9"),
                0.50f to Color.parseColor("#0EA5E9"),
                0.40f to Color.parseColor("#EF4444"),
                0.30f to Color.parseColor("#EF4444"),
                0.20f to Color.parseColor("#FACC15"),
                0.10f to Color.parseColor("#FACC15")
            )
        } else {
            listOf(
                1.00f to Color.parseColor("#0EA5E9"),
                0.80f to Color.parseColor("#EF4444"),
                0.60f to Color.parseColor("#EF4444"),
                0.40f to Color.parseColor("#FACC15"),
                0.20f to Color.parseColor("#FACC15")
            )
        }

        rings.forEach { (fraction, ringColor) ->
            fillPaint.color = ringColor
            canvas.drawCircle(cx, cy, radius * fraction, fillPaint)
            strokePaint.color = if (ringColor == Color.parseColor("#111827")) {
                Color.parseColor("#64748B")
            } else {
                Color.argb(125, 15, 23, 42)
            }
            canvas.drawCircle(cx, cy, radius * fraction, strokePaint)
        }

        // Crosshair at X
        strokePaint.color = Color.argb(150, 15, 23, 42)
        strokePaint.strokeWidth = 0.6f
        canvas.drawLine(cx - 4f, cy, cx + 4f, cy, strokePaint)
        canvas.drawLine(cx, cy - 4f, cx, cy + 4f, strokePaint)

        // Arrow dots
        val dotRadius = if (showLarge) 4.4f else 3.2f
        val dotFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") }
        val dotRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.WHITE
            strokeWidth = if (showLarge) 1.35f else 1.2f
        }
        val dotText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 5.4f
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
        dots.forEach { (nx, ny, tok) ->
            val px = cx + nx.coerceIn(-1.08f, 1.08f) * radius
            val py = cy + ny.coerceIn(-1.08f, 1.08f) * radius
            canvas.drawCircle(px, py, dotRadius, dotFill)
            canvas.drawCircle(px, py, dotRadius, dotRing)
            if (showLarge && dots.size <= 36) {
                val offset = (dotText.descent() + dotText.ascent()) / 2f
                canvas.drawText(tok.uppercase().take(2), px, py - offset, dotText)
            }
        }
    }

    private fun pdfBadgeColors(token: String): Pair<Int, Int> = when (token.uppercase()) {
        "X", "10", "9" -> Color.parseColor("#FACC15") to Color.parseColor("#0F172A")
        "8", "7" -> Color.parseColor("#EF4444") to Color.WHITE
        "6", "5" -> Color.parseColor("#0284C7") to Color.WHITE
        "4", "3" -> Color.parseColor("#1E293B") to Color.WHITE
        "2", "1" -> Color.WHITE to Color.parseColor("#0F172A")
        else -> Color.parseColor("#94A3B8") to Color.parseColor("#0F172A")
    }

    private fun createRtlLayout(
        text: String,
        width: Int,
        textSize: Float,
        color: Int,
        typeface: Typeface,
        align: Layout.Alignment
    ): StaticLayout {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.textSize = textSize
            this.color = color
            this.typeface = typeface
        }
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(10))
            .setAlignment(align)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setIncludePad(false)
            .build()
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
        val layout = createRtlLayout(text, width.toInt(), textSize, color, typeface, align)
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawRtlTextAndAdvance(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        width: Float,
        textSize: Float,
        color: Int,
        typeface: Typeface,
        align: Layout.Alignment
    ): Float {
        val layout = createRtlLayout(text, width.toInt(), textSize, color, typeface, align)
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return y + layout.height
    }
}
