package com.ba2plus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ba2plus.state.Key

// ---------------------------------------------------------------------------
// Button definition
// ---------------------------------------------------------------------------

/**
 * Describes a single calculator button: its [Key], display label, background
 * color, text color, optional secondary-function label (shown above the
 * button in orange), and layout weight.
 */
private data class ButtonDef(
    val key: Key,
    val label: String,
    val bgColor: Color,
    val textColor: Color = Color.White,
    val secondLabel: String? = null,
    val weight: Float = 1f
)

// ---------------------------------------------------------------------------
// Public composable
// ---------------------------------------------------------------------------

/**
 * The full 9-row x 5-column keypad for the TI BA II Plus calculator.
 *
 * Each row is rendered with evenly-weighted buttons. Row 9 has only 4
 * buttons; the remaining slot is filled with an invisible spacer so the
 * grid stays aligned.
 */
@Composable
fun KeypadView(onKey: (Key) -> Unit) {
    val rows = remember { buildKeypadRows() }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(CalcDimens.buttonSpacing)
    ) {
        for (row in rows) {
            KeypadRow(buttons = row, onKey = onKey)
        }
    }
}

// ---------------------------------------------------------------------------
// Internal composables
// ---------------------------------------------------------------------------

@Composable
private fun KeypadRow(buttons: List<ButtonDef>, onKey: (Key) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(CalcDimens.buttonSpacing)
    ) {
        for (btn in buttons) {
            CalcButton(
                def = btn,
                onClick = { onKey(btn.key) }
            )
        }
        // If the row has fewer than 5 buttons, fill the remaining space with
        // an invisible spacer so columns stay aligned.
        if (buttons.size < 5) {
            val remaining = 5 - buttons.size
            repeat(remaining) {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun RowScope.CalcButton(
    def: ButtonDef,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val shape = RoundedCornerShape(CalcDimens.buttonCornerRadius)

    // Darken the button colour when pressed for tactile feedback.
    val effectiveBg = if (isPressed) {
        lerp(def.bgColor, CalcColors.buttonPressed, 0.5f)
    } else {
        def.bgColor
    }

    Column(
        modifier = Modifier.weight(def.weight),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Secondary function label above the button (orange text).
        if (def.secondLabel != null) {
            Text(
                text = def.secondLabel,
                color = CalcColors.secondFunctionLabel,
                fontSize = CalcTypography.secondLabelSize,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 1.dp)
            )
        } else {
            // Reserve the same vertical space so all rows line up.
            Spacer(
                modifier = Modifier.height(
                    CalcTypography.secondLabelSize.value.dp + 1.dp
                )
            )
        }

        // The button itself.
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(CalcDimens.buttonHeight)
                .shadow(
                    elevation = if (isPressed) 0.5.dp else 2.dp,
                    shape = shape,
                    clip = false
                )
                .clip(shape)
                .background(effectiveBg)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                )
        ) {
            Text(
                text = def.label,
                color = def.textColor,
                fontSize = CalcTypography.buttonTextSize,
                fontWeight = CalcTypography.buttonWeight,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Keypad layout definition
// ---------------------------------------------------------------------------

/**
 * Builds the 9 rows of [ButtonDef] that describe the complete TI BA II Plus
 * keypad.  Each row contains 5 buttons except row 9 which has 4.
 *
 * Secondary-function labels are the orange text printed above the key on the
 * physical calculator, activated by pressing 2nd first.
 */
private fun buildKeypadRows(): List<List<ButtonDef>> {
    val num = CalcColors.numberKeyBg
    val op = CalcColors.operatorKeyBg
    val tvm = CalcColors.tvmKeyBg
    val sec = CalcColors.secondKeyBg
    val fn = CalcColors.functionKeyBg
    val onOff = CalcColors.onOffKeyBg

    return listOf(
        // Row 1: [2nd] [CPT] [ENTER] [UP] [DOWN]
        listOf(
            ButtonDef(Key.SECOND, "2nd",    sec, secondLabel = null),
            ButtonDef(Key.CPT,    "CPT",    fn,  secondLabel = "QUIT"),
            ButtonDef(Key.ENTER,  "ENTER",  fn,  secondLabel = "SET"),
            ButtonDef(Key.UP,     "\u2191", fn,  secondLabel = null),
            ButtonDef(Key.DOWN,   "\u2193", fn,  secondLabel = null)
        ),

        // Row 2: TVM keys [N] [I/Y] [PV] [PMT] [FV]
        listOf(
            ButtonDef(Key.N,   "N",   tvm, secondLabel = "xP/Y"),
            ButtonDef(Key.IY,  "I/Y", tvm, secondLabel = "P/Y"),
            ButtonDef(Key.PV,  "PV",  tvm, secondLabel = "AMORT"),
            ButtonDef(Key.PMT, "PMT", tvm, secondLabel = "BGN"),
            ButtonDef(Key.FV,  "FV",  tvm, secondLabel = "CLR TVM")
        ),

        // Row 3: [CF] [NPV] [IRR] [BACKSPACE] [ON/OFF]
        listOf(
            ButtonDef(Key.CF,        "CF",     fn,    secondLabel = "CLR WK"),
            ButtonDef(Key.NPV_KEY,   "NPV",    fn,    secondLabel = "NPV"),
            ButtonDef(Key.IRR_KEY,   "IRR",    fn,    secondLabel = "IRR"),
            ButtonDef(Key.BACKSPACE, "\u232B", fn,    secondLabel = null),
            ButtonDef(
                Key.ON_OFF, "ON/OFF", onOff,
                textColor = CalcColors.onOffKeyText, secondLabel = null
            )
        ),

        // Row 4: [%] [sqrt(x)] [x^2] [1/x] [div]
        listOf(
            ButtonDef(Key.PERCENT,    "%",         fn, secondLabel = "SIN"),
            ButtonDef(Key.SQRT,       "\u221Ax",   fn, secondLabel = "COS"),
            ButtonDef(Key.XSQUARED,   "x\u00B2",  fn, secondLabel = "TAN"),
            ButtonDef(Key.RECIPROCAL, "1/x",       fn, secondLabel = "ROUND"),
            ButtonDef(Key.DIVIDE,     "\u00F7",    op, secondLabel = "nPr")
        ),

        // Row 5: [INV] [(] [)] [y^x] [*]
        listOf(
            ButtonDef(Key.INV,      "INV",       fn, secondLabel = null),
            ButtonDef(Key.LPAREN,   "(",         fn, secondLabel = null),
            ButtonDef(Key.RPAREN,   ")",         fn, secondLabel = "HYP"),
            ButtonDef(Key.YPOWER,   "y\u02E3",  fn, secondLabel = "x!"),
            ButtonDef(Key.MULTIPLY, "\u00D7",    op, secondLabel = "nCr")
        ),

        // Row 6: [LN] [7] [8] [9] [-]
        listOf(
            ButtonDef(Key.LN_KEY, "LN", fn,  secondLabel = "e\u02E3"),
            ButtonDef(Key.SEVEN,  "7",  num, secondLabel = "DATA"),
            ButtonDef(Key.EIGHT,  "8",  num, secondLabel = "STAT"),
            ButtonDef(Key.NINE,   "9",  num, secondLabel = "BOND"),
            ButtonDef(Key.MINUS,  "\u2212", op, secondLabel = "RAND")
        ),

        // Row 7: [STO] [4] [5] [6] [+]
        listOf(
            ButtonDef(Key.STO,  "STO", fn,  secondLabel = "MEM"),
            ButtonDef(Key.FOUR, "4",   num, secondLabel = "DEPR"),
            ButtonDef(Key.FIVE, "5",   num, secondLabel = "\u0394%"),
            ButtonDef(Key.SIX,  "6",   num, secondLabel = "BRKEVN"),
            ButtonDef(Key.PLUS, "+",   op,  secondLabel = "ANS")
        ),

        // Row 8: [RCL] [1] [2] [3] [=]
        listOf(
            ButtonDef(Key.RCL,    "RCL", fn,  secondLabel = null),
            ButtonDef(Key.ONE,    "1",   num, secondLabel = "DATE"),
            ButtonDef(Key.TWO,    "2",   num, secondLabel = "ICONV"),
            ButtonDef(Key.THREE,  "3",   num, secondLabel = "PROFIT"),
            ButtonDef(Key.EQUALS, "=",   op,  secondLabel = "K")
        ),

        // Row 9: [CE/C] [0] [.] [+/-]  (4 buttons, 5th slot empty)
        listOf(
            ButtonDef(Key.CE_C,      "CE/C",       fn,  secondLabel = null),
            ButtonDef(Key.ZERO,      "0",          num, secondLabel = null),
            ButtonDef(Key.DOT,       ".",          num, secondLabel = "FORMAT"),
            ButtonDef(Key.PLUSMINUS, "+/\u2212",   num, secondLabel = "RESET")
        )
    )
}
