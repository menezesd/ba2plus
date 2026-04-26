package com.ba2plus.engine

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

enum class StatMode { ONE_VAR, LIN, LN, EXP, PWR }

data class StatResult(
    val n: Int,
    val meanX: Double,
    val meanY: Double,
    val sampleStdX: Double,
    val popStdX: Double,
    val sampleStdY: Double,
    val popStdY: Double,
    val sumX: Double,
    val sumX2: Double,
    val sumY: Double,
    val sumY2: Double,
    val sumXY: Double,
    val a: Double,
    val b: Double,
    val r: Double
)

class StatsEngine {
    val xData: MutableList<Double> = mutableListOf()
    val yData: MutableList<Double> = mutableListOf()
    var mode: StatMode = StatMode.ONE_VAR

    fun addPoint(x: Double, y: Double = 0.0) {
        xData.add(x)
        yData.add(y)
    }

    fun clear() {
        xData.clear()
        yData.clear()
    }

    /**
     * Compute statistics for the current data set and mode.
     *
     * For ONE_VAR mode, regression outputs (a, b, r) are set to 0.
     * For LIN: y = a + b*x (ordinary least squares on raw data)
     * For LN:  y = a + b*ln(x) (least squares on (ln(x), y))
     * For EXP: y = a*e^(b*x) => ln(y) = ln(a) + b*x (least squares on (x, ln(y)))
     * For PWR: y = a*x^b => ln(y) = ln(a) + b*ln(x) (least squares on (ln(x), ln(y)))
     */
    fun compute(): Result<StatResult> {
        val n = xData.size
        if (n == 0) {
            return Result.failure(CalcException(CalculatorError.DOMAIN_ERROR))
        }

        // Raw sums for x and y
        val sumX = xData.sum()
        val sumX2 = xData.sumOf { it * it }
        val sumY = yData.sum()
        val sumY2 = yData.sumOf { it * it }
        val sumXY = xData.indices.sumOf { xData[it] * yData[it] }

        val meanX = sumX / n
        val meanY = sumY / n

        // Standard deviations for raw x
        val varXPop = sumX2 / n - meanX * meanX
        val popStdX = sqrt(varXPop.coerceAtLeast(0.0))
        val sampleStdX = if (n > 1) sqrt((sumX2 - sumX * sumX / n) / (n - 1)) else 0.0

        // Standard deviations for raw y
        val varYPop = sumY2 / n - meanY * meanY
        val popStdY = sqrt(varYPop.coerceAtLeast(0.0))
        val sampleStdY = if (n > 1) sqrt((sumY2 - sumY * sumY / n) / (n - 1)) else 0.0

        // Regression
        var a = 0.0
        var b = 0.0
        var r = 0.0

        if (mode != StatMode.ONE_VAR && n >= 2) {
            val regResult = computeRegression()
            if (regResult != null) {
                a = regResult.first
                b = regResult.second
                r = regResult.third
            }
        }

        return Result.success(
            StatResult(
                n = n,
                meanX = meanX,
                meanY = meanY,
                sampleStdX = sampleStdX,
                popStdX = popStdX,
                sampleStdY = sampleStdY,
                popStdY = popStdY,
                sumX = sumX,
                sumX2 = sumX2,
                sumY = sumY,
                sumY2 = sumY2,
                sumXY = sumXY,
                a = a,
                b = b,
                r = r
            )
        )
    }

    /**
     * Predict y-hat for a given x value using the current regression model.
     */
    fun predict(xVal: Double): Double {
        val reg = computeRegression() ?: return 0.0
        val a = reg.first
        val b = reg.second

        return when (mode) {
            StatMode.ONE_VAR -> 0.0
            StatMode.LIN -> a + b * xVal
            StatMode.LN -> a + b * ln(xVal)
            StatMode.EXP -> a * exp(b * xVal)
            StatMode.PWR -> a * xVal.pow(b)
        }
    }

    /**
     * Perform least-squares linear regression on transformed data.
     * Returns Triple(a, b, r) where a and b are in the original model's terms.
     * Returns null if regression cannot be computed.
     */
    private fun computeRegression(): Triple<Double, Double, Double>? {
        val n = xData.size
        if (n < 2) return null

        // Build transformed data arrays depending on the mode
        val tx = DoubleArray(n)
        val ty = DoubleArray(n)

        for (i in 0 until n) {
            when (mode) {
                StatMode.ONE_VAR -> return null
                StatMode.LIN -> {
                    tx[i] = xData[i]
                    ty[i] = yData[i]
                }
                StatMode.LN -> {
                    if (xData[i] <= 0.0) return null
                    tx[i] = ln(xData[i])
                    ty[i] = yData[i]
                }
                StatMode.EXP -> {
                    if (yData[i] <= 0.0) return null
                    tx[i] = xData[i]
                    ty[i] = ln(yData[i])
                }
                StatMode.PWR -> {
                    if (xData[i] <= 0.0 || yData[i] <= 0.0) return null
                    tx[i] = ln(xData[i])
                    ty[i] = ln(yData[i])
                }
            }
        }

        // Least squares on transformed data: ty = alpha + beta * tx
        val sTx = tx.sum()
        val sTy = ty.sum()
        val sTx2 = tx.sumOf { it * it }
        val sTy2 = ty.sumOf { it * it }
        val sTxTy = (0 until n).sumOf { tx[it] * ty[it] }

        val denom = n * sTx2 - sTx * sTx
        if (denom == 0.0) return null

        val beta = (n * sTxTy - sTx * sTy) / denom
        val alpha = (sTy - beta * sTx) / n

        // Correlation coefficient r on transformed data
        val denomR = sqrt((n * sTx2 - sTx * sTx) * (n * sTy2 - sTy * sTy))
        val r = if (denomR == 0.0) 0.0 else (n * sTxTy - sTx * sTy) / denomR

        // Convert alpha/beta back to original model parameters a and b
        return when (mode) {
            StatMode.ONE_VAR -> null
            StatMode.LIN -> Triple(alpha, beta, r)
            StatMode.LN -> Triple(alpha, beta, r)
            StatMode.EXP -> Triple(exp(alpha), beta, r)  // a = e^alpha, b = beta
            StatMode.PWR -> Triple(exp(alpha), beta, r)   // a = e^alpha, b = beta
        }
    }
}
