@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package org.leafnote.mobile.editor

import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.*
import org.leafnote.mobile.*
import org.leafnote.mobile.core.*
import org.leafnote.mobile.ui.*

@Composable
fun Document(note: Draft, vm: NotesModel) {
    BackHandler { vm.flush(true) }
    var preview by rememberSaveable(note.id) { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val request = remember { FocusRequester() }
    var finding by remember { mutableStateOf(false) }
    var locate by remember { mutableStateOf<TextRange?>(null) }
    val scroll = rememberScrollState()
    val state = note.state
    val colors = MaterialTheme.colorScheme
    val exporter =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("text/markdown")
        ) { uri ->
            if (uri != null) vm.exports.export(uri) else vm.exports.markdown = null
        }
    Column(Modifier.fillMaxSize()) {
        TitleBar(note.status, { vm.flush(true) }) {
            if (!preview) {
                Action(Symbol.Undo, "撤销", state.undoState.canUndo) { state.undoState.undo() }
                Action(Symbol.Redo, "重做", state.undoState.canRedo) { state.undoState.redo() }
            }
            Action(Symbol.Search, "笔记内查找", state.text.isNotEmpty()) {
                focus.clearFocus()
                finding = true
            }
            Action(Symbol.Export, "导出 Markdown") {
                val raw = NoteFiles.merge(note.saved, note.text())
                vm.exports.markdown = raw
                exporter.launch(NoteFiles.fileName(NoteFiles.title(raw)))
            }
        }
        Box(Modifier.padding(horizontal = 18.dp)) {
            Segments(listOf("编辑", "预览"), if (preview) 1 else 0) {
                focus.clearFocus()
                preview = it == 1
            }
        }
        Spacer(Modifier.height(12.dp))
        Surface(Modifier.weight(1f).fillMaxWidth()) {
            Crossfade(preview, label = "编辑与预览") { reading ->
                if (reading) Preview(state)
                else
                    BasicTextField(
                        state,
                        Modifier.fillMaxSize()
                            .edgeScrollbar(scroll)
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                            .focusRequester(request),
                        scrollState = scroll,
                        textStyle =
                            MaterialTheme.typography.bodyLarge.copy(
                                color = colors.onSurface,
                                lineHeight = 27.sp,
                            ),
                        cursorBrush = SolidColor(colors.primary),
                        inputTransformation = InputTransformation.maxLength(NOTE_LIMIT),
                        decorator = { content ->
                            Box {
                                if (state.text.isEmpty()) Secondary("从这里开始写…")
                                content()
                            }
                        },
                    )
            }
        }
        AnimatedVisibility(!preview) { FormatBar(state) }
    }
    if (finding) {
        FindInNote(state.text.toString(), { finding = false }) { match ->
            finding = false
            preview = false
            locate = match
        }
    }
    LaunchedEffect(locate, preview) {
        val hit = locate ?: return@LaunchedEffect
        if (!preview && hit.end <= state.text.length) {
            withFrameNanos {}
            request.requestFocus()
            state.edit { selection = hit }
            locate = null
        }
    }
    LaunchedEffect(note.id) {
        if (!preview && state.text.isEmpty()) request.requestFocus()
    }
}
