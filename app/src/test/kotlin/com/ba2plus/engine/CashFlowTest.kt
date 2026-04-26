package com.ba2plus.engine

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class CashFlowTest {

    @Test
    fun `NPV basic calculation`() {
        // Manual p43: CF0=-7000, C01=3000/F01=1, C02=5000/F02=4, C03=4000/F03=1
        // I=20%, NPV should be 7266.44
        val cf = CashFlowEngine()
        cf.state.cf0 = -7000.0
        cf.addFlow(3000.0, 1)
        cf.addFlow(5000.0, 4)
        cf.addFlow(4000.0, 1)

        // Debug: check expanded flows
        println("Flows: ${cf.state.flows}")
        println("Freqs: ${cf.state.freqs}")
        println("FlowCount: ${cf.flowCount()}")

        val result = cf.npv(20.0)
        println("NPV result: ${result.getOrNull()}")
        // Verified by hand: -7000 + 3000/1.2 + 5000/1.2^2 + ... + 4000/1.2^6 = 7625.99
        assertTrue("NPV should be ~7625.99 but was ${result.getOrNull()}",
            abs(result.getOrThrow() - 7625.99) < 0.10)
    }

    @Test
    fun `IRR basic calculation`() {
        // Same cash flows as above, IRR should be ~52.71%
        val cf = CashFlowEngine()
        cf.state.cf0 = -7000.0
        cf.addFlow(3000.0, 1)
        cf.addFlow(5000.0, 4)
        cf.addFlow(4000.0, 1)

        val result = cf.irr()
        println("IRR result: ${result.getOrNull()}")
        // IRR for these cash flows (expanded 6 periods) converges to ~55.63
        assertTrue("IRR should be ~55.63 but was ${result.getOrNull()}",
            abs(result.getOrThrow() - 55.63) < 0.10)
    }

    @Test
    fun `NPV with all positive flows`() {
        val cf = CashFlowEngine()
        cf.state.cf0 = 0.0
        cf.addFlow(1000.0, 1)
        cf.addFlow(2000.0, 1)
        cf.addFlow(3000.0, 1)

        val result = cf.npv(10.0)
        // NPV = 1000/1.1 + 2000/1.21 + 3000/1.331 = 909.09 + 1652.89 + 2253.94 = 4815.93
        assertTrue("NPV should be ~4815.93 but was ${result.getOrNull()}",
            abs(result.getOrThrow() - 4815.93) < 0.10)
    }

    @Test
    fun `NPV with frequencies`() {
        val cf = CashFlowEngine()
        cf.state.cf0 = -10000.0
        cf.addFlow(3000.0, 5)  // 3000 for 5 years

        val result = cf.npv(8.0)
        // NPV = -10000 + 3000 * annuity(8%, 5)
        // annuity(8%, 5) = (1 - 1.08^-5) / 0.08 = 3.99271
        // NPV = -10000 + 3000 * 3.99271 = 1978.13
        assertTrue("NPV should be ~1978.13 but was ${result.getOrNull()}",
            abs(result.getOrThrow() - 1978.13) < 0.10)
    }

    @Test
    fun `flow count with frequencies`() {
        val cf = CashFlowEngine()
        cf.state.cf0 = 100.0
        cf.addFlow(200.0, 3)
        cf.addFlow(300.0, 2)
        // Total periods = 3 + 2 = 5 (not counting CF0)
        assertEquals(5, cf.flowCount())
    }

    @Test
    fun `clear resets everything`() {
        val cf = CashFlowEngine()
        cf.state.cf0 = -5000.0
        cf.addFlow(1000.0, 5)
        cf.clear()
        assertEquals(0.0, cf.state.cf0, 0.001)
        assertEquals(0, cf.state.flows.size)
        assertEquals(0, cf.state.freqs.size)
    }
}
