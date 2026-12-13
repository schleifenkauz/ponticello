package ponticello.model.instr

import bundles.PublicProperty
import bundles.publicProperty
import bundles.set
import hextant.context.Context
import javafx.scene.paint.Color
import ponticello.impl.json
import ponticello.model.obj.SuperColliderObject
import ponticello.model.registry.SuperColliderObjectRegistry
import ponticello.sc.ControlSpec
import ponticello.sc.client.SuperColliderClient
import ponticello.sc.client.getArgument
import ponticello.ui.registry.ParameterDefList
import reaktive.value.now
import reaktive.value.reactiveVariable

class InstrumentRegistry(
    override val objects: MutableList<InstrumentObject>,
) : SuperColliderObjectRegistry<InstrumentObject>() {
    override val liveCycleType: SuperColliderObject.LiveCycleType
        get() = SuperColliderObject.LiveCycleType.InterpreterBoot

    override val objectType: String
        get() = "Instrument"

    override fun initialize(context: Context) {
        context[InstrumentRegistry] = this
        super.initialize(context)
        context[SuperColliderClient].addListener("/register_synth_def") { _, msg ->
            val name = msg.getArgument<String>(0, "SynthDef Name") ?: return@addListener
            val specs = msg.getArgument<String>(1, "SynthDef Specs") ?: return@addListener
            val color = msg.getArgument<String>(2, "SynthDef Color") ?: return@addListener
            registerSynthDef(name, specs, color)
        }
    }

    override fun add(obj: InstrumentObject, idx: Int, allowOverwrite: Boolean) {
        val old = getOrNull(obj.name.now)
        if (!allowOverwrite || old == null) {
            super.add(obj, idx, false)
        } else if (obj is ReferencedSynthDefObject && old is ReferencedSynthDefObject) {
            val newParameterNames = obj.parameters.mapTo(mutableSetOf()) { it.name.now }
            for (param in old.parameters.toList()) {
                if (param.name.now !in newParameterNames) {
                    old.parameters.remove(param)
                }
            }
            for (param in obj.parameters) {
                val oldParam = old.parameters.getOrNull(param.name.now)
                if (oldParam != null) {
                    oldParam.spec.set(param.spec.now)
                } else {
                    old.parameters.add(param, old.parameters.size)
                }
            }
            client.run("SoundProcess.updatedInstrument(${obj.superColliderName})")
        }
    }

    private fun registerSynthDef(name: String, specsJson: String, color: String) {
        val specs: Map<String, ControlSpec> = json.decodeFromString(specsJson)
        val parameters = specs.mapTo(mutableListOf()) { (name, spec) -> ParameterDefObject(name, spec) }
        val synthDef = ReferencedSynthDefObject(
            name, ParameterDefList(parameters),
            reactiveVariable(Color.web(color))
        )
        add(synthDef, allowOverwrite = true)
    }

    override fun getOrNull(name: String) = when (name) {
        MidiInstrument.name.now -> MidiInstrument
        else -> super.getOrNull(name)
    }

    companion object : PublicProperty<InstrumentRegistry> by publicProperty("InstrumentRegistry") {
        fun createDefault(): InstrumentRegistry = InstrumentRegistry(mutableListOf())
    }
}