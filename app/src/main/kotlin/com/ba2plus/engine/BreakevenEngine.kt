package com.ba2plus.engine

enum class BreakevenVariable { FC, VC, P, PFT, Q }

class BreakevenEngine {
    var fc: Double = 0.0    // fixed cost
    var vc: Double = 0.0    // variable cost per unit
    var p: Double = 0.0     // price per unit
    var pft: Double = 0.0   // profit
    var q: Double = 0.0     // quantity

    /**
     * Solve for the specified variable given the other four.
     *
     * Core relationship:
     *   PFT = Q * (P - VC) - FC
     *
     * Rearrangements:
     *   Q   = (FC + PFT) / (P - VC)
     *   FC  = Q * (P - VC) - PFT
     *   VC  = P - (FC + PFT) / Q
     *   P   = (FC + PFT) / Q + VC
     *   PFT = Q * (P - VC) - FC
     */
    fun solve(variable: BreakevenVariable): Result<Double> {
        return when (variable) {
            BreakevenVariable.Q -> {
                val denom = p - vc
                if (denom == 0.0) {
                    return Result.failure(CalcException(CalculatorError.DIVIDE_BY_ZERO))
                }
                val result = (fc + pft) / denom
                q = result
                Result.success(result)
            }
            BreakevenVariable.FC -> {
                val result = q * (p - vc) - pft
                fc = result
                Result.success(result)
            }
            BreakevenVariable.VC -> {
                if (q == 0.0) {
                    return Result.failure(CalcException(CalculatorError.DIVIDE_BY_ZERO))
                }
                val result = p - (fc + pft) / q
                vc = result
                Result.success(result)
            }
            BreakevenVariable.P -> {
                if (q == 0.0) {
                    return Result.failure(CalcException(CalculatorError.DIVIDE_BY_ZERO))
                }
                val result = (fc + pft) / q + vc
                p = result
                Result.success(result)
            }
            BreakevenVariable.PFT -> {
                val result = q * (p - vc) - fc
                pft = result
                Result.success(result)
            }
        }
    }
}
