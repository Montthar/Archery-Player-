package com.example.data

enum class ThemeMode(val labelAr: String, val labelEn: String) {
    SYSTEM("لون النظام", "System"),
    LIGHT("فاتح", "Light"),
    DARK("داكن", "Dark")
}

enum class AppLanguage(val code: String, val labelNative: String, val isRtl: Boolean) {
    ARABIC("ar", "العربية", true),
    ENGLISH("en", "English", false);

    companion object {
        fun safeFrom(raw: String?): AppLanguage =
            entries.firstOrNull { it.name == raw || it.code == raw } ?: ARABIC
    }
}

val LocalAppLanguage = androidx.compose.runtime.compositionLocalOf { AppLanguage.ARABIC }

@androidx.compose.runtime.Composable
fun tr(ar: String, en: String): String =
    if (LocalAppLanguage.current == AppLanguage.ENGLISH) en else ar

enum class RoundType(val labelAr: String, val shortAr: String, val labelEn: String, val shortEn: String) {
    INDOOR_18M("داخلي 18م", "18م", "Indoor 18m", "18m"),
    OUTDOOR_70M("خارجي 70م", "70م", "Outdoor 70m", "70m"),
    OUTDOOR_50M("كومباوند 50م", "50م", "Compound 50m", "50m"),
    TRAINING("تدريب حر", "تدريب", "Free Practice", "Practice"),
    CUSTOM("جولة مخصصة", "مخصص", "Custom Round", "Custom");

    @androidx.compose.runtime.Composable
    fun label(): String = tr(labelAr, labelEn)

    @androidx.compose.runtime.Composable
    fun shortLabel(): String = tr(shortAr, shortEn)

    companion object {
        fun safeFrom(raw: String?): RoundType =
            entries.firstOrNull { it.name == raw } ?: TRAINING
    }
}

enum class TargetFaceType(val labelAr: String, val labelEn: String) {
    FULL_10_RING("وجه كامل (10 حلقات)", "Full 10-Ring"),
    INNER_5_RING("وجه مصغر (6-10)", "Inner 5-Ring (6-10)"),
    THREE_SPOT("ثلاثي (Vegas 3-Spot)", "Vegas 3-Spot");

    @androidx.compose.runtime.Composable
    fun label(): String = tr(labelAr, labelEn)

    companion object {
        fun safeFrom(raw: String?): TargetFaceType =
            entries.firstOrNull { it.name == raw } ?: FULL_10_RING
    }
}

enum class WeatherCondition(val labelAr: String, val labelEn: String) {
    INDOOR("صالة مغلقة", "Indoor"),
    CALM("هادئ", "Calm"),
    LIGHT_WIND("رياح خفيفة", "Light Wind"),
    STRONG_WIND("رياح قوية", "Strong Wind");

    @androidx.compose.runtime.Composable
    fun label(): String = tr(labelAr, labelEn)

    companion object {
        fun safeFrom(raw: String?): WeatherCondition =
            entries.firstOrNull { it.name == raw } ?: CALM
    }
}

enum class BowType(val labelAr: String, val labelEn: String) {
    RECURVE("ريكيرف (Recurve)", "Recurve"),
    COMPOUND("كومباوند (Compound)", "Compound"),
    BAREBOW("بيربو (Barebow)", "Barebow"),
    TRADITIONAL("تقليدي (Traditional)", "Traditional");

    @androidx.compose.runtime.Composable
    fun label(): String = tr(labelAr, labelEn)

    companion object {
        fun safeFrom(raw: String?): BowType =
            entries.firstOrNull { it.name == raw } ?: RECURVE
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class PlayerProfile(
    val id: String = "",
    val name: String = "",
    val bowType: String = BowType.RECURVE.name,
    val clubOrNote: String = "",
    val description: String = "",
    val photoPath: String = "",
    val isPinned: Boolean = false,
    val preferredDistance: Int = 18,
    val preferredArrowsPerEnd: Int = 6,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

data class ArcheryRound(
    val id: String = "",
    val playerId: String = "",
    val playerName: String = "",
    val title: String = "",
    val roundType: String = RoundType.INDOOR_18M.name,
    val distanceMeters: Long = 18L,
    val targetFace: String = TargetFaceType.FULL_10_RING.name,
    val arrowsPerEnd: Long = 3L,
    val totalEnds: Long = 20L,
    val endsCount: Long = 0L,
    val arrowsCount: Long = 0L,
    val totalScore: Long = 0L,
    val xCount: Long = 0L,
    val tenCount: Long = 0L,
    val missCount: Long = 0L,
    val averageArrow: Double = 0.0,
    val weather: String = WeatherCondition.INDOOR.name,
    val bowName: String = "",
    val notes: String = "",
    val endsScores: List<String> = emptyList(),
    val arrowHits: List<String> = emptyList(),
    val endNotes: List<String> = emptyList(),
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
) {
    val parsedEnds: List<List<String>>
        get() = endsScores.map { line ->
            if (line.isBlank()) emptyList() else line.split(",").filter { it.isNotBlank() }
        }

    fun noteForEnd(index: Int): String = endNotes.getOrNull(index).orEmpty()
}

data class BowProfile(
    val id: String = "",
    val name: String = "",
    val bowType: String = BowType.RECURVE.name,
    val drawWeightLbs: Double = 36.0,
    val drawLengthIn: Double = 28.0,
    val arrowSpec: String = "",
    val braceHeight: String = "",
    val tillerNote: String = "",
    val notes: String = "",
    val active: Boolean = false,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

data class SightMark(
    val id: String = "",
    val bowId: String = "",
    val bowName: String = "",
    val distanceMeters: Long = 18L,
    val elevation: String = "",
    val windage: String = "",
    val notes: String = "",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

data class ArrowShot(
    val token: String, // "X", "10".."1", "M"
    val normX: Float? = null, // -1f..1f relative to target radius
    val normY: Float? = null
) {
    val points: Int
        get() = tokenToPoints(token)

    fun toHitStringOrNull(): String? {
        val x = normX ?: return null
        val y = normY ?: return null
        return "%.3f,%.3f,%s".format(java.util.Locale.US, x, y, token)
    }
}

data class ActiveSession(
    val playerId: String = "",
    val playerName: String = "",
    val title: String,
    val roundType: RoundType,
    val distanceMeters: Int,
    val targetFace: TargetFaceType,
    val arrowsPerEnd: Int,
    val totalEnds: Int,
    val weather: WeatherCondition,
    val bowName: String,
    val notes: String = "",
    val ends: List<List<ArrowShot>> = emptyList(),
    val currentEnd: List<ArrowShot> = emptyList(),
    val endNotes: Map<Int, String> = emptyMap()
) {
    val allRecordedArrows: List<ArrowShot>
        get() = ends.flatten() + currentEnd

    val completedEndsCount: Int
        get() = ends.size

    val totalArrowsRecorded: Int
        get() = allRecordedArrows.size

    val plannedArrowsTotal: Int
        get() = arrowsPerEnd * totalEnds

    val maxPossibleScore: Int
        get() = plannedArrowsTotal * 10

    val totalScore: Int
        get() = allRecordedArrows.sumOf { it.points }

    val xCount: Int
        get() = allRecordedArrows.count { it.token == "X" }

    val tenPlusXCount: Int
        get() = allRecordedArrows.count { it.token == "X" || it.token == "10" }

    val missCount: Int
        get() = allRecordedArrows.count { it.token == "M" }

    val averageArrow: Double
        get() = if (totalArrowsRecorded == 0) 0.0 else totalScore.toDouble() / totalArrowsRecorded.toDouble()

    val projectedFinalTotal: Int
        get() = if (totalArrowsRecorded == 0) 0 else kotlin.math.round(averageArrow * plannedArrowsTotal).toInt()

    val currentEndScore: Int
        get() = currentEnd.sumOf { it.points }

    val currentEndNumber: Int
        get() = (ends.size + 1).coerceAtMost(totalEnds)

    val allEndsForDisplay: List<List<ArrowShot>>
        get() = if (currentEnd.isNotEmpty()) ends + listOf(currentEnd) else ends
}

data class RoundTemplate(
    val title: String,
    val subtitle: String,
    val roundType: RoundType,
    val distanceMeters: Int,
    val targetFace: TargetFaceType,
    val arrowsPerEnd: Int,
    val totalEnds: Int,
    val weather: WeatherCondition,
    val titleEn: String = title,
    val subtitleEn: String = subtitle
)

val defaultRoundTemplates = listOf(
    RoundTemplate(
        title = "WA 18م داخلي",
        subtitle = "60 سهم • 20 إرسال × 3",
        roundType = RoundType.INDOOR_18M,
        distanceMeters = 18,
        targetFace = TargetFaceType.FULL_10_RING,
        arrowsPerEnd = 3,
        totalEnds = 20,
        weather = WeatherCondition.INDOOR,
        titleEn = "WA 18m Indoor",
        subtitleEn = "60 arrows • 20 ends × 3"
    ),
    RoundTemplate(
        title = "WA 70م خارجي",
        subtitle = "72 سهم • 12 إرسال × 6",
        roundType = RoundType.OUTDOOR_70M,
        distanceMeters = 70,
        targetFace = TargetFaceType.FULL_10_RING,
        arrowsPerEnd = 6,
        totalEnds = 12,
        weather = WeatherCondition.CALM,
        titleEn = "WA 70m Outdoor",
        subtitleEn = "72 arrows • 12 ends × 6"
    ),
    RoundTemplate(
        title = "WA 50م كومباوند",
        subtitle = "72 سهم • 12 إرسال × 6",
        roundType = RoundType.OUTDOOR_50M,
        distanceMeters = 50,
        targetFace = TargetFaceType.INNER_5_RING,
        arrowsPerEnd = 6,
        totalEnds = 12,
        weather = WeatherCondition.CALM,
        titleEn = "WA 50m Compound",
        subtitleEn = "72 arrows • 12 ends × 6"
    ),
    RoundTemplate(
        title = "تدريب 30م سريع",
        subtitle = "36 سهم • 6 إرسالات × 6",
        roundType = RoundType.TRAINING,
        distanceMeters = 30,
        targetFace = TargetFaceType.FULL_10_RING,
        arrowsPerEnd = 6,
        totalEnds = 6,
        weather = WeatherCondition.CALM,
        titleEn = "Quick 30m Practice",
        subtitleEn = "36 arrows • 6 ends × 6"
    )
)

fun tokenToPoints(token: String): Int = when (token.uppercase()) {
    "X", "10" -> 10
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

fun parseHitTriple(raw: String): Triple<Float, Float, String>? {
    val parts = raw.split(",")
    if (parts.size < 3) return null
    val x = parts[0].toFloatOrNull() ?: return null
    val y = parts[1].toFloatOrNull() ?: return null
    return Triple(x.coerceIn(-1.2f, 1.2f), y.coerceIn(-1.2f, 1.2f), parts[2])
}

val ALL_SCORE_TOKENS = listOf("X", "10", "9", "8", "7", "6", "5", "4", "3", "2", "1", "M")

private const val END_NOTES_SEPARATOR = "\u001E"

fun encodeEndNotes(notes: List<String>): String =
    notes.joinToString(END_NOTES_SEPARATOR) {
        it.replace(END_NOTES_SEPARATOR, " ").replace("\n", " ").trim().take(200)
    }

fun decodeEndNotes(encoded: String): List<String> =
    if (encoded.isEmpty()) emptyList() else encoded.split(END_NOTES_SEPARATOR)

val QUICK_END_NOTE_PRESETS = listOf(
    "كمل لعب",
    "صارت له إصابة",
    "توقف مؤقت",
    "رياح قوية",
    "تعديل معدة"
)

val QUICK_END_NOTE_PRESETS_EN = listOf(
    "Continued shooting",
    "Minor injury",
    "Paused",
    "Strong wind",
    "Gear adjustment"
)

fun endNotePresetsFor(language: AppLanguage): List<String> =
    if (language == AppLanguage.ENGLISH) QUICK_END_NOTE_PRESETS_EN else QUICK_END_NOTE_PRESETS
