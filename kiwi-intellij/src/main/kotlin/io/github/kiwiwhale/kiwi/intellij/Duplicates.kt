package io.github.kiwiwhale.kiwi.intellij

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.openapi.module.ModuleUtilCore
import com.intellij.openapi.project.Project
import com.intellij.openapi.roots.ProjectFileIndex
import com.intellij.psi.PsiElementVisitor
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import com.intellij.psi.util.PsiModificationTracker
import org.jetbrains.kotlin.psi.*

private val UNIQUE = setOf("Command", "UserCommand", "MessageCommand", "TextCommand", "Button", "Select", "Modal")

/** What must be unique in one bot, or null. Tests are left out: each may start a bot of its own. */
private fun claim(function: KtNamedFunction): Pair<String, KtExpression>? {
    val found = function.kiwiAnnotation(UNIQUE) ?: return null
    val argument = found.argument(if (found.kiwiName in setOf("Button", "Select", "Modal")) "id" else "name", 0)
    val value = argument.literal()?.takeIf { it.isNotEmpty() } ?: return null
    val file = function.containingKtFile.virtualFile ?: return null
    if (ProjectFileIndex.getInstance(function.project).isInTestSourceContent(file)) return null
    val module = ModuleUtilCore.findModuleForPsiElement(function)?.name.orEmpty()
    return "$module ${claimKey(found.kiwiName, value)}" to argument!!
}

private fun claims(project: Project): Map<String, Int> =
    CachedValuesManager.getManager(project).getCachedValue(project) {
        val counts = allOf<KtNamedFunction>(project).mapNotNull { claim(it)?.first }.groupingBy { it }.eachCount()
        CachedValueProvider.Result.create(counts, PsiModificationTracker.MODIFICATION_COUNT)
    }

class DuplicateInspection : LocalInspectionTool() {
    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor = object : KtVisitorVoid() {
        override fun visitNamedFunction(function: KtNamedFunction) {
            val (key, argument) = claim(function) ?: return
            if ((claims(function.project)[key] ?: 0) > 1) {
                holder.registerProblem(argument, "Declared more than once, so the bot would not start")
            }
        }
    }
}
