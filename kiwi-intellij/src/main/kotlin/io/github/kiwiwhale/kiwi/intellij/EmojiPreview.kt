package io.github.kiwiwhale.kiwi.intellij

import com.intellij.codeHighlighting.TextEditorHighlightingPass
import com.intellij.codeHighlighting.TextEditorHighlightingPassFactory
import com.intellij.codeHighlighting.TextEditorHighlightingPassFactoryRegistrar
import com.intellij.codeHighlighting.TextEditorHighlightingPassRegistrar
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.EditorCustomElementRenderer
import com.intellij.openapi.editor.Inlay
import com.intellij.openapi.editor.markup.TextAttributes
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.ui.JBColor
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.Rectangle
import java.awt.Image
import java.awt.RenderingHints
import org.jetbrains.kotlin.psi.*

private val LOG = Logger.getInstance("kiwi.emojis")

/** Shows the picture of an emoji inside the code, right after its name in `emojis.of("name")`. */
class EmojiPreviewFactory : TextEditorHighlightingPassFactory, TextEditorHighlightingPassFactoryRegistrar {
    override fun registerHighlightingPassFactory(registrar: TextEditorHighlightingPassRegistrar, project: Project) {
        // Shows in idea.log that this build of the plugin is the one installed.
        LOG.info("emoji preview is on")
        registrar.registerTextEditorHighlightingPass(
            this, TextEditorHighlightingPassRegistrar.Anchor.LAST, -1, false, false,
        )
    }

    override fun createHighlightingPass(file: PsiFile, editor: Editor): TextEditorHighlightingPass? =
        if (file is KtFile && file.usesKiwi()) EmojiPreviewPass(file, editor) else null
}

private class EmojiPreviewPass(private val file: KtFile, private val editor: Editor) :
    TextEditorHighlightingPass(file.project, editor.document) {

    private var found = emptyList<Triple<Int, VirtualFile, Image?>>()

    override fun doCollectInformation(progress: ProgressIndicator) {
        found = emptyList()
        if (!KiwiSettings.icons) return
        val names = PsiTreeUtil.collectElementsOfType(file, KtCallExpression::class.java).mapNotNull { it.emojiName() } +
            PsiTreeUtil.collectElementsOfType(file, KtArrayAccessExpression::class.java).mapNotNull { it.emojiName() }
        if (names.isEmpty()) return
        val files = emojiFiles(file)
        found = names.mapNotNull { argument ->
            val image = argument.literal()?.let(files::get) ?: return@mapNotNull null
            Triple(argument.textRange.endOffset, image, emojiImage(image))
        }
        LOG.info("${file.name}: ${names.size} names, ${files.size} images, ${found.count { it.third != null }} drawn")
    }

    override fun doApplyInformationToEditor() {
        val inlays = editor.inlayModel
        inlays.getInlineElementsInRange(0, editor.document.textLength, EmojiRenderer::class.java)
            .forEach(Disposer::dispose)
        found.forEach { (offset, file, image) -> inlays.addInlineElement(offset, true, EmojiRenderer(file, image)) }
    }
}

/** Draws the picture as high as the text line, or an empty box when the file is not a picture Java can read. */
internal class EmojiRenderer(val file: VirtualFile, val image: Image?) : EditorCustomElementRenderer {
    private fun size(inlay: Inlay<*>) = (inlay.editor.lineHeight - 4).coerceAtLeast(10)

    override fun calcWidthInPixels(inlay: Inlay<*>): Int = size(inlay) + 4

    override fun paint(inlay: Inlay<*>, g: Graphics, targetRegion: Rectangle, textAttributes: TextAttributes) {
        val graphics = g.create() as Graphics2D
        try {
            val size = size(inlay)
            val left = targetRegion.x + 2
            val top = targetRegion.y + (targetRegion.height - size) / 2
            if (image == null) {
                graphics.color = JBColor.GRAY
                graphics.drawRect(left, top, size - 1, size - 1)
            } else {
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
                graphics.drawImage(image, left, top, size, size, null)
            }
        } finally {
            graphics.dispose()
        }
    }
}
