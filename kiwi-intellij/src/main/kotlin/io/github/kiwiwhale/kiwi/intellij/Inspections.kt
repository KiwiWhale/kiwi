package io.github.kiwiwhale.kiwi.intellij

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.openapi.project.Project
import com.intellij.openapi.roots.ProjectFileIndex
import com.intellij.psi.PsiElementVisitor
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import com.intellij.psi.util.PsiModificationTracker
import com.intellij.psi.util.PsiTreeUtil
import java.time.ZoneId
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.*
import org.jetbrains.kotlin.psi.psiUtil.containingClassOrObject

class CommandNameInspection : LocalInspectionTool() {
    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor = object : KtVisitorVoid() {
        override fun visitNamedFunction(function: KtNamedFunction) {
            val command = function.kiwiAnnotation(setOf("Command")) ?: return
            val name = command.argument("name", 0)
            name.literal()?.let { text ->
                val problem = commandNameProblem(text) ?: return@let
                val lower = text.lowercase()
                val fixable = lower != text && commandNameProblem(lower) == null
                holder.registerProblem(name!!, problem, *if (fixable) arrayOf(LowerCaseFix(lower)) else emptyArray())
            }
            val description = command.argument("description", 1)
            description.literal()?.let(::descriptionProblem)?.let { holder.registerProblem(description!!, it) }
        }
    }
}

class HandlerInspection : LocalInspectionTool() {
    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor = object : KtVisitorVoid() {
        override fun visitNamedFunction(function: KtNamedFunction) {
            val found = function.kiwiAnnotation(HANDLERS) ?: return
            val owner = function.containingClassOrObject as? KtClass ?: return
            val anchor = function.nameIdentifier ?: return
            if (owner.kiwiAnnotation(COMPONENTS) == null && !owner.isInterface() && !inTests(function)) {
                holder.registerProblem(anchor, "@${found.kiwiName} is only found in a class marked @Component")
            }
            if (function.hasModifier(KtTokens.PRIVATE_KEYWORD)) {
                holder.registerProblem(anchor, "kiwi can only call public functions")
            }
        }
    }
}

/** Tests register classes by hand, so nothing there has to be scanned. */
private fun inTests(element: KtElement): Boolean {
    val file = element.containingKtFile.virtualFile ?: return false
    return ProjectFileIndex.getInstance(element.project).isInTestSourceContent(file)
}

class TranslationKeyInspection : LocalInspectionTool() {
    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor = object : KtVisitorVoid() {
        override fun visitCallExpression(expression: KtCallExpression) {
            if (expression.callee != "t" || !expression.containingKtFile.usesKiwi()) return
            val argument = expression.valueArguments.firstOrNull()?.getArgumentExpression() ?: return
            val key = argument.literal() ?: return
            if (key.startsWith("kiwi.")) return
            val known = translations(expression.project).keys
            // Without lang files there is nothing to compare with.
            if (known.isNotEmpty() && key !in known) holder.registerProblem(argument, "No lang file has '$key'", AddTranslationFix(key))
        }
    }
}

class DashboardInspection : LocalInspectionTool() {
    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor = object : KtVisitorVoid() {
        override fun visitClass(klass: KtClass) {
            if (klass.kiwiAnnotation(setOf("Dashboard")) == null) return
            klass.primaryConstructorParameters.filterNot { it.hasDefaultValue() }.forEach {
                holder.registerProblem(it.nameIdentifier ?: it, "A @Dashboard setting needs a default value")
            }
        }
    }
}

class ButtonIdInspection : LocalInspectionTool() {
    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor = object : KtVisitorVoid() {
        override fun visitCallExpression(expression: KtCallExpression) {
            val file = expression.containingKtFile
            if (expression.callee != "button" || !file.usesKiwi()) return
            // A block after the id makes it the handler itself.
            if (expression.lambdaArguments.isNotEmpty()) return
            // Such a file waits for its own clicks, without a handler.
            if ("awaitComponent" in file.text) return
            val argument = expression.valueArguments.firstOrNull()?.getArgumentExpression() ?: return
            val id = argument.literal() ?: return
            if (id.startsWith("kiwi:")) return
            if (patterns(expression.project).none { idMatches(it, id) }) {
                holder.registerProblem(argument, "No handler answers the button '$id'", CreateButtonFix(id))
            }
        }
    }

    private fun patterns(project: Project): Set<String> =
        CachedValuesManager.getManager(project).getCachedValue(project) {
            val annotated = allOf<KtNamedFunction>(project)
                .mapNotNull { it.kiwiAnnotation(setOf("Button"))?.argument("id", 0).literal() }
            val blocks = kotlinFiles(project).filter { it.usesKiwi() }
                .flatMap { PsiTreeUtil.collectElementsOfType(it, KtCallExpression::class.java) }
                .filter { it.callee == "button" && it.lambdaArguments.isNotEmpty() }
                .mapNotNull { it.valueArguments.firstOrNull()?.getArgumentExpression().literal() }
            CachedValueProvider.Result.create((annotated + blocks).toSet(), PsiModificationTracker.MODIFICATION_COUNT)
        }
}

class ScheduleInspection : LocalInspectionTool() {
    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor = object : KtVisitorVoid() {
        override fun visitNamedFunction(function: KtNamedFunction) {
            function.kiwiAnnotation(setOf("Timeout"))?.let { check(it, "value", 0, ::timeoutProblem) }
            function.kiwiAnnotation(setOf("Panel"))?.let { check(it, "every", 1, ::panelProblem) }
            val found = function.kiwiAnnotation(setOf("Every", "Cron")) ?: return
            if (found.kiwiName == "Every") {
                check(found, "interval", 0) { intervalProblem(it) }
                check(found, "initialDelay", 1) { intervalProblem(it, allowZero = true) }
            } else {
                check(found, "value", 0, ::cronProblem)
                check(found, "zone", 1) { zone ->
                    if (zone.isEmpty() || runCatching { ZoneId.of(zone) }.isSuccess) null else "Unknown time zone '$zone'"
                }
            }
        }

        private fun check(entry: KtAnnotationEntry, name: String, position: Int, problem: (String) -> String?) {
            val argument = entry.argument(name, position) ?: return
            argument.literal()?.let(problem)?.let { holder.registerProblem(argument, it) }
        }
    }
}

class AutocompleteInspection : LocalInspectionTool() {
    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor = object : KtVisitorVoid() {
        override fun visitNamedFunction(function: KtNamedFunction) {
            val found = function.kiwiAnnotation(setOf("Autocomplete")) ?: return
            val target = found.argument("command", 0) ?: return
            val command = target.literal() ?: return
            val project = function.project
            val commands = allOf<KtNamedFunction>(project).mapNotNull { other ->
                other.kiwiAnnotation(setOf("Command"))?.let { it.argument("name", 0).literal() to other }
            }
            val slash = allOf<KtCallExpression>(project).filter { it.callee == "slash" }
                .map { it.valueArguments.firstOrNull()?.getArgumentExpression().literal() }
            val handler = commands.firstOrNull { it.first == command }?.second
            if (handler == null) {
                // A name that is not a plain string could be this one.
                if (command !in slash && null !in slash && commands.none { it.first == null }) {
                    holder.registerProblem(target, "No command is named '$command'")
                }
                return
            }
            val option = found.argument("option", 1) ?: return
            val wanted = option.literal() ?: return
            val names = handler.valueParameters
                .filter { it.typeReference.simpleName()?.endsWith("Context") != true }
                .map { parameter ->
                    val meta = parameter.kiwiAnnotation(setOf("Option"))
                    val named = meta?.argument("name", 1)
                    // Null when the name cannot be read here.
                    val written = if (named == null) "" else named.literal()
                    if (written == "") parameter.name?.let(::optionName) else written
                }
            if (null !in names && wanted !in names) {
                holder.registerProblem(option, "/$command has no option '$wanted'")
            }
        }
    }
}

class EmojiInspection : LocalInspectionTool() {
    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor = object : KtVisitorVoid() {
        override fun visitCallExpression(expression: KtCallExpression) = check(expression.emojiName())

        override fun visitArrayAccessExpression(expression: KtArrayAccessExpression) = check(expression.emojiName())

        private fun check(found: KtExpression?) {
            val argument = found ?: return
            val name = argument.literal() ?: return
            val known = emojiFiles(argument)
            // Without the folder the emojis may all come from the developer portal.
            if (known.isNotEmpty() && name !in known) {
                holder.registerProblem(argument, "No image in resources/emojis is named '$name'")
            }
        }
    }
}
