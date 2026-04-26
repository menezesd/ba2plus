package com.ba2plus.state

import com.ba2plus.engine.*
import kotlin.math.abs

// ---------------------------------------------------------------------------
// Enumerations
// ---------------------------------------------------------------------------

enum class CalcState {
    IDLE, INPUTTING_NUMBER, PENDING_BINARY_OP, SHOWING_RESULT,
    WORKSHEET_EDIT, ERROR_STATE, POWER_OFF
}

enum class Worksheet {
    NONE, TVM, CASH_FLOW, BOND, DEPRECIATION, STATISTICS,
    AMORTIZATION, PROFIT, BREAKEVEN, ICONV, DATE, PY_CY, FORMAT,
    PERCENT_CHANGE
}

enum class Key {
    ON_OFF, SECOND, CPT, ENTER, UP, DOWN,
    N, IY, PV, PMT, FV,
    CF, NPV_KEY, IRR_KEY, BACKSPACE,
    PERCENT, SQRT, XSQUARED, RECIPROCAL, DIVIDE,
    INV, LPAREN, RPAREN, YPOWER, MULTIPLY,
    LN_KEY, SEVEN, EIGHT, NINE, MINUS,
    STO, FOUR, FIVE, SIX, PLUS,
    RCL, ONE, TWO, THREE, EQUALS,
    CE_C, ZERO, DOT, PLUSMINUS
}

// ---------------------------------------------------------------------------
// Display model
// ---------------------------------------------------------------------------

data class DisplayState(
    var line1: String = "0",
    var line2: String = "",
    var secondActive: Boolean = false,
    var bgnMode: Boolean = false,
    var computeIndicator: Boolean = false,
    var invActive: Boolean = false,
    var hypActive: Boolean = false,
    var radMode: Boolean = false
)

// ---------------------------------------------------------------------------
// Calculator State Machine
// ---------------------------------------------------------------------------

class CalculatorState {

    // ---- Display ----
    val display = DisplayState()

    // ---- State ----
    var state: CalcState = CalcState.IDLE
    var secondActive: Boolean = false

    // ---- Engines ----
    val arithmetic = ArithmeticEngine()
    val tvm = TVMEngine()
    val cashFlow = CashFlowEngine()
    val amort = AmortizationEngine()
    val depreciation = DepreciationEngine()
    val profit = ProfitMarginEngine()
    val breakeven = BreakevenEngine()
    val interestConv = InterestConvEngine()
    val stats = StatsEngine()
    val dateEngine = DateEngine()
    val bond = BondEngine()

    // ---- Memory registers ----
    val memory = DoubleArray(10)

    // ---- Input buffer ----
    var inputBuffer: String = ""
    var hasDecimal: Boolean = false

    // ---- Current worksheet state ----
    var activeWorksheet: Worksheet = Worksheet.NONE
    var worksheetFieldIndex: Int = 0

    // ---- Settings ----
    var decimalPlaces: Int = 2
    var arithmeticMode: ArithmeticMode = ArithmeticMode.CHAIN

    // ---- STO/RCL pending ----
    var pendingSto: Boolean = false
    var pendingRcl: Boolean = false

    // ---- CPT pending (for TVM compute) ----
    var pendingCpt: Boolean = false

    // ---- CE/C double-press tracking ----
    var lastKeyWasClear: Boolean = false

    // ---- Last display value (numeric) for arithmetic continuity ----
    var lastDisplayValue: Double = 0.0

    // ---- Amortization worksheet fields ----
    var amortP1: Int = 1
    var amortP2: Int = 1
    var amortResult: AmortResult? = null

    // ---- Depreciation worksheet fields ----
    var depLife: Double = 0.0
    var depMonth: Int = 1
    var depCost: Double = 0.0
    var depSalvage: Double = 0.0
    var depYear: Int = 1
    var depMethod: DepMethod = DepMethod.SL
    var depResult: DepResult? = null

    // ---- Date worksheet fields ----
    var dateDt1: CalcDate = CalcDate(1, 1, 2000)
    var dateDt2: CalcDate = CalcDate(1, 1, 2000)
    var dateDbd: Int = 0
    var dateBasis: DayCountBasis = DayCountBasis.ACTUAL

    // ---- Bond worksheet: accrued interest result ----
    var bondAccruedInterest: Double = 0.0

    // ---- Statistics worksheet ----
    var statDataIndex: Int = 0   // current data point index in data entry
    var statResultIndex: Int = 0 // current field in stat results view
    var statIsDataEntry: Boolean = true // true = DATA worksheet, false = STAT results

    // ---- Cash flow worksheet ----
    var cfFieldIndex: Int = 0  // 0 = CF0, then pairs: C01, F01, C02, F02, ...

    // ---- Format worksheet ----
    var formatDisplayValue: Int = 2 // mirrors decimalPlaces; -1 = float

    // ---- Angle mode ----
    var angleInRadians: Boolean = false  // false = DEG (default), true = RAD

    // ---- Date format ----
    var dateFormatUS: Boolean = true  // true = US (mm.ddyyyy), false = EUR (dd.mmyyyy)

    // ---- Number separator format ----
    var separatorUS: Boolean = true  // true = US (1,000.00), false = EUR (1.000,00)

    // ---- INV modifier for trig (inverse trig) ----
    var pendingInv: Boolean = false

    // ---- HYP modifier for hyperbolic trig ----
    var pendingHyp: Boolean = false

    // ---- Last answer ----
    var lastAnswer: Double = 0.0

    // ---- Percent Change worksheet fields ----
    var pctOld: Double = 0.0
    var pctNew: Double = 0.0
    var pctCh: Double = 0.0
    var pctPd: Double = 1.0

    // ---- nCr / nPr pending binary op ----
    var pendingNCR: Boolean = false
    var pendingNPR: Boolean = false
    var ncrNprFirstOperand: Double = 0.0

    // ---- Observable callback ----
    var onDisplayChanged: (() -> Unit)? = null

    // ======================================================================
    // Main key dispatch
    // ======================================================================

    fun onKey(key: Key) {
        // --- POWER OFF: only ON_OFF wakes up ---
        if (state == CalcState.POWER_OFF) {
            if (key == Key.ON_OFF) {
                state = CalcState.IDLE
                display.line1 = formatNumber(lastDisplayValue)
                display.line2 = ""
                notifyDisplay()
            }
            return
        }

        // --- ON/OFF always works ---
        if (key == Key.ON_OFF) {
            state = CalcState.POWER_OFF
            display.line1 = ""
            display.line2 = ""
            display.secondActive = false
            display.computeIndicator = false
            secondActive = false
            notifyDisplay()
            return
        }

        // --- ERROR STATE: only CE/C clears ---
        if (state == CalcState.ERROR_STATE) {
            if (key == Key.CE_C) {
                clearError()
            }
            return
        }

        // --- 2nd key: toggle flag and return ---
        if (key == Key.SECOND) {
            secondActive = !secondActive
            display.secondActive = secondActive
            notifyDisplay()
            return
        }

        // --- Check if 2nd is active ---
        if (secondActive) {
            secondActive = false
            display.secondActive = false
            handleSecondFunction(key)
            return
        }

        // --- STO pending: next digit stores to memory ---
        if (pendingSto) {
            pendingSto = false
            val digit = keyToDigit(key)
            if (digit != null && digit in 0..9) {
                memory[digit] = getCurrentNumericValue()
                display.line2 = "STO $digit"
                notifyDisplay()
            }
            return
        }

        // --- RCL pending: next digit recalls from memory ---
        if (pendingRcl) {
            pendingRcl = false
            val digit = keyToDigit(key)
            if (digit != null && digit in 0..9) {
                val value = memory[digit]
                lastDisplayValue = value
                display.line1 = formatNumber(value)
                display.line2 = "RCL $digit"
                inputBuffer = ""
                hasDecimal = false
                state = CalcState.SHOWING_RESULT
                notifyDisplay()
            }
            return
        }

        // --- nCr / nPr pending: if equals is pressed, compute ---
        if ((pendingNCR || pendingNPR) && key == Key.EQUALS) {
            val r = getCurrentNumericValue()
            val n = ncrNprFirstOperand
            val result = if (pendingNCR) ArithmeticEngine.nCr(n, r) else ArithmeticEngine.nPr(n, r)
            pendingNCR = false
            pendingNPR = false
            result.onSuccess { computed ->
                lastDisplayValue = computed
                lastAnswer = computed
                display.line1 = formatNumber(computed)
                display.line2 = ""
                inputBuffer = ""
                hasDecimal = false
                state = CalcState.SHOWING_RESULT
                notifyDisplay()
            }
            result.onFailure { e ->
                showError(e)
            }
            return
        }

        // --- Worksheet mode dispatch ---
        if (state == CalcState.WORKSHEET_EDIT) {
            handleWorksheetKey(key)
            return
        }

        // --- Mark that this key is not CE/C (for double-press tracking) ---
        val wasClear = lastKeyWasClear
        if (key != Key.CE_C) {
            lastKeyWasClear = false
        }

        // --- Normal mode dispatch ---
        when (key) {
            // Digits
            Key.ZERO -> appendDigit('0')
            Key.ONE -> appendDigit('1')
            Key.TWO -> appendDigit('2')
            Key.THREE -> appendDigit('3')
            Key.FOUR -> appendDigit('4')
            Key.FIVE -> appendDigit('5')
            Key.SIX -> appendDigit('6')
            Key.SEVEN -> appendDigit('7')
            Key.EIGHT -> appendDigit('8')
            Key.NINE -> appendDigit('9')
            Key.DOT -> appendDecimalPoint()

            // Binary operators
            Key.PLUS -> handleBinaryOp(BinaryOp.ADD)
            Key.MINUS -> handleBinaryOp(BinaryOp.SUB)
            Key.MULTIPLY -> handleBinaryOp(BinaryOp.MUL)
            Key.DIVIDE -> handleBinaryOp(BinaryOp.DIV)
            Key.YPOWER -> handleBinaryOp(BinaryOp.POW)

            // Equals
            Key.EQUALS -> handleEquals()

            // Unary operations
            Key.SQRT -> handleUnary { ArithmeticEngine.sqrt(it) }
            Key.XSQUARED -> handleUnary { ArithmeticEngine.square(it) }
            Key.RECIPROCAL -> handleUnary { ArithmeticEngine.reciprocal(it) }
            Key.LN_KEY -> handleUnary { ArithmeticEngine.ln(it) }
            Key.PERCENT -> handlePercent()

            // Plus/minus (negate)
            Key.PLUSMINUS -> handlePlusMinus()

            // Backspace
            Key.BACKSPACE -> handleBackspace()

            // Clear
            Key.CE_C -> handleClear(wasClear)

            // Parentheses (AOS mode)
            Key.LPAREN -> handleOpenParen()
            Key.RPAREN -> handleCloseParen()

            // STO / RCL
            Key.STO -> { pendingSto = true; display.line2 = "STO _"; notifyDisplay() }
            Key.RCL -> { pendingRcl = true; display.line2 = "RCL _"; notifyDisplay() }

            // CPT (compute)
            Key.CPT -> {
                pendingCpt = true
                display.computeIndicator = true
                display.line2 = "CPT"
                notifyDisplay()
            }

            // TVM keys
            Key.N -> handleTvmKey(TVMVariable.N)
            Key.IY -> handleTvmKey(TVMVariable.IY)
            Key.PV -> handleTvmKey(TVMVariable.PV)
            Key.PMT -> handleTvmKey(TVMVariable.PMT)
            Key.FV -> handleTvmKey(TVMVariable.FV)

            // Cash flow worksheet
            Key.CF -> enterCashFlowWorksheet()

            // NPV
            Key.NPV_KEY -> handleNpv()

            // IRR
            Key.IRR_KEY -> handleIrr()

            // Enter (in non-worksheet mode, acts like equals for some contexts)
            Key.ENTER -> handleEquals()

            // Navigation keys do nothing in normal mode
            Key.UP, Key.DOWN -> { /* no-op outside worksheets */ }

            // INV key: set pendingInv for inverse trig
            Key.INV -> {
                pendingInv = true
                display.invActive = true
                display.line2 = "INV"
                notifyDisplay()
            }

            // SECOND already handled above
            Key.SECOND -> { /* handled above */ }

            // ON_OFF already handled above
            Key.ON_OFF -> { /* handled above */ }
        }
    }

    // ======================================================================
    // Second-function dispatch
    // ======================================================================

    private fun handleSecondFunction(key: Key) {
        when (key) {
            // QUIT: exit worksheet, return to standard calculator mode
            Key.CPT -> {
                if (activeWorksheet != Worksheet.NONE) {
                    exitWorksheet()
                } else {
                    // Already in normal mode, show 0.00
                    state = CalcState.IDLE
                    display.line1 = formatNumber(0.0)
                    display.line2 = ""
                    notifyDisplay()
                }
            }

            // SET: toggle setting for current worksheet variable
            Key.ENTER -> {
                if (state == CalcState.WORKSHEET_EDIT) {
                    val fields = getWorksheetFields()
                    if (fields.isNotEmpty()) {
                        val idx = worksheetFieldIndex.coerceIn(0, fields.lastIndex)
                        val field = fields[idx]
                        if (field.isToggle) {
                            field.onToggle?.invoke()
                            showWorksheetField()
                        }
                    }
                }
                notifyDisplay()
            }

            // HYP: set hyperbolic modifier
            Key.RPAREN -> {
                pendingHyp = true
                display.hypActive = true
                display.line2 = "HYP"
                notifyDisplay()
            }

            // CLR TVM
            Key.FV -> {
                tvm.clear()
                display.line1 = formatNumber(0.0)
                display.line2 = "CLR TVM"
                state = CalcState.IDLE
                lastDisplayValue = 0.0
                notifyDisplay()
            }

            // BGN/END toggle
            Key.PMT -> {
                tvm.state.bgn = !tvm.state.bgn
                display.bgnMode = tvm.state.bgn
                display.line2 = if (tvm.state.bgn) "BGN" else "END"
                notifyDisplay()
            }

            // P/Y worksheet
            Key.IY -> enterPyCyWorksheet()

            // x*P/Y: multiply current display by P/Y
            Key.N -> {
                val value = getCurrentNumericValue()
                val result = value * tvm.state.py
                lastDisplayValue = result
                lastAnswer = result
                display.line1 = formatNumber(result)
                display.line2 = "x*P/Y"
                state = CalcState.SHOWING_RESULT
                inputBuffer = ""
                hasDecimal = false
                notifyDisplay()
            }

            // CLR WORK (clear current worksheet)
            Key.CF -> {
                clearCurrentWorksheet()
            }

            // FORMAT worksheet
            Key.DOT -> enterFormatWorksheet()

            // RESET
            Key.PLUSMINUS -> resetAll()

            // e^x
            Key.LN_KEY -> handleUnary { ArithmeticEngine.exp(it) }

            // DATA (statistics data entry)
            Key.SEVEN -> enterStatDataWorksheet()

            // STAT (statistics results)
            Key.EIGHT -> enterStatResultWorksheet()

            // BOND worksheet
            Key.NINE -> enterBondWorksheet()

            // DEPRECIATION worksheet
            Key.FOUR -> enterDepreciationWorksheet()

            // Percent Change / Compound Interest worksheet
            Key.FIVE -> enterPercentChangeWorksheet()

            // BREAKEVEN worksheet
            Key.SIX -> enterBreakevenWorksheet()

            // DATE worksheet
            Key.ONE -> enterDateWorksheet()

            // ICONV worksheet
            Key.TWO -> enterIConvWorksheet()

            // PROFIT worksheet
            Key.THREE -> enterProfitWorksheet()

            // NPV computation (enter I to compute NPV)
            Key.NPV_KEY -> handleNpv()

            // IRR computation
            Key.IRR_KEY -> handleIrr()

            // AMORTIZATION worksheet (2nd + PV on real BA II Plus)
            Key.PV -> enterAmortWorksheet()

            // Trig functions: SIN, COS, TAN with INV/HYP modifiers
            Key.PERCENT -> handleTrigFunction(TrigType.SIN)
            Key.SQRT -> handleTrigFunction(TrigType.COS)
            Key.XSQUARED -> handleTrigFunction(TrigType.TAN)
            // 2nd+RECIPROCAL and 2nd+INV and 2nd+LPAREN no longer needed for
            // inverse trig (handled by INV modifier + trig key), but keep as
            // direct inverse trig for backward compatibility
            Key.RECIPROCAL -> handleTrigFunction(TrigType.ASIN)
            Key.INV -> handleTrigFunction(TrigType.ACOS)
            Key.LPAREN -> handleTrigFunction(TrigType.ATAN)

            // x! (factorial) - 2nd + y^x
            Key.YPOWER -> handleUnary { ArithmeticEngine.factorial(it) }

            // nCr - 2nd + multiply (binary operator: n nCr r =)
            Key.MULTIPLY -> {
                val n = getCurrentNumericValue()
                ncrNprFirstOperand = n
                pendingNCR = true
                pendingNPR = false
                display.line2 = "nCr"
                inputBuffer = ""
                hasDecimal = false
                state = CalcState.PENDING_BINARY_OP
                notifyDisplay()
            }

            // nPr - 2nd + divide (binary operator: n nPr r =)
            Key.DIVIDE -> {
                val n = getCurrentNumericValue()
                ncrNprFirstOperand = n
                pendingNPR = true
                pendingNCR = false
                display.line2 = "nPr"
                inputBuffer = ""
                hasDecimal = false
                state = CalcState.PENDING_BINARY_OP
                notifyDisplay()
            }

            // RAND - 2nd + minus
            Key.MINUS -> {
                val result = ArithmeticEngine.rand()
                lastDisplayValue = result
                lastAnswer = result
                display.line1 = formatNumber(result)
                display.line2 = "RAND"
                inputBuffer = ""
                hasDecimal = false
                state = CalcState.SHOWING_RESULT
                notifyDisplay()
            }

            // ANS - 2nd + plus (recall last answer)
            Key.PLUS -> {
                lastDisplayValue = lastAnswer
                display.line1 = formatNumber(lastAnswer)
                display.line2 = "ANS"
                inputBuffer = ""
                hasDecimal = false
                state = CalcState.SHOWING_RESULT
                notifyDisplay()
            }

            // K (constant) - 2nd + equals - placeholder
            Key.EQUALS -> {
                display.line2 = "K"
                notifyDisplay()
            }

            // BACKSPACE (2nd) - no-op
            Key.BACKSPACE -> { notifyDisplay() }

            // For any other key pressed after 2nd, just ignore
            else -> { notifyDisplay() }
        }
    }

    // ======================================================================
    // Trig type enumeration and handler
    // ======================================================================

    private enum class TrigType { SIN, COS, TAN, ASIN, ACOS, ATAN }

    private fun handleTrigFunction(type: TrigType) {
        val value = getCurrentNumericValue()
        val rad = angleInRadians

        // Determine effective type: if INV modifier is active, convert forward
        // trig to inverse trig. If the type is already inverse (from dedicated
        // keys like 2nd+RECIPROCAL), keep it as-is.
        val isInverse = pendingInv ||
            type == TrigType.ASIN || type == TrigType.ACOS || type == TrigType.ATAN
        val baseTrig = when (type) {
            TrigType.SIN, TrigType.ASIN -> TrigType.SIN
            TrigType.COS, TrigType.ACOS -> TrigType.COS
            TrigType.TAN, TrigType.ATAN -> TrigType.TAN
        }

        val result: Result<Double> = when {
            // Hyperbolic + inverse
            pendingHyp && isInverse && baseTrig == TrigType.SIN -> ArithmeticEngine.asinh(value)
            pendingHyp && isInverse && baseTrig == TrigType.COS -> ArithmeticEngine.acosh(value)
            pendingHyp && isInverse && baseTrig == TrigType.TAN -> ArithmeticEngine.atanh(value)
            // Hyperbolic (forward)
            pendingHyp && baseTrig == TrigType.SIN -> ArithmeticEngine.sinh(value)
            pendingHyp && baseTrig == TrigType.COS -> ArithmeticEngine.cosh(value)
            pendingHyp && baseTrig == TrigType.TAN -> ArithmeticEngine.tanh(value)
            // Inverse trig (non-hyperbolic)
            isInverse && baseTrig == TrigType.SIN -> ArithmeticEngine.asin(value, rad)
            isInverse && baseTrig == TrigType.COS -> ArithmeticEngine.acos(value, rad)
            isInverse && baseTrig == TrigType.TAN -> ArithmeticEngine.atan(value, rad)
            // Forward trig
            baseTrig == TrigType.SIN -> ArithmeticEngine.sin(value, rad)
            baseTrig == TrigType.COS -> ArithmeticEngine.cos(value, rad)
            baseTrig == TrigType.TAN -> ArithmeticEngine.tan(value, rad)
            else -> Result.success(value)
        }

        // Clear modifiers after use
        pendingInv = false
        pendingHyp = false
        display.invActive = false
        display.hypActive = false

        result.onSuccess { computed ->
            lastDisplayValue = computed
            lastAnswer = computed
            display.line1 = formatNumber(computed)
            display.line2 = ""
            inputBuffer = ""
            hasDecimal = false
            state = CalcState.SHOWING_RESULT
            notifyDisplay()
        }
        result.onFailure { e ->
            showError(e)
        }
    }

    // ======================================================================
    // Digit / decimal input
    // ======================================================================

    private fun appendDigit(ch: Char) {
        // If we were showing a result or idle, start fresh input
        if (state == CalcState.SHOWING_RESULT || state == CalcState.IDLE) {
            inputBuffer = ""
            hasDecimal = false
        }

        // Limit input length (10 digits max for BA II Plus)
        val digitCount = inputBuffer.count { it.isDigit() }
        if (digitCount >= 10) return

        // Leading zero handling
        if (inputBuffer == "0" && ch != '0' && !hasDecimal) {
            inputBuffer = ""
        }

        // Avoid multiple leading zeros without decimal
        if (inputBuffer == "0" && ch == '0' && !hasDecimal) {
            return
        }

        inputBuffer += ch
        state = CalcState.INPUTTING_NUMBER
        display.line1 = inputBuffer
        display.line2 = ""
        notifyDisplay()
    }

    private fun appendDecimalPoint() {
        if (hasDecimal) return

        if (state == CalcState.SHOWING_RESULT || state == CalcState.IDLE) {
            inputBuffer = "0"
        }

        if (inputBuffer.isEmpty()) {
            inputBuffer = "0"
        }

        inputBuffer += "."
        hasDecimal = true
        state = CalcState.INPUTTING_NUMBER
        display.line1 = inputBuffer
        display.line2 = ""
        notifyDisplay()
    }

    // ======================================================================
    // Binary operators
    // ======================================================================

    private fun handleBinaryOp(op: BinaryOp) {
        val value = getCurrentNumericValue()
        arithmetic.pushNumber(value)
        val result = arithmetic.pushOperator(op)

        result.onSuccess { displayValue ->
            if (displayValue != null) {
                lastDisplayValue = displayValue
                display.line1 = formatNumber(displayValue)
            }
        }
        result.onFailure { e ->
            showError(e)
            return
        }

        inputBuffer = ""
        hasDecimal = false
        state = CalcState.PENDING_BINARY_OP
        pendingCpt = false
        display.computeIndicator = false
        display.line2 = ""
        notifyDisplay()
    }

    // ======================================================================
    // Equals
    // ======================================================================

    private fun handleEquals() {
        val value = getCurrentNumericValue()
        arithmetic.pushNumber(value)
        val result = arithmetic.evaluate()

        result.onSuccess { evaluated ->
            lastDisplayValue = evaluated
            lastAnswer = evaluated
            display.line1 = formatNumber(evaluated)
            display.line2 = ""
            inputBuffer = ""
            hasDecimal = false
            state = CalcState.SHOWING_RESULT
        }
        result.onFailure { e ->
            showError(e)
            return
        }

        pendingCpt = false
        display.computeIndicator = false
        notifyDisplay()
    }

    // ======================================================================
    // Unary operations
    // ======================================================================

    private fun handleUnary(operation: (Double) -> Result<Double>) {
        val value = getCurrentNumericValue()
        val result = operation(value)

        result.onSuccess { computed ->
            lastDisplayValue = computed
            lastAnswer = computed
            display.line1 = formatNumber(computed)
            display.line2 = ""
            inputBuffer = ""
            hasDecimal = false
            state = CalcState.SHOWING_RESULT
            notifyDisplay()
        }
        result.onFailure { e ->
            showError(e)
        }
    }

    private fun handlePercent() {
        val value = getCurrentNumericValue()
        // percent uses the base from the last display value in context of arithmetic
        // On BA II Plus, % converts the current number to a percentage of the previous operand
        val base = lastDisplayValue
        val result = ArithmeticEngine.percent(value, base)
        lastDisplayValue = result
        display.line1 = formatNumber(result)
        display.line2 = ""
        inputBuffer = ""
        hasDecimal = false
        state = CalcState.SHOWING_RESULT
        // Also push this into the arithmetic engine as the current number
        arithmetic.pushNumber(result)
        notifyDisplay()
    }

    // ======================================================================
    // Plus/minus (negate)
    // ======================================================================

    private fun handlePlusMinus() {
        if (state == CalcState.INPUTTING_NUMBER && inputBuffer.isNotEmpty()) {
            inputBuffer = if (inputBuffer.startsWith("-")) {
                inputBuffer.substring(1)
            } else {
                "-$inputBuffer"
            }
            display.line1 = inputBuffer
        } else {
            val value = ArithmeticEngine.negate(getCurrentNumericValue())
            lastDisplayValue = value
            display.line1 = formatNumber(value)
            inputBuffer = ""
            hasDecimal = false
            state = CalcState.SHOWING_RESULT
        }
        notifyDisplay()
    }

    // ======================================================================
    // Backspace
    // ======================================================================

    private fun handleBackspace() {
        if (state != CalcState.INPUTTING_NUMBER || inputBuffer.isEmpty()) return

        val removed = inputBuffer.last()
        inputBuffer = inputBuffer.dropLast(1)
        if (removed == '.') hasDecimal = false

        if (inputBuffer.isEmpty() || inputBuffer == "-") {
            inputBuffer = "0"
            state = CalcState.IDLE
        }

        display.line1 = inputBuffer
        notifyDisplay()
    }

    // ======================================================================
    // CE/C (clear entry / clear)
    // ======================================================================

    private fun handleClear(wasAlreadyClear: Boolean) {
        if (wasAlreadyClear) {
            // Second press: full clear of arithmetic engine
            arithmetic.clear()
            lastDisplayValue = 0.0
            display.line1 = formatNumber(0.0)
            display.line2 = ""
            inputBuffer = ""
            hasDecimal = false
            state = CalcState.IDLE
            pendingCpt = false
            display.computeIndicator = false
            lastKeyWasClear = false
        } else {
            // First press: clear entry only
            inputBuffer = ""
            hasDecimal = false
            display.line1 = formatNumber(0.0)
            display.line2 = ""
            if (state == CalcState.INPUTTING_NUMBER) {
                state = CalcState.IDLE
            }
            lastKeyWasClear = true
        }
        notifyDisplay()
    }

    private fun clearError() {
        state = CalcState.IDLE
        inputBuffer = ""
        hasDecimal = false
        lastDisplayValue = 0.0
        display.line1 = formatNumber(0.0)
        display.line2 = ""
        pendingCpt = false
        display.computeIndicator = false
        notifyDisplay()
    }

    // ======================================================================
    // Parentheses (AOS mode only)
    // ======================================================================

    private fun handleOpenParen() {
        if (arithmeticMode == ArithmeticMode.AOS) {
            val value = getCurrentNumericValue()
            arithmetic.pushNumber(value)
            arithmetic.openParen()
            inputBuffer = ""
            hasDecimal = false
            display.line2 = "("
            notifyDisplay()
        }
    }

    private fun handleCloseParen() {
        if (arithmeticMode == ArithmeticMode.AOS) {
            val value = getCurrentNumericValue()
            arithmetic.pushNumber(value)
            val result = arithmetic.closeParen()
            result.onSuccess { displayValue ->
                if (displayValue != null) {
                    lastDisplayValue = displayValue
                    display.line1 = formatNumber(displayValue)
                }
            }
            result.onFailure { e ->
                showError(e)
                return
            }
            inputBuffer = ""
            hasDecimal = false
            state = CalcState.SHOWING_RESULT
            display.line2 = ""
            notifyDisplay()
        }
    }

    // ======================================================================
    // TVM keys
    // ======================================================================

    private fun handleTvmKey(variable: TVMVariable) {
        if (pendingCpt) {
            // CPT was pressed: compute the variable
            pendingCpt = false
            display.computeIndicator = false
            val result = tvm.solve(variable)
            result.onSuccess { value ->
                lastDisplayValue = value
                lastAnswer = value
                display.line1 = formatNumber(value)
                display.line2 = "CPT ${variable.name}"
                inputBuffer = ""
                hasDecimal = false
                state = CalcState.SHOWING_RESULT
                notifyDisplay()
            }
            result.onFailure { e ->
                showError(e)
            }
        } else if (state == CalcState.INPUTTING_NUMBER || state == CalcState.SHOWING_RESULT || state == CalcState.PENDING_BINARY_OP) {
            // Store the current display value to TVM field
            val value = getCurrentNumericValue()
            when (variable) {
                TVMVariable.N -> tvm.state.n = value
                TVMVariable.IY -> tvm.state.iy = value
                TVMVariable.PV -> tvm.state.pv = value
                TVMVariable.PMT -> tvm.state.pmt = value
                TVMVariable.FV -> tvm.state.fv = value
            }
            lastDisplayValue = value
            display.line1 = formatNumber(value)
            display.line2 = variable.name + "="
            inputBuffer = ""
            hasDecimal = false
            state = CalcState.SHOWING_RESULT
            notifyDisplay()
        } else {
            // IDLE: just recall the current TVM field value
            val value = when (variable) {
                TVMVariable.N -> tvm.state.n
                TVMVariable.IY -> tvm.state.iy
                TVMVariable.PV -> tvm.state.pv
                TVMVariable.PMT -> tvm.state.pmt
                TVMVariable.FV -> tvm.state.fv
            }
            lastDisplayValue = value
            display.line1 = formatNumber(value)
            display.line2 = variable.name + "="
            state = CalcState.SHOWING_RESULT
            inputBuffer = ""
            hasDecimal = false
            notifyDisplay()
        }
    }

    // ======================================================================
    // NPV / IRR
    // ======================================================================

    private fun handleNpv() {
        // Use the I/Y value from TVM as the discount rate if not inputting
        val rate = if (state == CalcState.INPUTTING_NUMBER) {
            getCurrentNumericValue()
        } else {
            tvm.state.iy
        }
        val result = cashFlow.npv(rate)
        result.onSuccess { value ->
            lastDisplayValue = value
            lastAnswer = value
            display.line1 = formatNumber(value)
            display.line2 = "NPV="
            inputBuffer = ""
            hasDecimal = false
            state = CalcState.SHOWING_RESULT
            notifyDisplay()
        }
        result.onFailure { e ->
            showError(e)
        }
    }

    private fun handleIrr() {
        val result = cashFlow.irr()
        result.onSuccess { value ->
            lastDisplayValue = value
            lastAnswer = value
            display.line1 = formatNumber(value)
            display.line2 = "IRR="
            inputBuffer = ""
            hasDecimal = false
            state = CalcState.SHOWING_RESULT
            notifyDisplay()
        }
        result.onFailure { e ->
            showError(e)
        }
    }

    // ======================================================================
    // Delta percent
    // ======================================================================

    private fun handleDeltaPercent() {
        // delta% = (new - old) / old * 100
        // old = lastDisplayValue, new = current input
        val newVal = getCurrentNumericValue()
        val oldVal = lastDisplayValue
        if (oldVal == 0.0) {
            showError(CalcException(CalculatorError.DIVIDE_BY_ZERO))
            return
        }
        val result = (newVal - oldVal) / oldVal * 100.0
        lastDisplayValue = result
        lastAnswer = result
        display.line1 = formatNumber(result)
        display.line2 = "delta%"
        inputBuffer = ""
        hasDecimal = false
        state = CalcState.SHOWING_RESULT
        notifyDisplay()
    }

    // ======================================================================
    // RESET
    // ======================================================================

    private fun resetAll() {
        arithmetic.clear()
        tvm.clear()
        cashFlow.clear()
        profit.cst = 0.0; profit.sel = 0.0; profit.mar = 0.0
        breakeven.fc = 0.0; breakeven.vc = 0.0; breakeven.p = 0.0
        breakeven.pft = 0.0; breakeven.q = 0.0
        interestConv.nom = 0.0; interestConv.eff = 0.0; interestConv.cy = 1.0
        stats.clear()

        for (i in memory.indices) memory[i] = 0.0

        depLife = 0.0; depMonth = 1; depCost = 0.0; depSalvage = 0.0
        depYear = 1; depMethod = DepMethod.SL; depResult = null
        amortP1 = 1; amortP2 = 1; amortResult = null
        dateDt1 = CalcDate(1, 1, 2000); dateDt2 = CalcDate(1, 1, 2000)
        dateDbd = 0; dateBasis = DayCountBasis.ACTUAL
        bond.state.settlement = CalcDate(1, 1, 2000)
        bond.state.maturity = CalcDate(1, 1, 2030)
        bond.state.couponRate = 0.0; bond.state.redemption = 100.0
        bond.state.dayCountBasis = DayCountBasis.ACTUAL
        bond.state.frequency = 2; bond.state.yield = 0.0; bond.state.price = 0.0
        bondAccruedInterest = 0.0
        formatDisplayValue = 2

        decimalPlaces = 2
        arithmeticMode = ArithmeticMode.CHAIN
        arithmetic.mode = ArithmeticMode.CHAIN

        angleInRadians = false
        dateFormatUS = true
        separatorUS = true
        pendingInv = false
        pendingHyp = false
        lastAnswer = 0.0
        pctOld = 0.0
        pctNew = 0.0
        pctCh = 0.0
        pctPd = 1.0
        pendingNCR = false
        pendingNPR = false
        ncrNprFirstOperand = 0.0

        lastDisplayValue = 0.0
        inputBuffer = ""
        hasDecimal = false
        state = CalcState.IDLE
        activeWorksheet = Worksheet.NONE
        worksheetFieldIndex = 0
        pendingSto = false
        pendingRcl = false
        pendingCpt = false
        lastKeyWasClear = false
        secondActive = false

        display.line1 = "RST 0.00"
        display.line2 = "RST"
        display.secondActive = false
        display.bgnMode = false
        display.computeIndicator = false
        display.invActive = false
        display.hypActive = false
        display.radMode = false
        notifyDisplay()
    }

    // ======================================================================
    // Clear current worksheet
    // ======================================================================

    private fun clearCurrentWorksheet() {
        when (activeWorksheet) {
            Worksheet.CASH_FLOW -> {
                cashFlow.clear()
                cfFieldIndex = 0
                display.line2 = "CLR WORK"
            }
            Worksheet.STATISTICS -> {
                stats.clear()
                statDataIndex = 0
                display.line2 = "CLR WORK"
            }
            Worksheet.AMORTIZATION -> {
                amortP1 = 1; amortP2 = 1; amortResult = null
                display.line2 = "CLR WORK"
            }
            Worksheet.DEPRECIATION -> {
                depLife = 0.0; depMonth = 1; depCost = 0.0; depSalvage = 0.0
                depYear = 1; depMethod = DepMethod.SL; depResult = null
                display.line2 = "CLR WORK"
            }
            Worksheet.BOND -> {
                bond.state.settlement = CalcDate(1, 1, 2000)
                bond.state.maturity = CalcDate(1, 1, 2030)
                bond.state.couponRate = 0.0; bond.state.redemption = 100.0
                bond.state.dayCountBasis = DayCountBasis.ACTUAL
                bond.state.frequency = 2; bond.state.yield = 0.0; bond.state.price = 0.0
                bondAccruedInterest = 0.0
                display.line2 = "CLR WORK"
            }
            Worksheet.PROFIT -> {
                profit.cst = 0.0; profit.sel = 0.0; profit.mar = 0.0
                display.line2 = "CLR WORK"
            }
            Worksheet.BREAKEVEN -> {
                breakeven.fc = 0.0; breakeven.vc = 0.0; breakeven.p = 0.0
                breakeven.pft = 0.0; breakeven.q = 0.0
                display.line2 = "CLR WORK"
            }
            Worksheet.ICONV -> {
                interestConv.nom = 0.0; interestConv.eff = 0.0; interestConv.cy = 1.0
                display.line2 = "CLR WORK"
            }
            Worksheet.DATE -> {
                dateDt1 = CalcDate(1, 1, 2000); dateDt2 = CalcDate(1, 1, 2000)
                dateDbd = 0; dateBasis = DayCountBasis.ACTUAL
                display.line2 = "CLR WORK"
            }
            Worksheet.PY_CY -> {
                tvm.state.py = 12.0; tvm.state.cy = 12.0
                display.line2 = "CLR WORK"
            }
            Worksheet.PERCENT_CHANGE -> {
                pctOld = 0.0; pctNew = 0.0; pctCh = 0.0; pctPd = 1.0
                display.line2 = "CLR WORK"
            }
            else -> {
                display.line2 = "CLR WORK"
            }
        }

        worksheetFieldIndex = 0
        inputBuffer = ""
        hasDecimal = false
        if (state == CalcState.WORKSHEET_EDIT) {
            showWorksheetField()
        } else {
            display.line1 = formatNumber(0.0)
            notifyDisplay()
        }
    }

    // ======================================================================
    // Worksheet entry points
    // ======================================================================

    private fun enterCashFlowWorksheet() {
        activeWorksheet = Worksheet.CASH_FLOW
        state = CalcState.WORKSHEET_EDIT
        cfFieldIndex = 0
        worksheetFieldIndex = 0
        inputBuffer = ""
        hasDecimal = false
        showWorksheetField()
    }

    private fun enterPyCyWorksheet() {
        activeWorksheet = Worksheet.PY_CY
        state = CalcState.WORKSHEET_EDIT
        worksheetFieldIndex = 0
        inputBuffer = ""
        hasDecimal = false
        showWorksheetField()
    }

    private fun enterFormatWorksheet() {
        activeWorksheet = Worksheet.FORMAT
        state = CalcState.WORKSHEET_EDIT
        worksheetFieldIndex = 0
        formatDisplayValue = decimalPlaces
        inputBuffer = ""
        hasDecimal = false
        showWorksheetField()
    }

    private fun enterAmortWorksheet() {
        activeWorksheet = Worksheet.AMORTIZATION
        state = CalcState.WORKSHEET_EDIT
        worksheetFieldIndex = 0
        inputBuffer = ""
        hasDecimal = false
        showWorksheetField()
    }

    private fun enterDepreciationWorksheet() {
        activeWorksheet = Worksheet.DEPRECIATION
        state = CalcState.WORKSHEET_EDIT
        worksheetFieldIndex = 0
        inputBuffer = ""
        hasDecimal = false
        showWorksheetField()
    }

    private fun enterProfitWorksheet() {
        activeWorksheet = Worksheet.PROFIT
        state = CalcState.WORKSHEET_EDIT
        worksheetFieldIndex = 0
        inputBuffer = ""
        hasDecimal = false
        showWorksheetField()
    }

    private fun enterBreakevenWorksheet() {
        activeWorksheet = Worksheet.BREAKEVEN
        state = CalcState.WORKSHEET_EDIT
        worksheetFieldIndex = 0
        inputBuffer = ""
        hasDecimal = false
        showWorksheetField()
    }

    private fun enterIConvWorksheet() {
        activeWorksheet = Worksheet.ICONV
        state = CalcState.WORKSHEET_EDIT
        worksheetFieldIndex = 0
        inputBuffer = ""
        hasDecimal = false
        showWorksheetField()
    }

    private fun enterStatDataWorksheet() {
        activeWorksheet = Worksheet.STATISTICS
        state = CalcState.WORKSHEET_EDIT
        statIsDataEntry = true
        statDataIndex = 0
        worksheetFieldIndex = 0
        inputBuffer = ""
        hasDecimal = false
        showWorksheetField()
    }

    private fun enterStatResultWorksheet() {
        activeWorksheet = Worksheet.STATISTICS
        state = CalcState.WORKSHEET_EDIT
        statIsDataEntry = false
        statResultIndex = 0
        worksheetFieldIndex = 0
        inputBuffer = ""
        hasDecimal = false
        // Compute stats now
        stats.compute()
        showWorksheetField()
    }

    private fun enterDateWorksheet() {
        activeWorksheet = Worksheet.DATE
        state = CalcState.WORKSHEET_EDIT
        worksheetFieldIndex = 0
        inputBuffer = ""
        hasDecimal = false
        showWorksheetField()
    }

    private fun enterBondWorksheet() {
        activeWorksheet = Worksheet.BOND
        state = CalcState.WORKSHEET_EDIT
        worksheetFieldIndex = 0
        inputBuffer = ""
        hasDecimal = false
        showWorksheetField()
    }

    private fun enterPercentChangeWorksheet() {
        activeWorksheet = Worksheet.PERCENT_CHANGE
        state = CalcState.WORKSHEET_EDIT
        worksheetFieldIndex = 0
        inputBuffer = ""
        hasDecimal = false
        showWorksheetField()
    }

    // ======================================================================
    // Worksheet field definitions
    // ======================================================================

    private data class WorksheetField(
        val label: String,
        val getValue: () -> Double,
        val setValue: ((Double) -> Unit)?,  // null = computed / read-only
        val isToggle: Boolean = false,
        val getToggleLabel: (() -> String)? = null,
        val onToggle: (() -> Unit)? = null,
        val isComputed: Boolean = false
    )

    private fun getWorksheetFields(): List<WorksheetField> = when (activeWorksheet) {
        Worksheet.PY_CY -> listOf(
            WorksheetField("P/Y", { tvm.state.py }, { tvm.state.py = it; tvm.state.cy = it }),
            WorksheetField("C/Y", { tvm.state.cy }, { tvm.state.cy = it })
        )

        Worksheet.FORMAT -> listOf(
            WorksheetField("DEC",
                { if (decimalPlaces < 0) 9.0 else decimalPlaces.toDouble() },
                { v ->
                    val intVal = v.toInt()
                    decimalPlaces = if (intVal < 0 || intVal == 9) -1 else intVal.coerceIn(0, 9)
                    formatDisplayValue = decimalPlaces
                }
            ),
            WorksheetField("DEG/RAD",
                { if (angleInRadians) 1.0 else 0.0 },
                null,
                isToggle = true,
                getToggleLabel = { if (angleInRadians) "RAD" else "DEG" },
                onToggle = {
                    angleInRadians = !angleInRadians
                    display.radMode = angleInRadians
                }
            ),
            WorksheetField("Date",
                { if (dateFormatUS) 0.0 else 1.0 },
                null,
                isToggle = true,
                getToggleLabel = { if (dateFormatUS) "US" else "EUR" },
                onToggle = { dateFormatUS = !dateFormatUS }
            ),
            WorksheetField("Sep",
                { if (separatorUS) 0.0 else 1.0 },
                null,
                isToggle = true,
                getToggleLabel = { if (separatorUS) "US" else "EUR" },
                onToggle = { separatorUS = !separatorUS }
            ),
            WorksheetField("Method",
                { if (arithmeticMode == ArithmeticMode.CHAIN) 0.0 else 1.0 },
                null,
                isToggle = true,
                getToggleLabel = { if (arithmeticMode == ArithmeticMode.CHAIN) "Chn" else "AOS" },
                onToggle = {
                    arithmeticMode = if (arithmeticMode == ArithmeticMode.CHAIN)
                        ArithmeticMode.AOS else ArithmeticMode.CHAIN
                    arithmetic.mode = arithmeticMode
                }
            )
        )

        Worksheet.CASH_FLOW -> buildCashFlowFields()

        Worksheet.AMORTIZATION -> listOf(
            WorksheetField("P1", { amortP1.toDouble() }, { amortP1 = it.toInt().coerceAtLeast(1) }),
            WorksheetField("P2", { amortP2.toDouble() }, { amortP2 = it.toInt().coerceAtLeast(1) }),
            WorksheetField("BAL", { amortResult?.bal ?: 0.0 }, null, isComputed = true),
            WorksheetField("PRN", { amortResult?.prn ?: 0.0 }, null, isComputed = true),
            WorksheetField("INT", { amortResult?.int ?: 0.0 }, null, isComputed = true)
        )

        Worksheet.DEPRECIATION -> listOf(
            WorksheetField("LIF", { depLife }, { depLife = it }),
            WorksheetField("MON", { depMonth.toDouble() }, { depMonth = it.toInt().coerceIn(1, 13) }),
            WorksheetField("CST", { depCost }, { depCost = it }),
            WorksheetField("SAL", { depSalvage }, { depSalvage = it }),
            WorksheetField("YR", { depYear.toDouble() }, { depYear = it.toInt().coerceAtLeast(1) }),
            WorksheetField("DEP", { depResult?.dep ?: 0.0 }, null, isComputed = true),
            WorksheetField("RBV", { depResult?.rbv ?: 0.0 }, null, isComputed = true),
            WorksheetField("RDV", { depResult?.rdv ?: 0.0 }, null, isComputed = true),
            WorksheetField("Method",
                { depMethod.ordinal.toDouble() },
                null,
                isToggle = true,
                getToggleLabel = { depMethod.name },
                onToggle = {
                    depMethod = when (depMethod) {
                        DepMethod.SL -> DepMethod.SYD
                        DepMethod.SYD -> DepMethod.DB
                        DepMethod.DB -> DepMethod.SL
                    }
                }
            )
        )

        Worksheet.PROFIT -> listOf(
            WorksheetField("CST", { profit.cst }, { profit.cst = it }),
            WorksheetField("SEL", { profit.sel }, { profit.sel = it }),
            WorksheetField("MAR", { profit.mar }, { profit.mar = it })
        )

        Worksheet.BREAKEVEN -> listOf(
            WorksheetField("FC", { breakeven.fc }, { breakeven.fc = it }),
            WorksheetField("VC", { breakeven.vc }, { breakeven.vc = it }),
            WorksheetField("P", { breakeven.p }, { breakeven.p = it }),
            WorksheetField("PFT", { breakeven.pft }, { breakeven.pft = it }),
            WorksheetField("Q", { breakeven.q }, { breakeven.q = it })
        )

        Worksheet.ICONV -> listOf(
            WorksheetField("NOM", { interestConv.nom }, { interestConv.nom = it }),
            WorksheetField("EFF", { interestConv.eff }, { interestConv.eff = it }),
            WorksheetField("C/Y", { interestConv.cy }, { interestConv.cy = it })
        )

        Worksheet.STATISTICS -> {
            if (statIsDataEntry) buildStatDataFields()
            else buildStatResultFields()
        }

        Worksheet.DATE -> listOf(
            WorksheetField("DT1",
                { dateToNumeric(dateDt1) },
                { dateDt1 = numericToDate(it) }
            ),
            WorksheetField("DT2",
                { dateToNumeric(dateDt2) },
                { dateDt2 = numericToDate(it) }
            ),
            WorksheetField("DBD", { dateDbd.toDouble() }, null, isComputed = true),
            WorksheetField("Basis",
                { if (dateBasis == DayCountBasis.ACTUAL) 0.0 else 1.0 },
                null,
                isToggle = true,
                getToggleLabel = { if (dateBasis == DayCountBasis.ACTUAL) "ACT" else "360" },
                onToggle = {
                    dateBasis = if (dateBasis == DayCountBasis.ACTUAL)
                        DayCountBasis.THIRTY_360 else DayCountBasis.ACTUAL
                }
            )
        )

        Worksheet.BOND -> listOf(
            WorksheetField("SDT",
                { dateToNumeric(bond.state.settlement) },
                { bond.state.settlement = numericToDate(it) }
            ),
            WorksheetField("MAT",
                { dateToNumeric(bond.state.maturity) },
                { bond.state.maturity = numericToDate(it) }
            ),
            WorksheetField("CPN", { bond.state.couponRate }, { bond.state.couponRate = it }),
            WorksheetField("RV", { bond.state.redemption }, { bond.state.redemption = it }),
            WorksheetField("DayCount",
                { if (bond.state.dayCountBasis == DayCountBasis.THIRTY_360) 1.0 else 0.0 },
                null,
                isToggle = true,
                getToggleLabel = {
                    if (bond.state.dayCountBasis == DayCountBasis.THIRTY_360) "360" else "ACT"
                },
                onToggle = {
                    bond.state.dayCountBasis =
                        if (bond.state.dayCountBasis == DayCountBasis.ACTUAL)
                            DayCountBasis.THIRTY_360 else DayCountBasis.ACTUAL
                }
            ),
            WorksheetField("Freq",
                { bond.state.frequency.toDouble() },
                null,
                isToggle = true,
                getToggleLabel = { if (bond.state.frequency == 2) "2/Y" else "1/Y" },
                onToggle = {
                    bond.state.frequency = if (bond.state.frequency == 2) 1 else 2
                }
            ),
            WorksheetField("YLD", { bond.state.yield }, { bond.state.yield = it }),
            WorksheetField("PRI", { bond.state.price }, { bond.state.price = it }),
            WorksheetField("AI", { bondAccruedInterest }, null, isComputed = true)
        )

        Worksheet.PERCENT_CHANGE -> listOf(
            WorksheetField("OLD", { pctOld }, { pctOld = it }),
            WorksheetField("NEW", { pctNew }, { pctNew = it }),
            WorksheetField("%CH", { pctCh }, { pctCh = it }),
            WorksheetField("#PD", { pctPd }, { pctPd = it })
        )

        else -> emptyList()
    }

    private fun buildCashFlowFields(): List<WorksheetField> {
        val fields = mutableListOf<WorksheetField>()

        // CF0
        fields.add(WorksheetField("CF0",
            { cashFlow.state.cf0 },
            { cashFlow.state.cf0 = it }
        ))

        // Existing flows: C01, F01, C02, F02, ...
        for (i in cashFlow.state.flows.indices) {
            val idx = i
            val num = String.format("%02d", i + 1)
            fields.add(WorksheetField("C$num",
                { cashFlow.state.flows[idx] },
                { cashFlow.state.flows[idx] = it }
            ))
            fields.add(WorksheetField("F$num",
                { cashFlow.state.freqs[idx].toDouble() },
                { cashFlow.state.freqs[idx] = it.toInt().coerceAtLeast(1) }
            ))
        }

        // Next available flow entry
        val nextNum = String.format("%02d", cashFlow.state.flows.size + 1)
        fields.add(WorksheetField("C$nextNum",
            { 0.0 },
            { value ->
                cashFlow.addFlow(value, 1)
            }
        ))

        return fields
    }

    private fun buildStatDataFields(): List<WorksheetField> {
        val fields = mutableListOf<WorksheetField>()

        for (i in stats.xData.indices) {
            val idx = i
            val num = String.format("%02d", i + 1)
            fields.add(WorksheetField("X$num",
                { stats.xData[idx] },
                { stats.xData[idx] = it }
            ))
            fields.add(WorksheetField("Y$num",
                { stats.yData[idx] },
                { stats.yData[idx] = it }
            ))
        }

        // Next entry point
        val nextNum = String.format("%02d", stats.xData.size + 1)
        fields.add(WorksheetField("X$nextNum",
            { 0.0 },
            { value ->
                stats.addPoint(value, 0.0)
            }
        ))

        return fields
    }

    private fun buildStatResultFields(): List<WorksheetField> {
        val result = stats.compute().getOrNull()
        return listOf(
            WorksheetField("n", { result?.n?.toDouble() ?: 0.0 }, null, isComputed = true),
            WorksheetField("mean(x)", { result?.meanX ?: 0.0 }, null, isComputed = true),
            WorksheetField("Sx", { result?.sampleStdX ?: 0.0 }, null, isComputed = true),
            WorksheetField("sigma_x", { result?.popStdX ?: 0.0 }, null, isComputed = true),
            WorksheetField("mean(y)", { result?.meanY ?: 0.0 }, null, isComputed = true),
            WorksheetField("Sy", { result?.sampleStdY ?: 0.0 }, null, isComputed = true),
            WorksheetField("sigma_y", { result?.popStdY ?: 0.0 }, null, isComputed = true),
            WorksheetField("sum(x)", { result?.sumX ?: 0.0 }, null, isComputed = true),
            WorksheetField("sum(x2)", { result?.sumX2 ?: 0.0 }, null, isComputed = true),
            WorksheetField("sum(y)", { result?.sumY ?: 0.0 }, null, isComputed = true),
            WorksheetField("sum(y2)", { result?.sumY2 ?: 0.0 }, null, isComputed = true),
            WorksheetField("sum(xy)", { result?.sumXY ?: 0.0 }, null, isComputed = true),
            WorksheetField("a", { result?.a ?: 0.0 }, null, isComputed = true),
            WorksheetField("b", { result?.b ?: 0.0 }, null, isComputed = true),
            WorksheetField("r", { result?.r ?: 0.0 }, null, isComputed = true),
            WorksheetField("LIN/LN/EXP/PWR",
                { stats.mode.ordinal.toDouble() },
                null,
                isToggle = true,
                getToggleLabel = { stats.mode.name },
                onToggle = {
                    stats.mode = when (stats.mode) {
                        StatMode.ONE_VAR -> StatMode.LIN
                        StatMode.LIN -> StatMode.LN
                        StatMode.LN -> StatMode.EXP
                        StatMode.EXP -> StatMode.PWR
                        StatMode.PWR -> StatMode.ONE_VAR
                    }
                }
            )
        )
    }

    // ======================================================================
    // Worksheet key handler
    // ======================================================================

    private fun handleWorksheetKey(key: Key) {
        // CE/C exits worksheet
        if (key == Key.CE_C) {
            exitWorksheet()
            return
        }

        // 2nd key in worksheet
        if (key == Key.SECOND) {
            secondActive = !secondActive
            display.secondActive = secondActive
            notifyDisplay()
            return
        }

        // 2nd function in worksheet
        if (secondActive) {
            secondActive = false
            display.secondActive = false
            when (key) {
                // CLR WORK
                Key.CF -> {
                    clearCurrentWorksheet()
                    return
                }
                // QUIT: exit worksheet
                Key.CPT -> {
                    exitWorksheet()
                    return
                }
                // SET: toggle current field if it's a toggle field
                Key.ENTER -> {
                    val fields = getWorksheetFields()
                    if (fields.isNotEmpty()) {
                        val idx = worksheetFieldIndex.coerceIn(0, fields.lastIndex)
                        val field = fields[idx]
                        if (field.isToggle) {
                            field.onToggle?.invoke()
                            showWorksheetField()
                        }
                    }
                    return
                }
                else -> { /* fall through to normal worksheet handling */ }
            }
        }

        val fields = getWorksheetFields()
        if (fields.isEmpty()) {
            exitWorksheet()
            return
        }

        // Clamp field index
        worksheetFieldIndex = worksheetFieldIndex.coerceIn(0, fields.lastIndex)
        val currentField = fields[worksheetFieldIndex]

        when (key) {
            // Navigation
            Key.DOWN -> {
                inputBuffer = ""
                hasDecimal = false
                worksheetFieldIndex = (worksheetFieldIndex + 1) % fields.size
                showWorksheetField()
            }
            Key.UP -> {
                inputBuffer = ""
                hasDecimal = false
                worksheetFieldIndex = (worksheetFieldIndex - 1 + fields.size) % fields.size
                showWorksheetField()
            }

            // Enter: store value or toggle
            Key.ENTER -> {
                if (currentField.isToggle) {
                    currentField.onToggle?.invoke()
                    showWorksheetField()
                } else if (currentField.setValue != null) {
                    val value = if (inputBuffer.isNotEmpty()) {
                        parseInput(inputBuffer)
                    } else {
                        currentField.getValue()
                    }
                    currentField.setValue.invoke(value)
                    inputBuffer = ""
                    hasDecimal = false
                    showWorksheetField()
                }
            }

            // CPT in worksheet: compute
            Key.CPT -> {
                handleWorksheetCompute()
            }

            // Digit entry in worksheet
            Key.ZERO -> appendWorksheetDigit('0')
            Key.ONE -> appendWorksheetDigit('1')
            Key.TWO -> appendWorksheetDigit('2')
            Key.THREE -> appendWorksheetDigit('3')
            Key.FOUR -> appendWorksheetDigit('4')
            Key.FIVE -> appendWorksheetDigit('5')
            Key.SIX -> appendWorksheetDigit('6')
            Key.SEVEN -> appendWorksheetDigit('7')
            Key.EIGHT -> appendWorksheetDigit('8')
            Key.NINE -> appendWorksheetDigit('9')
            Key.DOT -> appendWorksheetDecimal()
            Key.PLUSMINUS -> {
                if (inputBuffer.isNotEmpty()) {
                    inputBuffer = if (inputBuffer.startsWith("-")) {
                        inputBuffer.substring(1)
                    } else {
                        "-$inputBuffer"
                    }
                    display.line1 = inputBuffer
                    notifyDisplay()
                }
            }
            Key.BACKSPACE -> {
                if (inputBuffer.isNotEmpty()) {
                    val removed = inputBuffer.last()
                    inputBuffer = inputBuffer.dropLast(1)
                    if (removed == '.') hasDecimal = false
                    if (inputBuffer.isEmpty() || inputBuffer == "-") {
                        inputBuffer = ""
                        showWorksheetField()
                    } else {
                        display.line1 = inputBuffer
                        notifyDisplay()
                    }
                }
            }

            else -> { /* ignore other keys in worksheet mode */ }
        }
    }

    private fun appendWorksheetDigit(ch: Char) {
        val digitCount = inputBuffer.count { it.isDigit() }
        if (digitCount >= 10) return

        if (inputBuffer == "0" && ch != '0' && !hasDecimal) {
            inputBuffer = ""
        }
        if (inputBuffer == "0" && ch == '0' && !hasDecimal) return

        inputBuffer += ch
        display.line1 = inputBuffer
        notifyDisplay()
    }

    private fun appendWorksheetDecimal() {
        if (hasDecimal) return
        if (inputBuffer.isEmpty()) inputBuffer = "0"
        inputBuffer += "."
        hasDecimal = true
        display.line1 = inputBuffer
        notifyDisplay()
    }

    private fun showWorksheetField() {
        val fields = getWorksheetFields()
        if (fields.isEmpty()) {
            exitWorksheet()
            return
        }
        worksheetFieldIndex = worksheetFieldIndex.coerceIn(0, fields.lastIndex)
        val field = fields[worksheetFieldIndex]

        display.line2 = field.label
        if (field.isToggle && field.getToggleLabel != null) {
            display.line1 = field.getToggleLabel.invoke()
        } else {
            display.line1 = formatNumber(field.getValue())
        }
        notifyDisplay()
    }

    private fun exitWorksheet() {
        activeWorksheet = Worksheet.NONE
        state = CalcState.IDLE
        worksheetFieldIndex = 0
        inputBuffer = ""
        hasDecimal = false
        display.line1 = formatNumber(lastDisplayValue)
        display.line2 = ""
        notifyDisplay()
    }

    // ======================================================================
    // Worksheet compute (CPT key)
    // ======================================================================

    private fun handleWorksheetCompute() {
        when (activeWorksheet) {
            Worksheet.AMORTIZATION -> computeAmortization()
            Worksheet.DEPRECIATION -> computeDepreciation()
            Worksheet.PROFIT -> computeProfit()
            Worksheet.BREAKEVEN -> computeBreakeven()
            Worksheet.ICONV -> computeIConv()
            Worksheet.DATE -> computeDate()
            Worksheet.BOND -> computeBond()
            Worksheet.STATISTICS -> {
                if (!statIsDataEntry) {
                    // Recompute stats
                    val result = stats.compute()
                    result.onSuccess {
                        showWorksheetField()
                    }
                    result.onFailure { e ->
                        showError(e)
                    }
                }
            }
            Worksheet.PERCENT_CHANGE -> computePercentChange()
            else -> { /* no compute action */ }
        }
    }

    private fun computeAmortization() {
        try {
            val result = amort.compute(
                p1 = amortP1,
                p2 = amortP2,
                pv = tvm.state.pv,
                pmt = tvm.state.pmt,
                iy = tvm.state.iy,
                py = tvm.state.py,
                cy = tvm.state.cy,
                bgn = tvm.state.bgn
            )
            amortResult = result
            // Navigate to BAL field (index 2)
            worksheetFieldIndex = 2
            showWorksheetField()
        } catch (e: Exception) {
            showError(e)
        }
    }

    private fun computeDepreciation() {
        val result = depreciation.compute(
            method = depMethod,
            cost = depCost,
            salvage = depSalvage,
            life = depLife,
            year = depYear
        )
        result.onSuccess { dep ->
            depResult = dep
            // Navigate to DEP field (index 5)
            worksheetFieldIndex = 5
            showWorksheetField()
        }
        result.onFailure { e ->
            showError(e)
        }
    }

    private fun computeProfit() {
        val fields = getWorksheetFields()
        val field = fields[worksheetFieldIndex]
        val variable = when (field.label) {
            "CST" -> ProfitVariable.CST
            "SEL" -> ProfitVariable.SEL
            "MAR" -> ProfitVariable.MAR
            else -> return
        }
        val result = profit.solve(variable)
        result.onSuccess {
            showWorksheetField()
        }
        result.onFailure { e ->
            showError(e)
        }
    }

    private fun computeBreakeven() {
        val fields = getWorksheetFields()
        val field = fields[worksheetFieldIndex]
        val variable = when (field.label) {
            "FC" -> BreakevenVariable.FC
            "VC" -> BreakevenVariable.VC
            "P" -> BreakevenVariable.P
            "PFT" -> BreakevenVariable.PFT
            "Q" -> BreakevenVariable.Q
            else -> return
        }
        val result = breakeven.solve(variable)
        result.onSuccess {
            showWorksheetField()
        }
        result.onFailure { e ->
            showError(e)
        }
    }

    private fun computeIConv() {
        val fields = getWorksheetFields()
        val field = fields[worksheetFieldIndex]
        val variable = when (field.label) {
            "NOM" -> IConvVariable.NOM
            "EFF" -> IConvVariable.EFF
            "C/Y" -> IConvVariable.CY
            else -> return
        }
        val result = interestConv.solve(variable)
        result.onSuccess {
            showWorksheetField()
        }
        result.onFailure { e ->
            showError(e)
        }
    }

    private fun computeDate() {
        try {
            val days = dateEngine.daysBetween(dateDt1, dateDt2, dateBasis)
            dateDbd = days
            // Navigate to DBD field (index 2)
            worksheetFieldIndex = 2
            showWorksheetField()
        } catch (e: Exception) {
            showError(e)
        }
    }

    private fun computeBond() {
        val fields = getWorksheetFields()
        val field = fields[worksheetFieldIndex]
        when (field.label) {
            "YLD" -> {
                val result = bond.solve(BondVariable.YIELD)
                result.onSuccess {
                    try { bondAccruedInterest = bond.accruedInterest() } catch (_: Exception) {}
                    showWorksheetField()
                }
                result.onFailure { e -> showError(e) }
            }
            "PRI" -> {
                val result = bond.solve(BondVariable.PRICE)
                result.onSuccess {
                    try { bondAccruedInterest = bond.accruedInterest() } catch (_: Exception) {}
                    showWorksheetField()
                }
                result.onFailure { e -> showError(e) }
            }
            "AI" -> {
                try {
                    bondAccruedInterest = bond.accruedInterest()
                    showWorksheetField()
                } catch (e: Exception) {
                    showError(e)
                }
            }
            else -> { /* cannot compute this field */ }
        }
    }

    private fun computePercentChange() {
        val fields = getWorksheetFields()
        val field = fields[worksheetFieldIndex]
        try {
            when (field.label) {
                "%CH" -> {
                    // %CH = ((NEW - OLD) / OLD) * 100  when #PD = 1
                    // For compound: %CH requires solving NEW = OLD * (1 + %CH/100)^#PD
                    if (pctOld == 0.0) {
                        showError(CalcException(CalculatorError.DIVIDE_BY_ZERO))
                        return
                    }
                    if (pctPd == 1.0) {
                        pctCh = (pctNew - pctOld) / pctOld * 100.0
                    } else {
                        // %CH = ((NEW/OLD)^(1/#PD) - 1) * 100
                        val ratio = pctNew / pctOld
                        if (ratio <= 0.0) {
                            showError(CalcException(CalculatorError.DOMAIN_ERROR))
                            return
                        }
                        pctCh = (Math.pow(ratio, 1.0 / pctPd) - 1.0) * 100.0
                    }
                    lastAnswer = pctCh
                    showWorksheetField()
                }
                "NEW" -> {
                    // NEW = OLD * (1 + %CH/100)^#PD
                    pctNew = pctOld * Math.pow(1.0 + pctCh / 100.0, pctPd)
                    lastAnswer = pctNew
                    showWorksheetField()
                }
                "OLD" -> {
                    // OLD = NEW / (1 + %CH/100)^#PD
                    val factor = Math.pow(1.0 + pctCh / 100.0, pctPd)
                    if (factor == 0.0) {
                        showError(CalcException(CalculatorError.DIVIDE_BY_ZERO))
                        return
                    }
                    pctOld = pctNew / factor
                    lastAnswer = pctOld
                    showWorksheetField()
                }
                "#PD" -> {
                    // #PD = ln(NEW/OLD) / ln(1 + %CH/100)
                    if (pctOld == 0.0 || pctCh == -100.0) {
                        showError(CalcException(CalculatorError.DIVIDE_BY_ZERO))
                        return
                    }
                    val ratio = pctNew / pctOld
                    val base = 1.0 + pctCh / 100.0
                    if (ratio <= 0.0 || base <= 0.0) {
                        showError(CalcException(CalculatorError.DOMAIN_ERROR))
                        return
                    }
                    pctPd = Math.log(ratio) / Math.log(base)
                    lastAnswer = pctPd
                    showWorksheetField()
                }
            }
        } catch (e: Exception) {
            showError(e)
        }
    }

    // ======================================================================
    // Date <-> numeric helpers (MM.DDYYYY format for BA II Plus)
    // ======================================================================

    private fun dateToNumeric(date: CalcDate): Double {
        // BA II Plus date format: M.DDYY or MM.DDYYYY
        // We use: MM.DDYYYY
        return date.month + date.day / 100.0 + date.year / 1000000.0
    }

    private fun numericToDate(value: Double): CalcDate {
        // Parse MM.DDYYYY format
        val month = value.toInt()
        val remainder = (value - month) * 100.0
        val day = remainder.toInt()
        val yearPart = ((remainder - day) * 10000.0 + 0.5).toInt()
        return CalcDate(
            month = month.coerceIn(1, 12),
            day = day.coerceIn(1, 31),
            year = if (yearPart < 100) yearPart + 2000 else yearPart
        )
    }

    // ======================================================================
    // Error display
    // ======================================================================

    private fun showError(throwable: Throwable) {
        state = CalcState.ERROR_STATE
        val errorMsg = when {
            throwable is CalcException -> when (throwable.error) {
                CalculatorError.DOMAIN_ERROR -> "Error 1"
                CalculatorError.OVERFLOW -> "Error 2"
                CalculatorError.DIVIDE_BY_ZERO -> "Error 3"
                CalculatorError.NO_SOLUTION -> "Error 4"
                CalculatorError.ITERATION_FAIL -> "Error 5"
            }
            else -> "Error"
        }
        display.line1 = errorMsg
        display.line2 = ""
        inputBuffer = ""
        hasDecimal = false
        pendingCpt = false
        display.computeIndicator = false
        notifyDisplay()
    }

    // ======================================================================
    // Helpers
    // ======================================================================

    private fun getCurrentNumericValue(): Double {
        return if (inputBuffer.isNotEmpty()) {
            parseInput(inputBuffer)
        } else {
            lastDisplayValue
        }
    }

    private fun parseInput(s: String): Double {
        return s.toDoubleOrNull() ?: 0.0
    }

    private fun keyToDigit(key: Key): Int? = when (key) {
        Key.ZERO -> 0
        Key.ONE -> 1
        Key.TWO -> 2
        Key.THREE -> 3
        Key.FOUR -> 4
        Key.FIVE -> 5
        Key.SIX -> 6
        Key.SEVEN -> 7
        Key.EIGHT -> 8
        Key.NINE -> 9
        else -> null
    }

    private fun notifyDisplay() {
        display.bgnMode = tvm.state.bgn
        display.invActive = pendingInv
        display.hypActive = pendingHyp
        display.radMode = angleInRadians
        onDisplayChanged?.invoke()
    }

    // ======================================================================
    // Number formatting
    // ======================================================================

    /**
     * Format a numeric value for display according to the current decimal
     * places setting.
     *
     * Rules:
     * - If decimalPlaces >= 0: fixed decimal with that many places, up to 10
     *   digits total.
     * - If decimalPlaces == -1 (FLOAT): show up to 10 significant digits,
     *   trim trailing zeros.
     * - Use scientific notation if |value| >= 1e10 or (|value| < 1e-9 and
     *   value != 0).
     */
    fun formatNumber(value: Double): String {
        // Handle special cases
        if (value.isNaN()) return "Error"
        if (value.isInfinite()) return "Error"

        // Check if scientific notation is needed
        val absVal = abs(value)
        val needsSci = absVal != 0.0 && (absVal >= 1e10 || absVal < 1e-9)

        if (needsSci) {
            return formatScientific(value)
        }

        return if (decimalPlaces < 0) {
            // FLOAT mode: up to 10 significant digits, trim trailing zeros
            formatFloat(value)
        } else {
            // FIX mode: fixed number of decimal places
            formatFixed(value, decimalPlaces)
        }
    }

    private fun formatFixed(value: Double, places: Int): String {
        val formatted = String.format("%.${places}f", value)
        // Truncate to fit 10-character display if needed
        return truncateToDisplay(formatted)
    }

    private fun formatFloat(value: Double): String {
        if (value == 0.0) return "0"

        // Format with up to 10 significant digits
        val formatted = String.format("%.10G", value)

        // Clean up: the %G format may produce scientific notation for
        // certain values; if so, return as-is
        if (formatted.contains('E') || formatted.contains('e')) {
            return formatted
        }

        // Trim trailing zeros after decimal point
        var result = formatted
        if (result.contains('.')) {
            result = result.trimEnd('0').trimEnd('.')
        }

        return truncateToDisplay(result)
    }

    private fun formatScientific(value: Double): String {
        // BA II Plus scientific notation: up to 6-digit mantissa + exponent
        // Format: [-]d.ddddd E[-]dd
        val formatted = String.format("%.6E", value)
        // Simplify exponent: remove leading zeros, unnecessary plus sign
        val parts = formatted.split("E", "e")
        if (parts.size == 2) {
            val mantissa = parts[0].trimEnd('0').trimEnd('.')
            val exp = parts[1].toIntOrNull() ?: 0
            return if (mantissa.contains('.')) {
                "${mantissa}E$exp"
            } else {
                "${mantissa}.E$exp"
            }
        }
        return formatted
    }

    private fun truncateToDisplay(s: String): String {
        // The BA II Plus has a 10-digit display
        // The minus sign and decimal point don't count toward the 10 digits
        // But we need the whole string to fit reasonably
        if (s.length <= 14) return s

        // If the string is too long, we need to round more aggressively
        // This shouldn't normally happen with proper formatting
        return s.substring(0, 14)
    }
}
