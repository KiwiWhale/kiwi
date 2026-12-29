package io.github.kiwiwhale.kiwi.intellij

import com.intellij.codeInsight.daemon.GutterIconNavigationHandler
import com.intellij.codeInsight.daemon.LineMarkerInfo
import com.intellij.codeInsight.daemon.LineMarkerProvider
import com.intellij.execution.executors.DefaultDebugExecutor
import com.intellij.execution.executors.DefaultRunExecutor
import com.intellij.ide.DataManager
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.editor.markup.GutterIconRenderer
import com.intellij.openapi.externalSystem.util.ExternalSystemApiUtil
import com.intellij.openapi.module.ModuleUtilCore
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.ui.awt.RelativePoint
import org.jetbrains.kotlin.psi.*
import org.jetbrains.kotlin.psi.psiUtil.containingClassOrObject

/** ▶ beside `@Test` functions, their classes and test blocks. Runs `gradle test -Pfilter=...`. */
class TestRunMarkers : LineMarkerProvider {
    override fun getLineMarkerInfo(element: PsiElement): LineMarkerInfo<*>? {
        // Markers belong on leaves.
        if (element.firstChild != null || !KiwiSettings.runButtons) return null
        val filter = filterFor(element) ?: return null
        val path = ModuleUtilCore.findModuleForPsiElement(element)
            ?.let { ExternalSystemApiUtil.getExternalProjectPath(it) } ?: return null
        val parameters = "\"-Pfilter=$filter\""
        val actions = DefaultActionGroup(
            GradleAction("Run '$filter'", "test", DefaultRunExecutor.getRunExecutorInstance(), path, parameters),
            GradleAction("Debug '$filter'", "test", DefaultDebugExecutor.getDebugExecutorInstance(), path, parameters),
        )
        val popup = GutterIconNavigationHandler<PsiElement> { event, _ ->
            JBPopupFactory.getInstance().createActionGroupPopup(
                null, actions, DataManager.getInstance().getDataContext(event.component),
                JBPopupFactory.ActionSelectionAid.SPEEDSEARCH, true,
            ).show(RelativePoint(event))
        }
        return LineMarkerInfo(
            element, element.textRange, Icons.test, { "Run $filter" }, popup,
            GutterIconRenderer.Alignment.RIGHT, { "Run test" },
        )
    }

    /** The text the runner filters by, which is "Suite.test". */
    private fun filterFor(leaf: PsiElement): String? {
        annotationAt(leaf)?.let { (declaration, entry) ->
            if (declaration !is KtNamedFunction || declaration.kiwiAnnotation(setOf("Test")) != entry) return null
            val owner = declaration.containingClassOrObject?.name ?: return null
            return "$owner.${declaration.name}"
        }
        val parent = leaf.parent
        // A test class has no annotation of its own, so its name carries the button.
        if (parent is KtClass && parent.nameIdentifier == leaf) {
            val tested = parent.declarations.any { it is KtNamedFunction && it.kiwiAnnotation(setOf("Test")) != null }
            return if (tested) "${parent.name}." else null
        }
        // The callee of tests("..."), botTests<Bot>("...") or test("...").
        val reference = parent as? KtNameReferenceExpression ?: return null
        val call = reference.parent as? KtCallExpression ?: return null
        if (call.calleeExpression != reference || !call.containingKtFile.usesKiwi()) return null
        val name = call.valueArguments.firstOrNull()?.getArgumentExpression().literal() ?: return null
        return when (call.callee) {
            "tests", "botTests" -> "$name."
            "test" -> suiteOf(call)?.let { "$it.$name" }
            else -> null
        }
    }

    private fun suiteOf(call: KtCallExpression): String? =
        generateSequence(PsiTreeUtil.getParentOfType(call, KtCallExpression::class.java)) {
            PsiTreeUtil.getParentOfType(it, KtCallExpression::class.java)
        }.firstOrNull { it.callee == "tests" || it.callee == "botTests" }
            ?.valueArguments?.firstOrNull()?.getArgumentExpression().literal()
}
