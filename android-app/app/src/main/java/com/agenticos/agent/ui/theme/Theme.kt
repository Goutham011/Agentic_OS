package com.agenticos.agent.ui.theme

import android.content.Context
import android.view.Window
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat

// ===== THEME ENTRY POINT =====
@Composable
fun AgenticTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val context = LocalContext.current

    // Sync system bars with theme
    SideEffect {
        val activity = context as? androidx.appcompat.app.AppCompatActivity
        val window = activity?.window
        if (window != null) {
            val windowInsetsController = WindowCompat.getInsetsController(
                window,
                window.decorView
            )
            windowInsetsController.isAppearanceLightStatusBars = !darkTheme
            windowInsetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AgenticTypography,
        shapes = AgenticShapes,
        content = content,
    )
}

// ===== THEME EXTENSIONS FOR EASY ACCESS =====
@Composable
fun SurfaceContainer(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        color = color,
        shape = MaterialTheme.shapes.medium,
        tonalElevation = 0.dp,
    ) {
        content()
    }
}

@Composable
fun ElevatedCard(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    elevation: androidx.compose.ui.unit.Dp = 3.dp,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        color = color,
        shape = MaterialTheme.shapes.medium,
        tonalElevation = elevation,
    ) {
        content()
    }
}

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val glassColor = if (darkTheme) AgenticColors.GlassDark else AgenticColors.GlassLight
    val glassBorder = if (darkTheme) AgenticColors.GlassBorderDark else AgenticColors.GlassBorderLight

    Surface(
        modifier = modifier,
        color = glassColor,
        shape = MaterialTheme.shapes.medium,
        border = androidx.compose.foundation.BorderStroke(1.dp, glassBorder),
        tonalElevation = 0.dp,
    ) {
        content()
    }
}

@Composable
fun GradientBackground(
    modifier: Modifier = Modifier,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        // Base surface
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {}

        // Subtle gradient overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.verticalGradient(
                        colors = if (darkTheme) {
                            listOf(
                                AgenticColors.GradientStart.copy(alpha = 0.08f),
                                Color.Transparent,
                                AgenticColors.GradientEnd.copy(alpha = 0.06f),
                            )
                        } else {
                            listOf(
                                AgenticColors.GradientStart.copy(alpha = 0.04f),
                                Color.Transparent,
                                AgenticColors.GradientEnd.copy(alpha = 0.03f),
                            )
                        }
                    )
                )
        ) {}

        content()
    }
}