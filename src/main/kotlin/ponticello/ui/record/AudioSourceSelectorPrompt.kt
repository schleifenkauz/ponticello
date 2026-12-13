package ponticello.ui.record

import fxutils.prompt.SimpleSelectorPrompt
import javafx.scene.control.Label
import javafx.scene.layout.Region
import ponticello.model.record.CaptureSource
import ponticello.model.record.LiveBufferRegistry

class AudioSourceSelectorPrompt(registry: LiveBufferRegistry) : SimpleSelectorPrompt<CaptureSource>(
    "Select audio input device", getOptions(registry)
) {
    override fun createCell(option: CaptureSource): Region =
        when (option) {
            is CaptureSource.None -> Label("<none>")
            is CaptureSource.Mixer -> Label("hw: ${option.name}")
            is CaptureSource.Jack -> Label("JACK: ${option.name}")
        }

    override fun extractText(option: CaptureSource): String = when (option) {
        CaptureSource.None -> "<none>"
        is CaptureSource.Mixer -> option.name
        is CaptureSource.Jack -> option.name
    }

    companion object {
        private fun getOptions(registry: LiveBufferRegistry): List<CaptureSource> {
//            val sampleRate = context[SuperColliderClient].sampleRate
//            return CaptureSource.Mixer.getAvailableSources(sampleRate)
            val takenSources = registry.map { obj -> obj.source }.toSet()
            return CaptureSource.Jack.getAvailableSources() - takenSources
        }
    }
}