package io.github.kiwiwhale.kiwi.intellij

import com.intellij.openapi.project.Project
import com.intellij.openapi.util.IconLoader
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiManager
import com.intellij.psi.search.FileTypeIndex
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.idea.KotlinFileType
import org.jetbrains.kotlin.psi.*

object Icons {
    @JvmField val bird = IconLoader.getIcon("/icons/kiwi.svg", Icons::class.java)
    @JvmField val slice = IconLoader.getIcon("/icons/kiwiSlice.svg", Icons::class.java)
    @JvmField val test = IconLoader.getIcon("/icons/kiwiTest.svg", Icons::class.java)
}

private const val PACKAGE = "io.github.kiwiwhale.kiwi"

/** Classes that are created and injected. */
val COMPONENTS = setOf("Component", "Config", "KiwiApplication")

/** Functions that kiwi calls itself. */
val HANDLERS = setOf(
    "Command", "UserCommand", "MessageCommand", "TextCommand", "Button", "Select", "Modal", "Autocomplete",
    "Subscribe", "Post", "Panel", "Variable", "Options", "ExceptionHandler", "Task", "Every", "Cron",
    "OnStart", "OnStop", "EventListener", "Bean",
)

val TESTS = setOf("Test", "Setup", "Cleanup")

/** The imports are read instead of resolving names, which is quick and works while indexing. */
fun KtFile.usesKiwi(): Boolean = importDirectives.any { it.importPath?.pathStr?.startsWith(PACKAGE) == true }

/** The kiwi annotation of this name, not one from another library that happens to share it. */
fun KtDeclaration.kiwiAnnotation(names: Set<String>): KtAnnotationEntry? {
    val entry = annotationEntries.firstOrNull { it.shortName?.asString() in names } ?: return null
    val name = entry.shortName!!.asString()
    val imports = containingKtFile.importDirectives.mapNotNull { it.importPath?.pathStr }
    // An explicit import decides. Without one it has to come through a kiwi star import.
    val explicit = imports.firstOrNull { it.substringAfterLast('.') == name }
    val fromKiwi = explicit?.startsWith(PACKAGE)
        ?: imports.any { it.startsWith(PACKAGE) && it.endsWith(".*") }
    return entry.takeIf { fromKiwi }
}

/** Whether any annotation on this comes from kiwi, whatever it is for. */
fun KtDeclaration.hasKiwiAnnotation(): Boolean {
    if (annotationEntries.isEmpty()) return false
    val imports = containingKtFile.importDirectives.mapNotNull { it.importPath?.pathStr }
    val names = annotationEntries.mapNotNull { it.shortName?.asString() }
    return names.any { name ->
        val explicit = imports.firstOrNull { it.substringAfterLast('.') == name }
        explicit?.startsWith(PACKAGE)
            ?: (name !in STANDARD && imports.any { it.startsWith(PACKAGE) && it.endsWith(".annotation.*") })
    }
}

/** Kotlin's own annotations, which a kiwi star import does not provide. */
private val STANDARD = setOf("Suppress", "OptIn", "Deprecated", "Throws", "JvmName", "JvmStatic", "JvmField", "JvmInline")

// Not `name`: PsiElement has a getName() of its own, which is null here and would win.
val KtAnnotationEntry.kiwiName: String get() = shortName!!.asString()

/** The text of a string literal without `$` parts, or null. */
fun KtExpression?.literal(): String? {
    val template = this as? KtStringTemplateExpression ?: return null
    if (template.entries.any { it !is KtLiteralStringTemplateEntry }) return null
    return template.entries.joinToString("") { it.text }
}

fun KtAnnotationEntry.argument(name: String, position: Int): KtExpression? {
    val named = valueArguments.firstOrNull { it.getArgumentName()?.asName?.asString() == name }
    val argument = named ?: valueArguments.getOrNull(position)?.takeIf { it.getArgumentName() == null }
    return argument?.getArgumentExpression()
}

val KtCallExpression.callee: String? get() = calleeExpression?.text

fun KtTypeReference?.simpleName(): String? {
    var element = this?.typeElement
    if (element is KtNullableType) element = element.innerType
    return (element as? KtUserType)?.referencedName
}

fun kotlinFiles(project: Project): List<KtFile> {
    val manager = PsiManager.getInstance(project)
    return FileTypeIndex.getFiles(KotlinFileType.INSTANCE, GlobalSearchScope.projectScope(project))
        .mapNotNull { manager.findFile(it) as? KtFile }
}

/** Every [T] in the project's Kotlin files that use kiwi. */
inline fun <reified T : PsiElement> allOf(project: Project): List<T> = kotlinFiles(project)
    .filter { it.usesKiwi() }
    .flatMap { PsiTreeUtil.collectElementsOfType(it, T::class.java) }

/** The declaration and annotation when [leaf] is the `@` that starts it, where icons are put. */
fun annotationAt(leaf: PsiElement): Pair<KtDeclaration, KtAnnotationEntry>? {
    val entry = leaf.parent as? KtAnnotationEntry ?: return null
    if (PsiTreeUtil.getDeepestFirst(entry) != leaf) return null
    val declaration = PsiTreeUtil.getParentOfType(entry, KtDeclaration::class.java) ?: return null
    return declaration to entry
}
