package com.agenticos.agent.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// ===== PREMIUM SHAPE SYSTEM =====
// Rounded corners with subtle variation for premium feel

val AgenticShapes = Shapes(
    // Extra small - for chips, badges
    extraSmall = RoundedCornerShape(8.dp),
    // Small - for buttons, text fields
    small = RoundedCornerShape(12.dp),
    // Medium - for cards, dialogs
    medium = RoundedCornerShape(16.dp),
    // Large - for bottom sheets, modals
    large = RoundedCornerShape(24.dp),
    // Extra large - for full-screen containers
    extraLarge = RoundedCornerShape(32.dp),
)

// ===== CUSTOM SHAPES =====
object CustomShapes {
    // Pill shape for primary action button (mic)
    val Pill = RoundedCornerShape(100.dp)

    // Circle for avatar, status indicators
    val Circle = RoundedCornerShape(50.dp)

    // Rounded rectangle for cards with premium feel
    val Card = RoundedCornerShape(20.dp)

    // Rounded rectangle for elevated surfaces
    val ElevatedCard = RoundedCornerShape(24.dp)

    // Bottom sheet shape
    val BottomSheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

    // Dialog shape
    val Dialog = RoundedCornerShape(24.dp)

    // Chip shape
    val Chip = RoundedCornerShape(10.dp)

    // Progress indicator
    val Progress = RoundedCornerShape(8.dp)
}