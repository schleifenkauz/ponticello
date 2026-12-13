package ponticello.ui.actions

import fxutils.actions.Action
import fxutils.prompt.SimpleSelectorPrompt
import fxutils.runFXWithTimeout
import ponticello.model.obj.project
import ponticello.model.project.scripts
import ponticello.sc.client.executeScript
import ponticello.ui.dock.AppLayout
import ponticello.ui.misc.CodePopup
import ponticello.ui.registry.ScriptRegistryPane
import ponticello.ui.registry.SimpleRegistrySelectorPrompt
import java.io.File

object ScriptActions : Action.Collector<AppLayout>({
    addAction("Open script") {
        shortcut("Ctrl+K")
        executes { layout ->
            val registry = layout.context.project.scripts
            val script = SimpleRegistrySelectorPrompt(registry, "Open script...")
                .showDialog(layout.scene.window) ?: return@executes
            val pane = layout.get<ScriptRegistryPane>()
            pane.showContent(script)
        }
    }
    addAction("Evaluate expression") {
        shortcut("Ctrl+Alt+K")
        executes { layout ->
            val popup = CodePopup.get(layout.context)
            popup.show(layout.scene.window)
            runFXWithTimeout(50) {
                popup.requestFocus()
            }
        }
    }
    addAction("Execute script from file") {
        shortcut("Ctrl+Alt+E")
        executes { layout ->
            val scripts = layout.context.project.projectDirectory.resolve("scripts")
                .listFiles().filter { it.isFile && it.extension == "scd" }
            val selector = SimpleSelectorPrompt("Select script to execute", scripts, File::getName)
            val script = selector.showDialog(layout.scene.window) ?: return@executes
            val client = layout.context.project.client
            client.executeScript(script)
        }
    }
})