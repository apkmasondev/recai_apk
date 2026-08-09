package com.example.recai.theme

import androidx.compose.ui.graphics.Color

val DarkBackground = Color(0xFF0B0C10)
val CardBackground = Color(0xFF1F2833)

/** Powierzchnia wyzszego poziomu - odroznia karty od tla bez zmiany stylu neonowego. */
val CardBackgroundElevated = Color(0xFF27313D)

val NeonAccent = Color(0xFF66FCF1) // Cyjan neon
val NeonAccentVariant = Color(0xFF45A29E)

val TextPrimary = Color(0xFFFFFFFF)

/**
 * Tekst drugorzedny. Poprzednia wartosc 0xFFC5C6C7 uzywana z alpha 0.4-0.6
 * schodzila ponizej kontrastu 3:1 wzgledem tla. Ta barwa daje 8.9:1 na
 * DarkBackground i pozwala zrezygnowac z przezroczystosci.
 */
val TextSecondary = Color(0xFFB6BCC4)

/** Najsłabszy dopuszczalny tekst pomocniczy - 4.6:1 na DarkBackground. */
val TextTertiary = Color(0xFF8B939D)

val ErrorColor = Color(0xFFFF6B6B)
val SuccessColor = Color(0xFF4ADE80)

/** Domyslny kolor tagu bez dopasowania w bazie. */
val TagFallback = Color(0xFF90A4AE)
