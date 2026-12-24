package org.leafnote.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.leafnote.mobile.editor.Document
import org.leafnote.mobile.library.Shelf
import org.leafnote.mobile.plugins.PluginPage
import org.leafnote.mobile.ui.*

class MainActivity : ComponentActivity() {
    private val model by viewModels<NotesModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { LeafNote(model) }
    }

    override fun onStop() {
        model.flush()
        super.onStop()
    }
}

@Composable
private fun LeafNote(vm: NotesModel) {
    val mode = rememberMode()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm.message) {
        val text = vm.message ?: return@LaunchedEffect
        snackbar.showSnackbar(text)
        vm.message = null
    }
    NativeTheme(mode.intValue) {
        Box(Modifier.fillMaxSize()) {
            Pages(vm.page, Page.Shelf) { page ->
                when (page) {
                    Page.Shelf -> Shelf(vm)
                    Page.Document -> {
                        val note = remember { vm.draft }
                        if (note != null) Document(note, vm)
                    }
                    Page.Settings ->
                        Preferences(
                            mode,
                            { vm.page = Page.Shelf },
                            { vm.page = Page.Plugins },
                            { vm.page = Page.License },
                        )
                    Page.License -> LicensePage { vm.page = Page.Settings }
                    Page.Plugins -> PluginPage({ vm.page = Page.Settings }, vm::from)
                }
            }
            val inset =
                when {
                    vm.page == Page.Document -> 56.dp
                    vm.page == Page.Shelf && !vm.trash -> 84.dp
                    else -> 0.dp
                }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = inset))
        }
    }
}
