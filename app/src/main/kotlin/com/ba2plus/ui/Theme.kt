package com.ba2plus.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Color constants and typography for the TI BA II Plus calculator theme.
 *
 * The real calculator has a dark navy/charcoal body, an olive-green LCD,
 * dark keys with white text, an orange 2nd key, and orange secondary-function
 * labels printed above keys.
 */
object CalcColors {
    // ---- Calculator body ----
    val bodyBackground = Color(0xFF16213E)
    val bodyDarker = Color(0xFF0F1A2E)
    val bodyAccent = Color(0xFF1A2744)

    // ---- Display (LCD) ----
    val lcdBackground = Color(0xFFC5CFA0)
    val lcdBorder = Color(0xFF8A9468)
    val lcdShadowInner = Color(0xFFAAB580)
    val lcdShadowTop = Color(0xFF9AA070)
    val lcdTextPrimary = Color(0xFF1A1A1A)
    val lcdTextSecondary = Color(0xFF3A3A3A)
    val lcdIndicator = Color(0xFF2A2A2A)

    // ---- Branding text ----
    val brandingText = Color(0xFFB0B8C8)
    val modelText = Color(0xFFD4D8E0)

    // ---- Button colors ----
    val numberKeyBg = Color(0xFF3A3A3A)
    val numberKeyText = Color.White

    val operatorKeyBg = Color(0xFF4A4A4A)
    val operatorKeyText = Color.White

    val tvmKeyBg = Color(0xFF2D3748)
    val tvmKeyText = Color.White

    val secondKeyBg = Color(0xFFD4880F)
    val secondKeyText = Color.White

    val onOffKeyBg = Color(0xFF5A4A3A)
    val onOffKeyText = Color(0xFFE0D8C8)

    val functionKeyBg = Color(0xFF3A3A3A)
    val functionKeyText = Color.White

    val clearKeyBg = Color(0xFF3A3A3A)
    val clearKeyText = Color.White

    val buttonPressed = Color(0xFF1A1A1A)

    // ---- Secondary function label (orange text above buttons) ----
    val secondFunctionLabel = Color(0xFFD4880F)

    // ---- Primary label below buttons (white/gray labels on body) ----
    val primaryLabel = Color(0xFFCCCCCC)
}

/**
 * Standard dimensions used throughout the calculator UI.
 */
object CalcDimens {
    val buttonHeight = 48.dp
    val buttonSpacing = 2.5.dp
    val buttonCornerRadius = 6.dp
    val displayCornerRadius = 6.dp
    val displayPaddingH = 12.dp
    val displayPaddingV = 8.dp
    val screenPaddingH = 10.dp
    val displayBezelPadding = 4.dp
}

/**
 * Typography tokens for the calculator.
 */
object CalcTypography {
    val displayMainSize = 28.sp
    val displaySecondarySize = 14.sp
    val indicatorSize = 10.sp
    val buttonTextSize = 14.sp
    val secondLabelSize = 9.sp
    val brandingSize = 10.sp
    val modelSize = 16.sp

    val monoFamily = FontFamily.Monospace
    val displayWeight = FontWeight.Medium
    val buttonWeight = FontWeight.SemiBold
}
