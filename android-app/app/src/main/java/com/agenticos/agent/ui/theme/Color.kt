package com.agenticos.agent.ui.theme

import androidx.compose.ui.graphics.Color

// ===== PREMIUM COLOR PALETTE =====
// Deep charcoal base with electric cyan accent - premium, modern, tech-forward

// Light Theme
val LightColorScheme = androidx.compose.material3.lightColorScheme(
    primary = Color(0xFF006E6D),        // Deep teal - premium, trustworthy
    onPrimary = Color.White,
    primaryContainer = Color(0xFF9EF6F5),
    onPrimaryContainer = Color(0xFF002120),

    secondary = Color(0xFF4C6362),      // Muted teal-gray
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD0E8E7),
    onSecondaryContainer = Color(0xFF051F1E),

    tertiary = Color(0xFF7C5A00),       // Warm gold accent for highlights
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDD9F),
    onTertiaryContainer = Color(0xFF281500),

    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),

    background = Color(0xFFFAFDFC),     // Off-white with barely-there teal tint
    onBackground = Color(0xFF191C1C),
    surface = Color(0xFFFAFDFC),
    onSurface = Color(0xFF191C1C),
    surfaceVariant = Color(0xFFDCE4E3),
    onSurfaceVariant = Color(0xFF424948),
    outline = Color(0xFF737A79),
    outlineVariant = Color(0xFFC3CBCA),

    inverseSurface = Color(0xFF2E3131),
    inverseOnSurface = Color(0xFFF0F0F0),
    inversePrimary = Color(0xFF72F2F1),

    surfaceTint = Color(0xFF006E6D),
    scrim = Color(0xFF000000),
)

// Dark Theme
val DarkColorScheme = androidx.compose.material3.darkColorScheme(
    primary = Color(0xFF72F2F1),        // Bright cyan-teal
    onPrimary = Color(0xFF003736),
    primaryContainer = Color(0xFF005352),
    onPrimaryContainer = Color(0xFF9EF6F5),

    secondary = Color(0xFFB4CCCB),
    onSecondary = Color(0xFF1F3534),
    secondaryContainer = Color(0xFF344C4B),
    onSecondaryContainer = Color(0xFFD0E8E7),

    tertiary = Color(0xFFFFB84D),       // Warm gold
    onTertiary = Color(0xFF3E2600),
    tertiaryContainer = Color(0xFF5C4000),
    onTertiaryContainer = Color(0xFFFFDD9F),

    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),

    background = Color(0xFF161B1A),     // Deep charcoal with teal undertone
    onBackground = Color(0xFFE1E3E3),
    surface = Color(0xFF161B1A),
    onSurface = Color(0xFFE1E3E3),
    surfaceVariant = Color(0xFF424948),
    onSurfaceVariant = Color(0xFFC3CBCA),
    outline = Color(0xFF8D9594),
    outlineVariant = Color(0xFF424948),

    inverseSurface = Color(0xFFE1E3E3),
    inverseOnSurface = Color(0xFF2E3131),
    inversePrimary = Color(0xFF006E6D),

    surfaceTint = Color(0xFF72F2F1),
    scrim = Color(0xFF000000),
)

// ===== SEMANTIC COLORS FOR UI STATES =====
object AgenticColors {
    // Listening states
    val ListeningActive = Color(0xFF00C853)   // Bright green
    val ListeningInactive = Color(0xFF006E6D) // Primary teal
    val ListeningError = Color(0xFFD50000)    // Error red

    // Status indicators
    val StatusReady = Color(0xFF00C853)
    val StatusThinking = Color(0xFFFFB84D)    // Warm gold
    val StatusListening = Color(0xFF00C853)
    val StatusError = Color(0xFFD50000)
    val StatusIdle = Color(0xFF737A79)        // Outline

    // Gradients
    val GradientStart = Color(0xFF006E6D)
    val GradientEnd = Color(0xFF004D4C)
    val GradientAccentStart = Color(0xFF7C5A00)  // Gold
    val GradientAccentEnd = Color(0xFFA87700)

    // Glassmorphism
    val GlassLight = Color(0x80FFFFFF)      // 50% white
    val GlassDark = Color(0x80000000)       // 50% black
    val GlassBorderLight = Color(0x33FFFFFF) // 20% white
    val GlassBorderDark = Color(0x33000000)  // 20% black
}