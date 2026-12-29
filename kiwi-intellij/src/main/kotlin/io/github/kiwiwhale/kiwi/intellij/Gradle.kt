package io.github.kiwiwhale.kiwi.intellij

import com.intellij.execution.Executor
import com.intellij.execution.executors.DefaultDebugExecutor
import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.externalSystem.model.execution.ExternalSystemTaskExecutionSettings
import com.intellij.openapi.externalSystem.util.ExternalSystemUtil
import com.intellij.openapi.project.DumbAwareAction
import javax.swing.Icon
import org.jetbrains.plugins.gradle.util.GradleConstants

/** Runs or debugs one Gradle task of the project at [path], or of the open project. */
class GradleAction(
    text: String,
    private val task: String,
    private val executor: Executor,
    private val path: String? = null,
    private val parameters: String = "",
    icon: Icon = if (executor is DefaultDebugExecutor) AllIcons.Actions.StartDebugger else AllIcons.Actions.Execute,
) : DumbAwareAction(text, null, icon) {
    override fun actionPerformed(event: AnActionEvent) {
        val project = event.project ?: return
        val settings = ExternalSystemTaskExecutionSettings()
        settings.externalSystemIdString = GradleConstants.SYSTEM_ID.id
        settings.externalProjectPath = path ?: project.basePath ?: return
        settings.taskNames = listOf(task)
        settings.scriptParameters = parameters
        ExternalSystemUtil.runTask(settings, executor.id, project, GradleConstants.SYSTEM_ID)
    }
}
