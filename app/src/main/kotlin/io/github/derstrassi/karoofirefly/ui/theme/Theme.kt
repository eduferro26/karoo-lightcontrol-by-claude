package io.github.derstrassi.karoofirefly.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Colors measured from Karoo OS screenshots (480x800, density 1.875), so the extension looks like
 * a native Karoo screen.
 */
object KarooColors {
    val Background = Color(0xFFFFFFFF)

    /** Grey band behind section headers, menu cards, segmented control and slider track. */
    val Band = Color(0xFFF4F4F4)

    /** 1 dp separators under the title bar and between rows; also progress-bar track. */
    val Divider = Color(0xFFDDDDDD)

    /** Slate blue-grey: back button, list icons, selected segment, slider thumb. */
    val Accent = Color(0xFFA0B4BE)

    /** Darker slate used for filled buttons (e.g. "SELECCIONAR"). */
    val Button = Color(0xFF6E8A98)

    val Text = Color(0xFF000000)

    /** Dark slate of the big setting headings and segmented-control labels ("Brillo automático"). */
    val Heading = Color(0xFF1B2D2D)

    /** Unselected radio ring. */
    val RadioOff = Color(0xFF777777)

    /** Test sent but not confirmed by the light. */
    val Warning = Color(0xFFF5A623)

    /** Secondary / description text. */
    val TextSecondary = Color(0xFF7D7D7D)

    /** "Actual" style hint text. */
    val TextHint = Color(0xFF979797)

    /** "CONECTADO", check marks, connected card border. */
    val Green = Color(0xFF0DBA75)

    /** Battery / progress fill. */
    val GreenFill = Color(0xFF32E09A)

    /** "Eliminar" and other destructive actions. */
    val Red = Color(0xFFFF5252)
}

private val KarooColorScheme =
    lightColorScheme(
        primary = KarooColors.Button,
        onPrimary = Color.White,
        secondary = KarooColors.Accent,
        onSecondary = Color.Black,
        tertiary = KarooColors.Green,
        background = KarooColors.Background,
        onBackground = KarooColors.Text,
        surface = KarooColors.Background,
        onSurface = KarooColors.Text,
        surfaceVariant = KarooColors.Band,
        onSurfaceVariant = KarooColors.TextSecondary,
        outline = KarooColors.Divider,
        outlineVariant = KarooColors.Divider,
        error = KarooColors.Red,
    )

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KarooColorScheme,
        content = content,
    )
}
