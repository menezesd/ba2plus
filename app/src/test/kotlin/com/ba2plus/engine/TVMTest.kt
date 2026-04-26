package com.ba2plus.engine

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class TVMTest {

    private fun assertClose(expected: Double, actual: Double, tolerance: Double = 0.02) {
        assertTrue(
            "Expected $expected but got $actual (diff=${abs(expected - actual)})",
            abs(expected - actual) < tolerance
        )
    }

    @Test
    fun `solve IY - basic loan interest`() {
        // Manual p23: 30yr mortgage, $75,000, PMT=$425.84
        val tvm = TVMEngine()
        tvm.state.py = 12.0
        tvm.state.cy = 12.0
        tvm.state.n = 360.0
        tvm.state.pv = 75000.0
        tvm.state.pmt = -425.84
        tvm.state.fv = 0.0
        val result = tvm.solve(TVMVariable.IY)
        assertClose(5.50, result.getOrThrow())
    }

    @Test
    fun `solve FV - savings`() {
        // Manual p24: 20yr, 0.5% annual, PV=-5000
        val tvm = TVMEngine()
        tvm.state.py = 1.0
        tvm.state.cy = 1.0
        tvm.state.n = 20.0
        tvm.state.iy = 0.5
        tvm.state.pv = -5000.0
        tvm.state.pmt = 0.0
        tvm.state.fv = 0.0
        val result = tvm.solve(TVMVariable.FV)
        assertClose(5524.48, result.getOrThrow())
    }

    @Test
    fun `solve PMT - monthly payment`() {
        // Manual p24: $75,000, 5.5%, 30yr monthly
        val tvm = TVMEngine()
        tvm.state.py = 12.0
        tvm.state.cy = 12.0
        tvm.state.n = 360.0
        tvm.state.iy = 5.5
        tvm.state.pv = 75000.0
        tvm.state.pmt = 0.0
        tvm.state.fv = 0.0
        val result = tvm.solve(TVMVariable.PMT)
        assertClose(-425.84, result.getOrThrow())
    }

    @Test
    fun `solve PMT - small loan`() {
        // Manual p31: $525, 20% APR, 2yr monthly
        val tvm = TVMEngine()
        tvm.state.py = 12.0
        tvm.state.cy = 12.0
        tvm.state.n = 24.0
        tvm.state.iy = 20.0
        tvm.state.pv = 525.0
        tvm.state.pmt = 0.0
        tvm.state.fv = 0.0
        val result = tvm.solve(TVMVariable.PMT)
        assertClose(-26.72, result.getOrThrow())
    }

    @Test
    fun `solve PV - present value`() {
        // Manual p25: FV=10000, N=20, IY=0.5
        val tvm = TVMEngine()
        tvm.state.py = 1.0
        tvm.state.cy = 1.0
        tvm.state.n = 20.0
        tvm.state.iy = 0.5
        tvm.state.pv = 0.0
        tvm.state.pmt = 0.0
        tvm.state.fv = 10000.0
        val result = tvm.solve(TVMVariable.PV)
        assertClose(-9050.63, result.getOrThrow())
    }

    @Test
    fun `solve FV - BGN mode savings`() {
        // Manual p32: BGN, $200/mo, 7.5%, 20yr, monthly, solve FV
        val tvm = TVMEngine()
        tvm.state.py = 12.0
        tvm.state.cy = 12.0
        tvm.state.n = 240.0
        tvm.state.iy = 7.5
        tvm.state.pv = 0.0
        tvm.state.pmt = -200.0
        tvm.state.fv = 0.0
        tvm.state.bgn = true
        val result = tvm.solve(TVMVariable.FV)
        assertClose(111438.31, result.getOrThrow(), 0.10)
    }

    @Test
    fun `solve PMT - quarterly`() {
        // Manual p24: quarterly payments, $75,000, 5.5%, 30yr
        val tvm = TVMEngine()
        tvm.state.py = 4.0
        tvm.state.cy = 4.0
        tvm.state.n = 120.0
        tvm.state.iy = 5.5
        tvm.state.pv = 75000.0
        tvm.state.pmt = 0.0
        tvm.state.fv = 0.0
        val result = tvm.solve(TVMVariable.PMT)
        assertClose(-1279.82, result.getOrThrow())
    }

    @Test
    fun `solve PMT - different CY and PY`() {
        // Manual p33: P/Y=12, C/Y=4, 0.5%, 10yr, FV=25000, BGN
        val tvm = TVMEngine()
        tvm.state.py = 12.0
        tvm.state.cy = 4.0
        tvm.state.n = 120.0
        tvm.state.iy = 0.5
        tvm.state.pv = 0.0
        tvm.state.pmt = 0.0
        tvm.state.fv = 25000.0
        tvm.state.bgn = true
        val result = tvm.solve(TVMVariable.PMT)
        assertClose(-203.13, result.getOrThrow(), 0.10)
    }

    @Test
    fun `default PY is 12`() {
        val tvm = TVMEngine()
        assertEquals(12.0, tvm.state.py, 0.001)
        assertEquals(12.0, tvm.state.cy, 0.001)
    }
}
