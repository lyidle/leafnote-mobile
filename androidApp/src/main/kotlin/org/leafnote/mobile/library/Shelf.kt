package org.leafnote.mobile.library

import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.staggeredgrid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import org.leafnote.mobile.*
import org.leafnote.mobile.data.*
import org.leafnote.mobile.ui.*

@Composable
fun Shelf(vm: NotesModel) {
    var selected by remember(vm.scope, vm.query, vm.rows) { mutableStateOf(emptySet<Long>()) }
    val selecting = selected.isNotEmpty()
    var choosing by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf<List<Long>?>(null) }
    var removal by remember(vm.scope, vm.query, vm.rows) { mutableStateOf<List<Long>?>(null) }
    var export by remember { mutableStateOf(false) }
    val importer =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
            vm.importFiles(it)
        }
    val zip =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/zip")
        ) {
            it?.let(vm.exports::archive)
        }
    val gridState = rememberLazyStaggeredGridState()
    val filter = listOf(vm.scope, vm.query, vm.sort.name)
    var previous by rememberSaveable { mutableStateOf(filter) }
    LaunchedEffect(filter) {
        if (previous != filter) {
            gridState.scrollToItem(0)
            previous = filter
        }
    }
    BackHandler(enabled = selecting || vm.searching || vm.scope != ALL_NOTES) {
        when {
            selecting -> selected = emptySet()
            vm.searching -> {
                vm.searching = false
                vm.search("")
            }
            else -> vm.group(ALL_NOTES)
        }
    }
    Box(Modifier.fillMaxSize()) {
        Column {
            AnimatedContent(selecting, label = "笔记选择工具") { picking ->
                if (picking) {
                    TitleBar("已选 ${selected.size}", { selected = emptySet() }) {
                        TextButton({
                            selected =
                                if (selected.size == vm.rows.size) emptySet()
                                else vm.rows.map { it.id }.toSet()
                        }) {
                            Text(if (selected.size == vm.rows.size) "取消全选" else "全选")
                        }
                        Action(Symbol.Folder, "移至分组") { moving = selected.toList() }
                        Action(Symbol.Trash, "永久删除", selected.isNotEmpty()) {
                            removal = selected.toList()
                        }
                    }
                } else {
                    Column {
                        ShelfHeading(
                            vm,
                            { choosing = true },
                            {
                                importer.launch(
                                    arrayOf(
                                        "text/*",
                                        "application/octet-stream",
                                        "application/markdown",
                                    )
                                )
                            },
                            { export = true },
                        )
                        Row(
                            Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LibrarySearch(
                                "搜索标题或正文",
                                vm.query,
                                vm::search,
                                vm.searching,
                                { vm.searching = it },
                                Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Secondary("${vm.rows.size} 篇笔记", Modifier.weight(1f))
                if (!selecting) NoteSort(vm)
            }
            if (vm.loading || vm.opening || vm.actions.changing || vm.exports.exportingLibrary)
                LinearProgressIndicator(Modifier.fillMaxWidth())
            if (vm.rows.isEmpty() && !vm.loading) {
                val filtered = vm.query.isNotBlank()
                EmptyState(
                    Symbol.Note,
                    if (filtered) "没有找到笔记" else "写下第一篇笔记",
                    if (filtered) "试试其他关键词" else "用 Markdown 记录，也可以导入本地文件。",
                    if (filtered) "清空搜索" else "新建笔记",
                ) {
                    if (filtered) vm.search("") else vm.blank()
                }
            } else {
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val columns =
                        when {
                            !vm.grid || maxWidth < 310.dp -> 1
                            maxWidth >= 700.dp -> 4
                            maxWidth >= 540.dp -> 3
                            else -> 2
                        }
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(columns),
                        state = gridState,
                        modifier = Modifier.fillMaxSize().edgeScrollbar(gridState, columns),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 100.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalItemSpacing = 10.dp,
                    ) {
                        items(vm.rows, key = { it.id }) { note ->
                            val checked = note.id in selected
                            NoteCard(
                                note,
                                columns > 1,
                                selecting,
                                checked,
                                open = { vm.edit(note) },
                                select = {
                                    selected =
                                        if (checked) selected - note.id else selected + note.id
                                },
                                pin = { vm.actions.pin(note) },
                                duplicate = { vm.actions.duplicate(note) },
                                relocate = { moving = listOf(note.id) },
                                delete = { removal = listOf(note.id) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }
        androidx.compose.animation.AnimatedVisibility(
            !selecting && vm.rows.isNotEmpty(),
            Modifier.align(Alignment.BottomEnd).padding(20.dp),
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut(),
        ) {
            FloatingActionButton(
                vm::blank,
                Modifier.size(62.dp).semantics { contentDescription = "新建笔记" },
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Mark(Symbol.Add, size = 30)
            }
        }
    }
    if (choosing || moving != null)
        GroupPicker(vm, moving) {
            choosing = false
            moving = null
            selected = emptySet()
        }
    removal?.let { ids ->
        val single = ids.singleOrNull()?.let { id -> vm.rows.find { it.id == id } }
        if (ids.isEmpty() || (ids.size == 1 && single == null)) return@let
        val subject = single?.let { "「${it.title}」" } ?: "${ids.size} 篇笔记"
        AlertDialog(
            onDismissRequest = { removal = null },
            title = { Text("永久删除$subject？") },
            text = { Text("此操作无法撤销。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.actions.delete(ids)
                        removal = null
                        selected = emptySet()
                    },
                    enabled =
                        vm.page == Page.Shelf &&
                            vm.draft == null &&
                            !vm.opening &&
                            !vm.loading &&
                            !vm.actions.changing,
                ) {
                    Text("永久删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton({ removal = null }) { Text("取消") } },
        )
    }
    if (export)
        AlertDialog(
            onDismissRequest = { export = false },
            title = { Text("导出笔记库") },
            text = { Text("所有分组的笔记将保存为 ZIP 内的 Markdown 文件，附带分组和置顶信息。解压后可以在电脑上打开笔记文件夹。") },
            confirmButton = {
                TextButton({
                    export = false
                    zip.launch("墨页笔记.zip")
                }) {
                    Text("选择位置")
                }
            },
            dismissButton = { TextButton({ export = false }) { Text("取消") } },
        )
}
