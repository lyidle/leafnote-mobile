package org.leafnote.mobile.library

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
import org.leafnote.mobile.NotesModel
import org.leafnote.mobile.data.*
import org.leafnote.mobile.ui.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GroupPicker(vm: NotesModel, move: List<Long>?, dismiss: () -> Unit) {
    var editing by remember { mutableStateOf<NotebookGroup?>(null) }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<NotebookGroup?>(null) }
    val userGroups = vm.shelf.groups.filterNot { it.id in listOf(ALL_NOTES, UNGROUPED, TRASH) }
    val choices =
        listOfNotNull(
            vm.shelf.groups.find { it.id == ALL_NOTES && move == null },
            vm.shelf.groups.find { it.id == UNGROUPED },
        ) + userGroups + vm.shelf.groups.filter { it.id == TRASH && move == null }
    ModalBottomSheet(
        dismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 22.dp, end = 12.dp).heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (move == null) "笔记分组" else "移动到",
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            TextButton({ adding = true }) {
                Mark(Symbol.Add, size = 18)
                Text("新建分组")
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 26.dp)
        ) {
            items(choices, key = { it.id }) { group ->
                val builtin = group.id in listOf(ALL_NOTES, UNGROUPED, TRASH)
                val color = MaterialTheme.colorScheme
                var menu by remember { mutableStateOf(false) }
                val selected = move == null && vm.scope == group.id
                if (group.id == TRASH)
                    HorizontalDivider(Modifier.padding(10.dp), color = color.outlineVariant)
                Surface(
                    onClick = {
                        if (move == null) vm.group(group.id)
                        else vm.actions.move(move, group.id.takeUnless { it == UNGROUPED })
                        dismiss()
                    },
                    shape = RoundedCornerShape(15.dp),
                    color =
                        if (selected) color.primaryContainer
                        else androidx.compose.ui.graphics.Color.Transparent,
                ) {
                    Row(
                        Modifier.fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .padding(start = 14.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Mark(
                            when (group.id) {
                                ALL_NOTES -> Symbol.Note
                                TRASH -> Symbol.Trash
                                else -> Symbol.Folder
                            },
                            if (selected) color.primary else color.onSurfaceVariant,
                            20,
                        )
                        Text(
                            group.name,
                            Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Secondary(group.count.toString())
                        if (!builtin && move == null)
                            Box {
                                Action(Symbol.More, "管理分组") { menu = true }
                                DropdownMenu(menu, { menu = false }) {
                                    DropdownMenuItem(
                                        { Text("重命名") },
                                        {
                                            menu = false
                                            editing = group
                                        },
                                        leadingIcon = { Mark(Symbol.Rename, size = 19) },
                                    )
                                    DropdownMenuItem(
                                        { Text("删除分组", color = color.error) },
                                        {
                                            menu = false
                                            deleting = group
                                        },
                                        leadingIcon = { Mark(Symbol.Trash, color.error, 19) },
                                    )
                                }
                            }
                        else Spacer(Modifier.width(6.dp))
                    }
                }
            }
        }
    }
    if (adding || editing != null) {
        val current = editing
        CollectionNameDialog(
            if (current == null) "新建分组" else "重命名分组",
            current?.name.orEmpty(),
            vm.shelf.groups.filterNot { it.id == current?.id }.map { it.name },
            {
                adding = false
                editing = null
            },
        ) {
            vm.actions.rename(current, it, move)
            dismiss()
        }
    }
    deleting?.let { group ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("删除分组？") },
            text = { Text("「${group.name}」里的笔记将保留在未分类中。") },
            dismissButton = { TextButton({ deleting = null }) { Text("取消") } },
            confirmButton = {
                TextButton({
                    vm.actions.remove(group)
                    dismiss()
                }) {
                    Text("删除分组", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }
}
