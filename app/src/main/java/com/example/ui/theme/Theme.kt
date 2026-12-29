package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class TransitStatusColors(
    val allowed: Color,
    val allowedContainer: Color,
    val rejected: Color,
    val rejectedContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val lineGold: Color,
)

private val LightStatusColors = TransitStatusColors(
    allowed = GateEmeraldLight,
    allowedContainer = GateEmeraldContainerLight,
    rejected = GateCrimsonLight,
    rejectedContainer = GateCrimsonContainerLight,
    warning = WarningAmberLight,
    warningContainer = WarningAmberContainerLight,
    lineGold = TransitGoldDark,
)

private val DarkStatusColors = TransitStatusColors(
    allowed = GateEmeraldDark,
    allowedContainer = GateEmeraldContainerDark,
    rejected = GateCrimsonDark,
    rejectedContainer = GateCrimsonContainerDark,
    warning = WarningAmberDark,
    warningContainer = WarningAmberContainerDark,
    lineGold = TransitGold,
)

val LocalTransitStatusColors = staticCompositionLocalOf { LightStatusColors }

private val LightColorScheme = lightColorScheme(
    primary = TransitGoldDark,
    onPrimary = SignalSlate900,
    primaryContainer = TransitGoldContainerLight,
    onPrimaryContainer = SignalSlate900,
    secondary = SignalSlate900,
    onSecondary = PureWhite,
    secondaryContainer = SignalSlate100,
    onSecondaryContainer = SignalSlate900,
    tertiary = TransitGoldDeep,
    onTertiary = PureWhite,
    background = SignalSlate50,
    onBackground = SignalSlate900,
    surface = PureWhite,
    onSurface = SignalSlate900,
    surfaceVariant = SignalSlate100,
    onSurfaceVariant = SignalSlate500,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = Color(0xFFFBFBFD),
    surfaceContainer = Color(0xFFF2F4F7),
    surfaceContainerHigh = SignalSlate100,
    surfaceContainerHighest = Color(0xFFE3E7EC),
    outline = SignalSlate400,
    outlineVariant = SignalSlate75,
    error = GateCrimsonLight,
    onError = PureWhite,
    errorContainer = GateCrimsonContainerLight,
    onErrorContainer = GateCrimsonLight,
)

private val DarkColorScheme = darkColorScheme(
    primary = TransitGold,
    onPrimary = SignalSlate950,
    primaryContainer = TransitGoldContainerDark,
    onPrimaryContainer = TransitGold,
    secondary = SignalSlate200,
    onSecondary = SignalSlate950,
    secondaryContainer = SignalSlate800,
    onSecondaryContainer = SignalSlate200,
    tertiary = TransitGold,
    onTertiary = SignalSlate950,
    background = SignalSlate950,
    onBackground = Color(0xFFF0F4F8),
    surface = SignalSlate850,
    onSurface = Color(0xFFF0F4F8),
    surfaceVariant = SignalSlate800,
    onSurfaceVariant = SignalSlate300,
    surfaceContainerLowest = Color(0xFF0A0E12),
    surfaceContainerLow = SignalSlate900,
    surfaceContainer = SignalSlate850,
    surfaceContainerHigh = SignalSlate800,
    surfaceContainerHighest = SignalSlate700,
    outline = SignalSlate400,
    outlineVariant = SignalSlate700,
    error = GateCrimsonDark,
    onError = SignalSlate950,
    errorContainer = GateCrimsonContainerDark,
    onErrorContainer = GateCrimsonDark,
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun PyQrTicketTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val statusColors = if (darkTheme) DarkStatusColors else LightStatusColors

    CompositionLocalProvider(LocalTransitStatusColors provides statusColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

val MaterialTheme.statusColors: TransitStatusColors
    @Composable get() = LocalTransitStatusColors.current
