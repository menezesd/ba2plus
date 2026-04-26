package com.ba2plus.engine

import kotlin.math.abs
import kotlin.math.pow

data class CashFlowState(
    var cf0: Double = 0.0,
    var flows: MutableList<Double> = mutableListOf(),
    var freqs: MutableList<Int> = mutableListOf()
)

class CashFlowEngine(val state: CashFlowState = CashFlowState()) {

    fun clear() {
        state.cf0 = 0.0
        state.flows.clear()
        state.freqs.clear()
    }

    fun addFlow(amount: Double, freq: Int = 1) {
        state.flows.add(amount)
        state.freqs.add(freq)
    }

    /** Total number of cash flow periods including frequencies. */
    fun flowCount(): Int {
        return state.freqs.sum()
    }

    /**
     * Expand the grouped cash flows into a flat list of per-period cash flows
     * (excluding CF0).
     */
    private fun expandFlows(): List<Double> {
        val expanded = mutableListOf<Double>()
        for (i in state.flows.indices) {
            val freq = state.freqs[i]
            repeat(freq) { expanded.add(state.flows[i]) }
        }
        return expanded
    }

    /**
     * Compute NPV at the given annual rate (as a percentage).
     * NPV = CF0 + sum(CF_t / (1 + r)^t)  where r = rate / 100.
     */
    fun npv(rate: Double): Result<Double> {
        val r = rate / 100.0
        if (r <= -1.0) {
            return Result.failure(CalcException(CalculatorError.DOMAIN_ERROR))
        }
        val expanded = expandFlows()
        var result = state.cf0
        for (t in expanded.indices) {
            val period = t + 1
            result += expanded[t] / (1.0 + r).pow(period)
        }
        if (result.isInfinite()) return Result.failure(CalcException(CalculatorError.OVERFLOW))
        if (result.isNaN()) return Result.failure(CalcException(CalculatorError.DOMAIN_ERROR))
        return Result.success(result)
    }

    /**
     * Compute IRR by solving NPV(r) = 0 for r. Returns the annual rate as a percentage.
     * Uses Newton-Raphson with multiple initial guesses, falling back to bisection.
     * Max 200 iterations per attempt.
     */
    fun irr(): Result<Double> {
        val expanded = expandFlows()
        if (expanded.isEmpty()) {
            return Result.failure(CalcException(CalculatorError.NO_SOLUTION))
        }

        // f(r) = CF0 + sum(CF_t / (1+r)^t)
        // f'(r) = sum(-t * CF_t / (1+r)^(t+1))
        fun f(r: Double): Double {
            if (r <= -1.0) return Double.NaN
            var sum = state.cf0
            for (t in expanded.indices) {
                val period = t + 1
                sum += expanded[t] / (1.0 + r).pow(period)
            }
            return sum
        }

        fun fPrime(r: Double): Double {
            if (r <= -1.0) return Double.NaN
            var sum = 0.0
            for (t in expanded.indices) {
                val period = t + 1
                sum += -period * expanded[t] / (1.0 + r).pow(period + 1)
            }
            return sum
        }

        // Try Newton-Raphson from several initial guesses
        val guesses = doubleArrayOf(0.1, 0.0, -0.5, 0.5, -0.9, 1.0, 5.0, 10.0, -0.99)
        val tolerance = 1e-10

        for (guess in guesses) {
            var r = guess
            var converged = false
            for (iter in 0 until 200) {
                val fVal = f(r)
                if (fVal.isNaN() || fVal.isInfinite()) break
                if (abs(fVal) < tolerance) {
                    converged = true
                    break
                }
                val fDer = fPrime(r)
                if (fDer.isNaN() || fDer.isInfinite() || abs(fDer) < 1e-20) break
                val rNew = r - fVal / fDer
                if (rNew <= -1.0) break
                if (abs(rNew - r) < tolerance) {
                    converged = true
                    r = rNew
                    break
                }
                r = rNew
            }
            if (converged && r > -1.0 && !r.isNaN() && !r.isInfinite()) {
                return Result.success(r * 100.0)
            }
        }

        // Fallback: bisection search
        // Look for a sign change in the range (-0.999, 100)
        val lo = -0.999
        val hi = 100.0
        val fLo = f(lo)
        val fHi = f(hi)
        if (!fLo.isNaN() && !fHi.isNaN() && fLo * fHi < 0) {
            var a = lo
            var b = hi
            for (iter in 0 until 200) {
                val mid = (a + b) / 2.0
                val fMid = f(mid)
                if (fMid.isNaN()) break
                if (abs(fMid) < tolerance) {
                    return Result.success(mid * 100.0)
                }
                val fA = f(a)
                if (fA * fMid < 0) {
                    b = mid
                } else {
                    a = mid
                }
            }
            // Return best estimate
            val mid = (a + b) / 2.0
            return Result.success(mid * 100.0)
        }

        return Result.failure(CalcException(CalculatorError.NO_SOLUTION))
    }
}
