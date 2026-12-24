package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.example.data.AppLanguage
import com.example.data.ArrowShot
import com.example.data.TargetFaceType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.ArrayDeque
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Fully offline, on-device computer-vision detector for World Archery target faces.
 *
 * Pipeline (100% local, zero internet required):
 * 1. Downscale the captured photo to a clean working bitmap (~384px max side).
 * 2. Classify pixels in HSV color space (Gold / Red / Blue / Black / White).
 * 3. Find connected Gold bullseye regions to auto-detect target type
 *    (THREE_SPOT vs INNER_5_RING vs FULL_10_RING).
 * 4. Calibrate elliptical center + radius (cx, cy, rx, ry) using median radial
 *    boundaries so shadows/shafts on one ray do not skew calibration.
 * 5. Build a local color/luminance anomaly mask inside each calibrated target disc,
 *    ignore ring-border lines, cluster surviving blobs, score each hit from its
 *    normalized radial distance, and return detected arrows ordered by score.
 */
class OfflineScopeTargetAnalyzer(
    private val languageProvider: () -> AppLanguage = { AppLanguage.ARABIC }
) : ScopeTargetAnalyzer {

    override val isAiConfigured: Boolean = true

    override suspend fun analyzePhoto(
        context: Context,
        uri: Uri,
        expectedArrowCount: Int?
    ): Result<ScopeDetectedEnd> = withContext(Dispatchers.Default) {
        try {
            val rawBitmap = ScopeMediaHelper.loadPhotoBitmap(context, uri, maxDimension = 640)
            if (rawBitmap == null) {
                return@withContext Result.failure(
                    IllegalStateException(
                        msg(
                            "تعذر فتح الصورة. التقط صورة جديدة واضحة للهدف.",
                            "Could not open photo. Please take a clear picture of the target."
                        )
                    )
                )
            }

            val workBitmap = scaleToWorkingSize(rawBitmap, MAX_WORK_DIM)
            val result = detectFromBitmap(workBitmap, expectedArrowCount)
            if (workBitmap !== rawBitmap) workBitmap.recycle()
            rawBitmap.recycle()

            if (result == null) {
                return@withContext Result.failure(
                    IllegalStateException(
                        msg(
                            "لم يتم التعرف على لوح هدف واضح. قرّب الكاميرا واجعل الحلقات الصفراء والحمراء والزرقاء ظاهرة بإضاءة جيدة.",
                            "Could not detect a clear archery target. Move closer and keep the gold/red/blue rings well lit."
                        )
                    )
                )
            }

            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    msg(
                        "تعذر تحليل الصورة محلياً، حاول التقاط صورة أقرب للهدف.",
                        "Local target analysis failed. Please try a closer photo of the target."
                    ),
                    e
                )
            )
        }
    }

    private fun detectFromBitmap(
        bitmap: Bitmap,
        expectedArrowCount: Int?
    ): ScopeDetectedEnd? {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 64 || h < 64) return null

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val classes = ByteArray(w * h)
        val lumas = FloatArray(w * h)
        val sats = FloatArray(w * h)
        val hsv = FloatArray(3)

        var totalGold = 0
        for (i in pixels.indices) {
            val c = pixels[i]
            val r = Color.red(c)
            val g = Color.green(c)
            val b = Color.blue(c)
            Color.RGBToHSV(r, g, b, hsv)
            val hue = hsv[0]
            val sat = hsv[1]
            val value = hsv[2]
            lumas[i] = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
            sats[i] = sat

            val cls = classifyPixel(hue, sat, value)
            classes[i] = cls
            if (cls == CLS_GOLD) totalGold++
        }

        // Require at least a modest yellow bullseye presence
        if (totalGold < (w * h * 0.0022f).toInt().coerceAtLeast(20)) {
            return null
        }

        val goldClusters = findGoldClusters(classes, w, h)
        if (goldClusters.isEmpty()) return null

        // Auto-detect target face type from number of distinct Gold bullseyes and outer rings
        val largestArea = goldClusters.first().area
        val significantGolds = goldClusters
            .filter { it.area >= largestArea * 0.28f && it.area >= (w * h * 0.0012f).toInt().coerceAtLeast(18) }
            .take(3)

        val isThreeSpot = significantGolds.size >= 2 &&
            areDistinctTargets(significantGolds, min(w, h) * 0.16f)

        val detectedFace: TargetFaceType
        val calibratedTargets: List<TargetGeometry>

        if (isThreeSpot) {
            detectedFace = TargetFaceType.THREE_SPOT
            calibratedTargets = significantGolds.mapNotNull { gold ->
                calibrateTarget(classes, w, h, gold, isInnerFace = true)
            }
        } else {
            val mainGold = significantGolds.first()
            val hasFullOuterRings = checkForFullTenRingOuterBands(classes, w, h, mainGold)
            detectedFace = if (hasFullOuterRings) TargetFaceType.FULL_10_RING else TargetFaceType.INNER_5_RING
            val geom = calibrateTarget(classes, w, h, mainGold, isInnerFace = !hasFullOuterRings)
            calibratedTargets = listOfNotNull(geom)
        }

        if (calibratedTargets.isEmpty()) return null

        // Detect arrow hits inside each calibrated target face
        val isInnerFace = detectedFace != TargetFaceType.FULL_10_RING
        val allCandidates = mutableListOf<ArrowCandidate>()
        calibratedTargets.forEachIndexed { targetIndex, target ->
            allCandidates += detectArrowsInTarget(
                classes = classes,
                lumas = lumas,
                sats = sats,
                w = w,
                h = h,
                target = target,
                faceType = detectedFace,
                targetIndex = targetIndex
            )
        }

        // Sort strongest anomaly hits first, keep reasonable end count
        val maxArrows = expectedArrowCount?.coerceIn(1, 12) ?: 6
        val chosenCandidates = allCandidates
            .sortedByDescending { it.confidence }
            .take(maxArrows)
            .sortedByDescending { tokenToSortValue(it.token) }

        val chosen = chosenCandidates.map { ArrowShot(token = it.token, normX = it.normX, normY = it.normY) }
        val targetOverlays = calibratedTargets.map { t ->
            ScopeTargetOverlay(
                cxNorm = (t.cx / w.toFloat()).coerceIn(0f, 1f),
                cyNorm = (t.cy / h.toFloat()).coerceIn(0f, 1f),
                rxNorm = (t.rx / w.toFloat()).coerceIn(0.01f, 1f),
                ryNorm = (t.ry / h.toFloat()).coerceIn(0.01f, 1f),
                isInnerFace = isInnerFace
            )
        }
        val arrowOverlays = chosenCandidates.map {
            ScopeArrowOverlay(
                token = it.token,
                normX = it.normX,
                normY = it.normY,
                targetIndex = it.targetIndex
            )
        }

        val summary = buildSummaryNote(detectedFace, chosen.size)
        return ScopeDetectedEnd(
            arrows = chosen,
            targetFace = detectedFace,
            summaryNote = summary,
            targetOverlays = targetOverlays,
            arrowOverlays = arrowOverlays
        )
    }

    private fun classifyPixel(hue: Float, sat: Float, value: Float): Byte {
        // Gold / Yellow (rings 9, 10, X)
        if (hue in 34f..72f && sat >= 0.34f && value >= 0.38f) return CLS_GOLD
        // Red (rings 7, 8)
        if ((hue <= 20f || hue >= 332f) && sat >= 0.38f && value >= 0.25f) return CLS_RED
        // Blue (rings 5, 6)
        if (hue in 175f..248f && sat >= 0.30f && value >= 0.22f) return CLS_BLUE
        // Black (rings 3, 4 on full face)
        if (sat <= 0.32f && value <= 0.27f) return CLS_BLACK
        // White (rings 1, 2 on full face)
        if (sat <= 0.24f && value >= 0.72f) return CLS_WHITE
        return CLS_OTHER
    }

    private fun findGoldClusters(classes: ByteArray, w: Int, h: Int): List<GoldCluster> {
        val visited = BooleanArray(w * h)
        val queue = ArrayDeque<Int>()
        val clusters = mutableListOf<GoldCluster>()

        val dx = intArrayOf(1, -1, 0, 0)
        val dy = intArrayOf(0, 0, 1, -1)

        for (y in 1 until h - 1) {
            val rowOff = y * w
            for (x in 1 until w - 1) {
                val startIdx = rowOff + x
                if (visited[startIdx] || classes[startIdx] != CLS_GOLD) continue

                visited[startIdx] = true
                queue.add(startIdx)
                var count = 0
                var sumX = 0.0
                var sumY = 0.0
                var minX = x
                var maxX = x
                var minY = y
                var maxY = y

                while (queue.isNotEmpty()) {
                    val idx = queue.removeFirst()
                    val cx = idx % w
                    val cy = idx / w
                    count++
                    sumX += cx
                    sumY += cy
                    if (cx < minX) minX = cx
                    if (cx > maxX) maxX = cx
                    if (cy < minY) minY = cy
                    if (cy > maxY) maxY = cy

                    for (k in 0..3) {
                        val nx = cx + dx[k]
                        val ny = cy + dy[k]
                        if (nx in 0 until w && ny in 0 until h) {
                            val nIdx = ny * w + nx
                            if (!visited[nIdx] && classes[nIdx] == CLS_GOLD) {
                                visited[nIdx] = true
                                queue.add(nIdx)
                            }
                        }
                    }
                }

                if (count >= 16) {
                    val bw = (maxX - minX + 1).toFloat()
                    val bh = (maxY - minY + 1).toFloat()
                    val fillRatio = count / (bw * bh).coerceAtLeast(1f)
                    val aspect = min(bw, bh) / max(bw, bh).coerceAtLeast(1f)
                    // Prefer compact circular bullseyes over thin streaks/background
                    if (fillRatio >= 0.30f && aspect >= 0.35f) {
                        clusters.add(
                            GoldCluster(
                                cx = (sumX / count).toFloat(),
                                cy = (sumY / count).toFloat(),
                                area = count,
                                approxRadius = sqrt(count / PI).toFloat()
                            )
                        )
                    }
                }
            }
        }
        return clusters.sortedByDescending { it.area }
    }

    private fun areDistinctTargets(clusters: List<GoldCluster>, minSeparation: Float): Boolean {
        var distinctCount = 1
        for (i in 1 until clusters.size) {
            val c = clusters[i]
            val farFromPrev = (0 until i).all { j ->
                hypot(c.cx - clusters[j].cx, c.cy - clusters[j].cy) >= minSeparation
            }
            if (farFromPrev) distinctCount++
        }
        return distinctCount >= 2
    }

    private fun checkForFullTenRingOuterBands(
        classes: ByteArray,
        w: Int,
        h: Int,
        gold: GoldCluster
    ): Boolean {
        val estRGold = gold.approxRadius.coerceAtLeast(8f)
        // On FULL_10_RING, black band lies at ~3.0–4.0 * rGold and white at ~4.0–5.0 * rGold
        var blackHits = 0
        var whiteHits = 0
        var sampledRays = 0

        for (rIdx in 0 until 16) {
            val angle = (2.0 * PI * rIdx) / 16.0
            val cosA = cos(angle).toFloat()
            val sinA = sin(angle).toFloat()
            val endX = gold.cx + cosA * estRGold * 4.5f
            val endY = gold.cy + sinA * estRGold * 4.5f
            if (endX < 0f || endX >= w || endY < 0f || endY >= h) continue
            sampledRays++

            var foundBlack = false
            var foundWhite = false
            for (step in 30..49) {
                val dist = estRGold * (step / 10f)
                val sx = (gold.cx + cosA * dist).toInt().coerceIn(0, w - 1)
                val sy = (gold.cy + sinA * dist).toInt().coerceIn(0, h - 1)
                val cls = classes[sy * w + sx]
                if (step in 31..40 && cls == CLS_BLACK) foundBlack = true
                if (step in 41..49 && cls == CLS_WHITE) foundWhite = true
            }
            if (foundBlack) blackHits++
            if (foundWhite) whiteHits++
        }

        return sampledRays >= 6 && blackHits >= (sampledRays * 0.40f) &&
            (blackHits + whiteHits) >= (sampledRays * 0.70f)
    }

    private fun calibrateTarget(
        classes: ByteArray,
        w: Int,
        h: Int,
        gold: GoldCluster,
        isInnerFace: Boolean
    ): TargetGeometry? {
        val estGoldR = gold.approxRadius.coerceAtLeast(6f)
        val goldToRedRadii = mutableListOf<Float>()
        val redToBlueRadii = mutableListOf<Float>()
        val blueOuterRadii = mutableListOf<Float>()
        val horizEstimates = mutableListOf<Float>()
        val vertEstimates = mutableListOf<Float>()

        val numRays = 20
        val maxScan = (max(w, h) * 0.65f).toInt()
        for (i in 0 until numRays) {
            val angle = (2.0 * PI * i) / numRays
            val cosA = cos(angle).toFloat()
            val sinA = sin(angle).toFloat()

            var lastGold = -1f
            var lastRed = -1f
            var lastBlue = -1f
            var redSeen = 0
            var blueSeen = 0
            var missStreak = 0

            var d = (estGoldR * 0.4f).toInt().coerceAtLeast(3)
            while (d < maxScan) {
                val sx = (gold.cx + cosA * d).toInt()
                val sy = (gold.cy + sinA * d).toInt()
                if (sx !in 0 until w || sy !in 0 until h) break
                val cls = classes[sy * w + sx]
                when (cls) {
                    CLS_GOLD -> {
                        if (redSeen < 2) lastGold = d.toFloat()
                        missStreak = 0
                    }
                    CLS_RED -> {
                        redSeen++
                        lastRed = d.toFloat()
                        missStreak = 0
                    }
                    CLS_BLUE -> {
                        blueSeen++
                        lastBlue = d.toFloat()
                        missStreak = 0
                    }
                    else -> {
                        missStreak++
                        if (blueSeen >= 3 && missStreak >= 5) break
                        if (d > estGoldR * 4.5f && missStreak >= 6) break
                    }
                }
                d++
            }

            if (lastGold > 4f) {
                goldToRedRadii.add(lastGold)
                val fullFromGold = lastGold / if (isInnerFace) 0.40f else 0.20f
                if (abs(cosA) > 0.78f) horizEstimates.add(fullFromGold)
                if (abs(sinA) > 0.78f) vertEstimates.add(fullFromGold)
            }
            if (redSeen >= 2 && lastRed > lastGold) {
                redToBlueRadii.add(lastRed)
            }
            if (blueSeen >= 2 && lastBlue > lastRed) {
                blueOuterRadii.add(lastBlue)
            }
        }

        val rGold = medianOrNull(goldToRedRadii) ?: estGoldR
        val rRed = medianOrNull(redToBlueRadii)
        val rBlue = medianOrNull(blueOuterRadii)

        val candidates = mutableListOf<Float>()
        if (isInnerFace) {
            candidates.add(rGold / 0.40f)
            if (rRed != null && rRed > rGold * 1.15f) candidates.add(rRed / 0.80f)
            if (rBlue != null && rBlue > (rRed ?: rGold) * 1.05f) candidates.add(rBlue)
        } else {
            candidates.add(rGold / 0.20f)
            if (rRed != null && rRed > rGold * 1.3f) candidates.add(rRed / 0.40f)
            if (rBlue != null && rBlue > (rRed ?: rGold) * 1.2f) candidates.add(rBlue / 0.60f)
        }

        val baseRadius = medianOrNull(candidates)?.coerceIn(18f, max(w, h) * 0.75f) ?: return null
        val rx = medianOrNull(horizEstimates)?.coerceIn(baseRadius * 0.78f, baseRadius * 1.22f) ?: baseRadius
        val ry = medianOrNull(vertEstimates)?.coerceIn(baseRadius * 0.78f, baseRadius * 1.22f) ?: baseRadius

        return TargetGeometry(
            cx = gold.cx,
            cy = gold.cy,
            rx = rx,
            ry = ry
        )
    }

    private fun detectArrowsInTarget(
        classes: ByteArray,
        lumas: FloatArray,
        sats: FloatArray,
        w: Int,
        h: Int,
        target: TargetGeometry,
        faceType: TargetFaceType,
        targetIndex: Int
    ): List<ArrowCandidate> {
        val isInner = faceType != TargetFaceType.FULL_10_RING
        val minX = (target.cx - target.rx * 1.02f).toInt().coerceIn(2, w - 3)
        val maxX = (target.cx + target.rx * 1.02f).toInt().coerceIn(2, w - 3)
        val minY = (target.cy - target.ry * 1.02f).toInt().coerceIn(2, h - 3)
        val maxY = (target.cy + target.ry * 1.02f).toInt().coerceIn(2, h - 3)

        // Step A: Estimate typical luminance for each ring color inside this target
        val ringLumaSamples = Array(5) { ArrayList<Float>(128) }
        for (y in minY..maxY step 2) {
            val ny = (y - target.cy) / target.ry
            for (x in minX..maxX step 2) {
                val nx = (x - target.cx) / target.rx
                val d = sqrt(nx * nx + ny * ny)
                if (d > 1.0f) continue
                val idx = y * w + x
                val expected = expectedRingClass(d, isInner)
                if (classes[idx] == expected && expected in 0..4) {
                    ringLumaSamples[expected.toInt()].add(lumas[idx])
                }
            }
        }
        val expectedLuma = FloatArray(5) { ringIdx ->
            medianOrNull(ringLumaSamples[ringIdx]) ?: when (ringIdx.toByte()) {
                CLS_GOLD -> 0.80f
                CLS_RED -> 0.42f
                CLS_BLUE -> 0.45f
                CLS_BLACK -> 0.14f
                else -> 0.90f
            }
        }

        // Step B: Mark anomaly pixels that strongly disagree with their ring (shafts/holes/fletches)
        val mask = BooleanArray(w * h)
        val strength = FloatArray(w * h)

        for (y in minY..maxY) {
            val ny = (y - target.cy) / target.ry
            val rowOff = y * w
            for (x in minX..maxX) {
                val nx = (x - target.cx) / target.rx
                val d = sqrt(nx * nx + ny * ny)
                if (d > 1.0f) continue

                // Skip razor-thin printed ring borders (except keep real strong holes)
                val expected = expectedRingClass(d, isInner)
                val idx = rowOff + x
                val cls = classes[idx]
                val luma = lumas[idx]
                val sat = sats[idx]
                val lumaDiff = abs(luma - expectedLuma[expected.toInt()])

                val isRingBoundary = isNearRingBorder(d, isInner)
                val isAnomaly = when (expected) {
                    CLS_GOLD -> {
                        // Dark carbon shaft/hole or non-gold fletching inside gold circle
                        (luma < expectedLuma[CLS_GOLD.toInt()] - 0.30f && sat < 0.65f) ||
                            (cls == CLS_BLACK) ||
                            (!isRingBoundary && cls != CLS_GOLD && lumaDiff > 0.24f)
                    }
                    CLS_RED -> {
                        (luma < 0.18f) ||
                            (cls == CLS_BLACK) ||
                            (cls == CLS_WHITE && lumaDiff > 0.28f) ||
                            (!isRingBoundary && cls != CLS_RED && sat > 0.45f && lumaDiff > 0.22f)
                    }
                    CLS_BLUE -> {
                        (luma < 0.18f) ||
                            (cls == CLS_BLACK) ||
                            (!isRingBoundary && (cls == CLS_GOLD || cls == CLS_RED || cls == CLS_WHITE) && lumaDiff > 0.22f)
                    }
                    CLS_BLACK -> {
                        // On black rings, arrows show up as brighter shaft glints or colored fletches
                        (luma > expectedLuma[CLS_BLACK.toInt()] + 0.26f) ||
                            (!isRingBoundary && (cls == CLS_GOLD || cls == CLS_RED || cls == CLS_BLUE))
                    }
                    else -> {
                        // On white rings, arrows show up as dark holes/shafts or colored fletches
                        (luma < expectedLuma[CLS_WHITE.toInt()] - 0.32f) ||
                            (cls == CLS_BLACK) ||
                            (!isRingBoundary && sat > 0.40f && luma < 0.72f)
                    }
                }

                if (isAnomaly) {
                    // Require slight local support so 1px sensor grain doesn't fire
                    mask[idx] = true
                    strength[idx] = max(lumaDiff, if (cls == CLS_BLACK) 0.5f else 0.25f)
                }
            }
        }

        // Step C: Connected components on anomaly mask
        val targetArea = PI * target.rx * target.ry
        val minBlobPx = max(5, (targetArea * 0.00018).toInt())
        val maxBlobPx = (targetArea * 0.065).toInt().coerceAtLeast(80)

        val visited = BooleanArray(w * h)
        val queue = ArrayDeque<Int>()
        val rawHits = mutableListOf<ArrowCandidate>()
        val dx = intArrayOf(1, -1, 0, 0, 1, -1, 1, -1)
        val dy = intArrayOf(0, 0, 1, -1, 1, 1, -1, -1)

        for (y in minY..maxY) {
            val rowOff = y * w
            for (x in minX..maxX) {
                val startIdx = rowOff + x
                if (visited[startIdx] || !mask[startIdx]) continue

                visited[startIdx] = true
                queue.add(startIdx)
                var count = 0
                var weightSum = 0.0
                var wSumX = 0.0
                var wSumY = 0.0
                var minBx = x
                var maxBx = x
                var minBy = y
                var maxBy = y
                var bestLuma = 1f
                var darkAnchorX = x.toFloat()
                var darkAnchorY = y.toFloat()

                while (queue.isNotEmpty()) {
                    val idx = queue.removeFirst()
                    val cx = idx % w
                    val cy = idx / w
                    val wt = strength[idx].toDouble().coerceAtLeast(0.1)
                    count++
                    weightSum += wt
                    wSumX += cx * wt
                    wSumY += cy * wt
                    if (cx < minBx) minBx = cx
                    if (cx > maxBx) maxBx = cx
                    if (cy < minBy) minBy = cy
                    if (cy > maxBy) maxBy = cy
                    if (lumas[idx] < bestLuma) {
                        bestLuma = lumas[idx]
                        darkAnchorX = cx.toFloat()
                        darkAnchorY = cy.toFloat()
                    }

                    for (k in 0..7) {
                        val nx = cx + dx[k]
                        val ny = cy + dy[k]
                        if (nx in minX..maxX && ny in minY..maxY) {
                            val nIdx = ny * w + nx
                            if (!visited[nIdx] && mask[nIdx]) {
                                visited[nIdx] = true
                                queue.add(nIdx)
                            }
                        }
                    }
                }

                if (count < minBlobPx || count > maxBlobPx) continue

                val bw = (maxBx - minBx + 1).toFloat()
                val bh = (maxBy - minBy + 1).toFloat()
                val maxSpan = max(bw, bh)
                val targetMinR = min(target.rx, target.ry)
                // Skip huge streaks or long border arcs
                if (maxSpan > targetMinR * 0.52f) continue

                val avgX = (wSumX / weightSum).toFloat()
                val avgY = (wSumY / weightSum).toFloat()
                // Blend weighted centroid with darkest impact hole point for tight ring accuracy
                val hitX = (avgX * 0.65f + darkAnchorX * 0.35f)
                val hitY = (avgY * 0.65f + darkAnchorY * 0.35f)

                val normX = ((hitX - target.cx) / target.rx).coerceIn(-1.08f, 1.08f)
                val normY = ((hitY - target.cy) / target.ry).coerceIn(-1.08f, 1.08f)
                val dist = hypot(normX, normY)
                if (dist > 1.05f) continue

                // Skip thin circular line segments lying directly on a ring divider
                if (isNearRingBorder(dist, isInner) && count < minBlobPx * 3 && (bw / bh.coerceAtLeast(1f) > 2.4f || bh / bw.coerceAtLeast(1f) > 2.4f)) {
                    continue
                }

                val token = scoreFromNormalizedDistance(dist, faceType)
                val avgContrast = (weightSum / count).toFloat()
                val sizeScore = (count.toFloat() / (minBlobPx * 4f)).coerceIn(0.3f, 1.2f)
                val confidence = avgContrast * sizeScore

                rawHits.add(
                    ArrowCandidate(
                        token = token,
                        normX = normX,
                        normY = normY,
                        confidence = confidence,
                        targetIndex = targetIndex
                    )
                )
            }
        }

        // Step D: Non-maximum suppression so one arrow shaft + fletching isn't counted twice
        val minSep = if (isInner) 0.11f else 0.065f
        val merged = mutableListOf<ArrowCandidate>()
        for (candidate in rawHits.sortedByDescending { it.confidence }) {
            val tooClose = merged.any { existing ->
                hypot(candidate.normX - existing.normX, candidate.normY - existing.normY) < minSep
            }
            if (!tooClose) merged.add(candidate)
        }
        return merged
    }

    private fun expectedRingClass(normDist: Float, isInner: Boolean): Byte = if (isInner) {
        when {
            normDist <= 0.40f -> CLS_GOLD
            normDist <= 0.80f -> CLS_RED
            else -> CLS_BLUE
        }
    } else {
        when {
            normDist <= 0.20f -> CLS_GOLD
            normDist <= 0.40f -> CLS_RED
            normDist <= 0.60f -> CLS_BLUE
            normDist <= 0.80f -> CLS_BLACK
            else -> CLS_WHITE
        }
    }

    private fun isNearRingBorder(normDist: Float, isInner: Boolean): Boolean {
        val step = if (isInner) 0.20f else 0.10f
        val mod = normDist % step
        val distToLine = min(mod, step - mod)
        return distToLine < 0.018f
    }

    private fun scoreFromNormalizedDistance(normDist: Float, faceType: TargetFaceType): String =
        when (faceType) {
            TargetFaceType.FULL_10_RING -> when {
                normDist <= 0.055f -> "X"
                normDist <= 0.105f -> "10"
                normDist <= 0.205f -> "9"
                normDist <= 0.305f -> "8"
                normDist <= 0.405f -> "7"
                normDist <= 0.505f -> "6"
                normDist <= 0.605f -> "5"
                normDist <= 0.705f -> "4"
                normDist <= 0.805f -> "3"
                normDist <= 0.905f -> "2"
                normDist <= 1.005f -> "1"
                else -> "M"
            }
            TargetFaceType.INNER_5_RING, TargetFaceType.THREE_SPOT -> when {
                normDist <= 0.105f -> "X"
                normDist <= 0.205f -> "10"
                normDist <= 0.405f -> "9"
                normDist <= 0.605f -> "8"
                normDist <= 0.805f -> "7"
                normDist <= 1.005f -> "6"
                else -> "M"
            }
        }

    private fun buildSummaryNote(face: TargetFaceType, count: Int): String {
        return if (languageProvider() == AppLanguage.ENGLISH) {
            if (count == 0) "Target detected offline (${face.labelEn}) — tap closer if arrows were faint"
            else "Detected offline ($count arrows)"
        } else {
            if (count == 0) "تم تحديد ${face.labelAr} بدون نت — لم تتضح السهام"
            else "اكتشاف بدون نت ($count أسهم)"
        }
    }

    private fun tokenToSortValue(token: String): Int = when (token) {
        "X" -> 11
        "10" -> 10
        "9" -> 9
        "8" -> 8
        "7" -> 7
        "6" -> 6
        "5" -> 5
        "4" -> 4
        "3" -> 3
        "2" -> 2
        "1" -> 1
        else -> 0
    }

    private fun medianOrNull(values: List<Float>): Float? {
        if (values.isEmpty()) return null
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2f
    }

    private fun scaleToWorkingSize(bitmap: Bitmap, maxDim: Int): Bitmap {
        val maxSide = max(bitmap.width, bitmap.height)
        if (maxSide <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val tw = (bitmap.width * ratio).toInt().coerceAtLeast(64)
        val th = (bitmap.height * ratio).toInt().coerceAtLeast(64)
        return Bitmap.createScaledBitmap(bitmap, tw, th, true)
    }

    private fun msg(ar: String, en: String): String =
        if (languageProvider() == AppLanguage.ENGLISH) en else ar

    private data class GoldCluster(
        val cx: Float,
        val cy: Float,
        val area: Int,
        val approxRadius: Float
    )

    private data class TargetGeometry(
        val cx: Float,
        val cy: Float,
        val rx: Float,
        val ry: Float
    )

    private data class ArrowCandidate(
        val token: String,
        val normX: Float,
        val normY: Float,
        val confidence: Float,
        val targetIndex: Int = 0
    )

    private companion object {
        const val MAX_WORK_DIM = 400
        const val CLS_GOLD: Byte = 0
        const val CLS_RED: Byte = 1
        const val CLS_BLUE: Byte = 2
        const val CLS_BLACK: Byte = 3
        const val CLS_WHITE: Byte = 4
        const val CLS_OTHER: Byte = 5
    }
}
