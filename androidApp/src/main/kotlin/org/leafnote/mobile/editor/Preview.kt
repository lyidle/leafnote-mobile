package org.leafnote.mobile.editor

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import org.leafnote.mobile.core.*
import org.leafnote.mobile.ui.FontTarget
import org.leafnote.mobile.ui.LocalFonts
import org.leafnote.mobile.ui.Secondary
import org.leafnote.mobile.ui.edgeScrollbar

@Composable
fun Preview(state: TextFieldState) {
    val body = state.text.toString()
    val scroll = rememberLazyListState()
    val codeFont = LocalFonts.current.font(FontTarget.App) ?: FontFamily.Monospace
    val blocks by
        produceState<Pair<String, List<Block>>?>(null, body) {
            value = withContext(Dispatchers.Default) { body to Markdown.blocks(body) }
        }
    val items = blocks?.takeIf { it.first == body }?.second ?: return
    if (items.isEmpty()) {
        Secondary("还没有内容", Modifier.padding(22.dp))
        return
    }
    LazyColumn(
        Modifier.fillMaxSize().edgeScrollbar(scroll),
        state = scroll,
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(items, key = { it.offset }) { block ->
            val colors = MaterialTheme.colorScheme
            val rich =
                remember(block.type, block.text, codeFont) {
                    if (block.type == "code") AnnotatedString(block.text)
                    else inline(block.text, codeFont)
                }
            when (block.type) {
                "heading" ->
                    Text(
                        rich,
                        fontSize = (28 - block.level * 2).sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = (36 - block.level * 2).sp,
                    )
                "quote" ->
                    Row(Modifier.height(IntrinsicSize.Min)) {
                        Box(Modifier.fillMaxHeight().width(3.dp).background(colors.primary))
                        Text(rich, Modifier.padding(start = 12.dp), color = colors.onSurfaceVariant)
                    }
                "task" ->
                    Row(
                        Modifier.fillMaxWidth()
                            .semantics { contentDescription = block.text.ifEmpty { "待办事项" } }
                            .toggleable(value = block.checked, role = Role.Checkbox) {
                                if (state.text.toString() == body)
                                    state.edit {
                                        replace(
                                            block.offset,
                                            block.offset + 1,
                                            if (block.checked) " " else "x",
                                        )
                                    }
                            }
                            .heightIn(min = 44.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Checkbox(block.checked, null)
                        Text(rich)
                    }
                "code" ->
                    Column(
                        Modifier.fillMaxWidth()
                            .background(colors.surfaceVariant, MaterialTheme.shapes.medium)
                            .padding(14.dp)
                    ) {
                        if (block.language.isNotEmpty()) Secondary(block.language)
                        Text(block.text, fontFamily = codeFont, fontSize = 14.sp)
                    }
                "list" ->
                    Row {
                        Text("•  ", color = colors.primary)
                        Text(rich)
                    }
                "rule" -> HorizontalDivider()
                else -> Text(rich, lineHeight = 27.sp)
            }
        }
    }
}

private val inlineMarks = Regex("\\*\\*([^*\\n]+)\\*\\*|`([^`\\n]+)`")

private fun inline(raw: String, codeFont: FontFamily) = buildAnnotatedString {
    var at = 0
    for (mark in inlineMarks.findAll(raw)) {
        append(raw.substring(at, mark.range.first))
        val bold = mark.groupValues[1].isNotEmpty()
        withStyle(
            if (bold) SpanStyle(fontWeight = FontWeight.Bold) else SpanStyle(fontFamily = codeFont)
        ) {
            append(mark.groupValues[if (bold) 1 else 2])
        }
        at = mark.range.last + 1
    }
    append(raw.substring(at))
}
