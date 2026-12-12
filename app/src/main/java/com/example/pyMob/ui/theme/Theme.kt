package com.example.pyMob.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Color0B = Color(0xFF0B1220)

private val PyMobColorScheme = darkColorScheme(
    primary = Amber,
    onPrimary = Color0B,
    primaryContainer = AmberDim,
    onPrimaryContainer = AmberBright,
    secondary = Mint,
    onSecondary = Color0B,
    secondaryContainer = MintDim,
    onSecondaryContainer = Mint,
    tertiary = PythonBlue,
    onTertiary = Color0B,
    background = BlueprintBackground,
    onBackground = Ink,
    surface = BlueprintSurface,
    onSurface = Ink,
    surfaceVariant = BlueprintSurfaceRaised,
    onSurfaceVariant = InkSecondary,
    outline = BlueprintLine,
    outlineVariant = BlueprintLineSoft,
    error = Coral,
    onError = Color0B,
    errorContainer = CoralDim,
    onErrorContainer = Coral,
    scrim = Color0B,
)

@Composable
fun PyMobTheme(content: @Composable () -> Unit) {
    // PyMob is deliberately a dark studio: it keeps the focus on code and
    // matches the blueprint/robotics mood of the CS1 course.
    MaterialTheme(
        colorScheme = PyMobColorScheme,
        typography = PyMobTypography,
        content = content,
    )
}
