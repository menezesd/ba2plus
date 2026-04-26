package com.ba2plus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ba2plus.state.CalculatorState

/**
 * Main screen composable that assembles the full TI BA II Plus calculator UI.
 *
 * Layout (portrait, fills screen):
 * 1. Top section: "TEXAS INSTRUMENTS" branding text, then "BA II PLUS" model name
 * 2. Display area: Two-line LCD with indicators
 * 3. Keypad: 9 rows x 5 columns matching the TI BA II Plus layout
 *
 * The composable subscribes to [CalculatorState.onDisplayChanged] so that it
 * recomposes whenever the calculator engine updates the display model.
 */
@Composable
fun CalculatorScreen(calculatorState: CalculatorState) {
    // Force recomposition when the display changes by incrementing a counter
    // each time the state machine fires its callback.
    var displayVersion by remember { mutableIntStateOf(0) }

    DisposableEffect(calculatorState) {
        val previousCallback = calculatorState.onDisplayChanged
        calculatorState.onDisplayChanged = {
            displayVersion++
            previousCallback?.invoke()
        }
        onDispose {
            calculatorState.onDisplayChanged = previousCallback
        }
    }

    // Read the version to subscribe to changes and snapshot display state.
    val currentVersion = displayVersion
    val line1 = remember(currentVersion) { calculatorState.display.line1 }
    val line2 = remember(currentVersion) { calculatorState.display.line2 }
    val secondActive = remember(currentVersion) { calculatorState.display.secondActive }
    val bgnMode = remember(currentVersion) { calculatorState.display.bgnMode }
    val computeIndicator = remember(currentVersion) { calculatorState.display.computeIndicator }
    val invActive = remember(currentVersion) { calculatorState.display.invActive }
    val hypActive = remember(currentVersion) { calculatorState.display.hypActive }
    val radMode = remember(currentVersion) { calculatorState.display.radMode }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CalcColors.bodyBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = CalcDimens.screenPaddingH)
                .padding(top = 16.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // ---------- Top section: Branding + Display ----------
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(4.dp))

                // "TEXAS INSTRUMENTS" branding
                Text(
                    text = "TEXAS INSTRUMENTS",
                    color = CalcColors.brandingText,
                    fontSize = CalcTypography.brandingSize,
                    fontWeight = FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    letterSpacing = CalcTypography.brandingSize * 0.2f,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(2.dp))

                // "BA II PLUS" model name
                Text(
                    text = "BA II PLUS",
                    color = CalcColors.modelText,
                    fontSize = CalcTypography.modelSize,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    letterSpacing = CalcTypography.modelSize * 0.08f,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Two-line LCD display
                DisplayView(
                    line1 = line1,
                    line2 = line2,
                    secondActive = secondActive,
                    bgnMode = bgnMode,
                    computeIndicator = computeIndicator,
                    invActive = invActive,
                    hypActive = hypActive,
                    radMode = radMode
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // ---------- Keypad ----------
            KeypadView(onKey = { key -> calculatorState.onKey(key) })
        }
    }
}
