package org.leafnote.mobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
    Column {
        TitleBar("源代码与许可", back)
        Column(
            Modifier.padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SelectionContainer {
                Text(
                    "https://github.com/lyidle/leafnote-mobile",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Segments(listOf("GNU GPL v3", "第三方声明"), selected) { selected = it }
            key(selected) {
                val paragraphs =
                    remember(assets, selected) {
                        val file = if (selected == 0) "LICENSE" else "THIRD-PARTY.txt"
                        assets
                            .open(file)
                            .bufferedReader()
                            .use { it.readText() }
                            .replace("\r\n", "\n")
                            .split("\n\n")
                    }
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(paragraphs) { paragraph ->
                        SelectionContainer {
                            Text(paragraph, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}
