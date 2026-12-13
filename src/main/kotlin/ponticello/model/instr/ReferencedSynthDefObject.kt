package ponticello.model.instr

import hextant.context.Context
import javafx.scene.paint.Color
import kotlinx.serialization.Serializable
import ponticello.impl.ColorSerializer
import ponticello.model.obj.AbstractNamedObject
import ponticello.sc.client.ScWriter
import ponticello.ui.registry.ParameterDefList
import reaktive.value.ReactiveValue
import reaktive.value.ReactiveVariable
import reaktive.value.now
import reaktive.value.reactiveValue

@Serializable
class ReferencedSynthDefObject(
    private val _name: String,
    override val parameters: ParameterDefList,
    override val color: ReactiveVariable<@Serializable(with = ColorSerializer::class) Color>,
) : SynthDefObject, AbstractNamedObject() {
    override fun initialize(context: Context) {
        super.initialize(context)
        parameters.initialize(context)
    }

    override fun sync() {}

    override fun ScWriter.createObject() {
        +"if ($superColliderName.isNil) { $superColliderName = SynthInstrument(\\${name.now}) }"
    }

    override fun ScWriter.freeObject() {}

    override val name: ReactiveValue<String>
        get() = reactiveValue(_name)

    override fun toString(): String = "ReferencedSynthDef #$name"
}