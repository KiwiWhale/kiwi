package io.github.kiwiwhale.kiwi.intellij

import com.intellij.codeInsight.daemon.DaemonCodeAnalyzer
import com.intellij.ide.util.PropertiesComponent
import com.intellij.openapi.options.Configurable
import com.intellij.openapi.project.ProjectManager
import com.intellij.util.ui.FormBuilder
import javax.swing.JCheckBox
import javax.swing.JComponent
import javax.swing.JPanel
import kotlin.reflect.KMutableProperty0

/** What can be switched off. Inspections have their own switches under Editor | Inspections. */
object KiwiSettings {
    var icons: Boolean
        get() = read("kiwi.icons")
        set(value) = write("kiwi.icons", value)
    var runButtons: Boolean
        get() = read("kiwi.runButtons")
        set(value) = write("kiwi.runButtons", value)
    var folding: Boolean
        get() = read("kiwi.folding")
        set(value) = write("kiwi.folding", value)

    private fun read(key: String) = PropertiesComponent.getInstance().getBoolean(key, true)

    private fun write(key: String, value: Boolean) = PropertiesComponent.getInstance().setValue(key, value, true)
}

/** Settings | Tools | Kiwi. */
class KiwiConfigurable : Configurable {
    private val boxes: List<Pair<JCheckBox, KMutableProperty0<Boolean>>> = listOf(
        JCheckBox("Show icons beside components and handlers") to KiwiSettings::icons,
        JCheckBox("Show run buttons beside tests") to KiwiSettings::runButtons,
        JCheckBox("Fold t(\"key\") into its text") to KiwiSettings::folding,
    )

    override fun getDisplayName() = "Kiwi"

    override fun createComponent(): JComponent {
        val form = FormBuilder.createFormBuilder()
        boxes.forEach { (box, _) -> form.addComponent(box) }
        return form.addComponentFillVertically(JPanel(), 0).panel
    }

    override fun isModified(): Boolean = boxes.any { (box, setting) -> box.isSelected != setting.get() }

    override fun apply() {
        boxes.forEach { (box, setting) -> setting.set(box.isSelected) }
        ProjectManager.getInstance().openProjects.forEach { DaemonCodeAnalyzer.getInstance(it).restart("kiwi settings changed") }
    }

    override fun reset() {
        boxes.forEach { (box, setting) -> box.isSelected = setting.get() }
    }
}
