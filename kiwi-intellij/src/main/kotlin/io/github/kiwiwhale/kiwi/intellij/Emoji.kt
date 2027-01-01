package io.github.kiwiwhale.kiwi.intellij

import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.module.ModuleUtilCore
import com.intellij.openapi.roots.ProjectFileIndex
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiElement
import com.intellij.psi.search.FilenameIndex
import com.intellij.psi.search.GlobalSearchScope
import java.awt.Component
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.Image
import java.awt.RenderingHints
import javax.swing.Icon
import javax.swing.ImageIcon
import org.jetbrains.kotlin.psi.*

private val IMAGES = listOf("png", "jpg", "jpeg", "gif", "webp")

/**
 * The images in `resources/emojis` that the code at [context] starts with, by the name they are uploaded under.
 * Another module may hold a file of the same name, so only what this module runs with counts, its own first.
 */
fun emojiFiles(context: PsiElement): Map<String, VirtualFile> {
    val project = context.project
    val module = ModuleUtilCore.findModuleForPsiElement(context)
    val file = context.containingFile?.originalFile?.virtualFile
    val tests = file != null && ProjectFileIndex.getInstance(project).isInTestSourceContent(file)
    val scope = module?.let { GlobalSearchScope.moduleRuntimeScope(it, tests) } ?: GlobalSearchScope.projectScope(project)
    return FilenameIndex.getVirtualFilesByName("emojis", scope)
        .filter { it.isDirectory && it.parent?.name == "resources" }
        // The later one wins below.
        .sortedBy { module != null && ModuleUtilCore.findModuleForFile(it, project) == module }
        .flatMap { it.children.asList() }
        .filter { !it.isDirectory && it.extension?.lowercase() in IMAGES }
        .associateBy { it.nameWithoutExtension }
}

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

private val LOG = Logger.getInstance("kiwi.emojis")

/** ImageIcon waits until the picture is loaded. A width of -1 means that it could not be. */
fun emojiImage(file: VirtualFile): Image? {
    val icon = ImageIcon(file.contentsToByteArray())
    if (icon.iconWidth > 0) return icon.image
    LOG.warn("Cannot draw ${file.path}")
    return null
}

/** An emoji drawn [size] wide and high. */
class EmojiIcon(private val image: Image, private val size: Int) : Icon {
    override fun getIconWidth() = size

    override fun getIconHeight() = size

    override fun paintIcon(component: Component?, g: Graphics, x: Int, y: Int) {
        val graphics = g.create() as Graphics2D
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            graphics.drawImage(image, x, y, size, size, null)
        } finally {
            graphics.dispose()
        }
    }
}
