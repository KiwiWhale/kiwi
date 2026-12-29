package io.github.kiwiwhale.kiwi.intellij

import com.intellij.codeInspection.InspectionSuppressor
import com.intellij.codeInspection.SuppressQuickFix
import com.intellij.psi.PsiElement
import org.jetbrains.kotlin.psi.*

private val UNUSED = setOf("unused", "UnusedSymbol")

/**
 * [KiwiUsage] is asked about the Java view, which a function taking a `Duration` or a value class lacks.
 * This looks at the Kotlin declaration itself.
 */
class KiwiSuppressor : InspectionSuppressor {
    override fun isSuppressedFor(element: PsiElement, toolId: String): Boolean {
        if (toolId !in UNUSED) return false
        val declaration = element as? KtDeclaration ?: element.parent as? KtDeclaration ?: return false
        if (declaration.hasKiwiAnnotation()) return true
        return when (declaration) {
            // An enum entry is a class too, so it comes first.
            is KtEnumEntry -> chosen(declaration)
            // A class of tests needs no annotation of its own.
            is KtClass -> declaration.declarations.any { it.kiwiAnnotation(TESTS) != null }
            is KtProperty -> declaration.isTopLevel && declaration.containingKtFile.usesKiwi() &&
                (declaration.initializer as? KtCallExpression)?.callee == "tests"
            else -> false
        }
    }

    override fun getSuppressActions(element: PsiElement?, toolId: String): Array<SuppressQuickFix> =
        SuppressQuickFix.EMPTY_ARRAY

    /** Discord's choice picks the entry, so no code names it. */
    private fun chosen(entry: KtEnumEntry): Boolean {
        val name = (entry.parent?.parent as? KtClass)?.name ?: return false
        val file = entry.containingKtFile
        return file.usesKiwi() && Regex("(<|:\\s*)$name\\b").containsMatchIn(file.text)
    }
}
