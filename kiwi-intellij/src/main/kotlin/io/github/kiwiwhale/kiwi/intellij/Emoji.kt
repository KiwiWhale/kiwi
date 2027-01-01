package io.github.kiwiwhale.kiwi.intellij

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.search.FilenameIndex
import com.intellij.psi.search.GlobalSearchScope
import java.awt.Image
import javax.imageio.ImageIO
import javax.swing.Icon
import javax.swing.ImageIcon
import org.jetbrains.kotlin.psi.*

private val IMAGES = listOf("png", "jpg", "jpeg", "gif", "webp")

/** The images in `resources/emojis`, by the name they are uploaded under. */
fun emojiFiles(project: Project): Map<String, VirtualFile> = IMAGES
    .flatMap { FilenameIndex.getAllFilesByExt(project, it, GlobalSearchScope.projectScope(project)) }
    .filter { it.parent?.name == "emojis" && it.parent?.parent?.name == "resources" }
    .associateBy { it.nameWithoutExtension }

private fun KtExpression?.isEmojis(): Boolean =
    this != null && text.substringAfterLast('.').contains("emoji", ignoreCase = true) && containingKtFile.usesKiwi()

/** The name in `emojis.of("name")`. */
fun KtCallExpression.emojiName(): KtExpression? {
    val qualified = parent as? KtQualifiedExpression ?: return null
    if (callee != "of" || qualified.selectorExpression != this || !qualified.receiverExpression.isEmojis()) return null
    return valueArguments.singleOrNull()?.getArgumentExpression()
}

/** The name in `emojis["name"]`. */
fun KtArrayAccessExpression.emojiName(): KtExpression? =
    if (arrayExpression.isEmojis()) indexExpressions.singleOrNull() else null

/** A small picture of the emoji, or null when Java cannot read the format. */
fun emojiIcon(file: VirtualFile): Icon? = runCatching {
    file.inputStream.use { ImageIO.read(it) }?.let { ImageIcon(it.getScaledInstance(14, 14, Image.SCALE_SMOOTH)) }
}.getOrNull()
