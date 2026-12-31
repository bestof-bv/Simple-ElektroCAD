package com.simpleelektrocad.app.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.simpleelektrocad.core.model.Category

/** Design tokens from DESIGN.md: an EPLAN drawing sheet — paper, ink, grey frame, blue for numbers. */
object Tokens {
    val Paper = Color(0xFFFFFFFF)
    val Table = Color(0xFFF3F4F5)
    val Rule = Color(0xFFD3D7DC)
    val RuleStrong = Color(0xFF8A939C)
    val Muted = Color(0xFF555555)
    val Ink = Color(0xFF111111)
    val Frame = Color(0xFF1E2328)
    val Primary = Color(0xFF1565C0)
    val PrimaryHover = Color(0xFF0F4F99)
    val PrimaryTint = Color(0xFFE3EEFA)
    val Signal = Color(0xFFF9A825)
    val OnSignal = Color(0xFF1A1200)
    val Error = Color(0xFFC62828)
    val ErrorTint = Color(0xFFFDECEC)
    val Warning = Color(0xFFEF6C00)
    val Success = Color(0xFF2E7D32)

    // IEC 60445 conductor colours for device groups
    val WireBrown = Color(0xFF6D4C41)
    val WireGreen = Color(0xFF4A7A23)
    val WireBlue = Color(0xFF1565C0)
    val WireGrey = Color(0xFF5F6B73)
    val WireBlack = Color(0xFF212121)

    /** group-1…8: groups of lamps on the cable plan, the same values as on the sheets. */
    val Groups = com.simpleelektrocad.core.render.Shape.Color.groups.map { Color(0xFF000000 or it.rgb.toLong()) }

    fun category(c: Category): Color = when (c) {
        Category.SUPPLY -> WireBrown
        Category.PROTECTION -> WireGreen
        Category.CIRCUIT -> WireBlue
        Category.CONTROL -> WireGrey
        Category.CONSUMER -> WireBlack
    }
}

private val EplanColors = lightColorScheme(
    primary = Tokens.Primary,
    onPrimary = Color.White,
    primaryContainer = Tokens.PrimaryTint,
    onPrimaryContainer = Color(0xFF0A2E5C),
    secondary = Tokens.Frame,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6E8EB),
    onSecondaryContainer = Tokens.Ink,
    tertiary = Tokens.Signal,
    onTertiary = Tokens.OnSignal,
    tertiaryContainer = Color(0xFFFFF1D0),
    onTertiaryContainer = Tokens.OnSignal,
    error = Tokens.Error,
    onError = Color.White,
    errorContainer = Tokens.ErrorTint,
    onErrorContainer = Color(0xFF5C0E0E),
    background = Tokens.Table,
    onBackground = Tokens.Ink,
    surface = Tokens.Paper,
    onSurface = Tokens.Ink,
    surfaceVariant = Color(0xFFECEEF0),
    onSurfaceVariant = Tokens.Muted,
    surfaceTint = Color.Transparent,
    outline = Tokens.RuleStrong,
    outlineVariant = Tokens.Rule,
    surfaceBright = Tokens.Paper,
    surfaceDim = Color(0xFFE2E5E8),
    surfaceContainerLowest = Tokens.Paper,
    surfaceContainerLow = Color(0xFFF8F9FA),
    surfaceContainer = Tokens.Table,
    surfaceContainerHigh = Color(0xFFECEEF0),
    surfaceContainerHighest = Color(0xFFE6E8EB),
    inverseSurface = Tokens.Frame,
    inverseOnSurface = Color(0xFFE8EAEC),
    inversePrimary = Color(0xFF5B9BE8),
    scrim = Color.Black,
)

/** Square, thin shapes like on a drawing: 2 dp controls, 4 dp cards and dialogs. */
private val EplanShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(2.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(4.dp),
    extraLarge = RoundedCornerShape(4.dp),
)

@Composable
fun ElektroTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = EplanColors, shapes = EplanShapes, content = content)
