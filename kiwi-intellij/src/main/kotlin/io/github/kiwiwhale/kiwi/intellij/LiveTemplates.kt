package io.github.kiwiwhale.kiwi.intellij

import com.intellij.codeInsight.template.TemplateActionContext
import com.intellij.codeInsight.template.TemplateContextType

class KotlinFileContext : TemplateContextType("Kiwi") {
    override fun isInContext(templateActionContext: TemplateActionContext): Boolean =
        templateActionContext.file.name.endsWith(".kt")
}
