package io.github.kiwiwhale.kiwi.intellij

import com.intellij.codeInsight.navigation.actions.GotoDeclarationHandler
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.event.EditorMouseEvent
import com.intellij.openapi.editor.event.EditorMouseListener
import com.intellij.openapi.editor.event.EditorMouseMotionListener
import com.intellij.openapi.editor.ex.EditorEx
import com.intellij.openapi.fileEditor.OpenFileDescriptor
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiManager
import com.intellij.psi.util.PsiTreeUtil
import java.awt.Cursor
import java.awt.event.MouseEvent
import org.jetbrains.kotlin.psi.*

private val EditorMouseEvent.emoji: EmojiRenderer? get() = inlay?.renderer as? EmojiRenderer

/** A click on the picture opens its file. */
class EmojiClick : EditorMouseListener {
    override fun mouseClicked(event: EditorMouseEvent) {
        val file = event.emoji?.file ?: return
        val project = event.editor.project ?: return
        if (event.mouseEvent.button != MouseEvent.BUTTON1 || !file.isValid) return
        OpenFileDescriptor(project, file).navigate(true)
        event.consume()
    }
}

/** The hand cursor over a picture, to show that it can be clicked. */
class EmojiCursor : EditorMouseMotionListener {
    override fun mouseMoved(event: EditorMouseEvent) {
        val editor = event.editor as? EditorEx ?: return
        val cursor = event.emoji?.let { Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) }
        editor.setCustomCursor(EmojiCursor::class.java, cursor)
    }
}

/** Go to Declaration on the name in `emojis.of("name")` or on the key in `t("key")`. */
class KiwiGoto : GotoDeclarationHandler {
    override fun getGotoDeclarationTargets(element: PsiElement?, offset: Int, editor: Editor?): Array<PsiElement>? {
        val text = PsiTreeUtil.getParentOfType(element, KtStringTemplateExpression::class.java) ?: return null
        val call = PsiTreeUtil.getParentOfType(text, KtCallExpression::class.java)
        val access = PsiTreeUtil.getParentOfType(text, KtArrayAccessExpression::class.java)
        val name = text.literal() ?: return null
        if (call?.emojiName() == text || access?.emojiName() == text) {
            val file = emojiFiles(text)[name] ?: return null
            return PsiManager.getInstance(text.project).findFile(file)?.let { arrayOf<PsiElement>(it) }
        }
        val isKey = call?.callee == "t" && call.valueArguments.firstOrNull()?.getArgumentExpression() == text
        if (!isKey || !text.containingKtFile.usesKiwi()) return null
        // One place for each language: the IDE asks which.
        val places = langFiles(text.project).mapNotNull { it.findPropertyByKey(name)?.psiElement }
        return places.takeIf { it.isNotEmpty() }?.toTypedArray()
    }
}
