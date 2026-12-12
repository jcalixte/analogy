package dev.apoena.analogy.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.apoena.analogy.R

/** A 4dp spacing scale. Related things sit `sm` or `md` apart, unrelated ones `xl` or more. */
object Space {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    val xxxl = 48.dp

    /** The gutter between the screen edge and its content. */
    val gutter = 20.dp
}

object Size {
    /** The smallest thing a thumb is asked to hit. */
    val touch = 48.dp
    val button = 52.dp
    val row = 64.dp

    /** Content stops growing here, so lines stay readable on a tablet or an unfolded phone. */
    val contentMax = 560.dp
    val dial = 280.dp
    val icon = 24.dp
}

/** Fraunces for the numeral and the titles, Figtree for everything you read or tap. */
private val Display = FontFamily(Font(R.font.fraunces_display, FontWeight.Light))
private val Title = FontFamily(Font(R.font.fraunces_title, FontWeight.Normal))
private val Text = FontFamily(
    Font(R.font.figtree_regular, FontWeight.Normal),
    Font(R.font.figtree_semibold, FontWeight.SemiBold),
)

private const val TABULAR = "tnum"

private val AnalogyTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = Display, fontWeight = FontWeight.Light,
        fontSize = 96.sp, lineHeight = 96.sp, letterSpacing = (-0.02).em,
    ),
    displaySmall = TextStyle(
        fontFamily = Display, fontWeight = FontWeight.Light,
        fontSize = 40.sp, lineHeight = 46.sp, letterSpacing = (-0.01).em,
    ),
    headlineLarge = TextStyle(
        fontFamily = Title, fontWeight = FontWeight.Normal,
        fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.01).em,
    ),
    headlineSmall = TextStyle(
        fontFamily = Title, fontWeight = FontWeight.Normal,
        fontSize = 24.sp, lineHeight = 30.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = Title, fontWeight = FontWeight.Normal,
        fontSize = 20.sp, lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = Text, fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp, lineHeight = 24.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = Text, fontWeight = FontWeight.Normal,
        fontSize = 16.sp, lineHeight = 24.sp, fontFeatureSettings = TABULAR,
    ),
    bodyMedium = TextStyle(
        fontFamily = Text, fontWeight = FontWeight.Normal,
        fontSize = 14.sp, lineHeight = 20.sp, fontFeatureSettings = TABULAR,
    ),
    labelLarge = TextStyle(
        fontFamily = Text, fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp, lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = Text, fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp, lineHeight = 16.sp, letterSpacing = 0.08.em,
    ),
)

private val AnalogyShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

/**
 * Dark only, on purpose: this is a screen you look at in the evening, and the Block Screen it
 * shares a palette with has to be the same object whichever way the system theme is set.
 */
@Composable
fun AnalogyTheme(content: @Composable () -> Unit) {
    val ink = colorResource(R.color.analogy_ink)
    val inkSoft = colorResource(R.color.analogy_ink_soft)
    val background = colorResource(R.color.analogy_background)
    val leaf = colorResource(R.color.analogy_leaf)
    val onLeaf = colorResource(R.color.analogy_on_leaf)
    val surfaceHighest = colorResource(R.color.analogy_surface_highest)
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = leaf,
            onPrimary = onLeaf,
            primaryContainer = colorResource(R.color.analogy_leaf_container),
            onPrimaryContainer = colorResource(R.color.analogy_on_leaf_container),
            inversePrimary = onLeaf,
            secondary = inkSoft,
            onSecondary = background,
            secondaryContainer = surfaceHighest,
            onSecondaryContainer = ink,
            tertiary = colorResource(R.color.analogy_sage),
            onTertiary = colorResource(R.color.analogy_on_sage),
            error = colorResource(R.color.analogy_clay),
            onError = colorResource(R.color.analogy_on_clay),
            background = background,
            onBackground = ink,
            surface = background,
            onSurface = ink,
            surfaceVariant = colorResource(R.color.analogy_surface_high),
            onSurfaceVariant = inkSoft,
            surfaceTint = leaf,
            inverseSurface = ink,
            inverseOnSurface = background,
            surfaceDim = background,
            surfaceBright = surfaceHighest,
            surfaceContainerLowest = background,
            surfaceContainerLow = colorResource(R.color.analogy_surface_low),
            surfaceContainer = colorResource(R.color.analogy_surface),
            surfaceContainerHigh = colorResource(R.color.analogy_surface_high),
            surfaceContainerHighest = surfaceHighest,
            outline = colorResource(R.color.analogy_outline),
            outlineVariant = colorResource(R.color.analogy_hairline),
            scrim = Color.Black,
        ),
        typography = AnalogyTypography,
        shapes = AnalogyShapes,
        content = content,
    )
}
