package org.leafnote.mobile.editor

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.input.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import org.leafnote.mobile.core.Markdown

@Composable
internal fun FormatBar(state: TextFieldState) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 5.dp)
    ) {
        listOf(
                "标题" to "# ",
                "加粗" to "**",
                "待办" to "- [ ] ",
                "列表" to "- ",
                "引用" to "> ",
                "代码" to "code",
            )
            .forEach { (label, mark) ->
                TextButton({
                    state.edit {
                        val from = selection.min
                        val to = selection.max
                        val word = asCharSequence().subSequence(from, to).toString()
                        when (mark) {
                            "**" -> {
                                replace(from, to, "**$word**")
                                selection = TextRange(from + 2, to + 2)
                            }
                            "code" -> {
                                val block = Markdown.fence(word)
                                replace(from, to, block)
                                selection = TextRange(from + block.indexOf('\n') + 1)
                            }
                            else -> {
                                val at = asCharSequence().subSequence(0, from).lastIndexOf('\n') + 1
                                insert(at, mark)
                                selection = TextRange(from + mark.length, to + mark.length)
                            }
                        }
                    }
                }) {
                    Text(label)
                }
            }
    }
}
