package io.github.kiwiwhale.kiwi.intellij

import com.intellij.codeInsight.daemon.ImplicitUsageProvider
import com.intellij.psi.PsiElement
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtDeclaration
import org.jetbrains.kotlin.psi.KtNamedFunction

/** What only kiwi calls or creates is used all the same. */
class KiwiUsage : ImplicitUsageProvider {
    override fun isImplicitUsage(element: PsiElement): Boolean {
        // The IDE asks with the Java view of a Kotlin declaration as often as with the declaration.
        val declaration = element.navigationElement as? KtDeclaration ?: return false
        return when (declaration) {
            is KtNamedFunction -> declaration.kiwiAnnotation(HANDLERS + TESTS) != null
            is KtClassOrObject -> declaration.kiwiAnnotation(COMPONENTS) != null ||
                declaration.declarations.any { it is KtNamedFunction && it.kiwiAnnotation(setOf("Test")) != null }
            else -> false
        }
    }

    override fun isImplicitRead(element: PsiElement) = false

    override fun isImplicitWrite(element: PsiElement) = false
}
