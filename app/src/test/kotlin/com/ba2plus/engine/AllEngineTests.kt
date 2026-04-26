package com.ba2plus.engine

import com.ba2plus.state.CalculatorState
import com.ba2plus.state.Key
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class AllEngineTests {

    // ======================================================================
    // Helpers
    // ======================================================================

    private fun assertClose(expected: Double, actual: Double, tolerance: Double = 0.02) {
        assertTrue(
            "Expected $expected but got $actual (diff=${abs(expected - actual)}, tol=$tolerance)",
            abs(expected - actual) < tolerance
        )
    }

    private fun typeNumber(calc: CalculatorState, number: String) {
        for (ch in number) {
            when (ch) {
                '0' -> calc.onKey(Key.ZERO)
                '1' -> calc.onKey(Key.ONE)
                '2' -> calc.onKey(Key.TWO)
                '3' -> calc.onKey(Key.THREE)
                '4' -> calc.onKey(Key.FOUR)
                '5' -> calc.onKey(Key.FIVE)
                '6' -> calc.onKey(Key.SIX)
                '7' -> calc.onKey(Key.SEVEN)
                '8' -> calc.onKey(Key.EIGHT)
                '9' -> calc.onKey(Key.NINE)
                '.' -> calc.onKey(Key.DOT)
            }
        }
    }

    // ======================================================================
    // 1. ArithmeticEngine
    // ======================================================================

    // --- AOS mode: operator precedence ---

    @Test
    fun `AOS mode - 3 + 2 x 4 = 11 (precedence)`() {
        val engine = ArithmeticEngine()
        engine.mode = ArithmeticMode.AOS
        engine.clear()

        engine.pushNumber(3.0)
        engine.pushOperator(BinaryOp.ADD)
        engine.pushNumber(2.0)
        engine.pushOperator(BinaryOp.MUL)
        engine.pushNumber(4.0)
        val result = engine.evaluate().getOrThrow()
        assertClose(11.0, result)
    }

    @Test
    fun `AOS mode - (3 + 5) x 2 = 16 (parens)`() {
        val engine = ArithmeticEngine()
        engine.mode = ArithmeticMode.AOS
        engine.clear()

        engine.openParen()
        engine.pushNumber(3.0)
        engine.pushOperator(BinaryOp.ADD)
        engine.pushNumber(5.0)
        engine.closeParen()
        engine.pushOperator(BinaryOp.MUL)
        engine.pushNumber(2.0)
        val result = engine.evaluate().getOrThrow()
        assertClose(16.0, result)
    }

    // --- CHAIN mode: left to right ---

    @Test
    fun `CHAIN mode - 3 + 2 x 4 = 20 (left to right)`() {
        val engine = ArithmeticEngine()
        engine.mode = ArithmeticMode.CHAIN
        engine.clear()

        engine.pushNumber(3.0)
        engine.pushOperator(BinaryOp.ADD)
        engine.pushNumber(2.0)
        engine.pushOperator(BinaryOp.MUL)
        engine.pushNumber(4.0)
        val result = engine.evaluate().getOrThrow()
        assertClose(20.0, result)
    }

    // --- Unary operations ---

    @Test
    fun `sqrt(16) = 4`() {
        val result = ArithmeticEngine.sqrt(16.0).getOrThrow()
        assertClose(4.0, result)
    }

    @Test
    fun `square(5) = 25`() {
        val result = ArithmeticEngine.square(5.0).getOrThrow()
        assertClose(25.0, result)
    }

    @Test
    fun `reciprocal(4) = 0_25`() {
        val result = ArithmeticEngine.reciprocal(4.0).getOrThrow()
        assertClose(0.25, result)
    }

    @Test
    fun `ln(e) = 1`() {
        val result = ArithmeticEngine.ln(Math.E).getOrThrow()
        assertClose(1.0, result)
    }

    @Test
    fun `exp(0) = 1`() {
        val result = ArithmeticEngine.exp(0.0).getOrThrow()
        assertClose(1.0, result)
    }

    // --- Trig (degrees) ---

    @Test
    fun `sin(30 degrees) = 0_5`() {
        val result = ArithmeticEngine.sin(30.0, radians = false).getOrThrow()
        assertClose(0.5, result)
    }

    @Test
    fun `cos(60 degrees) = 0_5`() {
        val result = ArithmeticEngine.cos(60.0, radians = false).getOrThrow()
        assertClose(0.5, result)
    }

    @Test
    fun `tan(45 degrees) = 1`() {
        val result = ArithmeticEngine.tan(45.0, radians = false).getOrThrow()
        assertClose(1.0, result)
    }

    @Test
    fun `asin(0_5) = 30 degrees`() {
        val result = ArithmeticEngine.asin(0.5, radians = false).getOrThrow()
        assertClose(30.0, result)
    }

    @Test
    fun `acos(0_5) = 60 degrees`() {
        val result = ArithmeticEngine.acos(0.5, radians = false).getOrThrow()
        assertClose(60.0, result)
    }

    // --- Trig (radians) ---

    @Test
    fun `sin(pi div 6 radians) approx 0_5`() {
        val result = ArithmeticEngine.sin(Math.PI / 6.0, radians = true).getOrThrow()
        assertClose(0.5, result)
    }

    // --- Hyperbolic ---

    @Test
    fun `sinh(0) = 0`() {
        val result = ArithmeticEngine.sinh(0.0).getOrThrow()
        assertClose(0.0, result)
    }

    @Test
    fun `cosh(0) = 1`() {
        val result = ArithmeticEngine.cosh(0.0).getOrThrow()
        assertClose(1.0, result)
    }

    @Test
    fun `tanh(0) = 0`() {
        val result = ArithmeticEngine.tanh(0.0).getOrThrow()
        assertClose(0.0, result)
    }

    // --- Factorial ---

    @Test
    fun `0! = 1`() {
        val result = ArithmeticEngine.factorial(0.0).getOrThrow()
        assertClose(1.0, result)
    }

    @Test
    fun `5! = 120`() {
        val result = ArithmeticEngine.factorial(5.0).getOrThrow()
        assertClose(120.0, result)
    }

    @Test
    fun `10! = 3628800`() {
        val result = ArithmeticEngine.factorial(10.0).getOrThrow()
        assertClose(3628800.0, result)
    }

    // --- nCr ---

    @Test
    fun `nCr(52, 5) = 2598960`() {
        val result = ArithmeticEngine.nCr(52.0, 5.0).getOrThrow()
        assertClose(2598960.0, result, 1.0)
    }

    @Test
    fun `nCr(8, 3) = 56`() {
        val result = ArithmeticEngine.nCr(8.0, 3.0).getOrThrow()
        assertClose(56.0, result)
    }

    // --- nPr ---

    @Test
    fun `nPr(8, 3) = 336`() {
        val result = ArithmeticEngine.nPr(8.0, 3.0).getOrThrow()
        assertClose(336.0, result)
    }

    // --- Errors ---

    @Test
    fun `sqrt(-1) fails with DOMAIN_ERROR`() {
        val result = ArithmeticEngine.sqrt(-1.0)
        assertTrue(result.isFailure)
        val ex = result.exceptionOrNull() as CalcException
        assertEquals(CalculatorError.DOMAIN_ERROR, ex.error)
    }

    @Test
    fun `ln(0) fails with DOMAIN_ERROR`() {
        val result = ArithmeticEngine.ln(0.0)
        assertTrue(result.isFailure)
        val ex = result.exceptionOrNull() as CalcException
        assertEquals(CalculatorError.DOMAIN_ERROR, ex.error)
    }

    @Test
    fun `reciprocal(0) fails with DIVIDE_BY_ZERO`() {
        val result = ArithmeticEngine.reciprocal(0.0)
        assertTrue(result.isFailure)
        val ex = result.exceptionOrNull() as CalcException
        assertEquals(CalculatorError.DIVIDE_BY_ZERO, ex.error)
    }

    @Test
    fun `factorial(70) fails with OVERFLOW`() {
        val result = ArithmeticEngine.factorial(70.0)
        assertTrue(result.isFailure)
        val ex = result.exceptionOrNull() as CalcException
        assertEquals(CalculatorError.OVERFLOW, ex.error)
    }

    // ======================================================================
    // 2. TVMEngine
    // ======================================================================

    @Test
    fun `TVM solve N - 30yr mortgage`() {
        // Given I/Y=5.5, PV=75000, PMT=-425.84, FV=0 -> N ~ 360
        val tvm = TVMEngine()
        tvm.state.py = 12.0
        tvm.state.cy = 12.0
        tvm.state.iy = 5.5
        tvm.state.pv = 75000.0
        tvm.state.pmt = -425.84
        tvm.state.fv = 0.0
        val result = tvm.solve(TVMVariable.N).getOrThrow()
        assertClose(360.0, result, 0.5)
    }

    @Test
    fun `TVM zero interest - solve IY`() {
        // N=10, PV=-1000, PMT=100, FV=0 -> I/Y=0
        // TVM equation: PV + PMT*N + FV = -1000 + 100*10 + 0 = 0
        val tvm = TVMEngine()
        tvm.state.py = 1.0
        tvm.state.cy = 1.0
        tvm.state.n = 10.0
        tvm.state.pv = -1000.0
        tvm.state.pmt = 100.0
        tvm.state.fv = 0.0
        val result = tvm.solve(TVMVariable.IY).getOrThrow()
        assertClose(0.0, result)
    }

    // ======================================================================
    // 3. AmortizationEngine
    // ======================================================================

    @Test
    fun `Amortization - basic loan schedule P1=1, P2=12`() {
        // PV=120000, PMT=-729.13 (approx for 6.125%, 30yr monthly), I/Y=6.125, P/Y=12, C/Y=12, END
        val amort = AmortizationEngine()
        val result = amort.compute(
            p1 = 1,
            p2 = 12,
            pv = 120000.0,
            pmt = -729.13,
            iy = 6.125,
            py = 12.0,
            cy = 12.0,
            bgn = false
        )
        // After 12 payments, balance should be less than the original loan
        assertTrue("BAL should be less than 120000", result.bal < 120000.0)
        assertTrue("BAL should be positive", result.bal > 0.0)
        // Total principal paid (prn) should be negative (paid toward principal)
        assertTrue("PRN should be negative", result.prn < 0.0)
        // Total interest paid should be negative (paid out)
        assertTrue("INT should be negative", result.int < 0.0)
        // PRN + INT should roughly equal total payments
        val totalPayments = -729.13 * 12
        assertClose(totalPayments, result.prn + result.int, 1.0)
    }

    // ======================================================================
    // 4. DepreciationEngine
    // ======================================================================

    @Test
    fun `SL depreciation - cost=10000, salvage=1000, life=5, year=1`() {
        // DEP = (10000 - 1000) / 5 = 1800
        val engine = DepreciationEngine()
        val result = engine.compute(
            method = DepMethod.SL,
            cost = 10000.0,
            salvage = 1000.0,
            life = 5.0,
            year = 1
        ).getOrThrow()
        assertClose(1800.0, result.dep)
        assertClose(8200.0, result.rbv)
        assertClose(7200.0, result.rdv)
    }

    @Test
    fun `SYD depreciation - year 1`() {
        // cost=10000, salvage=1000, life=5, year=1
        // sumOfYears = 5*6/2 = 15
        // DEP = 9000 * 5/15 = 3000
        val engine = DepreciationEngine()
        val result = engine.compute(
            method = DepMethod.SYD,
            cost = 10000.0,
            salvage = 1000.0,
            life = 5.0,
            year = 1
        ).getOrThrow()
        assertClose(3000.0, result.dep)
    }

    @Test
    fun `SYD depreciation - year 2`() {
        // cost=10000, salvage=1000, life=5, year=2
        // DEP = 9000 * 4/15 = 2400
        val engine = DepreciationEngine()
        val result = engine.compute(
            method = DepMethod.SYD,
            cost = 10000.0,
            salvage = 1000.0,
            life = 5.0,
            year = 2
        ).getOrThrow()
        assertClose(2400.0, result.dep)
    }

    // ======================================================================
    // 5. ProfitMarginEngine
    // ======================================================================

    @Test
    fun `ProfitMargin - solve MAR from CST=100, SEL=125`() {
        // MAR = (125 - 100) / 125 * 100 = 20%
        val engine = ProfitMarginEngine()
        engine.cst = 100.0
        engine.sel = 125.0
        val result = engine.solve(ProfitVariable.MAR).getOrThrow()
        assertClose(20.0, result)
    }

    @Test
    fun `ProfitMargin - solve CST from SEL=125, MAR=20`() {
        // CST = 125 * (1 - 0.20) = 100
        val engine = ProfitMarginEngine()
        engine.sel = 125.0
        engine.mar = 20.0
        val result = engine.solve(ProfitVariable.CST).getOrThrow()
        assertClose(100.0, result)
    }

    // ======================================================================
    // 6. BreakevenEngine
    // ======================================================================

    @Test
    fun `Breakeven - solve Q with FC=3000, VC=15, P=20, PFT=0`() {
        // Q = (3000 + 0) / (20 - 15) = 600
        val engine = BreakevenEngine()
        engine.fc = 3000.0
        engine.vc = 15.0
        engine.p = 20.0
        engine.pft = 0.0
        val result = engine.solve(BreakevenVariable.Q).getOrThrow()
        assertClose(600.0, result)
    }

    // ======================================================================
    // 7. InterestConvEngine
    // ======================================================================

    @Test
    fun `IConv - NOM=15, CY=4, solve EFF`() {
        // EFF = ((1 + 0.15/4)^4 - 1) * 100 ~ 15.8650...
        val engine = InterestConvEngine()
        engine.nom = 15.0
        engine.cy = 4.0
        val result = engine.solve(IConvVariable.EFF).getOrThrow()
        assertClose(15.87, result, 0.02)
    }

    // ======================================================================
    // 8. StatsEngine
    // ======================================================================

    @Test
    fun `Stats 1-var - data 10, 20, 30`() {
        val engine = StatsEngine()
        engine.mode = StatMode.ONE_VAR
        engine.addPoint(10.0)
        engine.addPoint(20.0)
        engine.addPoint(30.0)
        val result = engine.compute().getOrThrow()
        assertEquals(3, result.n)
        assertClose(20.0, result.meanX)
        assertClose(10.0, result.sampleStdX)
    }

    @Test
    fun `Stats LIN regression - perfect linear y=2x`() {
        // x=[1,2,3,4,5], y=[2,4,6,8,10]: a=0, b=2, r=1
        val engine = StatsEngine()
        engine.mode = StatMode.LIN
        engine.addPoint(1.0, 2.0)
        engine.addPoint(2.0, 4.0)
        engine.addPoint(3.0, 6.0)
        engine.addPoint(4.0, 8.0)
        engine.addPoint(5.0, 10.0)
        val result = engine.compute().getOrThrow()
        assertClose(0.0, result.a)
        assertClose(2.0, result.b)
        assertClose(1.0, result.r)
    }

    // ======================================================================
    // 9. DateEngine
    // ======================================================================

    @Test
    fun `Date - days between 9 div 4 div 2003 and 11 div 1 div 2003 ACT = 58`() {
        // Manual p66: September 4, 2003 to November 1, 2003 = 58 days (ACTUAL)
        val engine = DateEngine()
        val d1 = CalcDate(month = 9, day = 4, year = 2003)
        val d2 = CalcDate(month = 11, day = 1, year = 2003)
        val days = engine.daysBetween(d1, d2, DayCountBasis.ACTUAL)
        assertEquals(58, days)
    }

    @Test
    fun `Date - isValid returns true for valid date`() {
        val engine = DateEngine()
        assertTrue(engine.isValid(CalcDate(1, 15, 2000)))
        assertTrue(engine.isValid(CalcDate(2, 29, 2000)))  // 2000 is leap year
        assertTrue(engine.isValid(CalcDate(12, 31, 2099)))
    }

    @Test
    fun `Date - isValid returns false for month 13`() {
        val engine = DateEngine()
        assertFalse(engine.isValid(CalcDate(13, 1, 2000)))
    }

    @Test
    fun `Date - isValid returns false for Feb 29 on non-leap year`() {
        val engine = DateEngine()
        assertFalse(engine.isValid(CalcDate(2, 29, 2001)))
    }

    // ======================================================================
    // 10. State machine integration tests
    // ======================================================================

    @Test
    fun `State - arithmetic 6 + 4 = displays 10_00`() {
        val calc = CalculatorState()
        typeNumber(calc, "6")
        calc.onKey(Key.PLUS)
        typeNumber(calc, "4")
        calc.onKey(Key.EQUALS)
        assertEquals("10.00", calc.display.line1)
    }

    @Test
    fun `State - memory STO 5 and RCL 5`() {
        val calc = CalculatorState()

        // Type 42, STO 5
        typeNumber(calc, "42")
        calc.onKey(Key.STO)
        calc.onKey(Key.FIVE)

        // Clear entry
        calc.onKey(Key.CE_C)

        // RCL 5
        calc.onKey(Key.RCL)
        calc.onKey(Key.FIVE)

        assertEquals("42.00", calc.display.line1)
    }

    @Test
    fun `State - 2nd indicator shows then clears`() {
        val calc = CalculatorState()

        // Press 2nd: indicator should show
        calc.onKey(Key.SECOND)
        assertTrue("2nd indicator should be active", calc.display.secondActive)

        // Press any non-2nd key: indicator should clear
        calc.onKey(Key.FV)  // 2nd+FV = CLR TVM
        assertFalse("2nd indicator should be cleared after use", calc.display.secondActive)
    }

    @Test
    fun `State - CE_C once clears entry, twice clears all`() {
        val calc = CalculatorState()

        // Set up a pending operation: 5 +
        typeNumber(calc, "5")
        calc.onKey(Key.PLUS)

        // Type a new number
        typeNumber(calc, "3")

        // First CE/C: clears entry (the 3), display shows 0.00
        calc.onKey(Key.CE_C)
        assertEquals("0.00", calc.display.line1)

        // Second CE/C: clears all (arithmetic engine reset)
        calc.onKey(Key.CE_C)
        assertEquals("0.00", calc.display.line1)

        // Now type a new expression; the pending + 5 should be gone
        typeNumber(calc, "7")
        calc.onKey(Key.EQUALS)
        // If arithmetic was fully cleared, evaluating just 7 should give 7
        assertEquals("7.00", calc.display.line1)
    }
}
