package io.github.kiwiwhale.kiwi.intellij

import com.intellij.ide.actions.CreateFileFromTemplateAction
import com.intellij.ide.actions.CreateFileFromTemplateDialog
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiDirectory

/** New | Kiwi File: a component, a command or a test. */
class NewKiwiFileAction :
    CreateFileFromTemplateAction("Kiwi File", "Create a component, command or test", Icons.bird), DumbAware {
    override fun buildDialog(project: Project, directory: PsiDirectory, builder: CreateFileFromTemplateDialog.Builder) {
        builder.setTitle("New Kiwi File")
            .addKind("Component", Icons.slice, "Kiwi Component")
            .addKind("Command", Icons.bird, "Kiwi Command")
            .addKind("Test", Icons.test, "Kiwi Test")
    }

    override fun getActionName(directory: PsiDirectory, newName: String, templateName: String): String = "Create $newName"
}
