package io.github.kiwiwhale.kiwi.intellij

import com.intellij.codeInsight.completion.CompletionContributor
import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.openapi.project.Project
import com.intellij.util.ui.JBUI
import org.jetbrains.kotlin.psi.*

private val BY_NAME = KIWI_KEY_HELP.mapKeys { environmentName(it.key) }

/** Keys in `kiwi*.properties`, `.env` and `configuration["..."]`, with those of your `@Config` classes. */
class ConfigCompletion : CompletionContributor() {
    override fun fillCompletionVariants(parameters: CompletionParameters, result: CompletionResultSet) {
        val file = parameters.originalFile
        val project = file.project
        val before = parameters.editor.document.charsSequence
            .subSequence(0, parameters.offset).toString().substringAfterLast('\n').trimStart()
        val name = file.name
        when {
            name == ".env" || name.startsWith(".env.") -> if ('=' !in before) {
                add(result.withPrefixMatcher(before), keys(project).map(::environmentName), "=")
            }
            name.startsWith("kiwi") && name.endsWith(".properties") -> if ('=' !in before) {
                add(result.withPrefixMatcher(before), keys(project), "=")
            }
            file is KtFile && file.usesKiwi() -> {
                val key = Regex("\\bt\\(\"([^\"]*)$").find(before)
                if (key != null) {
                    val found = result.withPrefixMatcher(key.groupValues[1])
                    translations(project).forEach { (name, text) ->
                        found.addElement(LookupElementBuilder.create(name).withIcon(Icons.slice).withTypeText(text.take(40)))
                    }
                    return
                }
                val emoji = Regex("(?i)emojis?(?:\\.of\\(|\\[)\"([^\"]*)$").find(before)
                if (emoji != null) {
                    val found = result.withPrefixMatcher(emoji.groupValues[1])
                    emojiFiles(file).forEach { (name, image) ->
                        val icon = emojiImage(image)?.let { EmojiIcon(it, JBUI.scale(16)) }
                        found.addElement(LookupElementBuilder.create(name).withIcon(icon))
                    }
                    return
                }
                val typed = Regex("(?:configuration|settings)(?:\\.require\\(|\\[)\"([^\"]*)$").find(before) ?: return
                add(result.withPrefixMatcher(typed.groupValues[1]), keys(project), "")
            }
        }
    }

    private fun add(result: CompletionResultSet, keys: List<String>, suffix: String) {
        keys.forEach { key ->
            result.addElement(
                LookupElementBuilder.create(key).withIcon(Icons.slice).withTypeText(KIWI_KEY_HELP[key] ?: BY_NAME[key] ?: "kiwi")
                    .withInsertHandler { context, _ ->
                        if (suffix.isNotEmpty()) {
                            context.document.insertString(context.tailOffset, suffix)
                            context.editor.caretModel.moveToOffset(context.tailOffset)
                        }
                    },
            )
        }
    }

    private fun keys(project: Project): List<String> {
        val own = allOf<KtClass>(project).flatMap { type ->
            val prefix = type.kiwiAnnotation(setOf("Config"))?.argument("prefix", 0).literal() ?: return@flatMap emptyList()
            type.primaryConstructorParameters.mapNotNull { parameter -> parameter.name?.let { "$prefix.$it" } }
        }
        return (KIWI_KEYS + own).distinct()
    }
}
