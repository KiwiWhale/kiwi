package io.github.kiwiwhale.kiwi.intellij

import com.intellij.lang.ASTNode
import com.intellij.lang.folding.FoldingBuilderEx
import com.intellij.lang.folding.FoldingDescriptor
import com.intellij.lang.properties.psi.PropertiesFile
import com.intellij.openapi.editor.Document
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiManager
import com.intellij.psi.search.FilenameIndex
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import com.intellij.psi.util.PsiModificationTracker
import com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtFile

/** The properties files in lang folders, with English last so that its texts win. */
fun langFiles(project: Project): List<PropertiesFile> {
    val manager = PsiManager.getInstance(project)
    return FilenameIndex.getAllFilesByExt(project, "properties", GlobalSearchScope.projectScope(project))
        .filter { it.parent?.name == "lang" }
        .sortedBy { it.name == "en.properties" }
        .mapNotNull { manager.findFile(it) as? PropertiesFile }
}

fun translations(project: Project): Map<String, String> =
    CachedValuesManager.getManager(project).getCachedValue(project) {
        val texts = langFiles(project)
            .flatMap { it.properties }
            .mapNotNull { property -> property.unescapedKey?.let { it to property.unescapedValue.orEmpty() } }
            .toMap()
        CachedValueProvider.Result.create(texts, PsiModificationTracker.MODIFICATION_COUNT)
    }

/** Shows `t("greeting")` as the text it stands for. Click to see the code again. */
class TranslationFolding : FoldingBuilderEx() {
    override fun buildFoldRegions(root: PsiElement, document: Document, quick: Boolean): Array<FoldingDescriptor> {
        val file = root as? KtFile ?: return emptyArray()
        if (quick || !KiwiSettings.folding || !file.usesKiwi()) return emptyArray()
        val texts = translations(file.project)
        return PsiTreeUtil.collectElementsOfType(file, KtCallExpression::class.java)
            .filter { it.callee == "t" }
            .mapNotNull { call ->
                val key = call.valueArguments.firstOrNull()?.getArgumentExpression().literal() ?: return@mapNotNull null
                val text = texts[key] ?: return@mapNotNull null
                val short = if (text.length > 60) text.take(60) + "…" else text
                FoldingDescriptor(call.node, call.textRange, null, "“$short”")
            }
            .toTypedArray()
    }

    override fun getPlaceholderText(node: ASTNode): String = "“…”"

    override fun isCollapsedByDefault(node: ASTNode) = true
}
