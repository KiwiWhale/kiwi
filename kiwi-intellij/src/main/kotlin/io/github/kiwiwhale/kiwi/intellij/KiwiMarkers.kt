package io.github.kiwiwhale.kiwi.intellij

import com.intellij.codeInsight.daemon.RelatedItemLineMarkerInfo
import com.intellij.codeInsight.daemon.RelatedItemLineMarkerProvider
import com.intellij.codeInsight.navigation.NavigationGutterIconBuilder
import com.intellij.openapi.editor.markup.GutterIconRenderer
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.NotNullLazyValue
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiManager
import javax.swing.Icon
import org.jetbrains.kotlin.psi.*

/** Gutter icons that lead from a declaration to what it is connected with. */
class KiwiMarkers : RelatedItemLineMarkerProvider() {
    override fun collectNavigationMarkers(
        element: PsiElement, result: MutableCollection<in RelatedItemLineMarkerInfo<*>>,
    ) {
        if (element.firstChild != null || !KiwiSettings.icons) return
        fun mark(icon: Icon, tooltip: String, targets: () -> Collection<PsiElement>) {
            result.add(
                NavigationGutterIconBuilder.create(icon)
                    .setTargets(NotNullLazyValue.lazy { targets() })
                    .setTooltipText(tooltip)
                    .setEmptyPopupText("Nothing found")
                    .setAlignment(GutterIconRenderer.Alignment.RIGHT)
                    .createLineMarkerInfo(element),
            )
        }
        val project = element.project
        val call = (element.parent as? KtNameReferenceExpression)?.parent as? KtCallExpression
        val emoji = call?.emojiName().literal()
        if (emoji != null) {
            val file = emojiFiles(project)[emoji] ?: return
            mark(emojiIcon(file) ?: Icons.slice, "Emoji $emoji") { listOfNotNull(PsiManager.getInstance(project).findFile(file)) }
            return
        }
        annotationAt(element)?.let { (declaration, entry) ->
            if (declaration is KtClass && declaration.kiwiAnnotation(COMPONENTS) == entry) {
                val icon = if (declaration.kiwiAnnotation(COMPONENTS)?.kiwiName == "KiwiApplication") Icons.bird else Icons.slice
                mark(icon, "kiwi component: where it is injected") { injectionsOf(project, declaration) }
            }
            if (declaration is KtNamedFunction && declaration.kiwiAnnotation(HANDLERS) == entry) {
                mark(Icons.slice, "@${entry.kiwiName}: what it is connected with") { relatedTo(project, declaration, entry) }
            }
            return
        }
        // A constructor parameter has no annotation, so its name carries the icon.
        val parameter = element.parent as? KtParameter ?: return
        if (parameter.nameIdentifier != element) return
        val owner = (parameter.ownerFunction as? KtPrimaryConstructor)?.getContainingClassOrObject() ?: return
        if (owner.kiwiAnnotation(setOf("Component")) == null) return
        val type = parameter.typeReference.simpleName() ?: return
        if (providersOf(project, type, probe = true).isEmpty()) return
        mark(Icons.slice, "Injected by kiwi: what provides it") { providersOf(project, type) }
    }

    private fun injectionsOf(project: Project, type: KtClass): List<PsiElement> {
        val names = setOfNotNull(type.name) + type.superTypeListEntries.mapNotNull { it.typeReference.simpleName() }
        return allOf<KtClass>(project)
            .filter { it.kiwiAnnotation(setOf("Component")) != null }
            .flatMap { it.primaryConstructorParameters }
            .filter { it.typeReference.simpleName() in names }
    }

    /** `@Component` classes of this type and `@Bean` functions returning it. [probe] stops at classes. */
    private fun providersOf(project: Project, type: String, probe: Boolean = false): List<PsiElement> {
        val classes = allOf<KtClass>(project).filter { declaration ->
            declaration.kiwiAnnotation(COMPONENTS) != null && (declaration.name == type ||
                declaration.superTypeListEntries.any { it.typeReference.simpleName() == type })
        }
        if (probe && classes.isNotEmpty()) return classes
        return classes + allOf<KtNamedFunction>(project)
            .filter { it.kiwiAnnotation(setOf("Bean")) != null && it.typeReference.simpleName() == type }
    }

    private fun relatedTo(project: Project, function: KtNamedFunction, found: KtAnnotationEntry): List<PsiElement> =
        when (found.kiwiName) {
            "Command" -> {
                val command = found.argument("name", 0).literal()
                allOf<KtNamedFunction>(project).filter {
                    it.kiwiAnnotation(setOf("Autocomplete"))?.argument("command", 0).literal() == command
                }
            }
            "Autocomplete" -> {
                val command = found.argument("command", 0).literal()
                allOf<KtNamedFunction>(project).filter {
                    it.kiwiAnnotation(setOf("Command"))?.argument("name", 0).literal() == command
                }
            }
            "Button", "Select" -> callsWithId(project, found, setOf("button", "stringSelect", "userSelect", "roleSelect", "channelSelect", "mentionableSelect"))
            "Modal" -> callsWithId(project, found, setOf("showModal", "modal"))
            "EventListener" -> {
                val event = function.valueParameters.firstOrNull()?.typeReference.simpleName()
                allOf<KtCallExpression>(project).filter { call ->
                    call.callee == "publish" &&
                        (call.valueArguments.firstOrNull()?.getArgumentExpression() as? KtCallExpression)?.callee == event
                }
            }
            "Bean" -> {
                val type = function.typeReference.simpleName()
                allOf<KtClass>(project).flatMap { it.primaryConstructorParameters }
                    .filter { it.typeReference.simpleName() == type }
            }
            else -> emptyList()
        }

    private fun callsWithId(project: Project, found: KtAnnotationEntry, callees: Set<String>): List<PsiElement> {
        val pattern = found.argument("id", 0).literal() ?: return emptyList()
        return allOf<KtCallExpression>(project).filter { call ->
            call.callee in callees &&
                call.valueArguments.firstOrNull()?.getArgumentExpression().sample()?.let { idMatches(pattern, it) } == true
        }
    }

    /** "kick:$id" stands for any id that starts with "kick:". */
    private fun KtExpression?.sample(): String? {
        val template = this as? KtStringTemplateExpression ?: return null
        return template.entries.joinToString("") { if (it is KtLiteralStringTemplateEntry) it.text else "0" }
    }
}
