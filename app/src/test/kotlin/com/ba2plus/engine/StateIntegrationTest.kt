package com.ba2plus.engine

import com.ba2plus.state.CalculatorState
import com.ba2plus.state.Key
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class StateIntegrationTest {

    private fun pressKeys(state: CalculatorState, vararg keys: Key) {
        for (key in keys) {
            state.onKey(key)
        }
    }

    private fun typeNumber(state: CalculatorState, number: String) {
        for (ch in number) {
            when (ch) {
                '0' -> state.onKey(Key.ZERO)
                '1' -> state.onKey(Key.ONE)
                '2' -> state.onKey(Key.TWO)
                '3' -> state.onKey(Key.THREE)
                '4' -> state.onKey(Key.FOUR)
                '5' -> state.onKey(Key.FIVE)
                '6' -> state.onKey(Key.SIX)
                '7' -> state.onKey(Key.SEVEN)
                '8' -> state.onKey(Key.EIGHT)
                '9' -> state.onKey(Key.NINE)
                '.' -> state.onKey(Key.DOT)
            }
        }
    }

    @Test
    fun `basic arithmetic 6 + 4`() {
        val calc = CalculatorState()
        typeNumber(calc, "6")
        calc.onKey(Key.PLUS)
        typeNumber(calc, "4")
        calc.onKey(Key.EQUALS)
        assertEquals("10.00", calc.display.line1)
    }

    @Test
    fun `TVM - manual example compute IY`() {
        // Manual p23: Set P/Y=12, N=360, PV=75000, PMT=-425.84, CPT I/Y -> 5.50
        val calc = CalculatorState()

        // Set P/Y to 12 (enter P/Y worksheet)
        calc.onKey(Key.SECOND)
        calc.onKey(Key.IY)  // 2nd I/Y = P/Y worksheet
        typeNumber(calc, "12")
        calc.onKey(Key.ENTER)
        println("After P/Y: line1='${calc.display.line1}' line2='${calc.display.line2}'")

        // QUIT back to standard mode
        calc.onKey(Key.SECOND)
        calc.onKey(Key.CPT)  // 2nd CPT = QUIT
        println("After QUIT: line1='${calc.display.line1}' line2='${calc.display.line2}'")
        println("P/Y=${calc.tvm.state.py} C/Y=${calc.tvm.state.cy}")

        // Enter N using xP/Y: 30 * 12 = 360
        typeNumber(calc, "30")
        calc.onKey(Key.SECOND)
        calc.onKey(Key.N)  // 2nd N = xP/Y
        println("After xP/Y: line1='${calc.display.line1}' line2='${calc.display.line2}'")

        // Store to N
        calc.onKey(Key.N)
        println("After N store: line1='${calc.display.line1}' line2='${calc.display.line2}' N=${calc.tvm.state.n}")

        // Enter PV
        typeNumber(calc, "75000")
        calc.onKey(Key.PV)
        println("After PV: line1='${calc.display.line1}' line2='${calc.display.line2}' PV=${calc.tvm.state.pv}")

        // Enter PMT (negative)
        typeNumber(calc, "425.84")
        calc.onKey(Key.PLUSMINUS)
        calc.onKey(Key.PMT)
        println("After PMT: line1='${calc.display.line1}' line2='${calc.display.line2}' PMT=${calc.tvm.state.pmt}")

        // Compute I/Y
        calc.onKey(Key.CPT)
        calc.onKey(Key.IY)
        println("After CPT I/Y: line1='${calc.display.line1}' line2='${calc.display.line2}' I/Y=${calc.tvm.state.iy}")

        // Check result
        assertTrue("I/Y should be ~5.50 but was ${calc.tvm.state.iy}",
            abs(calc.tvm.state.iy - 5.50) < 0.02)
    }

    @Test
    fun `TVM - simple store and compute PMT`() {
        // Directly set values and compute: N=360, IY=5.5, PV=75000, FV=0, PMT=?
        val calc = CalculatorState()
        // P/Y defaults to 12

        // Type 360, press N
        typeNumber(calc, "360")
        calc.onKey(Key.N)
        println("N=${calc.tvm.state.n}")
        assertEquals(360.0, calc.tvm.state.n, 0.01)

        // Type 5.5, press I/Y
        typeNumber(calc, "5.5")
        calc.onKey(Key.IY)
        println("I/Y=${calc.tvm.state.iy}")
        assertEquals(5.5, calc.tvm.state.iy, 0.01)

        // Type 75000, press PV
        typeNumber(calc, "75000")
        calc.onKey(Key.PV)
        println("PV=${calc.tvm.state.pv}")
        assertEquals(75000.0, calc.tvm.state.pv, 0.01)

        // CPT PMT
        calc.onKey(Key.CPT)
        calc.onKey(Key.PMT)
        println("PMT=${calc.tvm.state.pmt} display='${calc.display.line1}'")
        assertTrue("PMT should be ~-425.84 but was ${calc.tvm.state.pmt}",
            abs(calc.tvm.state.pmt - (-425.84)) < 0.02)
    }

    @Test
    fun `TVM - store negative value with plusminus`() {
        val calc = CalculatorState()

        typeNumber(calc, "5000")
        calc.onKey(Key.PLUSMINUS)
        calc.onKey(Key.PV)
        println("PV=${calc.tvm.state.pv}")
        assertEquals(-5000.0, calc.tvm.state.pv, 0.01)
    }

    @Test
    fun `TVM - xPY multiplier`() {
        val calc = CalculatorState()
        // P/Y defaults to 12, so 30 * 12 = 360

        typeNumber(calc, "30")
        calc.onKey(Key.SECOND)
        calc.onKey(Key.N)  // 2nd N = xP/Y  -> 30 * 12 = 360
        println("After xP/Y: display='${calc.display.line1}'")

        // Now store this result to N
        calc.onKey(Key.N)
        println("N=${calc.tvm.state.n}")
        assertEquals(360.0, calc.tvm.state.n, 0.01)
    }
}
