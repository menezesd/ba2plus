package com.ba2plus.engine

enum class CalculatorError {
    DOMAIN_ERROR, OVERFLOW, DIVIDE_BY_ZERO, NO_SOLUTION, ITERATION_FAIL
}

class CalcException(val error: CalculatorError) : Exception(error.name)

enum class ArithmeticMode { AOS, CHAIN }

enum class BinaryOp { ADD, SUB, MUL, DIV, POW }

class ArithmeticEngine {

    var mode: ArithmeticMode = ArithmeticMode.CHAIN

    // --------------- internal state ---------------

    // Shunting-yard stacks (AOS mode)
    private val outputStack = ArrayDeque<Double>()
    private val operatorStack = ArrayDeque<Token>()

    // Chain mode accumulator
    private var chainAccumulator: Double = 0.0
    private var chainOp: BinaryOp? = null
    private var chainHasValue = false

    // Shared
    private var currentNumber: Double? = null
    private var lastPushWasOperator = false

    // --------------- tokens -----------------------

    private sealed class Token {
        data class Op(val op: BinaryOp) : Token()
        object LeftParen : Token()
    }

    // --------------- precedence -------------------

    private fun precedence(op: BinaryOp): Int = when (op) {
        BinaryOp.ADD, BinaryOp.SUB -> 1
        BinaryOp.MUL, BinaryOp.DIV -> 2
        BinaryOp.POW -> 3
    }

    private fun isRightAssociative(op: BinaryOp): Boolean = op == BinaryOp.POW

    // --------------- helpers ----------------------

    private fun applyBinary(op: BinaryOp, left: Double, right: Double): Result<Double> {
        val raw = when (op) {
            BinaryOp.ADD -> left + right
            BinaryOp.SUB -> left - right
            BinaryOp.MUL -> left * right
            BinaryOp.DIV -> {
                if (right == 0.0) return Result.failure(CalcException(CalculatorError.DIVIDE_BY_ZERO))
                left / right
            }
            BinaryOp.POW -> Math.pow(left, right)
        }
        return validateResult(raw)
    }

    private fun validateResult(value: Double): Result<Double> {
        if (value.isInfinite()) return Result.failure(CalcException(CalculatorError.OVERFLOW))
        if (value.isNaN()) return Result.failure(CalcException(CalculatorError.DOMAIN_ERROR))
        return Result.success(value)
    }

    /**
     * Pop one operator from operatorStack, pop two operands from outputStack,
     * apply, push result back. Returns failure on error.
     */
    private fun applyTopOperator(): Result<Unit> {
        val token = operatorStack.removeLastOrNull()
            ?: return Result.failure(CalcException(CalculatorError.DOMAIN_ERROR))
        val opToken = token as? Token.Op
            ?: return Result.failure(CalcException(CalculatorError.DOMAIN_ERROR))
        val right = outputStack.removeLastOrNull()
            ?: return Result.failure(CalcException(CalculatorError.DOMAIN_ERROR))
        val left = outputStack.removeLastOrNull()
            ?: return Result.failure(CalcException(CalculatorError.DOMAIN_ERROR))
        val result = applyBinary(opToken.op, left, right)
        result.onSuccess { outputStack.addLast(it) }
        return result.map { }
    }

    // --------------- public API --------------------

    fun clear() {
        outputStack.clear()
        operatorStack.clear()
        chainAccumulator = 0.0
        chainOp = null
        chainHasValue = false
        currentNumber = null
        lastPushWasOperator = false
    }

    fun pushNumber(value: Double) {
        currentNumber = value
        lastPushWasOperator = false
    }

    fun pushOperator(op: BinaryOp): Result<Double?> {
        return when (mode) {
            ArithmeticMode.CHAIN -> pushOperatorChain(op)
            ArithmeticMode.AOS -> pushOperatorAos(op)
        }
    }

    private fun pushOperatorChain(op: BinaryOp): Result<Double?> {
        val num = currentNumber ?: 0.0

        if (!chainHasValue) {
            // First number entered
            chainAccumulator = num
            chainHasValue = true
            chainOp = op
            currentNumber = null
            lastPushWasOperator = true
            return Result.success(chainAccumulator)
        }

        // We have a pending operation — evaluate it now (left-to-right, no precedence)
        if (chainOp != null && !lastPushWasOperator) {
            val result = applyBinary(chainOp!!, chainAccumulator, num)
            if (result.isFailure) return Result.failure(result.exceptionOrNull()!!)
            chainAccumulator = result.getOrThrow()
        }

        chainOp = op
        currentNumber = null
        lastPushWasOperator = true
        return Result.success(chainAccumulator)
    }

    private fun pushOperatorAos(op: BinaryOp): Result<Double?> {
        // Push the current number onto the output stack
        val num = currentNumber
        if (num != null) {
            outputStack.addLast(num)
            currentNumber = null
        } else if (lastPushWasOperator) {
            // Operator pressed twice in a row — just replace the previous operator
            if (operatorStack.isNotEmpty() && operatorStack.last() is Token.Op) {
                operatorStack.removeLast()
            }
            operatorStack.addLast(Token.Op(op))
            lastPushWasOperator = true
            return Result.success(null)
        }

        // Shunting-yard: pop operators with higher (or equal for left-assoc) precedence
        while (operatorStack.isNotEmpty()) {
            val top = operatorStack.last()
            if (top is Token.LeftParen) break
            val topOp = (top as Token.Op).op
            val topPrec = precedence(topOp)
            val curPrec = precedence(op)
            if (topPrec > curPrec || (topPrec == curPrec && !isRightAssociative(op))) {
                val result = applyTopOperator()
                if (result.isFailure) return Result.failure(result.exceptionOrNull()!!)
            } else {
                break
            }
        }

        operatorStack.addLast(Token.Op(op))
        lastPushWasOperator = true

        // Return the current top of the output stack as display value
        val display = outputStack.lastOrNull()
        return Result.success(display)
    }

    fun openParen() {
        if (mode != ArithmeticMode.AOS) return

        // If there is a current number without a preceding operator, treat as implicit multiply?
        // On a real BA II Plus, opening paren just starts a new sub-expression.
        // If an operator was just pushed, fine. If a number is pending, push it and assume multiply.
        // Actually the real calculator requires explicit operator. We just push the paren.
        if (currentNumber != null && !lastPushWasOperator) {
            // Push the pending number
            outputStack.addLast(currentNumber!!)
            currentNumber = null
        }

        operatorStack.addLast(Token.LeftParen)
        lastPushWasOperator = false
    }

    fun closeParen(): Result<Double?> {
        if (mode != ArithmeticMode.AOS) return Result.success(null)

        // Push pending number
        val num = currentNumber
        if (num != null) {
            outputStack.addLast(num)
            currentNumber = null
        }

        // Pop and apply until we find the matching left paren
        while (operatorStack.isNotEmpty()) {
            val top = operatorStack.last()
            if (top is Token.LeftParen) {
                operatorStack.removeLast()
                lastPushWasOperator = false
                val display = outputStack.lastOrNull()
                return Result.success(display)
            }
            val result = applyTopOperator()
            if (result.isFailure) return Result.failure(result.exceptionOrNull()!!)
        }

        // No matching left paren found — just return current value (BA II Plus is lenient)
        val display = outputStack.lastOrNull()
        return Result.success(display)
    }

    fun evaluate(): Result<Double> {
        return when (mode) {
            ArithmeticMode.CHAIN -> evaluateChain()
            ArithmeticMode.AOS -> evaluateAos()
        }
    }

    private fun evaluateChain(): Result<Double> {
        val num = currentNumber ?: chainAccumulator

        if (!chainHasValue) {
            return Result.success(num)
        }

        if (chainOp != null) {
            val right = currentNumber ?: chainAccumulator
            val result = applyBinary(chainOp!!, chainAccumulator, right)
            if (result.isFailure) return result
            chainAccumulator = result.getOrThrow()
        }

        val finalResult = chainAccumulator
        // Reset for next expression but keep the result available
        chainOp = null
        currentNumber = finalResult
        chainHasValue = false
        lastPushWasOperator = false
        return validateResult(finalResult)
    }

    private fun evaluateAos(): Result<Double> {
        // Push pending number
        val num = currentNumber
        if (num != null) {
            outputStack.addLast(num)
            currentNumber = null
        }

        // Apply all remaining operators (discard unmatched left parens)
        while (operatorStack.isNotEmpty()) {
            val top = operatorStack.last()
            if (top is Token.LeftParen) {
                operatorStack.removeLast()
                continue
            }
            val result = applyTopOperator()
            if (result.isFailure) return Result.failure(result.exceptionOrNull()!!)
        }

        val finalResult = outputStack.removeLastOrNull() ?: 0.0
        outputStack.clear()
        operatorStack.clear()
        currentNumber = finalResult
        lastPushWasOperator = false
        return validateResult(finalResult)
    }

    // --------------- unary operations (static) ----------

    companion object {

        fun sqrt(x: Double): Result<Double> {
            if (x < 0.0) return Result.failure(CalcException(CalculatorError.DOMAIN_ERROR))
            val r = kotlin.math.sqrt(x)
            return validateStatic(r)
        }

        fun square(x: Double): Result<Double> {
            val r = x * x
            return validateStatic(r)
        }

        fun reciprocal(x: Double): Result<Double> {
            if (x == 0.0) return Result.failure(CalcException(CalculatorError.DIVIDE_BY_ZERO))
            val r = 1.0 / x
            return validateStatic(r)
        }

        fun ln(x: Double): Result<Double> {
            if (x <= 0.0) return Result.failure(CalcException(CalculatorError.DOMAIN_ERROR))
            val r = kotlin.math.ln(x)
            return validateStatic(r)
        }

        fun exp(x: Double): Result<Double> {
            val r = kotlin.math.exp(x)
            return validateStatic(r)
        }

        /**
         * Returns x% of base.
         * For example percent(5.0, 200.0) = 10.0  (5% of 200)
         */
        fun percent(x: Double, base: Double): Double {
            return x / 100.0 * base
        }

        fun negate(x: Double): Double {
            return -x
        }

        fun sin(x: Double, radians: Boolean = false): Result<Double> {
            val angle = if (radians) x else Math.toRadians(x)
            return validateStatic(kotlin.math.sin(angle))
        }

        fun cos(x: Double, radians: Boolean = false): Result<Double> {
            val angle = if (radians) x else Math.toRadians(x)
            return validateStatic(kotlin.math.cos(angle))
        }

        fun tan(x: Double, radians: Boolean = false): Result<Double> {
            val angle = if (radians) x else Math.toRadians(x)
            val r = kotlin.math.tan(angle)
            if (r.isInfinite() || r.isNaN()) return Result.failure(CalcException(CalculatorError.DOMAIN_ERROR))
            return Result.success(r)
        }

        fun asin(x: Double, radians: Boolean = false): Result<Double> {
            if (x < -1.0 || x > 1.0) return Result.failure(CalcException(CalculatorError.DOMAIN_ERROR))
            val r = kotlin.math.asin(x)
            return Result.success(if (radians) r else Math.toDegrees(r))
        }

        fun acos(x: Double, radians: Boolean = false): Result<Double> {
            if (x < -1.0 || x > 1.0) return Result.failure(CalcException(CalculatorError.DOMAIN_ERROR))
            val r = kotlin.math.acos(x)
            return Result.success(if (radians) r else Math.toDegrees(r))
        }

        fun atan(x: Double, radians: Boolean = false): Result<Double> {
            val r = kotlin.math.atan(x)
            return Result.success(if (radians) r else Math.toDegrees(r))
        }

        // --------------- hyperbolic functions ----------------

        fun sinh(x: Double): Result<Double> {
            val r = kotlin.math.sinh(x)
            return validateStatic(r)
        }

        fun cosh(x: Double): Result<Double> {
            val r = kotlin.math.cosh(x)
            return validateStatic(r)
        }

        fun tanh(x: Double): Result<Double> {
            val r = kotlin.math.tanh(x)
            return validateStatic(r)
        }

        fun asinh(x: Double): Result<Double> {
            val r = kotlin.math.asinh(x)
            return validateStatic(r)
        }

        fun acosh(x: Double): Result<Double> {
            if (x < 1.0) return Result.failure(CalcException(CalculatorError.DOMAIN_ERROR))
            val r = kotlin.math.acosh(x)
            return validateStatic(r)
        }

        fun atanh(x: Double): Result<Double> {
            if (x <= -1.0 || x >= 1.0) return Result.failure(CalcException(CalculatorError.DOMAIN_ERROR))
            val r = kotlin.math.atanh(x)
            return validateStatic(r)
        }

        // --------------- factorial ---------------------------

        fun factorial(x: Double): Result<Double> {
            if (x < 0.0 || x != kotlin.math.floor(x)) {
                return Result.failure(CalcException(CalculatorError.DOMAIN_ERROR))
            }
            val n = x.toLong()
            if (n > 69) return Result.failure(CalcException(CalculatorError.OVERFLOW))
            var result = 1.0
            for (i in 2..n) {
                result *= i.toDouble()
            }
            return validateStatic(result)
        }

        // --------------- combinations & permutations ---------

        fun nCr(n: Double, r: Double): Result<Double> {
            if (n < 0.0 || r < 0.0 || n != kotlin.math.floor(n) || r != kotlin.math.floor(r)) {
                return Result.failure(CalcException(CalculatorError.DOMAIN_ERROR))
            }
            if (r > n) return Result.failure(CalcException(CalculatorError.DOMAIN_ERROR))
            val nFact = factorial(n).getOrElse { return Result.failure(it) }
            val rFact = factorial(r).getOrElse { return Result.failure(it) }
            val nrFact = factorial(n - r).getOrElse { return Result.failure(it) }
            val result = nFact / (rFact * nrFact)
            return validateStatic(result)
        }

        fun nPr(n: Double, r: Double): Result<Double> {
            if (n < 0.0 || r < 0.0 || n != kotlin.math.floor(n) || r != kotlin.math.floor(r)) {
                return Result.failure(CalcException(CalculatorError.DOMAIN_ERROR))
            }
            if (r > n) return Result.failure(CalcException(CalculatorError.DOMAIN_ERROR))
            val nFact = factorial(n).getOrElse { return Result.failure(it) }
            val nrFact = factorial(n - r).getOrElse { return Result.failure(it) }
            val result = nFact / nrFact
            return validateStatic(result)
        }

        // --------------- random ------------------------------

        fun rand(): Double = Math.random()

        // --------------- round -------------------------------

        fun round(x: Double, decimals: Int): Double {
            val factor = Math.pow(10.0, decimals.toDouble())
            return Math.round(x * factor).toDouble() / factor
        }

        // --------------- validation --------------------------

        private fun validateStatic(value: Double): Result<Double> {
            if (value.isInfinite()) return Result.failure(CalcException(CalculatorError.OVERFLOW))
            if (value.isNaN()) return Result.failure(CalcException(CalculatorError.DOMAIN_ERROR))
            return Result.success(value)
        }
    }
}
