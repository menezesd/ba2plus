package com.ba2plus.engine

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow

data class TVMState(
    var n: Double = 0.0,
    var iy: Double = 0.0,
    var pv: Double = 0.0,
    var pmt: Double = 0.0,
    var fv: Double = 0.0,
    var py: Double = 12.0,
    var cy: Double = 12.0,
    var bgn: Boolean = false
)

enum class TVMVariable { N, IY, PV, PMT, FV }

class TVMEngine(val state: TVMState = TVMState()) {

    companion object {
        private const val MAX_ITERATIONS = 100
        private const val TOLERANCE = 1e-10
    }

    fun solve(variable: TVMVariable): Result<Double> {
        return try {
            val value = when (variable) {
                TVMVariable.N -> solveN()
                TVMVariable.IY -> solveIY()
                TVMVariable.PV -> solvePV()
                TVMVariable.PMT -> solvePMT()
                TVMVariable.FV -> solveFV()
            }
            when (variable) {
                TVMVariable.N -> state.n = value
                TVMVariable.IY -> state.iy = value
                TVMVariable.PV -> state.pv = value
                TVMVariable.PMT -> state.pmt = value
                TVMVariable.FV -> state.fv = value
            }
            Result.success(value)
        } catch (e: CalcException) {
            Result.failure(e)
        }
    }

    fun clear() {
        state.n = 0.0
        state.iy = 0.0
        state.pv = 0.0
        state.pmt = 0.0
        state.fv = 0.0
        state.py = 12.0
        state.cy = 12.0
        state.bgn = false
    }

    /**
     * Compute the periodic interest rate from I/Y, P/Y, and C/Y.
     *
     * When C/Y == P/Y: i = (I/Y / 100) / P/Y
     * When C/Y != P/Y: i = (1 + I/Y / (100 * C/Y))^(C/Y / P/Y) - 1
     */
    private fun periodicRate(iy: Double): Double {
        val nominalRate = iy / 100.0
        return if (abs(state.cy - state.py) < TOLERANCE) {
            nominalRate / state.py
        } else {
            (1.0 + nominalRate / state.cy).pow(state.cy / state.py) - 1.0
        }
    }

    /**
     * Evaluate the TVM equation:
     *   f(i) = PV + PMT * annuityFactor(i) * (1 + i*k) + FV * (1+i)^(-N)
     * where k = 1 if BGN, 0 if END.
     *
     * When i == 0: f = PV + PMT*N + FV
     */
    private fun tvmEquation(n: Double, i: Double, pv: Double, pmt: Double, fv: Double): Double {
        val k = if (state.bgn) 1.0 else 0.0
        if (abs(i) < TOLERANCE) {
            return pv + pmt * n + fv
        }
        val factor1 = (1.0 + i).pow(-n)          // (1+i)^(-N)
        val annuity = (1.0 - factor1) / i          // annuity factor
        return pv + pmt * annuity * (1.0 + i * k) + fv * factor1
    }

    // --- Solve for N ---
    private fun solveN(): Double {
        val i = periodicRate(state.iy)
        val k = if (state.bgn) 1.0 else 0.0
        val pv = state.pv
        val pmt = state.pmt
        val fv = state.fv

        if (abs(i) < TOLERANCE) {
            // PV + PMT*N + FV = 0 => N = -(PV + FV) / PMT
            if (abs(pmt) < TOLERANCE) {
                throw CalcException(CalculatorError.NO_SOLUTION)
            }
            return -(pv + fv) / pmt
        }

        val pmtAdj = pmt * (1.0 + i * k)
        val numerator = pmtAdj - fv * i
        val denominator = pmtAdj + pv * i

        if (abs(denominator) < TOLERANCE || (numerator / denominator) <= 0.0) {
            throw CalcException(CalculatorError.NO_SOLUTION)
        }

        return ln(numerator / denominator) / ln(1.0 + i)
    }

    // --- Solve for PV ---
    private fun solvePV(): Double {
        val i = periodicRate(state.iy)
        val k = if (state.bgn) 1.0 else 0.0
        val n = state.n
        val pmt = state.pmt
        val fv = state.fv

        if (abs(i) < TOLERANCE) {
            // PV + PMT*N + FV = 0
            return -(pmt * n + fv)
        }

        val factor1 = (1.0 + i).pow(-n)
        val annuity = (1.0 - factor1) / i
        return -(pmt * annuity * (1.0 + i * k) + fv * factor1)
    }

    // --- Solve for PMT ---
    private fun solvePMT(): Double {
        val i = periodicRate(state.iy)
        val k = if (state.bgn) 1.0 else 0.0
        val n = state.n
        val pv = state.pv
        val fv = state.fv

        if (abs(i) < TOLERANCE) {
            // PV + PMT*N + FV = 0 => PMT = -(PV + FV) / N
            if (abs(n) < TOLERANCE) {
                throw CalcException(CalculatorError.NO_SOLUTION)
            }
            return -(pv + fv) / n
        }

        val factor1 = (1.0 + i).pow(-n)
        val annuity = (1.0 - factor1) / i
        val denominator = annuity * (1.0 + i * k)

        if (abs(denominator) < TOLERANCE) {
            throw CalcException(CalculatorError.NO_SOLUTION)
        }

        return -(pv + fv * factor1) / denominator
    }

    // --- Solve for FV ---
    private fun solveFV(): Double {
        val i = periodicRate(state.iy)
        val k = if (state.bgn) 1.0 else 0.0
        val n = state.n
        val pv = state.pv
        val pmt = state.pmt

        if (abs(i) < TOLERANCE) {
            // PV + PMT*N + FV = 0
            return -(pv + pmt * n)
        }

        val factor1 = (1.0 + i).pow(-n)
        val annuity = (1.0 - factor1) / i

        if (abs(factor1) < TOLERANCE) {
            throw CalcException(CalculatorError.NO_SOLUTION)
        }

        return -(pv + pmt * annuity * (1.0 + i * k)) / factor1
    }

    // --- Solve for I/Y (the hard one) ---
    private fun solveIY(): Double {
        val n = state.n
        val pv = state.pv
        val pmt = state.pmt
        val fv = state.fv

        // Check if zero-rate is the solution: PV + PMT*N + FV = 0
        if (abs(pv + pmt * n + fv) < TOLERANCE) {
            return 0.0
        }

        // We need to find i (periodic rate) such that tvmEquation == 0,
        // then convert back to I/Y.

        // f(i) = PV + PMT * ((1-(1+i)^-N)/i) * (1+i*k) + FV*(1+i)^-N
        // f'(i) = derivative with respect to i

        val k = if (state.bgn) 1.0 else 0.0

        // Evaluate the TVM equation for a given periodic rate
        fun f(i: Double): Double {
            if (abs(i) < 1e-15) {
                return pv + pmt * n + fv
            }
            val v = (1.0 + i).pow(-n)
            val annuity = (1.0 - v) / i
            return pv + pmt * annuity * (1.0 + i * k) + fv * v
        }

        // Derivative of TVM equation with respect to i
        fun fPrime(i: Double): Double {
            if (abs(i) < 1e-15) {
                // Use limit form: approximate derivative near zero
                // f(i) ~ PV + PMT*(N - N*(N+1)*i/2 + ...) * (1 + k*i) + FV*(1 - N*i + ...)
                // f'(0) ~ PMT * (-N*(N+1)/2 + k*N) + FV*(-N)
                return pmt * (-n * (n + 1.0) / 2.0 + k * n) + fv * (-n)
            }
            val v = (1.0 + i).pow(-n)
            val annuity = (1.0 - v) / i
            // d/di [(1+i)^(-N)] = -N * (1+i)^(-N-1)
            val dv = -n * (1.0 + i).pow(-n - 1.0)
            // d/di [annuity] = d/di [(1 - (1+i)^-N) / i]
            //   = (-dv * i - (1 - v)) / i^2
            //   = (-dv / i) - annuity / i
            val dAnnuity = (-dv * i - (1.0 - v)) / (i * i)

            // f = PV + PMT * annuity * (1 + i*k) + FV * v
            // f' = PMT * (dAnnuity * (1 + i*k) + annuity * k) + FV * dv
            return pmt * (dAnnuity * (1.0 + i * k) + annuity * k) + fv * dv
        }

        // --- Step 1: Try to find a bracket [iLow, iHigh] where f changes sign ---
        var solution: Double? = tryBracketAndBisect(::f)

        // --- Step 2: If bracketing found a rough solution, refine with Newton-Raphson ---
        if (solution != null) {
            solution = refineNewtonRaphson(solution, ::f, ::fPrime)
            return periodicToIY(solution)
        }

        // --- Step 3: Newton-Raphson with multiple initial guesses ---
        val initialGuesses = generateInitialGuesses()

        for (guess in initialGuesses) {
            val result = newtonRaphson(guess, ::f, ::fPrime)
            if (result != null && result > -1.0) {
                return periodicToIY(result)
            }
        }

        // --- Step 4: Secant method as fallback ---
        for (j in initialGuesses.indices) {
            val g1 = initialGuesses[j]
            val g2 = if (j + 1 < initialGuesses.size) initialGuesses[j + 1] else g1 * 1.1 + 0.001
            val result = secantMethod(g1, g2, ::f)
            if (result != null && result > -1.0) {
                return periodicToIY(result)
            }
        }

        throw CalcException(CalculatorError.NO_SOLUTION)
    }

    /**
     * Generate a set of initial guesses for the periodic rate solver.
     */
    private fun generateInitialGuesses(): List<Double> {
        val n = state.n
        val pv = state.pv
        val pmt = state.pmt
        val fv = state.fv

        val guesses = mutableListOf<Double>()

        // Heuristic guess 1: simple approximation from PMT and PV
        if (abs(pv) > TOLERANCE && abs(n) > TOLERANCE) {
            val simpleRate = if (abs(pmt) > TOLERANCE) {
                (-pmt / pv - (pv + fv) / (pv * n)) / 2.0
            } else if (abs(fv) > TOLERANCE) {
                ((-fv / pv).pow(1.0 / n) - 1.0)
            } else {
                0.01
            }
            if (simpleRate.isFinite()) {
                guesses.add(simpleRate)
            }
        }

        // Standard set of guesses spread across common rate ranges
        guesses.addAll(
            listOf(
                0.001, 0.005, 0.01, 0.02, 0.05, 0.08, 0.10, 0.15, 0.25,
                0.50, 1.0, -0.001, -0.01, -0.05, -0.10, -0.25, -0.50
            )
        )

        return guesses
    }

    /**
     * Try to bracket the root and use bisection to get a rough estimate.
     */
    private fun tryBracketAndBisect(f: (Double) -> Double): Double? {
        // Search for a sign change in a broad range of periodic rates
        // Periodic rate > -1 (i.e., total loss) is the only hard constraint
        val testPoints = mutableListOf<Double>()

        // Fine grid near zero
        var r = -0.99
        while (r < -0.1) {
            testPoints.add(r)
            r += 0.05
        }
        r = -0.1
        while (r < 0.1) {
            testPoints.add(r)
            r += 0.005
        }
        r = 0.1
        while (r <= 1.0) {
            testPoints.add(r)
            r += 0.05
        }
        r = 1.0
        while (r <= 10.0) {
            testPoints.add(r)
            r += 0.5
        }

        var prevI = testPoints[0]
        var prevF = f(prevI)
        if (!prevF.isFinite()) {
            prevI = testPoints.getOrElse(1) { return null }
            prevF = f(prevI)
        }

        for (idx in 1 until testPoints.size) {
            val curI = testPoints[idx]
            val curF = f(curI)
            if (!curF.isFinite()) continue

            if (prevF * curF < 0.0) {
                // Found a bracket [prevI, curI] — bisect to narrow down
                return bisect(prevI, curI, f)
            }
            prevI = curI
            prevF = curF
        }

        return null
    }

    /**
     * Bisection method to narrow down a root within a bracket.
     */
    private fun bisect(a: Double, b: Double, f: (Double) -> Double): Double {
        var lo = a
        var hi = b
        var fLo = f(lo)

        for (iter in 0 until MAX_ITERATIONS) {
            val mid = (lo + hi) / 2.0
            val fMid = f(mid)

            if (abs(fMid) < TOLERANCE || abs(hi - lo) < TOLERANCE) {
                return mid
            }

            if (fLo * fMid < 0.0) {
                hi = mid
            } else {
                lo = mid
                fLo = fMid
            }
        }

        return (lo + hi) / 2.0
    }

    /**
     * Refine an approximate solution using Newton-Raphson.
     */
    private fun refineNewtonRaphson(
        initial: Double,
        f: (Double) -> Double,
        fPrime: (Double) -> Double
    ): Double {
        return newtonRaphson(initial, f, fPrime) ?: initial
    }

    /**
     * Newton-Raphson iteration. Returns null if it fails to converge.
     */
    private fun newtonRaphson(
        initial: Double,
        f: (Double) -> Double,
        fPrime: (Double) -> Double
    ): Double? {
        var x = initial

        for (iter in 0 until MAX_ITERATIONS) {
            val fx = f(x)
            if (abs(fx) < TOLERANCE) {
                return x
            }

            val fpx = fPrime(x)
            if (abs(fpx) < 1e-20) {
                // Derivative too small, Newton step would be huge — bail out
                return null
            }

            var step = fx / fpx

            // Dampen large steps to prevent divergence
            if (abs(step) > 1.0) {
                step = if (step > 0) 1.0 else -1.0
            }

            val xNew = x - step

            // Don't allow the rate to go below -1 (total loss)
            if (xNew <= -1.0) {
                x = (x + (-0.999)) / 2.0
                continue
            }

            if (abs(xNew - x) < TOLERANCE) {
                return xNew
            }

            x = xNew
        }

        // Check if we ended up close enough
        return if (abs(f(x)) < TOLERANCE * 1000) x else null
    }

    /**
     * Secant method as a fallback when Newton-Raphson fails.
     */
    private fun secantMethod(
        x0: Double,
        x1: Double,
        f: (Double) -> Double
    ): Double? {
        var xPrev = x0
        var xCur = x1
        var fPrev = f(xPrev)
        var fCur = f(xCur)

        for (iter in 0 until MAX_ITERATIONS) {
            if (abs(fCur) < TOLERANCE) {
                return xCur
            }

            val denominator = fCur - fPrev
            if (abs(denominator) < 1e-20) {
                return null
            }

            val xNext = xCur - fCur * (xCur - xPrev) / denominator

            // Don't allow the rate to go below -1
            if (xNext <= -1.0) {
                xPrev = xCur
                fPrev = fCur
                xCur = (xCur + (-0.999)) / 2.0
                fCur = f(xCur)
                continue
            }

            if (abs(xNext - xCur) < TOLERANCE) {
                return xNext
            }

            xPrev = xCur
            fPrev = fCur
            xCur = xNext
            fCur = f(xCur)

            if (!fCur.isFinite()) {
                return null
            }
        }

        return if (abs(fCur) < TOLERANCE * 1000) xCur else null
    }

    /**
     * Convert a periodic rate back to I/Y (annual nominal rate).
     *
     * Inverse of periodicRate():
     *   If C/Y == P/Y: I/Y = i * P/Y * 100
     *   If C/Y != P/Y: I/Y = ((1 + i)^(P/Y / C/Y) - 1) * C/Y * 100
     */
    private fun periodicToIY(i: Double): Double {
        return if (abs(state.cy - state.py) < TOLERANCE) {
            i * state.py * 100.0
        } else {
            ((1.0 + i).pow(state.py / state.cy) - 1.0) * state.cy * 100.0
        }
    }
}
