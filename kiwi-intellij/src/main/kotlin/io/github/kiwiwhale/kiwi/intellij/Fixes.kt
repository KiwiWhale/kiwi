package io.github.kiwiwhale.kiwi.intellij

import com.intellij.codeInsight.intention.preview.IntentionPreviewInfo
import com.intellij.codeInspection.LocalQuickFix
import com.intellij.codeInspection.ProblemDescriptor
import com.intellij.openapi.project.Project
import com.intellij.psi.codeStyle.CodeStyleManager
import com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.psi.*
import org.jetbrains.kotlin.resolve.ImportPath

private const val BUTTON = "io.github.kiwiwhale.kiwi.discord.annotation.Button"
private const val CONTEXT = "io.github.kiwiwhale.kiwi.discord.context.ComponentContext"

class LowerCaseFix(private val name: String) : LocalQuickFix {
    override fun getFamilyName() = "Make the command name lower case"

    override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
        descriptor.psiElement.replace(KtPsiFactory(project).createExpression("\"$name\""))
    }
}

/** Writes the `@Button` function into the class that sends the button. */
class CreateButtonFix(private val id: String) : LocalQuickFix {
    override fun getFamilyName() = "Create a @Button handler"

    override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
        val type = PsiTreeUtil.getParentOfType(descriptor.psiElement, KtClass::class.java) ?: return
        val body = type.body ?: return
        val file = type.containingKtFile
        val factory = KtPsiFactory(project)
        val words = id.split(Regex("[^A-Za-z0-9]+")).filter { it.isNotEmpty() }
        val name = "on" + words.joinToString("") { it.replaceFirstChar(Char::uppercase) }.ifEmpty { "Click" }
        body.addBefore(factory.createNewLine(), body.rBrace)
        val added = body.addBefore(
            factory.createFunction("@Button(\"$id\")\nsuspend fun $name(context: ComponentContext) {\ncontext.reply(\"\")\n}"),
            body.rBrace,
        )
        body.addBefore(factory.createNewLine(), body.rBrace)
        CodeStyleManager.getInstance(project).reformat(added)
        listOf(BUTTON, CONTEXT).forEach { addImport(file, factory, it) }
    }

    private fun addImport(file: KtFile, factory: KtPsiFactory, name: String) {
        val wanted = setOf(name, name.substringBeforeLast('.') + ".*")
        if (file.importDirectives.any { it.importPath?.pathStr in wanted }) return
        val list = file.importList ?: return
        list.add(factory.createNewLine())
        list.add(factory.createImportDirective(ImportPath(FqName(name), false)))
    }
}

/** Adds the key to every lang file, with the key itself as the text to replace. */
class AddTranslationFix(private val key: String) : LocalQuickFix {
    override fun getFamilyName() = "Add the key to the lang files"

    // It writes other files, which a preview cannot show.
    override fun generatePreview(project: Project, previewDescriptor: ProblemDescriptor): IntentionPreviewInfo =
        IntentionPreviewInfo.EMPTY

    override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
        langFiles(project).forEach { it.addProperty(key, key) }
    }
}
