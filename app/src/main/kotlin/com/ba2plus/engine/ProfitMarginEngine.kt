package com.ba2plus.engine

enum class ProfitVariable { CST, SEL, MAR }

class ProfitMarginEngine {
    var cst: Double = 0.0
    var sel: Double = 0.0
    var mar: Double = 0.0  // as percentage

    /**
     * Solve for the specified variable given the other two.
     *
     * Relationships:
     *   MAR = (SEL - CST) / SEL * 100
     *   SEL = CST / (1 - MAR/100)
     *   CST = SEL * (1 - MAR/100)
     */
    fun solve(variable: ProfitVariable): Result<Double> {
        return when (variable) {
            ProfitVariable.CST -> {
                // CST = SEL * (1 - MAR/100)
                val result = sel * (1.0 - mar / 100.0)
                cst = result
                Result.success(result)
            }
            ProfitVariable.SEL -> {
                // SEL = CST / (1 - MAR/100)
                val denom = 1.0 - mar / 100.0
                if (denom == 0.0) {
                    return Result.failure(CalcException(CalculatorError.DIVIDE_BY_ZERO))
                }
                val result = cst / denom
                sel = result
                Result.success(result)
            }
            ProfitVariable.MAR -> {
                // MAR = (SEL - CST) / SEL * 100
                if (sel == 0.0) {
                    return Result.failure(CalcException(CalculatorError.DIVIDE_BY_ZERO))
                }
                val result = (sel - cst) / sel * 100.0
                mar = result
                Result.success(result)
            }
        }
    }
}
