package com.ba2plus.engine

enum class DepMethod { SL, SYD, DB }

data class DepResult(val dep: Double, val rbv: Double, val rdv: Double)

class DepreciationEngine {

    /**
     * Compute depreciation for a given year.
     *
     * @param method  depreciation method (SL, SYD, or DB)
     * @param cost    original cost of the asset
     * @param salvage salvage value
     * @param life    useful life in years
     * @param year    the year to compute depreciation for (1-based)
     * @return DepResult containing:
     *   - dep: depreciation expense for the year
     *   - rbv: remaining book value after this year's depreciation
     *   - rdv: remaining depreciable value (rbv - salvage)
     */
    fun compute(
        method: DepMethod,
        cost: Double,
        salvage: Double,
        life: Double,
        year: Int
    ): Result<DepResult> {
        if (life <= 0.0 || year < 1 || year > life.toInt() || cost < salvage) {
            return Result.failure(CalcException(CalculatorError.DOMAIN_ERROR))
        }

        return when (method) {
            DepMethod.SL -> computeSL(cost, salvage, life, year)
            DepMethod.SYD -> computeSYD(cost, salvage, life, year)
            DepMethod.DB -> computeDB(cost, salvage, life, year)
        }
    }

    /**
     * Straight-line depreciation.
     * dep = (cost - salvage) / life, same each year.
     */
    private fun computeSL(cost: Double, salvage: Double, life: Double, year: Int): Result<DepResult> {
        val dep = (cost - salvage) / life
        val rbv = cost - dep * year
        val rdv = rbv - salvage
        return Result.success(DepResult(dep = dep, rbv = rbv, rdv = rdv))
    }

    /**
     * Sum-of-the-years'-digits depreciation.
     * dep = (cost - salvage) * (life - year + 1) / (life * (life + 1) / 2)
     */
    private fun computeSYD(cost: Double, salvage: Double, life: Double, year: Int): Result<DepResult> {
        val sumOfYears = life * (life + 1.0) / 2.0
        val dep = (cost - salvage) * (life - year + 1) / sumOfYears

        // Remaining book value: cost minus accumulated depreciation through this year
        var accumulatedDep = 0.0
        for (y in 1..year) {
            accumulatedDep += (cost - salvage) * (life - y + 1) / sumOfYears
        }
        val rbv = cost - accumulatedDep
        val rdv = rbv - salvage
        return Result.success(DepResult(dep = dep, rbv = rbv, rdv = rdv))
    }

    /**
     * Declining-balance depreciation (double-declining balance, multiplier = 2).
     * dep = rbv_prev * (1/life) * 2, but book value never drops below salvage.
     */
    private fun computeDB(cost: Double, salvage: Double, life: Double, year: Int): Result<DepResult> {
        val rate = 2.0 / life  // DDB multiplier
        var rbv = cost

        var dep = 0.0
        for (y in 1..year) {
            var yearDep = rbv * rate
            // Don't depreciate below salvage value
            if (rbv - yearDep < salvage) {
                yearDep = rbv - salvage
            }
            if (yearDep < 0.0) yearDep = 0.0
            rbv -= yearDep
            if (y == year) {
                dep = yearDep
            }
        }

        val rdv = rbv - salvage
        return Result.success(DepResult(dep = dep, rbv = rbv, rdv = rdv))
    }
}
