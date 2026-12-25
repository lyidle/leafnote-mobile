package org.leafnote.mobile.editor

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.leafnote.mobile.core.NoteFind
import org.leafnote.mobile.ui.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FindInNote(body: String, dismiss: () -> Unit, select: (TextRange) -> Unit) {
    val scroll = rememberLazyListState()
    var term by remember { mutableStateOf("") }
    val request = remember { FocusRequester() }
    val colors = MaterialTheme.colorScheme
    val hits by
        produceState<List<org.leafnote.mobile.core.Match>>(emptyList(), term, body) {
            value = emptyList()
            if (term.isNotBlank()) {
                delay(110)
                value = withContext(Dispatchers.Default) { NoteFind.results(body, term) }
            }
        }
    ModalBottomSheet(
        dismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.fillMaxWidth()) {
            OutlinedTextField(
                term,
                { term = it.take(160) },
                Modifier.fillMaxWidth().padding(horizontal = 18.dp).focusRequester(request),
                singleLine = true,
                label = { Text("笔记内查找") },
                leadingIcon = { Mark(Symbol.Search) },
                trailingIcon = { if (term.isNotEmpty()) Action(Symbol.Close, "清空") { term = "" } },
            )
            LaunchedEffect(request) { request.requestFocus() }
            Secondary(
                when {
                    term.isBlank() -> "输入要查找的文字"
                    hits.isEmpty() -> "没有找到匹配文字"
                    hits.size > NoteFind.LIMIT -> "仅显示前 ${NoteFind.LIMIT} 处，输入更多文字缩小范围"
                    else -> "共 ${hits.size} 处，点按结果定位到正文"
                },
                Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
            )
            LazyColumn(
                Modifier.fillMaxWidth().weight(1f, fill = false).edgeScrollbar(scroll),
                state = scroll,
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 18.dp),
            ) {
                items(hits.take(NoteFind.LIMIT), key = { it.offset }) { hit ->
                    val text = buildAnnotatedString {
                        append(hit.before)
                        withStyle(
                            SpanStyle(
                                color = colors.onPrimaryContainer,
                                background = colors.primaryContainer,
                                fontWeight = FontWeight.Bold,
                            )
                        ) {
                            append(hit.match)
                        }
                        append(hit.after)
                    }
                    Text(
                        text,
                        Modifier.fillMaxWidth()
                            .clickable {
                                select(TextRange(hit.offset, hit.offset + hit.match.length))
                            }
                            .padding(vertical = 14.dp),
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                    HorizontalDivider(color = colors.outlineVariant)
                }
            }
        }
    }
}
