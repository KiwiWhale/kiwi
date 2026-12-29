package io.github.kiwiwhale.kiwi.intellij

import com.intellij.execution.executors.DefaultDebugExecutor
import com.intellij.execution.executors.DefaultRunExecutor
import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.SimpleToolWindowPanel
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.openapi.vfs.newvfs.BulkFileListener
import com.intellij.openapi.vfs.newvfs.events.VFileEvent
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowFactory
import com.intellij.psi.NavigatablePsiElement
import com.intellij.psi.SmartPointerManager
import com.intellij.psi.SmartPsiElementPointer
import com.intellij.ui.ColoredTreeCellRenderer
import com.intellij.ui.DocumentAdapter
import com.intellij.ui.SearchTextField
import com.intellij.ui.DoubleClickListener
import com.intellij.ui.ScrollPaneFactory
import com.intellij.ui.SimpleTextAttributes
import com.intellij.ui.content.ContentFactory
import com.intellij.ui.treeStructure.Tree
import com.intellij.util.Alarm
import com.intellij.util.concurrency.AppExecutorUtil
import java.awt.BorderLayout
import java.awt.event.MouseEvent
import javax.swing.JPanel
import javax.swing.event.DocumentEvent
import javax.swing.JTree
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.DefaultTreeModel
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtNamedFunction

private class Entry(val label: String, val where: String, val target: SmartPsiElementPointer<NavigatablePsiElement>)

private val GROUPS = linkedMapOf(
    "Commands" to setOf("Command", "TextCommand", "UserCommand", "MessageCommand"),
    "Buttons, menus and modals" to setOf("Button", "Select", "Modal"),
    "Events" to setOf("Subscribe", "EventListener"),
    "Schedules and tasks" to setOf("Every", "Cron", "Task"),
)

/** Everything the bot answers to, in one list. Double-click goes to the code. */
class KiwiToolWindow : ToolWindowFactory, DumbAware {
    override fun createToolWindowContent(project: Project, toolWindow: ToolWindow) {
        val tree = Tree(DefaultTreeModel(DefaultMutableTreeNode("kiwi")))
        tree.isRootVisible = false
        tree.cellRenderer = object : ColoredTreeCellRenderer() {
            override fun customizeCellRenderer(
                tree: JTree, value: Any?, selected: Boolean, expanded: Boolean, leaf: Boolean, row: Int, hasFocus: Boolean,
            ) {
                when (val item = (value as? DefaultMutableTreeNode)?.userObject) {
                    is Entry -> {
                        icon = Icons.slice
                        append(item.label)
                        append("  ${item.where}", SimpleTextAttributes.GRAYED_ATTRIBUTES)
                    }
                    else -> {
                        icon = Icons.bird
                        append(item.toString(), SimpleTextAttributes.REGULAR_BOLD_ATTRIBUTES)
                    }
                }
            }
        }
        object : DoubleClickListener() {
            override fun onDoubleClick(event: MouseEvent): Boolean {
                val node = tree.lastSelectedPathComponent as? DefaultMutableTreeNode
                val entry = node?.userObject as? Entry ?: return false
                entry.target.element?.navigate(true)
                return true
            }
        }.installOn(tree)

        val refresh = object : DumbAwareAction("Refresh", "Read the project again", AllIcons.Actions.Refresh) {
            override fun actionPerformed(event: AnActionEvent) = load(project, tree, "")
        }
        val panel = SimpleToolWindowPanel(true, true)
        val toolbar = ActionManager.getInstance().createActionToolbar("Kiwi", DefaultActionGroup(
            RunBotAction(),
            GradleAction("Debug Bot", "run", DefaultDebugExecutor.getDebugExecutorInstance()),
            GradleAction("Build Jar", "shadowJar", DefaultRunExecutor.getRunExecutorInstance(), icon = AllIcons.Actions.Compile),
            refresh,
        ), true)
        toolbar.targetComponent = panel
        panel.toolbar = toolbar.component
        val search = SearchTextField(false)
        val content = JPanel(BorderLayout())
        content.add(search, BorderLayout.NORTH)
        content.add(ScrollPaneFactory.createScrollPane(tree), BorderLayout.CENTER)
        panel.setContent(content)
        toolWindow.contentManager.addContent(ContentFactory.getInstance().createContent(panel, "", false))
        search.addDocumentListener(object : DocumentAdapter() {
            override fun textChanged(event: DocumentEvent) = load(project, tree, search.text)
        })
        // Read again a moment after Kotlin files are saved.
        val later = Alarm(Alarm.ThreadToUse.SWING_THREAD, toolWindow.disposable)
        project.messageBus.connect(toolWindow.disposable).subscribe(
            VirtualFileManager.VFS_CHANGES,
            object : BulkFileListener {
                override fun after(events: List<VFileEvent>) {
                    if (events.none { it.path.endsWith(".kt") }) return
                    later.cancelAllRequests()
                    later.addRequest({ load(project, tree, search.text) }, 800)
                }
            },
        )
        load(project, tree, search.text)
    }

    private fun load(project: Project, tree: Tree, query: String) {
        ReadAction.nonBlocking<Map<String, List<Entry>>> { collect(project) }
            .inSmartMode(project)
            .finishOnUiThread(ModalityState.defaultModalityState()) { groups ->
                val root = DefaultMutableTreeNode("kiwi")
                groups.forEach { (title, all) ->
                    val entries = all.filter { it.label.contains(query, true) || it.where.contains(query, true) }
                    if (entries.isEmpty() && query.isNotEmpty()) return@forEach
                    val group = DefaultMutableTreeNode("$title (${entries.size})")
                    entries.forEach { group.add(DefaultMutableTreeNode(it)) }
                    root.add(group)
                }
                tree.model = DefaultTreeModel(root)
                for (row in root.childCount - 1 downTo 0) tree.expandRow(row)
            }
            .submit(AppExecutorUtil.getAppExecutorService())
    }

    private fun collect(project: Project): Map<String, List<Entry>> {
        val pointers = SmartPointerManager.getInstance(project)
        fun entry(label: String, where: String, target: NavigatablePsiElement) =
            Entry(label, where, pointers.createSmartPsiElementPointer(target))

        val functions = allOf<KtNamedFunction>(project)
        val result = linkedMapOf<String, List<Entry>>()
        GROUPS.forEach { (title, names) ->
            result[title] = functions.mapNotNull { function ->
                val found = function.kiwiAnnotation(names) ?: return@mapNotNull null
                val first = found.valueArguments.firstOrNull()?.getArgumentExpression().literal()
                val label = when (found.kiwiName) {
                    "Command" -> "/$first"
                    "Subscribe", "EventListener" ->
                        function.valueParameters.firstOrNull()?.typeReference.simpleName() ?: function.name.orEmpty()
                    "Every" -> "every $first"
                    "Cron" -> "cron $first"
                    else -> "${found.kiwiName} ${first ?: function.name.orEmpty()}"
                }
                entry(label, "${function.containingKtFile.name} · ${function.name}", function)
            }.sortedBy { it.label }
        }
        result["Components"] = allOf<KtClass>(project)
            .filter { it.kiwiAnnotation(COMPONENTS) != null }
            .map { entry(it.name.orEmpty(), it.containingKtFile.name, it) }
            .sortedBy { it.label }
        return result
    }
}
