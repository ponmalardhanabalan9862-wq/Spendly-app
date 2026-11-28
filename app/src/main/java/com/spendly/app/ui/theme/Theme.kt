package com.spendly.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.spendly.app.domain.BudgetStatus

private val ForestTeal = Color(0xFF0F5C4D)
private val DeepForest = Color(0xFF083D33)
private val SoftMintContainer = Color(0xFFD6F0E8)
private val WarmAmber = Color(0xFFC87D20)
private val WarmAmberContainer = Color(0xFFFFEED6)
private val WarmIvory = Color(0xFFFAF8F4)
private val WarmPaper = Color(0xFFFFFFFF)
private val WarmSurfaceVariant = Color(0xFFF1ECE3)
private val InkCharcoal = Color(0xFF17211E)
private val MutedSlate = Color(0xFF55635E)
private val OutlineWarm = Color(0xFFD8D1C5)
private val CrimsonError = Color(0xFFC62828)
private val CrimsonContainer = Color(0xFFFFDAD6)

private val DarkCanvas = Color(0xFF0F1513)
private val DarkCard = Color(0xFF17201D)
private val DarkCardHigh = Color(0xFF202C28)
private val BrightMint = Color(0xFF7CDAC2)
private val BrightAmber = Color(0xFFF3B75E)
private val DarkText = Color(0xFFEDF3F0)
private val DarkMuted = Color(0xFFA9B7B2)

private val LightColorScheme = lightColorScheme(
    primary = ForestTeal,
    onPrimary = Color.White,
    primaryContainer = SoftMintContainer,
    onPrimaryContainer = DeepForest,
    secondary = WarmAmber,
    onSecondary = Color.White,
    secondaryContainer = WarmAmberContainer,
    onSecondaryContainer = Color(0xFF3E2200),
    tertiary = Color(0xFF2B6CB0),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD7E8FF),
    onTertiaryContainer = Color(0xFF092A4C),
    background = WarmIvory,
    onBackground = InkCharcoal,
    surface = WarmPaper,
    onSurface = InkCharcoal,
    surfaceVariant = WarmSurfaceVariant,
    onSurfaceVariant = MutedSlate,
    surfaceContainerLowest = WarmPaper,
    surfaceContainerLow = Color(0xFFF6F3EC),
    surfaceContainer = WarmSurfaceVariant,
    surfaceContainerHigh = Color(0xFFEBE5DA),
    outline = OutlineWarm,
    outlineVariant = Color(0xFFE5DFD4),
    error = CrimsonError,
    onError = Color.White,
    errorContainer = CrimsonContainer,
    onErrorContainer = Color(0xFF5C0A0A)
)

private val DarkColorScheme = darkColorScheme(
    primary = BrightMint,
    onPrimary = Color(0xFF00382D),
    primaryContainer = Color(0xFF124D40),
    onPrimaryContainer = Color(0xFFD4F5EC),
    secondary = BrightAmber,
    onSecondary = Color(0xFF422600),
    secondaryContainer = Color(0xFF5D3A06),
    onSecondaryContainer = WarmAmberContainer,
    tertiary = Color(0xFF9AC5FF),
    onTertiary = Color(0xFF062C54),
    tertiaryContainer = Color(0xFF19426F),
    onTertiaryContainer = Color(0xFFD7E8FF),
    background = DarkCanvas,
    onBackground = DarkText,
    surface = DarkCard,
    onSurface = DarkText,
    surfaceVariant = DarkCardHigh,
    onSurfaceVariant = DarkMuted,
    surfaceContainerLowest = Color(0xFF0B100E),
    surfaceContainerLow = DarkCard,
    surfaceContainer = DarkCardHigh,
    surfaceContainerHigh = Color(0xFF283632),
    outline = Color(0xFF3A4944),
    outlineVariant = Color(0xFF2B3733),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF5C0A0A),
    errorContainer = Color(0xFF7D1A1A),
    onErrorContainer = CrimsonContainer
)

val SpendlyShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Immutable
data class SpendlySemanticColors(
    val healthy: Color,
    val healthyBg: Color,
    val positive: Color,
    val positiveBg: Color,
    val caution: Color,
    val cautionBg: Color,
    val low: Color,
    val lowBg: Color,
    val exceeded: Color,
    val exceededBg: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val upiAccent: Color,
    val cashAccent: Color,
    val cardAccent: Color
) {
    fun colorFor(status: BudgetStatus): Color = when (status) {
        BudgetStatus.HEALTHY -> healthy
        BudgetStatus.POSITIVE -> positive
        BudgetStatus.CAUTION -> caution
        BudgetStatus.LOW -> low
        BudgetStatus.EXCEEDED -> exceeded
    }

    fun containerFor(status: BudgetStatus): Color = when (status) {
        BudgetStatus.HEALTHY -> healthyBg
        BudgetStatus.POSITIVE -> positiveBg
        BudgetStatus.CAUTION -> cautionBg
        BudgetStatus.LOW -> lowBg
        BudgetStatus.EXCEEDED -> exceededBg
    }
}

val LightSemanticColors = SpendlySemanticColors(
    healthy = Color(0xFF15803D),
    healthyBg = Color(0xFFDCFCE7),
    positive = Color(0xFF0D7C6B),
    positiveBg = Color(0xFFD6F4EE),
    caution = Color(0xFFB45309),
    cautionBg = Color(0xFFFEF3C7),
    low = Color(0xFFC2410C),
    lowBg = Color(0xFFFFEDD5),
    exceeded = Color(0xFFC62828),
    exceededBg = Color(0xFFFEE2E2),
    heroStart = Color(0xFF0E5A4B),
    heroEnd = Color(0xFF07362D),
    upiAccent = Color(0xFF0F766E),
    cashAccent = Color(0xFFC87D20),
    cardAccent = Color(0xFF2B6CB0)
)

val DarkSemanticColors = SpendlySemanticColors(
    healthy = Color(0xFF4ADE80),
    healthyBg = Color(0xFF123622),
    positive = Color(0xFF5EEAD4),
    positiveBg = Color(0xFF103733),
    caution = Color(0xFFFBBF24),
    cautionBg = Color(0xFF3E2D0B),
    low = Color(0xFFFB923C),
    lowBg = Color(0xFF43210A),
    exceeded = Color(0xFFF87171),
    exceededBg = Color(0xFF471515),
    heroStart = Color(0xFF146858),
    heroEnd = Color(0xFF0A2E27),
    upiAccent = Color(0xFF5EEAD4),
    cashAccent = Color(0xFFF3B75E),
    cardAccent = Color(0xFF9AC5FF)
)

val LocalSpendlyColors = staticCompositionLocalOf { LightSemanticColors }

@Composable
fun SpendlyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    androidx.compose.runtime.CompositionLocalProvider(
        LocalSpendlyColors provides semanticColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SpendlyTypography,
            shapes = SpendlyShapes,
            content = content
        )
    }
}
