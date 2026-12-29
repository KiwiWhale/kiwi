package io.github.kiwiwhale.kiwi.intellij

import com.intellij.execution.RunContentExecutor
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.process.KillableColoredProcessHandler
import com.intellij.execution.process.ProcessTerminatedListener
import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.util.SystemInfo
import java.io.File

/** `./gradlew run` in a console of its own, which shows what the bot prints and nothing else. */
class RunBotAction : DumbAwareAction("Run Bot", "Run ./gradlew run in this project", AllIcons.Actions.Execute) {
    override fun actionPerformed(event: AnActionEvent) {
        event.project?.let(::start)
    }

    private fun start(project: Project) {
        val directory = project.basePath ?: return
        val wrapper = File(directory, if (SystemInfo.isWindows) "gradlew.bat" else "gradlew")
        if (!wrapper.isFile) {
            Messages.showErrorDialog(project, "There is no Gradle wrapper in $directory.", "Run Bot")
            return
        }
        val command = GeneralCommandLine(wrapper.absolutePath, "run", "--quiet", "--console=plain")
            .withWorkDirectory(directory)
            // kiwi colors its output when it sees a terminal that can show it.
            .withEnvironment("TERM", "xterm-256color")
            .withCharset(Charsets.UTF_8)
        val process = KillableColoredProcessHandler(command)
        ProcessTerminatedListener.attach(process)
        RunContentExecutor(project, process)
            .withTitle("Kiwi Bot: ${project.name}")
            .withActivateToolWindow(true)
            .withStop({ process.destroyProcess() }, { !process.isProcessTerminated })
            .withRerun {
                process.destroyProcess()
                process.waitFor(5000)
                start(project)
            }
            .run()
    }
}
