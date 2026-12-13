package ponticello.sc

import hextant.codegen.Choice
import hextant.context.Context
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.serialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import ponticello.impl.*
import ponticello.sc.client.ScWriter
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow

@Serializable(with = Warp.Serializer::class)
@Choice(initialValue = "Warp.Linear")
sealed class Warp : ScExpr {
    abstract fun mappingFunction(min: String, max: String): String

    abstract override fun toString(): String

    abstract val code: String

    final override fun code(writer: ScWriter, context: Context) {
        writer.append(code)
    }

    object Linear : Warp() {
        override val code: String
            get() = "\\lin"

        override fun toString(): String = "lin"

        override fun mappingFunction(min: String, max: String): String = "linlin(0, 1, $min, $max)"
    }

    object Exponential : Warp() {
        override fun toString(): String = "exp"

        override val code: String
            get() = "\\exp"

        override fun mappingFunction(min: String, max: String): String = "linexp(0, 1, $min, $max)"
    }

    data class Monomial(val exponent: Decimal) : Warp() {
        override fun toString(): String = "$exponent"

        override val code: String
            get() = exponent.toString()

        override fun mappingFunction(min: String, max: String): String =
            "lincurve(0, 0, $min, $max, $exponent)"
    }

    companion object {
        val entries get() = listOf(Linear, Exponential, Monomial(2.0.toDecimal()), Monomial(3.0.toDecimal()))
    }

    object Serializer : KSerializer<Warp> {
        override val descriptor: SerialDescriptor
            get() = serialDescriptor<String>()

        override fun serialize(encoder: Encoder, value: Warp) {
            encoder.encodeString(value.toString())
        }

        override fun deserialize(decoder: Decoder): Warp {
            val str = decoder.decodeString()
            return when {
                str == "lin" || str == "\\lin" || str == "linear" -> Linear
                str == "exp" || str == "\\exp" || str == "exponential" -> Exponential
                str.startsWith("x^") -> Monomial(str.drop(2).parseDecimal()!!)
                else -> throw IllegalArgumentException("Invalid warp string $str")
            }
        }
    }
}

val Warp.map
    get(): (Double) -> Double = when (this) {
        Warp.Linear -> { x -> x }
        Warp.Exponential -> { x -> ln(x) }
        is Warp.Monomial -> { x -> x.pow(1 / exponent.toDouble()) }
    }

val Warp.unmap
    get(): (Double) -> Double = when (this) {
        Warp.Linear -> { x -> x }
        Warp.Exponential -> { x -> exp(x) }
        is Warp.Monomial -> { x -> x.pow(exponent.toDouble()) }
    }

interface Transformation {
    val sourceRange: DecimalRange
    val targetRange: DoubleRange

    fun map(value: Double): Double
    fun unmap(value: Double): Double
}

data class IdentityTransformation(val range: DoubleRange) : Transformation {
    override val sourceRange: DecimalRange
        get() = range.asDecimal

    override val targetRange: DoubleRange
        get() = range

    override fun map(value: Double): Double = value

    override fun unmap(value: Double): Double = value
}

data class LinearTransformation(
    override val sourceRange: DecimalRange,
    override val targetRange: DoubleRange,
) : Transformation {
    private val factor = (targetRange.endInclusive - targetRange.start) / (sourceRange.endInclusive - targetRange.start)
    private val summand = targetRange.start - sourceRange.start

    override fun map(value: Double): Double = (value * factor + summand).value

    override fun unmap(value: Double): Double = (value / factor + summand).value
}

data class WarpTransformation(
    override val sourceRange: DecimalRange,
    val warp: Warp,
    override val targetRange: DoubleRange
) : Transformation {
    constructor(spec: NumericalControlSpec, targetRange: DoubleRange) : this(spec.range, spec.warp, targetRange)

    private val tdiff = targetRange.endInclusive - targetRange.start
    private val wmap = warp.map
    private val wunmap = warp.unmap
    private val fmin = wmap(sourceRange.start.toDouble())
    private val fmax = wmap(sourceRange.endInclusive.toDouble())
    private val fdiff = fmax - fmin

    override fun map(value: Double): Double = targetRange.start + (wmap(value) - fmin) * tdiff / fdiff

    override fun unmap(value: Double) = wunmap(((value - targetRange.start) * fdiff / tdiff) + fmin)
}
