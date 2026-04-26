package com.ba2plus.state

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.ba2plus.engine.ArithmeticMode
import com.ba2plus.engine.BondState
import com.ba2plus.engine.CalcDate
import com.ba2plus.engine.CashFlowState
import com.ba2plus.engine.DayCountBasis
import com.ba2plus.engine.DepMethod
import com.ba2plus.engine.StatMode
import com.ba2plus.engine.TVMState

class PersistenceManager(context: Context) {
    private val prefs = context.getSharedPreferences("ba2plus_state", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun save(state: CalculatorState) {
        prefs.edit().apply {
            // Memory registers
            putString("memory", gson.toJson(state.memory.toList()))

            // TVM state
            putString("tvm_state", gson.toJson(state.tvm.state))

            // Cash flow state
            putString("cash_flow_state", gson.toJson(state.cashFlow.state))

            // Bond state
            putString("bond_state", gson.toJson(state.bond.state))

            // Statistics data
            putString("stats_x_data", gson.toJson(state.stats.xData))
            putString("stats_y_data", gson.toJson(state.stats.yData))
            putString("stats_mode", state.stats.mode.name)

            // Settings
            putInt("decimal_places", state.decimalPlaces)
            putString("arithmetic_mode", state.arithmeticMode.name)

            // Profit fields
            putFloat("profit_cst", state.profit.cst.toFloat())
            putFloat("profit_sel", state.profit.sel.toFloat())
            putFloat("profit_mar", state.profit.mar.toFloat())

            // Breakeven fields
            putFloat("breakeven_fc", state.breakeven.fc.toFloat())
            putFloat("breakeven_vc", state.breakeven.vc.toFloat())
            putFloat("breakeven_p", state.breakeven.p.toFloat())
            putFloat("breakeven_pft", state.breakeven.pft.toFloat())
            putFloat("breakeven_q", state.breakeven.q.toFloat())

            // Interest conversion fields
            putFloat("iconv_nom", state.interestConv.nom.toFloat())
            putFloat("iconv_eff", state.interestConv.eff.toFloat())
            putFloat("iconv_cy", state.interestConv.cy.toFloat())

            // Depreciation fields
            putString("dep_life", state.depLife.toString())
            putInt("dep_month", state.depMonth)
            putString("dep_cost", state.depCost.toString())
            putString("dep_salvage", state.depSalvage.toString())
            putInt("dep_year", state.depYear)
            putString("dep_method", state.depMethod.name)

            // Amortization fields
            putInt("amort_p1", state.amortP1)
            putInt("amort_p2", state.amortP2)

            // Date worksheet fields
            putString("date_dt1", gson.toJson(state.dateDt1))
            putString("date_dt2", gson.toJson(state.dateDt2))
            putInt("date_dbd", state.dateDbd)
            putString("date_basis", state.dateBasis.name)

            // Bond accrued interest
            putString("bond_accrued_interest", state.bondAccruedInterest.toString())

            // Last display value
            putString("last_display_value", state.lastDisplayValue.toString())

            // Format worksheet
            putInt("format_display_value", state.formatDisplayValue)

            apply()
        }
    }

    fun restore(state: CalculatorState) {
        // Memory registers
        val memoryJson = prefs.getString("memory", null)
        if (memoryJson != null) {
            val type = object : TypeToken<List<Double>>() {}.type
            val list: List<Double> = gson.fromJson(memoryJson, type)
            for (i in list.indices) {
                if (i < state.memory.size) state.memory[i] = list[i]
            }
        }

        // TVM state
        val tvmJson = prefs.getString("tvm_state", null)
        if (tvmJson != null) {
            val saved = gson.fromJson(tvmJson, TVMState::class.java)
            state.tvm.state.n = saved.n
            state.tvm.state.iy = saved.iy
            state.tvm.state.pv = saved.pv
            state.tvm.state.pmt = saved.pmt
            state.tvm.state.fv = saved.fv
            state.tvm.state.py = saved.py
            state.tvm.state.cy = saved.cy
            state.tvm.state.bgn = saved.bgn
        }

        // Cash flow state
        val cfJson = prefs.getString("cash_flow_state", null)
        if (cfJson != null) {
            val saved = gson.fromJson(cfJson, CashFlowState::class.java)
            state.cashFlow.state.cf0 = saved.cf0
            state.cashFlow.state.flows.clear()
            state.cashFlow.state.flows.addAll(saved.flows)
            state.cashFlow.state.freqs.clear()
            state.cashFlow.state.freqs.addAll(saved.freqs)
        }

        // Bond state
        val bondJson = prefs.getString("bond_state", null)
        if (bondJson != null) {
            val saved = gson.fromJson(bondJson, BondState::class.java)
            state.bond.state.settlement = saved.settlement
            state.bond.state.maturity = saved.maturity
            state.bond.state.couponRate = saved.couponRate
            state.bond.state.redemption = saved.redemption
            state.bond.state.frequency = saved.frequency
            state.bond.state.dayCountBasis = saved.dayCountBasis
            state.bond.state.yield = saved.yield
            state.bond.state.price = saved.price
        }

        // Statistics data
        val statsXJson = prefs.getString("stats_x_data", null)
        val statsYJson = prefs.getString("stats_y_data", null)
        if (statsXJson != null && statsYJson != null) {
            val type = object : TypeToken<List<Double>>() {}.type
            val xList: List<Double> = gson.fromJson(statsXJson, type)
            val yList: List<Double> = gson.fromJson(statsYJson, type)
            state.stats.xData.clear()
            state.stats.xData.addAll(xList)
            state.stats.yData.clear()
            state.stats.yData.addAll(yList)
        }
        val statsModeStr = prefs.getString("stats_mode", null)
        if (statsModeStr != null) {
            state.stats.mode = try { StatMode.valueOf(statsModeStr) } catch (_: Exception) { StatMode.ONE_VAR }
        }

        // Settings
        state.decimalPlaces = prefs.getInt("decimal_places", 2)
        val arithmeticModeStr = prefs.getString("arithmetic_mode", null)
        if (arithmeticModeStr != null) {
            state.arithmeticMode = try { ArithmeticMode.valueOf(arithmeticModeStr) } catch (_: Exception) { ArithmeticMode.CHAIN }
        }
        state.arithmetic.mode = state.arithmeticMode

        // Profit fields
        state.profit.cst = prefs.getFloat("profit_cst", 0f).toDouble()
        state.profit.sel = prefs.getFloat("profit_sel", 0f).toDouble()
        state.profit.mar = prefs.getFloat("profit_mar", 0f).toDouble()

        // Breakeven fields
        state.breakeven.fc = prefs.getFloat("breakeven_fc", 0f).toDouble()
        state.breakeven.vc = prefs.getFloat("breakeven_vc", 0f).toDouble()
        state.breakeven.p = prefs.getFloat("breakeven_p", 0f).toDouble()
        state.breakeven.pft = prefs.getFloat("breakeven_pft", 0f).toDouble()
        state.breakeven.q = prefs.getFloat("breakeven_q", 0f).toDouble()

        // Interest conversion fields
        state.interestConv.nom = prefs.getFloat("iconv_nom", 0f).toDouble()
        state.interestConv.eff = prefs.getFloat("iconv_eff", 0f).toDouble()
        state.interestConv.cy = prefs.getFloat("iconv_cy", 1f).toDouble()

        // Depreciation fields
        state.depLife = prefs.getString("dep_life", "0.0")?.toDoubleOrNull() ?: 0.0
        state.depMonth = prefs.getInt("dep_month", 1)
        state.depCost = prefs.getString("dep_cost", "0.0")?.toDoubleOrNull() ?: 0.0
        state.depSalvage = prefs.getString("dep_salvage", "0.0")?.toDoubleOrNull() ?: 0.0
        state.depYear = prefs.getInt("dep_year", 1)
        val depMethodStr = prefs.getString("dep_method", null)
        if (depMethodStr != null) {
            state.depMethod = try { DepMethod.valueOf(depMethodStr) } catch (_: Exception) { DepMethod.SL }
        }

        // Amortization fields
        state.amortP1 = prefs.getInt("amort_p1", 1)
        state.amortP2 = prefs.getInt("amort_p2", 1)

        // Date worksheet fields
        val dt1Json = prefs.getString("date_dt1", null)
        if (dt1Json != null) {
            state.dateDt1 = try { gson.fromJson(dt1Json, CalcDate::class.java) } catch (_: Exception) { CalcDate(1, 1, 2000) }
        }
        val dt2Json = prefs.getString("date_dt2", null)
        if (dt2Json != null) {
            state.dateDt2 = try { gson.fromJson(dt2Json, CalcDate::class.java) } catch (_: Exception) { CalcDate(1, 1, 2000) }
        }
        state.dateDbd = prefs.getInt("date_dbd", 0)
        val dateBasisStr = prefs.getString("date_basis", null)
        if (dateBasisStr != null) {
            state.dateBasis = try { DayCountBasis.valueOf(dateBasisStr) } catch (_: Exception) { DayCountBasis.ACTUAL }
        }

        // Bond accrued interest
        state.bondAccruedInterest = prefs.getString("bond_accrued_interest", "0.0")?.toDoubleOrNull() ?: 0.0

        // Last display value
        state.lastDisplayValue = prefs.getString("last_display_value", "0.0")?.toDoubleOrNull() ?: 0.0

        // Format worksheet
        state.formatDisplayValue = prefs.getInt("format_display_value", 2)

        // Refresh display with restored value
        state.display.line1 = state.formatNumber(state.lastDisplayValue)
        state.display.bgnMode = state.tvm.state.bgn
    }
}
