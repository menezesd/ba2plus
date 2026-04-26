package com.ba2plus.engine

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.pow

data class BondState(
    var settlement: CalcDate = CalcDate(1, 1, 2000),
    var maturity: CalcDate = CalcDate(1, 1, 2030),
    var couponRate: Double = 0.0,    // annual %
    var redemption: Double = 100.0,
    var frequency: Int = 2,          // 1=annual, 2=semi-annual
    var dayCountBasis: DayCountBasis = DayCountBasis.ACTUAL,
    var yield: Double = 0.0,         // annual %
    var price: Double = 0.0          // clean price
)

enum class BondVariable { YIELD, PRICE }

class BondEngine(val state: BondState = BondState()) {

    companion object {
        private const val MAX_ITERATIONS = 200
        private const val TOLERANCE = 1e-10
    }

    private val dateEngine = DateEngine()

    /**
     * Solve for the requested [variable] (PRICE or YIELD).
     *
     * For PRICE: computes the clean price from the current yield and stores it.
     * For YIELD: solves numerically for yield given the current price and stores it.
     */
    fun solve(variable: BondVariable): Result<Double> {
        return try {
            validateInputs()
            val value = when (variable) {
                BondVariable.PRICE -> solvePrice()
                BondVariable.YIELD -> solveYield()
            }
            when (variable) {
                BondVariable.PRICE -> state.price = value
                BondVariable.YIELD -> state.yield = value
            }
            Result.success(value)
        } catch (e: CalcException) {
            Result.failure(e)
        }
    }

    /**
     * Compute accrued interest based on current state.
     *
     * Accrued = couponPerPeriod * (E - DSC) / E * (redemption / 100)
     *
     * where E = days in coupon period, DSC = days from settlement to next coupon.
     */
    fun accruedInterest(): Double {
        validateInputs()
        val info = couponPeriodInfo()
        val couponPerPeriod = state.couponRate / state.frequency
        val accruedFraction = (info.e - info.dsc).toDouble() / info.e.toDouble()
        return couponPerPeriod * accruedFraction * (state.redemption / 100.0)
    }

    // -------- validation --------

    private fun validateInputs() {
        if (!dateEngine.isValid(state.settlement)) throw CalcException(CalculatorError.DOMAIN_ERROR)
        if (!dateEngine.isValid(state.maturity)) throw CalcException(CalculatorError.DOMAIN_ERROR)

        val sld = toLocalDate(state.settlement)
        val mld = toLocalDate(state.maturity)
        if (!sld.isBefore(mld)) throw CalcException(CalculatorError.DOMAIN_ERROR)

        if (state.frequency != 1 && state.frequency != 2) {
            throw CalcException(CalculatorError.DOMAIN_ERROR)
        }
        if (state.redemption <= 0.0) throw CalcException(CalculatorError.DOMAIN_ERROR)
    }

    // -------- coupon schedule helpers --------

    /**
     * Information about the coupon period that contains the settlement date.
     *
     * @property prevCoupon  date of the most recent coupon on or before settlement
     * @property nextCoupon  date of the next coupon strictly after settlement
     * @property dsc         days from settlement to next coupon (under the chosen basis)
     * @property e           days in the full coupon period (under the chosen basis)
     * @property n           number of remaining coupon payments (including the next one)
     */
    private data class CouponPeriodInfo(
        val prevCoupon: LocalDate,
        val nextCoupon: LocalDate,
        val dsc: Int,
        val e: Int,
        val n: Int
    )

    /**
     * Generate coupon dates backward from maturity, find the surrounding period,
     * and compute DSC, E, N.
     */
    private fun couponPeriodInfo(): CouponPeriodInfo {
        val sld = toLocalDate(state.settlement)
        val mld = toLocalDate(state.maturity)
        val monthsPerPeriod = 12 / state.frequency

        // Walk backward from maturity to build coupon dates until we pass settlement
        val couponDates = mutableListOf(mld)
        var cd = mld
        while (true) {
            cd = cd.minusMonths(monthsPerPeriod.toLong())
            couponDates.add(cd)
            if (cd <= sld) break
            // Safety: don't go more than 200 years back
            if (cd.year < 1900) break
        }

        // couponDates is [maturity, maturity-1period, maturity-2periods, ...]
        // Reverse so it is ascending
        couponDates.reverse()

        // Find the coupon period containing settlement: prevCoupon <= settlement < nextCoupon
        var prevCoupon = couponDates.first()
        var nextCoupon = couponDates.first()
        var idxNext = 0

        for (i in 1 until couponDates.size) {
            if (couponDates[i] > sld) {
                prevCoupon = couponDates[i - 1]
                nextCoupon = couponDates[i]
                idxNext = i
                break
            }
        }

        // N = number of remaining coupon payments = number of coupon dates from nextCoupon to maturity inclusive
        val n = couponDates.size - idxNext

        // Compute DSC and E using the selected day count basis
        val dsc = daysBetweenForBond(sld, nextCoupon, state.dayCountBasis)
        val e = daysBetweenForBond(prevCoupon, nextCoupon, state.dayCountBasis)

        // Guard against degenerate period
        if (e <= 0) throw CalcException(CalculatorError.DOMAIN_ERROR)

        return CouponPeriodInfo(prevCoupon, nextCoupon, dsc, e, n)
    }

    /**
     * Day count between two [LocalDate]s using the bond's day-count basis.
     */
    private fun daysBetweenForBond(from: LocalDate, to: LocalDate, basis: DayCountBasis): Int {
        return when (basis) {
            DayCountBasis.ACTUAL -> {
                ChronoUnit.DAYS.between(from, to).toInt()
            }
            DayCountBasis.THIRTY_360 -> {
                days30_360(from, to)
            }
        }
    }

    /**
     * NASD 30/360 between two [LocalDate]s.
     */
    private fun days30_360(d1: LocalDate, d2: LocalDate): Int {
        var dd1 = d1.dayOfMonth
        var dd2 = d2.dayOfMonth
        val m1 = d1.monthValue
        val m2 = d2.monthValue
        val y1 = d1.year
        val y2 = d2.year

        if (dd1 == 31) dd1 = 30
        if (dd2 == 31 && dd1 >= 30) dd2 = 30

        return 360 * (y2 - y1) + 30 * (m2 - m1) + (dd2 - dd1)
    }

    // -------- price computation --------

    /**
     * Compute clean price from yield.
     *
     * dirty_price = (redemption / (1+y)^N  +  coupon * SUM_{k=1}^{N} 1/(1+y)^k) * 1/(1+y)^(DSC/E - 1)
     *
     * The first coupon payment at k=1 occurs DSC days from settlement, so we discount
     * the whole stream by (DSC/E) of a period (fractional first period), which is
     * equivalent to multiplying by 1/(1+y)^(DSC/E) then multiplying by (1+y)^1 for
     * the shift from k=0 to k=1. The net exponent for the k-th coupon from the
     * next coupon date is (k - 1 + DSC/E).
     *
     * clean_price = dirty_price - accrued_interest
     */
    private fun solvePrice(): Double {
        val info = couponPeriodInfo()
        val y = state.yield / (100.0 * state.frequency)
        val coupon = state.couponRate / state.frequency * (state.redemption / 100.0)
        val n = info.n
        val w = info.dsc.toDouble() / info.e.toDouble() // fractional period to next coupon

        val dirtyPrice = computeDirtyPrice(y, coupon, n, w)
        val ai = accruedInterestInternal(info)
        return dirtyPrice - ai
    }

    /**
     * Compute dirty price given periodic yield [y], periodic [coupon] payment amount,
     * number of remaining coupons [n], and fractional period to next coupon [w] (DSC/E).
     *
     * dirty_price = sum_{k=1}^{N} coupon/(1+y)^(k-1+w) + redemption/(1+y)^(N-1+w)
     */
    private fun computeDirtyPrice(y: Double, coupon: Double, n: Int, w: Double): Double {
        if (abs(y) < 1e-14) {
            // Zero yield: dirty price is just sum of all cash flows (no discounting)
            return coupon * n + state.redemption
        }

        val onePlusY = 1.0 + y
        // Discount to the settlement date: the k-th coupon (k=1..N) is at time (k-1+w) periods
        // k=1 is the next coupon at time w
        // k=N is the last coupon at time (N-1+w), paid together with redemption

        var pv = 0.0
        for (k in 1..n) {
            val t = (k - 1).toDouble() + w
            pv += coupon / onePlusY.pow(t)
        }
        // Redemption at time (N-1+w)
        val tMaturity = (n - 1).toDouble() + w
        pv += state.redemption / onePlusY.pow(tMaturity)

        return pv
    }

    /**
     * Internal accrued interest computation from pre-computed coupon period info.
     */
    private fun accruedInterestInternal(info: CouponPeriodInfo): Double {
        val couponPerPeriod = state.couponRate / state.frequency
        val accruedFraction = (info.e - info.dsc).toDouble() / info.e.toDouble()
        return couponPerPeriod * accruedFraction * (state.redemption / 100.0)
    }

    // -------- yield computation (Newton-Raphson) --------

    /**
     * Solve for yield given the current clean price, using Newton-Raphson.
     * Returns the annual yield as a percentage.
     */
    private fun solveYield(): Double {
        val info = couponPeriodInfo()
        val targetCleanPrice = state.price
        val coupon = state.couponRate / state.frequency * (state.redemption / 100.0)
        val n = info.n
        val w = info.dsc.toDouble() / info.e.toDouble()
        val ai = accruedInterestInternal(info)
        val targetDirty = targetCleanPrice + ai

        // f(y) = computeDirtyPrice(y, ...) - targetDirty = 0
        fun f(y: Double): Double {
            return computeDirtyPrice(y, coupon, n, w) - targetDirty
        }

        // f'(y) = d/dy [ sum coupon/(1+y)^(k-1+w) + redemption/(1+y)^(N-1+w) ]
        //       = sum -(k-1+w)*coupon/(1+y)^(k+w)  - (N-1+w)*redemption/(1+y)^(N+w)
        fun fPrime(y: Double): Double {
            if (abs(y) < 1e-14) {
                // Limit of derivative at y=0
                var deriv = 0.0
                for (k in 1..n) {
                    val t = (k - 1).toDouble() + w
                    deriv += -t * coupon
                }
                val tMat = (n - 1).toDouble() + w
                deriv += -tMat * state.redemption
                return deriv
            }
            val onePlusY = 1.0 + y
            var deriv = 0.0
            for (k in 1..n) {
                val t = (k - 1).toDouble() + w
                deriv += -t * coupon / onePlusY.pow(t + 1.0)
            }
            val tMat = (n - 1).toDouble() + w
            deriv += -tMat * state.redemption / onePlusY.pow(tMat + 1.0)
            return deriv
        }

        // --- Try Newton-Raphson with multiple initial guesses ---
        val guesses = generateYieldGuesses()

        for (guess in guesses) {
            val result = newtonRaphson(guess, ::f, ::fPrime)
            if (result != null && result > -1.0 && result.isFinite()) {
                return result * state.frequency * 100.0
            }
        }

        // --- Fallback: bisection ---
        val bisectResult = bisectionSearch(::f)
        if (bisectResult != null) {
            // Refine with Newton-Raphson
            val refined = newtonRaphson(bisectResult, ::f, ::fPrime) ?: bisectResult
            return refined * state.frequency * 100.0
        }

        throw CalcException(CalculatorError.NO_SOLUTION)
    }

    /**
     * Generate initial guesses for the periodic yield.
     */
    private fun generateYieldGuesses(): List<Double> {
        val guesses = mutableListOf<Double>()

        // Heuristic: current yield approximation
        val couponAnnual = state.couponRate * state.redemption / 100.0
        if (abs(state.price) > TOLERANCE) {
            val currentYield = couponAnnual / state.price
            val periodicGuess = currentYield / state.frequency
            if (periodicGuess.isFinite()) {
                guesses.add(periodicGuess)
            }
        }

        // Standard grid
        guesses.addAll(
            listOf(
                0.001, 0.005, 0.01, 0.02, 0.025, 0.03, 0.04, 0.05,
                0.06, 0.08, 0.10, 0.15, 0.20, 0.30, 0.50,
                -0.001, -0.005, -0.01, -0.05, -0.10
            )
        )

        return guesses
    }

    /**
     * Newton-Raphson iteration. Returns the periodic yield or null if it fails to converge.
     */
    private fun newtonRaphson(
        initial: Double,
        f: (Double) -> Double,
        fPrime: (Double) -> Double
    ): Double? {
        var x = initial

        for (iter in 0 until MAX_ITERATIONS) {
            val fx = f(x)
            if (!fx.isFinite()) return null
            if (abs(fx) < TOLERANCE) return x

            val fpx = fPrime(x)
            if (!fpx.isFinite() || abs(fpx) < 1e-20) return null

            var step = fx / fpx
            // Dampen large steps
            if (abs(step) > 0.5) {
                step = if (step > 0) 0.5 else -0.5
            }

            val xNew = x - step

            // Don't allow periodic yield below -1
            if (xNew <= -1.0) {
                x = (x + (-0.999)) / 2.0
                continue
            }

            if (abs(xNew - x) < TOLERANCE) return xNew
            x = xNew
        }

        return if (abs(f(x)) < TOLERANCE * 1000) x else null
    }

    /**
     * Bisection fallback: search for a sign change in the periodic yield range (-0.99, 2.0).
     */
    private fun bisectionSearch(f: (Double) -> Double): Double? {
        val points = mutableListOf<Double>()
        var r = -0.99
        while (r <= 2.0) {
            points.add(r)
            r += 0.005
        }

        var prevR = points[0]
        var prevF = f(prevR)
        if (!prevF.isFinite()) {
            prevR = points.getOrElse(1) { return null }
            prevF = f(prevR)
        }

        for (i in 1 until points.size) {
            val curR = points[i]
            val curF = f(curR)
            if (!curF.isFinite()) continue

            if (prevF * curF < 0.0) {
                // Bisect
                var lo = prevR
                var hi = curR
                var fLo = prevF
                for (iter in 0 until MAX_ITERATIONS) {
                    val mid = (lo + hi) / 2.0
                    val fMid = f(mid)
                    if (abs(fMid) < TOLERANCE || abs(hi - lo) < TOLERANCE) return mid
                    if (fLo * fMid < 0.0) {
                        hi = mid
                    } else {
                        lo = mid
                        fLo = fMid
                    }
                }
                return (lo + hi) / 2.0
            }
            prevR = curR
            prevF = curF
        }

        return null
    }

    // -------- utility --------

    private fun toLocalDate(d: CalcDate): LocalDate = LocalDate.of(d.year, d.month, d.day)
}
