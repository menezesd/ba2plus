package com.ba2plus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Two-line LCD display composable for the TI BA II Plus emulator.
 *
 * Renders an olive/green-tinted LCD with an indicator row at the top,
 * a main line (right-aligned, larger monospace text for numbers/errors),
 * and a secondary line (left-aligned, smaller text for labels/prompts).
 *
 * A subtle inner shadow and border give the display a realistic recessed
 * LCD appearance with rounded corners.
 */
@Composable
fun DisplayView(
    line1: String,
    line2: String,
    secondActive: Boolean,
    bgnMode: Boolean,
    computeIndicator: Boolean,
    invActive: Boolean = false,
    hypActive: Boolean = false,
    radMode: Boolean = false
) {
    val shape = RoundedCornerShape(CalcDimens.displayCornerRadius)
    val innerShadowColor = CalcColors.lcdShadowInner
    val topShadowColor = CalcColors.lcdShadowTop

    // Outer bezel: a slightly darker border around the LCD for depth
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CalcColors.lcdBorder, shape)
            .padding(CalcDimens.displayBezelPadding)
    ) {
        // Inner LCD surface
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(CalcColors.lcdBackground, shape)
                .border(0.5.dp, CalcColors.lcdBorder.copy(alpha = 0.5f), shape)
                .drawBehind {
                    // Inner shadow: top edge (recessed look, light from below)
                    val shadowHeight = 4.dp.toPx()
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                topShadowColor.copy(alpha = 0.55f),
                                Color.Transparent
                            ),
                            startY = 0f,
                            endY = shadowHeight
                        ),
                        topLeft = Offset.Zero,
                        size = Size(size.width, shadowHeight)
                    )
                    // Inner shadow: left edge
                    val shadowWidth = 3.dp.toPx()
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                innerShadowColor.copy(alpha = 0.35f),
                                Color.Transparent
                            ),
                            startX = 0f,
                            endX = shadowWidth
                        ),
                        topLeft = Offset.Zero,
                        size = Size(shadowWidth, size.height)
                    )
                }
                .padding(
                    horizontal = CalcDimens.displayPaddingH,
                    vertical = CalcDimens.displayPaddingV
                )
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // ---- Indicator row ----
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (secondActive) {
                        IndicatorText("2ND")
                    }
                    if (invActive) {
                        IndicatorText("INV")
                    }
                    if (hypActive) {
                        IndicatorText("HYP")
                    }
                    if (computeIndicator) {
                        IndicatorText("COMPUTE")
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    if (bgnMode) {
                        IndicatorText("BGN")
                    }
                    if (radMode) {
                        IndicatorText("RAD")
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                // ---- Main line (line1): larger text, right-aligned ----
                Text(
                    text = line1,
                    color = CalcColors.lcdTextPrimary,
                    fontSize = CalcTypography.displayMainSize,
                    fontFamily = CalcTypography.monoFamily,
                    fontWeight = CalcTypography.displayWeight,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                )

                Spacer(modifier = Modifier.height(2.dp))

                // ---- Secondary line (line2): smaller text, left-aligned ----
                Text(
                    text = line2,
                    color = CalcColors.lcdTextSecondary,
                    fontSize = CalcTypography.displaySecondarySize,
                    fontFamily = CalcTypography.monoFamily,
                    fontWeight = FontWeight.Normal,
                    textAlign = TextAlign.Start,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(18.dp)
                )
            }
        }
    }
}

@Composable
private fun IndicatorText(label: String) {
    Text(
        text = label,
        color = CalcColors.lcdIndicator,
        fontSize = CalcTypography.indicatorSize,
        fontFamily = CalcTypography.monoFamily,
        fontWeight = FontWeight.Bold
    )
}
