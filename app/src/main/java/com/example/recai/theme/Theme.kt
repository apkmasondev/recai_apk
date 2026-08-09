package com.example.recai.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = NeonAccent,
    onPrimary = DarkBackground,
    primaryContainer = NeonAccentVariant,
    onPrimaryContainer = DarkBackground,
    secondary = NeonAccentVariant,
    onSecondary = DarkBackground,
    tertiary = NeonAccent,
    onTertiary = DarkBackground,
    background = DarkBackground,
    onBackground = TextPrimary,
    surface = CardBackground,
    onSurface = TextPrimary,
    // Wczesniej surfaceVariant/onSurfaceVariant zostawaly domyslne (fioletowawe
    // z palety Material), przez co nieaktywne FilterChipy i obramowania pol
    // tekstowych odstawaly od motywu i mialy slaby kontrast.
    surfaceVariant = CardBackgroundElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerHighest = CardBackgroundElevated,
    outline = TextTertiary,
    outlineVariant = CardBackgroundElevated,
    error = ErrorColor,
    onError = DarkBackground,
    scrim = DarkBackground
)

@Composable
fun RecAITheme(
    content: @Composable () -> Unit
) {
    // Aplikacja celowo dziala tylko w ciemnym motywie "Premium Cyberpunk Neon",
    // dlatego nie ma tu przelacznika ani dynamicznych kolorow.
    //
    // Usunieto SideEffect ustawiajacy window.statusBarColor: to API jest
    // deprecated i nie dziala od Androida 15, a rzutowanie
    // (view.context as Activity) wywalalo sie w podgladzie i w kontekstach
    // opakowanych. Kolory paskow systemowych sa ustawione w themes.xml,
    // a tryb edge-to-edge wlacza MainActivity.
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography,
        content = content
    )
}
