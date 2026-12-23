package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// World Archery Brand & Target Ring Palette
val ArcheryGold = Color(0xFFF5B700)
val ArcheryGoldDeep = Color(0xFFD99B00)
val ArcheryGoldSoft = Color(0xFFFFF3CC)
val ArcheryCobalt = Color(0xFF0077C8)
val ArcheryCobaltDark = Color(0xFF005A99)
val ArcheryCobaltSoft = Color(0xFFDCEFFF)
val ArcheryCrimson = Color(0xFFD92638)
val ArcheryCrimsonSoft = Color(0xFFFFE1E4)
val ArcheryEmerald = Color(0xFF15803D)
val ArcheryEmeraldSoft = Color(0xFFDCFCE7)
val ArcheryAmber = Color(0xFFD97706)

// Light Daylight Range Palette (Crisp Outdoor Readability)
val LightBackground = Color(0xFFF4F6F9)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFEAEFF5)
val LightOutline = Color(0xFFD0D9E4)
val LightOnBackground = Color(0xFF0F172A)
val LightOnSurfaceVariant = Color(0xFF475569)
val LightHeroCard = Color(0xFF0F172A)
val LightHeroCardSurface = Color(0xFF1E293B)

// Dark Indoor Range Palette (Obsidian Precision)
val DarkBackground = Color(0xFF0B0F17)
val DarkSurface = Color(0xFF141B27)
val DarkSurfaceVariant = Color(0xFF1F293B)
val DarkOutline = Color(0xFF334155)
val DarkOnBackground = Color(0xFFF1F5F9)
val DarkOnSurfaceVariant = Color(0xFF94A3B8)

// Official Target Face Ring Colors
val RingGold = Color(0xFFF7C927)
val RingGoldInner = Color(0xFFFFDC55)
val RingRed = Color(0xFFE02838)
val RingBlue = Color(0xFF0084D6)
val RingBlack = Color(0xFF1E242B)
val RingWhite = Color(0xFFF8FAFC)
val RingMiss = Color(0xFF64748B)
val RingBorderDark = Color(0xFF0F172A)
val RingBorderLight = Color(0xFFCBD5E1)

fun arrowRingColor(scoreToken: String): Color = when (scoreToken.uppercase()) {
    "X", "10", "9" -> RingGold
    "8", "7" -> RingRed
    "6", "5" -> RingBlue
    "4", "3" -> RingBlack
    "2", "1" -> RingWhite
    else -> RingMiss
}

fun arrowRingContentColor(scoreToken: String): Color = when (scoreToken.uppercase()) {
    "X", "10", "9", "2", "1" -> Color(0xFF0F172A)
    else -> Color(0xFFFFFFFF)
}
