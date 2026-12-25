package org.leafnote.mobile.plugins

import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.leafnote.mobile.core.*
import org.leafnote.mobile.ui.*

@Composable
fun PluginPage(back: () -> Unit, use: (Plugin) -> Unit, vm: Plugins = viewModel()) {
    BackHandler(onBack = back)
    var installed by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var confirm by remember { mutableStateOf<Plugin?>(null) }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                installed = false
                query = ""
                vm.importCatalog(uri)
            }
        }
    Column {
        TitleBar("插件中心", back) {
            CatalogMenu(
                enabled = !vm.busy,
                importFile = { picker.launch(arrayOf("*/*")) },
                refresh = {
                    installed = false
                    vm.refresh()
                },
                bundled = {
                    installed = false
                    query = ""
                    vm.bundled()
                },
            )
        }
        BoxWithConstraints(Modifier.padding(horizontal = 18.dp)) {
            val tabs: @Composable () -> Unit = {
                Segments(listOf("发现", "已安装"), if (installed) 1 else 0) { installed = it == 1 }
            }
            val filter: @Composable () -> Unit = { FilterField(query, "搜索插件或作者") { query = it } }
            if (maxWidth >= 510.dp) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(Modifier.weight(0.45f)) { tabs() }
                    Box(Modifier.weight(0.55f)) { filter() }
                }
            } else
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    tabs()
                    filter()
                }
        }
        AnimatedVisibility(vm.busy) { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        AnimatedContent(installed, Modifier.weight(1f), label = "插件列表") { tab ->
            val entries = remember(vm.revision, query, tab) { vm.center.browse(tab, query) }
            val scroll = rememberLazyListState()
            LazyColumn(
                modifier = Modifier.fillMaxWidth().edgeScrollbar(scroll),
                state = scroll,
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    AnimatedContent(vm.status, label = "操作提示") { status ->
                        Secondary(status.ifBlank { "模板只在新建时写入文本，订阅后可在已安装中启用。" })
                    }
                }
                if (entries.isEmpty() && !vm.busy)
                    item {
                        Panel {
                            Secondary(if (tab && query.isEmpty()) "尚未订阅插件，前往「发现」试试。" else "没有匹配的插件")
                        }
                    }
                items(entries, key = { it.id }) { plugin ->
                    PluginCard(
                        plugin,
                        vm,
                        tab,
                        remove = { confirm = plugin },
                        manage = { id ->
                            if (id != null) query = id
                            installed = true
                        },
                        use = use,
                    )
                }
            }
        }
    }
    confirm?.let { p ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("卸载「" + p.name + "」？") },
            text = { Text("已创建的内容和已应用的设置会保留。") },
            confirmButton = {
                TextButton({
                    vm.change(p.id, Edit.Remove)
                    confirm = null
                }) {
                    Text("卸载")
                }
            },
            dismissButton = { TextButton({ confirm = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun CatalogMenu(
    enabled: Boolean,
    importFile: () -> Unit,
    refresh: () -> Unit,
    bundled: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    fun choose(action: () -> Unit) {
        expanded = false
        action()
    }
    Box {
        TextButton(onClick = { expanded = true }, enabled = enabled) {
            Text("目录")
            Mark(Symbol.Down, size = 18)
        }
        DropdownMenu(expanded, { expanded = false }) {
            DropdownMenuItem(
                text = { Text("导入本地目录") },
                leadingIcon = { Mark(Symbol.Import) },
                onClick = { choose(importFile) },
            )
            DropdownMenuItem(
                text = { Text("刷新社区目录") },
                leadingIcon = { Mark(Symbol.Refresh) },
                onClick = { choose(refresh) },
            )
            DropdownMenuItem(
                text = { Text("恢复内置目录") },
                leadingIcon = { Mark(Symbol.Plugins) },
                onClick = { choose(bundled) },
            )
        }
    }
}

@Composable
private fun PluginCard(
    p: Plugin,
    vm: Plugins,
    installed: Boolean,
    remove: () -> Unit,
    manage: (String?) -> Unit,
    use: (Plugin) -> Unit,
) {
    val center = vm.center
    var detail by rememberSaveable(p.id) { mutableStateOf(false) }
    val status = remember(p, vm.revision) { center.status(p) }
    val available = !vm.busy
    Panel {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Text(p.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            Secondary("v" + p.version)
            if (installed)
                Switch(
                    status.enabled,
                    { vm.change(p.id, Edit.Toggle) },
                    modifier = Modifier.semantics { contentDescription = "启用" + p.name },
                    enabled = available,
                )
        }
        Secondary(p.author + if (p.local) "  ·  本地" else "")
        Text(p.summary, style = MaterialTheme.typography.bodyMedium)
        if (status.conflict) Secondary("来源或作者不同，请先到「已安装」移除旧版。")
        AnimatedVisibility(detail) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Secondary(p.id)
                Text(
                    p.content.replace("\\n", "\n"),
                    maxLines = 12,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton({ detail = !detail }) { Text(if (detail) "收起" else "详情") }
            if (installed) {
                TextButton(remove, enabled = available) { Text("卸载") }
                if (status.enabled)
                    FilledTonalButton({ center.active(p.id)?.let(use) }, enabled = available) {
                        Text("用模板新建")
                    }
            }
            if (status.conflict) {
                OutlinedButton({ manage(p.id) }, enabled = available) { Text("查看旧版") }
            } else if (!status.installed || status.update) {
                Button({ vm.change(p.id, Edit.Subscribe) }, enabled = available) {
                    Text(if (status.update) "更新" else "订阅")
                }
            } else if (!installed) {
                OutlinedButton({ manage(null) }) { Text("已安装") }
            }
        }
    }
}
