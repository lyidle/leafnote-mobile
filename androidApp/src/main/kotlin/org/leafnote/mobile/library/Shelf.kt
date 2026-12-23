package org.leafnote.mobile.library

import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.*
import java.time.format.DateTimeFormatter
import org.leafnote.mobile.*
import org.leafnote.mobile.data.Entry
import org.leafnote.mobile.ui.*

@Composable
fun Shelf(vm: NotesModel) {
    var remove by remember { mutableStateOf<Entry?>(null) }
    val importer =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
            it?.let(vm::import)
        }
    BackHandler(enabled = vm.searching || vm.trash) {
        if (vm.searching) {
            vm.searching = false
            vm.search("")
        } else vm.search("", false)
    }
    Box(Modifier.fillMaxSize()) {
        Column {
            TitleBar("墨页") {
                Action(
                    if (vm.searching) Symbol.Close else Symbol.Search,
                    if (vm.searching) "关闭搜索" else "搜索",
                ) {
                    vm.searching = !vm.searching
                    if (!vm.searching) vm.search("")
                }
                Action(Symbol.Import, "导入笔记", !vm.opening) {
                    importer.launch(arrayOf("text/*", "application/octet-stream"))
                }
                Action(Symbol.Settings, "设置") { vm.page = Page.Settings }
            }
            Column(Modifier.padding(horizontal = 18.dp, vertical = 6.dp)) {
                Segments(listOf("我的笔记", "回收站"), if (vm.trash) 1 else 0) { vm.search("", it == 1) }
                AnimatedVisibility(vm.searching) {
                    Column(Modifier.padding(top = 12.dp)) {
                        FilterField(vm.query, "搜索标题或正文") { vm.search(it) }
                    }
                }
            }
            if (vm.loading || vm.opening) LinearProgressIndicator(Modifier.fillMaxWidth())
            AnimatedContent(vm.trash, Modifier.weight(1f), label = "笔记列表") { trash ->
                if (vm.rows.isEmpty() && !vm.loading) {
                    val filtered = vm.query.isNotBlank()
                    EmptyState(
                        if (trash) Symbol.Trash else Symbol.Note,
                        if (filtered) "没有找到笔记" else if (trash) "回收站是空的" else "写下第一篇笔记",
                        if (filtered) "试试其他关键词"
                        else if (trash) "移到这里的笔记可以恢复" else "支持 Markdown，也可以导入本地文件。",
                        if (filtered) "清空搜索" else if (trash) "返回笔记" else "新建笔记",
                    ) {
                        if (filtered) vm.search("")
                        else if (trash) vm.search("", false) else vm.blank()
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(18.dp, 8.dp, 18.dp, 100.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(vm.rows, key = { it.id }) { entry ->
                            NoteRow(
                                entry,
                                trash,
                                { vm.edit(entry) },
                                { vm.pin(entry) },
                                { vm.move(entry) },
                                { remove = entry },
                                Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }
        if (!vm.trash && vm.rows.isNotEmpty()) {
            ExtendedFloatingActionButton(
                onClick = vm::blank,
                modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = { Mark(Symbol.Add) },
                text = { Text("新建") },
            )
        }
    }
    remove?.let { entry ->
        AlertDialog(
            onDismissRequest = { remove = null },
            title = { Text("永久删除笔记？") },
            text = { Text("「" + entry.title + "」删除后无法恢复。") },
            confirmButton = {
                TextButton({
                    vm.delete(entry)
                    remove = null
                }) {
                    Text("永久删除")
                }
            },
            dismissButton = { TextButton({ remove = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun NoteRow(
    e: Entry,
    trash: Boolean,
    open: () -> Unit,
    pin: () -> Unit,
    move: () -> Unit,
    delete: () -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    val timestamp =
        remember(e.modified) {
            val local = Instant.ofEpochMilli(e.modified).atZone(ZoneId.systemDefault())
            local.format(
                DateTimeFormatter.ofPattern(
                    if (local.toLocalDate() == LocalDate.now()) "HH:mm" else "yyyy/MM/dd"
                )
            )
        }
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
        Row(
            Modifier.clickable(enabled = !trash, onClick = open)
                .padding(start = 16.dp, top = 13.dp, bottom = 13.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (e.pinned) Mark(Symbol.Pin, colors.primary, 16)
                    Text(
                        e.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (e.snippet.isNotBlank())
                    Text(
                        e.snippet,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                Text(
                    timestamp,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Box {
                Action(Symbol.More, "笔记操作") { menu = true }
                DropdownMenu(menu, { menu = false }) {
                    if (!trash)
                        DropdownMenuItem(
                            { Text(if (e.pinned) "取消置顶" else "置顶") },
                            {
                                menu = false
                                pin()
                            },
                        )
                    DropdownMenuItem(
                        { Text(if (trash) "恢复" else "移至回收站") },
                        {
                            menu = false
                            move()
                        },
                    )
                    if (trash)
                        DropdownMenuItem(
                            { Text("永久删除", color = colors.error) },
                            {
                                menu = false
                                delete()
                            },
                        )
                }
            }
        }
    }
}
