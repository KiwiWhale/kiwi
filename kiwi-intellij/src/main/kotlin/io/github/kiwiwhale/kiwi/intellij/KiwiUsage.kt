package io.github.kiwiwhale.kiwi.intellij

import com.intellij.codeInsight.daemon.ImplicitUsageProvider
import com.intellij.psi.PsiElement
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtDeclaration

/** What only kiwi calls or creates is used all the same. */
class KiwiUsage : ImplicitUsageProvider {
    override fun isImplicitUsage(element: PsiElement): Boolean {
        // The IDE asks with the Java view of a Kotlin declaration as often as with the declaration.
        val declaration = element.navigationElement as? KtDeclaration ?: return false
        if (declaration.hasKiwiAnnotation()) return true
        // A class of tests needs no annotation of its own.
        return declaration is KtClassOrObject && declaration.declarations.any { it.kiwiAnnotation(TESTS) != null }
    }

    override fun isImplicitRead(element: PsiElement) = false

    override fun isImplicitWrite(element: PsiElement) = false
}
