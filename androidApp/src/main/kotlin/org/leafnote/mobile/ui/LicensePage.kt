package org.leafnote.mobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun LicensePage(back: () -> Unit) {
    BackHandler(onBack = back)
    val assets = LocalContext.current.assets
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var font by rememberSaveable { mutableIntStateOf(0) }
    val file =
        when (selected) {
            0 -> "LICENSE"
            1 -> "THIRD-PARTY.txt"
            else -> if (font == 0) "OFL-LXGW.txt" else "OFL.txt"
        }
    val paragraphs =
        remember(assets, file) {
            assets
                .open(file)
                .bufferedReader()
                .use { it.readText() }
                .replace("\r\n", "\n")
                .split("\n\n")
        }
    Column {
        TitleBar("源代码与许可", back)
        // Let the controls scroll with the text on short landscape screens.
        val scroll = rememberLazyListState()
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f).edgeScrollbar(scroll),
            state = scroll,
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "project") {
                SelectionContainer {
                    Text(
                        "https://github.com/lyidle/leafnote-mobile",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            item(key = "license") {
                Segments(listOf("GPL v3", "第三方", "字体"), selected) { selected = it }
            }
            if (selected == 2) {
                item(key = "typeface") {
                    Segments(BundledFont.entries.map { it.title }, font) { font = it }
                }
                item(key = "source") {
                    SelectionContainer {
                        Text(
                            if (font == 0)
                                "霞鹜文楷 Regular · SIL OFL 1.1\nhttps://github.com/lxgw/LxgwWenKai"
                            else
                                "Mochi Mono Regular · SIL OFL 1.1\nhttps://github.com/Euphrosina/mochi-mono"
                        )
                    }
                }
            }
            items(paragraphs) { paragraph ->
                SelectionContainer {
                    Text(paragraph, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
