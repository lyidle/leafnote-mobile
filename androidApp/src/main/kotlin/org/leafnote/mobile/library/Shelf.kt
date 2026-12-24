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
    val trash = vm.trash
    var selected by remember(vm.scope) { mutableStateOf(emptySet<Long>()) }
    val selecting = selected.isNotEmpty()
    var choosing by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf<List<Long>?>(null) }
    var purge by remember { mutableStateOf<List<Long>?>(null) }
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
                        Action(
                            if (trash) Symbol.Undo else Symbol.Folder,
                            if (trash) "恢复" else "移至分组",
                        ) {
                            if (trash) {
                                vm.actions.recycle(selected.toList(), false)
                                selected = emptySet()
                            } else moving = selected.toList()
                        }
                        Action(Symbol.Trash, if (trash) "永久删除" else "移至回收站") {
                            if (trash) purge = selected.toList()
                            else {
                                vm.actions.recycle(selected.toList(), true)
                                selected = emptySet()
                            }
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
            if (vm.loading || vm.opening || vm.exports.exportingLibrary)
                LinearProgressIndicator(Modifier.fillMaxWidth())
            if (vm.rows.isEmpty() && !vm.loading) {
                val filtered = vm.query.isNotBlank()
                EmptyState(
                    if (trash) Symbol.Trash else Symbol.Note,
                    if (filtered) "没有找到笔记" else if (trash) "回收站是空的" else "写下第一篇笔记",
                    if (filtered) "试试其他关键词"
                    else if (trash) "移到这里的笔记可以恢复" else "用 Markdown 记录，也可以导入本地文件。",
                    if (filtered) "清空搜索" else if (trash) "返回笔记" else "新建笔记",
                ) {
                    if (filtered) vm.search("") else if (trash) vm.group(ALL_NOTES) else vm.blank()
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
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 100.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalItemSpacing = 10.dp,
                    ) {
                        items(vm.rows, key = { it.id }) { note ->
                            val checked = note.id in selected
                            NoteCard(
                                note,
                                columns > 1,
                                trash,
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
                                recycle = { vm.actions.recycle(listOf(note.id), !trash) },
                                purge = { purge = listOf(note.id) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }
        androidx.compose.animation.AnimatedVisibility(
            !trash && !selecting && vm.rows.isNotEmpty(),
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
    purge?.let { ids ->
        AlertDialog(
            onDismissRequest = { purge = null },
            title = { Text("永久删除 ${ids.size} 篇笔记？") },
            text = { Text("永久删除后无法恢复。") },
            confirmButton = {
                TextButton({
                    vm.actions.delete(ids)
                    purge = null
                    selected = emptySet()
                }) {
                    Text("永久删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton({ purge = null }) { Text("取消") } },
        )
    }
    if (export)
        AlertDialog(
            onDismissRequest = { export = false },
            title = { Text("导出笔记库") },
            text = { Text("所有分组的笔记将保存为 ZIP 内的 Markdown 文件，附带分组和置顶信息。回收站内容不导出。解压后可以在电脑上打开笔记文件夹。") },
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
