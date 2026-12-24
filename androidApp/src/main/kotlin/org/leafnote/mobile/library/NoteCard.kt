package org.leafnote.mobile.library

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.*
import java.time.format.DateTimeFormatter
import org.leafnote.mobile.data.Entry
import org.leafnote.mobile.ui.*

@Composable
internal fun NoteCard(
    note: Entry,
    grid: Boolean,
    trash: Boolean,
    selecting: Boolean,
    checked: Boolean,
    open: () -> Unit,
    select: () -> Unit,
    pin: () -> Unit,
    duplicate: () -> Unit,
    relocate: () -> Unit,
    recycle: () -> Unit,
    purge: () -> Unit,
    modifier: Modifier,
) {
    val color = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    val date =
        remember(note.modified, LocalDate.now()) {
            val time = Instant.ofEpochMilli(note.modified).atZone(ZoneId.systemDefault())
            val today = LocalDate.now()
            when (time.toLocalDate()) {
                today -> time.format(DateTimeFormatter.ofPattern("HH:mm"))
                today.minusDays(1) -> "昨天"
                else ->
                    time.format(
                        DateTimeFormatter.ofPattern(
                            if (today.year == time.year) "M月d日" else "yyyy/MM/dd"
                        )
                    )
            }
        }
    val background by
        androidx.compose.animation.animateColorAsState(
            if (checked) color.primaryContainer else color.surface,
            label = "选中笔记",
        )
    Surface(modifier.fillMaxWidth(), color = background, shape = RoundedCornerShape(19.dp)) {
        Column(
            Modifier.combinedClickable(
                    onClick = { if (selecting) select() else if (trash) menu = true else open() },
                    onLongClick = select,
                    onLongClickLabel = "选择笔记",
                )
                .semantics { if (selecting) selected = checked }
                .padding(top = 15.dp, start = 15.dp, end = 5.dp, bottom = 3.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(end = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (note.pinned) Mark(Symbol.Pin, color.primary, 16)
                Text(
                    note.title,
                    maxLines = if (grid) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (note.snippet.isNotBlank())
                Text(
                    note.snippet,
                    Modifier.padding(top = 7.dp, end = 10.dp),
                    maxLines = if (grid) 5 else 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                    color = color.onSurfaceVariant,
                )
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    if (note.group != null)
                        Text(
                            note.group,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = color.primary,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    Text(
                        date,
                        style = MaterialTheme.typography.labelMedium,
                        color = color.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (selecting) Checkbox(checked, { select() })
                else
                    Box {
                        IconButton(
                            { menu = true },
                            Modifier.semantics { contentDescription = "笔记操作" },
                        ) {
                            Mark(Symbol.More, color.onSurfaceVariant, 19)
                        }
                        DropdownMenu(menu, { menu = false }) {
                            if (!trash) {
                                DropdownMenuItem(
                                    { Text(if (note.pinned) "取消置顶" else "置顶") },
                                    {
                                        menu = false
                                        pin()
                                    },
                                    leadingIcon = { Mark(Symbol.Pin, size = 18) },
                                )
                                DropdownMenuItem(
                                    { Text("移至分组") },
                                    {
                                        menu = false
                                        relocate()
                                    },
                                    leadingIcon = { Mark(Symbol.Folder, size = 18) },
                                )
                                DropdownMenuItem(
                                    { Text("创建副本") },
                                    {
                                        menu = false
                                        duplicate()
                                    },
                                    leadingIcon = { Mark(Symbol.Copy, size = 18) },
                                )
                            }
                            DropdownMenuItem(
                                { Text(if (trash) "恢复" else "移至回收站") },
                                {
                                    menu = false
                                    recycle()
                                },
                                leadingIcon = {
                                    Mark(if (trash) Symbol.Undo else Symbol.Trash, size = 18)
                                },
                            )
                            if (trash)
                                DropdownMenuItem(
                                    { Text("永久删除", color = color.error) },
                                    {
                                        menu = false
                                        purge()
                                    },
                                )
                        }
                    }
            }
        }
    }
}
