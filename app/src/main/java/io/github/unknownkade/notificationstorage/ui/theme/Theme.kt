package io.github.unknownkade.notificationstorage.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import io.github.unknownkade.notificationstorage.data.settings.ColorPalette
import io.github.unknownkade.notificationstorage.data.settings.ThemeMode

/** Whether [mode] means dark colors right now; Auto follows the system setting. */
@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.AUTO -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

/**
 * The card design's colors. Material components get the same colors through
 * [MaterialTheme.colorScheme]; the cards, stacks and swipe-to-delete read these directly.
 */
@Immutable
data class AppColors(
    /** Screen background. */
    val bg: Color,
    /** Card and field background. */
    val card: Color,
    /** Main text. */
    val on: Color,
    /** Secondary text and icons. */
    val variant: Color,
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    /** Borders, dividers and switch tracks when off. */
    val line: Color,
    /** The first and second cards peeking out from under a folded stack. */
    val layerA: Color,
    val layerB: Color,
    val error: Color,
    val onError: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val snackBg: Color,
    val snackFg: Color,
    val snackAccent: Color,
    val dark: Boolean,
    /** Selection: the selected chip, the segmented highlight, the open filter button. */
    val selection: Color = on,
    val onSelection: Color = bg,
    /** Marks: stars and unread dots. */
    val mark: Color = accent,
    /** The "New" badge. */
    val badge: Color = accentContainer,
    val onBadge: Color = onAccentContainer,
)

val LocalAppColors = staticCompositionLocalOf { classicLight }

/** The current [AppColors]. */
val appColors: AppColors
    @Composable get() = LocalAppColors.current

/** The colors of [palette], light or dark. */
fun ColorPalette.colors(dark: Boolean): AppColors = when (this) {
    ColorPalette.CLASSIC -> if (dark) classicDark else classicLight
    ColorPalette.DUSK -> if (dark) duskDark else duskLight
    ColorPalette.LAGOON -> if (dark) lagoonDark else lagoonLight
    ColorPalette.EMBER -> if (dark) emberDark else emberLight
}

/** The four colors the Colors picker shows for [this]. */
val ColorPalette.swatch: List<Color>
    get() = when (this) {
        ColorPalette.CLASSIC -> listOf(c(0xF2F0EC), c(0x64605A), c(0x2F55D4), c(0x1C1B19))
        // Kade's colorhunt.co palette, navy to raspberry.
        ColorPalette.DUSK -> listOf(c(0x1D356D), c(0x52366F), c(0x86396E), c(0xC23E73))
        ColorPalette.LAGOON -> listOf(c(0x0B3B4F), c(0x13667A), c(0x2A9D8F), c(0xE9C46A))
        ColorPalette.EMBER -> listOf(c(0x2B2118), c(0x6F3B1F), c(0xC8553D), c(0xF2A65A))
    }

/** The app's theme: [palette] in light or dark, for both the cards and Material components. */
@Composable
fun NotificationStorageTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    palette: ColorPalette = ColorPalette.CLASSIC,
    content: @Composable () -> Unit,
) {
    val colors = animated(palette.colors(darkTheme))
    CompositionLocalProvider(LocalAppColors provides colors) {
        MaterialTheme(colorScheme = colors.toColorScheme(), content = content)
    }
}

/** [target], with every color fading to its new value when the theme or palette changes. */
@Composable
private fun animated(target: AppColors): AppColors {
    val spec = tween<Color>(400)
    return AppColors(
        bg = animateColorAsState(target.bg, spec, label = "bg").value,
        card = animateColorAsState(target.card, spec, label = "card").value,
        on = animateColorAsState(target.on, spec, label = "on").value,
        variant = animateColorAsState(target.variant, spec, label = "variant").value,
        accent = animateColorAsState(target.accent, spec, label = "accent").value,
        onAccent = animateColorAsState(target.onAccent, spec, label = "onAccent").value,
        accentContainer = animateColorAsState(target.accentContainer, spec, label = "accentContainer").value,
        onAccentContainer = animateColorAsState(target.onAccentContainer, spec, label = "onAccentContainer").value,
        line = animateColorAsState(target.line, spec, label = "line").value,
        layerA = animateColorAsState(target.layerA, spec, label = "layerA").value,
        layerB = animateColorAsState(target.layerB, spec, label = "layerB").value,
        error = animateColorAsState(target.error, spec, label = "error").value,
        onError = animateColorAsState(target.onError, spec, label = "onError").value,
        errorContainer = animateColorAsState(target.errorContainer, spec, label = "errorContainer").value,
        onErrorContainer = animateColorAsState(target.onErrorContainer, spec, label = "onErrorContainer").value,
        snackBg = animateColorAsState(target.snackBg, spec, label = "snackBg").value,
        snackFg = animateColorAsState(target.snackFg, spec, label = "snackFg").value,
        snackAccent = animateColorAsState(target.snackAccent, spec, label = "snackAccent").value,
        dark = target.dark,
        selection = animateColorAsState(target.selection, spec, label = "selection").value,
        onSelection = animateColorAsState(target.onSelection, spec, label = "onSelection").value,
        mark = animateColorAsState(target.mark, spec, label = "mark").value,
        badge = animateColorAsState(target.badge, spec, label = "badge").value,
        onBadge = animateColorAsState(target.onBadge, spec, label = "onBadge").value,
    )
}

private fun AppColors.toColorScheme() = if (dark) {
    darkColorScheme(
        primary = accent, onPrimary = onAccent, primaryContainer = accentContainer, onPrimaryContainer = onAccentContainer,
        secondary = accent, onSecondary = onAccent, secondaryContainer = accentContainer, onSecondaryContainer = onAccentContainer,
        tertiary = accent, onTertiary = onAccent,
        background = bg, onBackground = on, surface = bg, onSurface = on, surfaceVariant = line, onSurfaceVariant = variant,
        surfaceContainerLowest = card, surfaceContainerLow = card, surfaceContainer = card, surfaceContainerHigh = card,
        surfaceContainerHighest = layerA, surfaceBright = card, surfaceDim = bg,
        outline = variant, outlineVariant = line,
        error = error, onError = onError, errorContainer = errorContainer, onErrorContainer = onErrorContainer,
        inverseSurface = snackBg, inverseOnSurface = snackFg, inversePrimary = snackAccent,
    )
} else {
    lightColorScheme(
        primary = accent, onPrimary = onAccent, primaryContainer = accentContainer, onPrimaryContainer = onAccentContainer,
        secondary = accent, onSecondary = onAccent, secondaryContainer = accentContainer, onSecondaryContainer = onAccentContainer,
        tertiary = accent, onTertiary = onAccent,
        background = bg, onBackground = on, surface = bg, onSurface = on, surfaceVariant = line, onSurfaceVariant = variant,
        surfaceContainerLowest = card, surfaceContainerLow = card, surfaceContainer = card, surfaceContainerHigh = card,
        surfaceContainerHighest = layerB, surfaceBright = card, surfaceDim = layerB,
        outline = variant, outlineVariant = line,
        error = error, onError = onError, errorContainer = errorContainer, onErrorContainer = onErrorContainer,
        inverseSurface = snackBg, inverseOnSurface = snackFg, inversePrimary = snackAccent,
    )
}

private fun c(rgb: Long) = Color(0xFF000000 or rgb)

// Colors from the design prototype. Each palette overrides Classic's colors; error colors are shared.
// Dusk, Lagoon and Ember use all four of their colors: text, selection, marks and accent.
private val classicLight = AppColors(
    bg = c(0xF2F0EC), card = c(0xFFFFFF), on = c(0x1C1B19), variant = c(0x64605A),
    accent = c(0x2F55D4), onAccent = c(0xFFFFFF), accentContainer = c(0xE2E8FB), onAccentContainer = c(0x16307F),
    line = c(0xE2DED7), layerA = c(0xFAF9F6), layerB = c(0xEFEDE8),
    error = c(0xC4321F), onError = c(0xFFFFFF), errorContainer = c(0xF9DEDA), onErrorContainer = c(0x8A1C12),
    snackBg = c(0x2C2B29), snackFg = c(0xF2F0EC), snackAccent = c(0x9DB2FF), dark = false,
)

private val classicDark = AppColors(
    bg = c(0x121211), card = c(0x1E1D1B), on = c(0xEEECE8), variant = c(0xABA69F),
    accent = c(0x9DB2FF), onAccent = c(0x0E1F5C), accentContainer = c(0x24305A), onAccentContainer = c(0xD6DEFF),
    line = c(0x2E2C29), layerA = c(0x1A1918), layerB = c(0x161514),
    error = c(0xFF8A7A), onError = c(0x3A0A04), errorContainer = c(0x5C1D17), onErrorContainer = c(0xFFDAD4),
    snackBg = c(0xEEECE8), snackFg = c(0x1C1B19), snackAccent = c(0x2F55D4), dark = true,
)

private val duskLight = classicLight.copy(
    bg = c(0xF3EEF3), card = c(0xFFFFFF), on = c(0x1D356D), variant = c(0x665C77),
    accent = c(0xC23E73), onAccent = c(0xFFFFFF), accentContainer = c(0xF5DEEA), onAccentContainer = c(0x86396E),
    line = c(0xE5DAE5), layerA = c(0xFAF6F9), layerB = c(0xEEE6EE),
    snackBg = c(0x1D356D), snackFg = c(0xF3EEF3), snackAccent = c(0xF3A2C3),
    selection = c(0x52366F), onSelection = c(0xFFFFFF), mark = c(0x86396E), badge = c(0x86396E), onBadge = c(0xFFFFFF),
)

private val duskDark = classicDark.copy(
    bg = c(0x10172E), card = c(0x1D2648), on = c(0xEEE8F4), variant = c(0xAFA3C6),
    accent = c(0xE7739F), onAccent = c(0x3B0A22), accentContainer = c(0x52366F), onAccentContainer = c(0xF7DDEA),
    line = c(0x2E3663), layerA = c(0x19213F), layerB = c(0x151C37),
    snackBg = c(0xEEE8F4), snackFg = c(0x1D2343), snackAccent = c(0xC23E73),
    selection = c(0x52366F), onSelection = c(0xFFFFFF), mark = c(0xB4579A), badge = c(0xB4579A), onBadge = c(0xFFFFFF),
)

private val lagoonLight = classicLight.copy(
    bg = c(0xEEF3F2), card = c(0xFFFFFF), on = c(0x0B3B4F), variant = c(0x5B6E70),
    accent = c(0x1F8A7D), onAccent = c(0xFFFFFF), accentContainer = c(0xD6EEF0), onAccentContainer = c(0x0B4F5E),
    line = c(0xD9E4E3), layerA = c(0xF7FAFA), layerB = c(0xE8EFEE),
    snackBg = c(0x0B3B4F), snackFg = c(0xEEF3F2), snackAccent = c(0xE9C46A),
    selection = c(0x13667A), onSelection = c(0xFFFFFF), mark = c(0xE0A93B), badge = c(0xE0A93B), onBadge = c(0x3A2A05),
)

private val lagoonDark = classicDark.copy(
    bg = c(0x0A1A20), card = c(0x13282F), on = c(0xE6F0EF), variant = c(0x98ADAD),
    accent = c(0x5CC8B8), onAccent = c(0x032A26), accentContainer = c(0x13525C), onAccentContainer = c(0xCFF3EE),
    line = c(0x20383F), layerA = c(0x11242A), layerB = c(0x0E1F25),
    snackBg = c(0xE6F0EF), snackFg = c(0x10262E), snackAccent = c(0x13798A),
    selection = c(0x13667A), onSelection = c(0xFFFFFF), mark = c(0xE9C46A), badge = c(0xE9C46A), onBadge = c(0x3A2A05),
)

private val emberLight = classicLight.copy(
    bg = c(0xF6F0EA), card = c(0xFFFFFF), on = c(0x2B2118), variant = c(0x76665A),
    accent = c(0xC8553D), onAccent = c(0xFFFFFF), accentContainer = c(0xF8E0D4), onAccentContainer = c(0x7A2E16),
    line = c(0xE8DDD3), layerA = c(0xFBF7F3), layerB = c(0xF0E8E0),
    snackBg = c(0x2B2118), snackFg = c(0xF6F0EA), snackAccent = c(0xF2A65A),
    selection = c(0x6F3B1F), onSelection = c(0xFFFFFF), mark = c(0xE8913A), badge = c(0xE8913A), onBadge = c(0x3A1A02),
)

private val emberDark = classicDark.copy(
    bg = c(0x17110D), card = c(0x261C16), on = c(0xF3E9E0), variant = c(0xB8A595),
    accent = c(0xF08A5D), onAccent = c(0x3A1305), accentContainer = c(0x5A2A17), onAccentContainer = c(0xFFDCC9),
    line = c(0x3A2C22), layerA = c(0x211812), layerB = c(0x1C1410),
    snackBg = c(0xF3E9E0), snackFg = c(0x2B2118), snackAccent = c(0xC0502F),
    selection = c(0x8A4A28), onSelection = c(0xFFFFFF), mark = c(0xF2A65A), badge = c(0xF2A65A), onBadge = c(0x3A1A02),
)
