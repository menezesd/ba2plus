package com.ba2plus.engine

import kotlin.math.pow

data class AmortResult(val bal: Double, val prn: Double, val int: Double)

class AmortizationEngine {

    /**
     * Compute an amortization schedule for periods [p1..p2].
     *
     * @param p1   starting period (1-based)
     * @param p2   ending period (1-based, p2 >= p1)
     * @param pv   present value (loan amount)
     * @param pmt  payment per period (typically negative for a loan)
     * @param iy   annual interest rate as a percentage (I/Y)
     * @param py   payments per year (P/Y)
     * @param cy   compounding periods per year (C/Y)
     * @param bgn  true for beginning-of-period payments, false for end-of-period
     * @return AmortResult with the remaining balance after p2, the total principal
     *         paid over [p1..p2], and the total interest paid over [p1..p2].
     */
    fun compute(
        p1: Int,
        p2: Int,
        pv: Double,
        pmt: Double,
        iy: Double,
        py: Double,
        cy: Double,
        bgn: Boolean
    ): AmortResult {
        // Periodic interest rate: convert nominal annual rate with C/Y compounding
        // to the per-payment-period rate.
        val periodicRate = if (iy == 0.0) {
            0.0
        } else {
            (1.0 + (iy / 100.0) / cy).pow(cy / py) - 1.0
        }

        // Follow the TI manual formula exactly (p73):
        //   l_m = RND12(-i × bal(m-1))          [interest portion, negative for loans]
        //   bal(m) = bal(m-1) - l_m + RND(PMT)   [new balance]
        //   ΣPrn = bal(p2) - bal(p1-1)
        //   ΣInt = (p2-p1+1) × RND(PMT) - ΣPrn
        val roundedPmt = roundToNearestCent(pmt)
        var balance = roundToNearestCent(pv)

        // Iterate from period 1 through p2
        for (period in 1..p2) {
            val interestPortion: Double = if (bgn) {
                roundTo12(-periodicRate * (balance + roundedPmt))
            } else {
                roundTo12(-periodicRate * balance)
            }
            balance = balance - interestPortion + roundedPmt
        }

        val balAtP2 = roundToNearestCent(balance)

        // Now compute balance at p1-1
        var balanceP1 = roundToNearestCent(pv)
        for (period in 1 until p1) {
            val interestPortion: Double = if (bgn) {
                roundTo12(-periodicRate * (balanceP1 + roundedPmt))
            } else {
                roundTo12(-periodicRate * balanceP1)
            }
            balanceP1 = balanceP1 - interestPortion + roundedPmt
        }
        val balAtP1Minus1 = roundToNearestCent(balanceP1)

        val totalPrincipal = balAtP2 - balAtP1Minus1
        val numPayments = p2 - p1 + 1
        val totalInterest = numPayments * roundedPmt - totalPrincipal

        return AmortResult(
            bal = balAtP2,
            prn = roundToNearestCent(totalPrincipal),
            int = roundToNearestCent(totalInterest)
        )
    }

    private fun roundToNearestCent(value: Double): Double {
        return Math.round(value * 100.0) / 100.0
    }

    private fun roundTo12(value: Double): Double {
        val factor = 1e12
        return Math.round(value * factor) / factor
    }
}
