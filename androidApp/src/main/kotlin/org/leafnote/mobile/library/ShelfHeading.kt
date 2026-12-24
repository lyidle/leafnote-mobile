package org.leafnote.mobile.library

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.unit.dp
import org.leafnote.mobile.*
import org.leafnote.mobile.data.*
import org.leafnote.mobile.ui.*

@Composable
internal fun ShelfHeading(
    vm: NotesModel,
    choose: () -> Unit,
    importFile: () -> Unit,
    export: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    LibraryHeading(vm.shelf.name(vm.scope), "打开笔记分组", choose) {
        Action(
            if (vm.grid) Symbol.ListView else Symbol.Grid,
            if (vm.grid) "切换到列表" else "切换到双列",
            onClick = vm::changeView,
        )
        Action(Symbol.Settings, "设置") { vm.page = Page.Settings }
        Box {
            Action(Symbol.More, "更多操作") { menu = true }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem(
                    { Text("笔记分组") },
                    {
                        menu = false
                        choose()
                    },
                    leadingIcon = { Mark(Symbol.Folder, size = 19) },
                )
                DropdownMenuItem(
                    { Text("导入笔记") },
                    {
                        menu = false
                        importFile()
                    },
                    enabled = !vm.opening && !vm.exports.exportingLibrary,
                    leadingIcon = { Mark(Symbol.Import, size = 19) },
                )
                DropdownMenuItem(
                    { Text("导出笔记库") },
                    {
                        menu = false
                        export()
                    },
                    enabled = !vm.exports.exportingLibrary && !vm.opening,
                    leadingIcon = { Mark(Symbol.Export, size = 19) },
                )
                DropdownMenuItem(
                    { Text("回收站") },
                    {
                        menu = false
                        vm.group(TRASH)
                    },
                    leadingIcon = { Mark(Symbol.Trash, size = 19) },
                )
            }
        }
    }
}

@Composable
internal fun NoteSort(vm: NotesModel) {
    var menu by remember { mutableStateOf(false) }
    Box {
        TextButton({ menu = true }) {
            Mark(Symbol.Sort, size = 17)
            Spacer(Modifier.width(5.dp))
            Text(vm.sort.label, style = MaterialTheme.typography.labelLarge)
        }
        DropdownMenu(menu, { menu = false }) {
            NoteOrder.entries.forEach { value ->
                DropdownMenuItem(
                    { Text(value.label) },
                    {
                        menu = false
                        vm.order(value)
                    },
                    trailingIcon = {
                        if (value == vm.sort)
                            Mark(Symbol.Check, MaterialTheme.colorScheme.primary, 18)
                    },
                )
            }
        }
    }
}
