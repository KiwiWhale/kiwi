package io.github.kiwiwhale.kiwi.intellij

import com.intellij.ide.impl.ProjectUtil
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.fileChooser.FileChooser
import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.ui.Messages
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipInputStream
import kotlin.io.path.exists

/** Unpacks the template into an empty folder and opens it. */
class NewBotAction : AnAction() {
    override fun actionPerformed(event: AnActionEvent) {
        val descriptor = FileChooserDescriptorFactory.createSingleFolderDescriptor()
            .withTitle("New Kiwi Bot").withDescription("Choose an empty folder for the bot")
        val folder = FileChooser.chooseFile(descriptor, event.project, null)?.toNioPath() ?: return
        if (Files.list(folder).use { it.findAny().isPresent }) {
            Messages.showErrorDialog(event.project, "The folder is not empty.", "New Kiwi Bot")
            return
        }
        try {
            unpack(folder)
        } catch (e: IOException) {
            Messages.showErrorDialog(event.project, "Could not write the bot: ${e.message}", "New Kiwi Bot")
            return
        }
        ProjectUtil.openOrImport(folder, event.project, false)
    }

    private fun unpack(folder: Path) {
        val resource = javaClass.getResourceAsStream("/template.zip") ?: throw IOException("template.zip is missing")
        ZipInputStream(resource).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val target = folder.resolve(entry.name).normalize()
                if (!target.startsWith(folder)) throw IOException("Unexpected path ${entry.name}")
                if (entry.isDirectory) {
                    Files.createDirectories(target)
                } else {
                    Files.createDirectories(target.parent)
                    Files.copy(zip, target)
                }
            }
        }
        val gradlew = folder.resolve("gradlew")
        if (gradlew.exists()) gradlew.toFile().setExecutable(true)
    }
}
