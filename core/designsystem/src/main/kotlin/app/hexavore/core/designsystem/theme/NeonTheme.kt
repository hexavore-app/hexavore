package app.hexavore.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hexavore.core.designsystem.R

/**
 * Le thème : schéma Material 3, typographie, formes, et les jetons propres au projet. Un
 * néon fonctionnel : une seule chose brille par zone, le fond reste sombre et neutre, une
 * couleur a un seul sens.
 */
@Composable
fun NeonTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val macros = remember(darkTheme) { macroColorScheme(darkTheme) }
    val colors = remember(darkTheme) { neonColorScheme(darkTheme) }

    CompositionLocalProvider(
        LocalMacroColors provides macros,
        LocalMotion provides rememberMotion(),
        LocalGold provides if (darkTheme) DarkGold else LightGold,
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = NeonTypography,
            shapes = NeonShapes,
            content = content,
        )
    }
}

/** Accès aux jetons que Material 3 ne couvre pas. */
object NeonTheme {
    /** Les six teintes et leurs déclinaisons, pour le thème courant. */
    val macros: MacroColorScheme
        @Composable @ReadOnlyComposable
        get() = LocalMacroColors.current

    /** Les durées d'animation, déjà ramenées à zéro si l'appareil le demande. */
    val motion: Motion
        @Composable @ReadOnlyComposable
        get() = LocalMotion.current

    /**
     * L'or d'une journée parfaite : seule teinte hors des six et de Material, parce qu'elle
     * récompense sans désigner de donnée.
     */
    val gold: Color
        @Composable @ReadOnlyComposable
        get() = LocalGold.current
}

// Aucun role de couleur au-dela de Material 3, des six macros et de l'or. L'estimation se
// signale par la forme (SourceBadge).

// --- Fonds et surfaces -------------------------------------------------------

/**
 * Les fonds d'un thème. Pas de noir pur : bords durs autour des lueurs et traînées sur
 * OLED.
 */
@Immutable
private data class Surfaces(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val outline: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val error: Color,
)

private val DarkSurfaces =
    Surfaces(
        background = Color(0xFF08080C),
        surface = Color(0xFF111119),
        surfaceVariant = Color(0xFF1A1A26),
        outline = Color(0xFF2A2A3A),
        onSurface = Color(0xFFEDEDF5),
        onSurfaceVariant = Color(0xFF9A9AB0),
        error = Color(0xFFFF5C7A),
    )

// Theme clair secondaire ; ses surfaces intermediaires gardent la hierarchie du sombre.
private val LightSurfaces =
    Surfaces(
        background = Color(0xFFFAFAFC),
        surface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFFEFEFF4),
        outline = Color(0xFFD5D5E0),
        onSurface = Color(0xFF14141C),
        onSurfaceVariant = Color(0xFF5A5A70),
        error = Color(0xFFB3153B),
    )

private fun surfaces(dark: Boolean): Surfaces = if (dark) DarkSurfaces else LightSurfaces

/**
 * Le voile sur une image qu'on ne maîtrise pas, sombre dans les deux thèmes : en thème
 * clair, le cyan tomberait à 2,8:1 sur du blanc ; sur ce voile, il tient 6,7:1.
 */
internal val ScrimBackground: Color = DarkSurfaces.surface.copy(alpha = SCRIM_ALPHA)

/** L'encre du voile. Elle vient du thème sombre parce que le fond en vient aussi. */
internal val ScrimInk: Color = DarkSurfaces.onSurface

/** Le rouge du voile : celui du thème clair perdrait son contraste sur ce fond. */
internal val ScrimError: Color = DarkSurfaces.error

/** Le fond d'une photo regardée en grand, opaque et sombre dans les deux thèmes. */
internal val ViewerBackground: Color = DarkSurfaces.background

/**
 * Opaque pour le bruit plus que le contraste : la texture de l'image passerait sous les
 * lettres.
 */
private const val SCRIM_ALPHA = 0.92f

/** Le schéma Material 3, dérivé de [macroColorScheme]. */
private fun neonColorScheme(dark: Boolean): ColorScheme {
    val macros = macroColorScheme(dark)
    val fonds = surfaces(dark)

    // Jamais de texte fonce sur un aplat neon.
    val onAccent = if (dark) fonds.background else fonds.surface
    val base = if (dark) darkColorScheme() else lightColorScheme()

    return base.copy(
        primary = macros.calories.base,
        onPrimary = onAccent,
        primaryContainer = fonds.surfaceVariant,
        onPrimaryContainer = macros.calories.base,
        secondary = macros.protein.base,
        onSecondary = onAccent,
        tertiary = macros.fiber.base,
        onTertiary = onAccent,
        background = fonds.background,
        onBackground = fonds.onSurface,
        surface = fonds.surface,
        onSurface = fonds.onSurface,
        surfaceVariant = fonds.surfaceVariant,
        onSurfaceVariant = fonds.onSurfaceVariant,
        outline = fonds.outline,
        outlineVariant = fonds.outline,
        error = fonds.error,
        onError = onAccent,
    )
}

// --- Typographie -------------------------------------------------------------

/**
 * Chiffres tabulaires : un total qui passe de 1 199 à 1 200 ne fait pas sauter la mise en
 * page.
 */
private const val TABULAR_FIGURES = "tnum"

private const val LINE_HEIGHT_RATIO = 1.3f

/** Une graisse d'Inter, par l'axe `wght` : l'API expérimentale n'est utilisée qu'ici. */
@OptIn(ExperimentalTextApi::class)
private fun interFont(weight: FontWeight, axis: Int) = Font(
    resId = R.font.inter_variable,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(axis)),
)

// Inter, variable, embarquée : aucun appel réseau à un service de polices.
private val InterFontFamily =
    FontFamily(
        interFont(FontWeight.Normal, 400),
        interFont(FontWeight.Medium, 500),
        interFont(FontWeight.SemiBold, 600),
        interFont(FontWeight.Bold, 700),
    )

private fun neonStyle(sizeSp: Int, weight: FontWeight): TextStyle = TextStyle(
    fontFamily = InterFontFamily,
    fontWeight = weight,
    // sp et non dp : la mise en page doit tenir jusqu'à 200 % de taille de police.
    fontSize = sizeSp.sp,
    lineHeight = (sizeSp * LINE_HEIGHT_RATIO).sp,
    fontFeatureSettings = TABULAR_FIGURES,
)

private fun TextStyle.withInter(): TextStyle = copy(fontFamily = InterFontFamily, fontFeatureSettings = TABULAR_FIGURES)

private val MaterialDefaults = Typography()

// Les six styles sur leurs emplacements Material ; les autres heritent d'Inter.
private val NeonTypography =
    Typography(
        displayLarge = neonStyle(48, FontWeight.Bold),
        displayMedium = MaterialDefaults.displayMedium.withInter(),
        displaySmall = MaterialDefaults.displaySmall.withInter(),
        headlineLarge = MaterialDefaults.headlineLarge.withInter(),
        headlineMedium = neonStyle(28, FontWeight.SemiBold),
        headlineSmall = MaterialDefaults.headlineSmall.withInter(),
        titleLarge = MaterialDefaults.titleLarge.withInter(),
        titleMedium = neonStyle(20, FontWeight.SemiBold),
        titleSmall = MaterialDefaults.titleSmall.withInter(),
        bodyLarge = neonStyle(16, FontWeight.Normal),
        bodyMedium = MaterialDefaults.bodyMedium.withInter(),
        bodySmall = MaterialDefaults.bodySmall.withInter(),
        labelLarge = neonStyle(14, FontWeight.Medium),
        labelMedium = MaterialDefaults.labelMedium.withInter(),
        labelSmall = neonStyle(12, FontWeight.Normal),
    )

// --- Espacement et formes ----------------------------------------------------

/** Grille de 4 dp. Toute marge du projet est un multiple pris ici. */
object Spacing {
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 24.dp

    /** Marge latérale d'un écran. */
    val screenMargin: Dp = 16.dp

    /** Espace entre deux cartes. */
    val betweenCards: Dp = 12.dp

    /** Padding interne d'une carte. */
    val cardPadding: Dp = 16.dp
}

/** Rayons de coin. */
object Radius {
    /** Champs et badges. */
    val field: Dp = 8.dp

    /** Cartes. */
    val card: Dp = 16.dp

    /** Feuilles modales. */
    val sheet: Dp = 24.dp

    /** Pastilles et boutons : entièrement arrondis. */
    val pill = RoundedCornerShape(percent = 50)
}

/** Cible tactile minimale, plus grande que le visuel au besoin (pastilles du calendrier). */
object TouchTarget {
    val min: Dp = 48.dp
}

private val NeonShapes =
    Shapes(
        extraSmall = RoundedCornerShape(Radius.field),
        small = RoundedCornerShape(Radius.field),
        medium = RoundedCornerShape(Radius.card),
        large = RoundedCornerShape(Radius.sheet),
        extraLarge = RoundedCornerShape(Radius.sheet),
    )

// --- Locaux de composition ---------------------------------------------------

private val LocalMacroColors =
    staticCompositionLocalOf<MacroColorScheme> {
        error("Aucun NeonTheme dans l'arbre : envelopper le contenu dans NeonTheme { }.")
    }

private val LocalMotion = staticCompositionLocalOf { Motion.Standard }

/** L'or, plus clair sur fond sombre, plus profond sur fond clair. */
private val DarkGold = Color(0xFFFFD24A)
private val LightGold = Color(0xFFB8860B)

private val LocalGold = staticCompositionLocalOf { DarkGold }
