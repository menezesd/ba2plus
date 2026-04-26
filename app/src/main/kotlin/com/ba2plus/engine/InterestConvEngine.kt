package com.ba2plus.engine

import kotlin.math.ln
import kotlin.math.pow

enum class IConvVariable { NOM, EFF, CY }

class InterestConvEngine {
    var nom: Double = 0.0   // nominal rate %
    var eff: Double = 0.0   // effective rate %
    var cy: Double = 1.0    // compounding periods per year

    /**
     * Solve for the specified variable given the other two.
     *
     * Relationships:
     *   EFF = ((1 + NOM/(100*CY))^CY - 1) * 100
     *   NOM = CY * ((1 + EFF/100)^(1/CY) - 1) * 100
     *   CY:  solved numerically (Newton-Raphson) from EFF = ((1 + NOM/(100*CY))^CY - 1) * 100
     */
    fun solve(variable: IConvVariable): Result<Double> {
        return when (variable) {
            IConvVariable.EFF -> {
                if (cy == 0.0) {
                    return Result.failure(CalcException(CalculatorError.DIVIDE_BY_ZERO))
                }
                val result = ((1.0 + nom / (100.0 * cy)).pow(cy) - 1.0) * 100.0
                if (result.isNaN() || result.isInfinite()) {
                    return Result.failure(CalcException(CalculatorError.DOMAIN_ERROR))
                }
                eff = result
                Result.success(result)
            }
            IConvVariable.NOM -> {
                if (cy == 0.0) {
                    return Result.failure(CalcException(CalculatorError.DIVIDE_BY_ZERO))
                }
                val base = 1.0 + eff / 100.0
                if (base < 0.0) {
                    return Result.failure(CalcException(CalculatorError.DOMAIN_ERROR))
                }
                val result = cy * (base.pow(1.0 / cy) - 1.0) * 100.0
                if (result.isNaN() || result.isInfinite()) {
                    return Result.failure(CalcException(CalculatorError.DOMAIN_ERROR))
                }
                nom = result
                Result.success(result)
            }
            IConvVariable.CY -> {
                // Solve EFF = ((1 + NOM/(100*c))^c - 1) * 100 for c
                // Let effDecimal = EFF/100, nomDecimal = NOM/100
                // effDecimal + 1 = (1 + nomDecimal/c)^c
                // Take ln: ln(1 + effDecimal) = c * ln(1 + nomDecimal/c)
                // Use Newton-Raphson on g(c) = c * ln(1 + nomDecimal/c) - ln(1 + effDecimal) = 0

                val effDecimal = eff / 100.0
                val nomDecimal = nom / 100.0
                val target = ln(1.0 + effDecimal)

                if ((1.0 + effDecimal) <= 0.0) {
                    return Result.failure(CalcException(CalculatorError.DOMAIN_ERROR))
                }

                // g(c) = c * ln(1 + nomDecimal/c) - target
                // g'(c) = ln(1 + nomDecimal/c) - nomDecimal / (c + nomDecimal)
                fun g(c: Double): Double {
                    if (c <= 0.0) return Double.NaN
                    val inside = 1.0 + nomDecimal / c
                    if (inside <= 0.0) return Double.NaN
                    return c * ln(inside) - target
                }

                fun gPrime(c: Double): Double {
                    if (c <= 0.0) return Double.NaN
                    val inside = 1.0 + nomDecimal / c
                    if (inside <= 0.0) return Double.NaN
                    return ln(inside) - nomDecimal / (c + nomDecimal)
                }

                var c = cy.coerceAtLeast(1.0)  // initial guess
                val tolerance = 1e-10
                var converged = false

                for (iter in 0 until 200) {
                    val gVal = g(c)
                    if (gVal.isNaN()) break
                    if (kotlin.math.abs(gVal) < tolerance) {
                        converged = true
                        break
                    }
                    val gDer = gPrime(c)
                    if (gDer.isNaN() || kotlin.math.abs(gDer) < 1e-20) break
                    val cNew = c - gVal / gDer
                    if (cNew <= 0.0) break
                    if (kotlin.math.abs(cNew - c) < tolerance) {
                        converged = true
                        c = cNew
                        break
                    }
                    c = cNew
                }

                if (!converged || c.isNaN() || c.isInfinite() || c <= 0.0) {
                    return Result.failure(CalcException(CalculatorError.NO_SOLUTION))
                }
                cy = c
                Result.success(c)
            }
        }
    }
}
