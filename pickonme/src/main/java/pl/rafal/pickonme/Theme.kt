package pl.rafal.pickonme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val DarkBackground = Color(0xFF0A0A0D)      // Głęboka czerń pod AMOLED
val DarkSurface = Color(0xFF141419)         // Tło kart i kontenerów
val DarkSurfaceVariant = Color(0xFF202028)  // Tło przycisków pomocniczych i pigułek
val DarkOutline = Color(0xFF2E2E38)         // Subtelne obramowania
val AccentDelete = Color(0xFFFF453A)        // Nowoczesny koralowy czerwony (iOS/M3 Dark)
val AccentKeep = Color(0xFF32D74B)          // Szmaragdowa zieleń
val AccentPrimary = Color(0xFF7B61FF)       // Fioletowy akcent dla postępu i statystyk

private val PickOnMeDarkColorScheme = darkColorScheme(
    primary = AccentPrimary,
    onPrimary = Color.White,
    background = DarkBackground,
    onBackground = Color(0xFFF2F2F7),
    surface = DarkSurface,
    onSurface = Color(0xFFF2F2F7),
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFF9E9EA9),
    outline = DarkOutline,
    error = AccentDelete,
    onError = Color.White
)

@Composable
fun PickOnMeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PickOnMeDarkColorScheme,
        content = content
    )
}
