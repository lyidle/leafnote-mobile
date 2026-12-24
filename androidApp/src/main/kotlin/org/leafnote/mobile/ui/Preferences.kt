package org.leafnote.mobile.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.edit

@Composable
fun rememberMode(): MutableIntState {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("appearance", Context.MODE_PRIVATE) }
    val initial = remember { prefs.getInt("mode", 0).coerceIn(0, 2) }
    val selected = remember { mutableIntStateOf(initial) }
    LaunchedEffect(selected.intValue) {
        if (prefs.getInt("mode", 0) != selected.intValue)
            prefs.edit { putInt("mode", selected.intValue) }
    }
    return selected
}

@Composable
fun Preferences(
    mode: MutableIntState,
    back: () -> Unit,
    plugins: () -> Unit,
    license: () -> Unit,
    extra: @Composable ColumnScope.() -> Unit = {},
) {
    BackHandler(onBack = back)
    Column {
        TitleBar("设置", back)
        Column(
            Modifier.verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Panel {
                Text("外观", fontWeight = FontWeight.SemiBold)
                Segments(listOf("跟随系统", "浅色", "深色"), mode.intValue) { mode.intValue = it }
                HorizontalDivider()
                FontChoice(FontTarget.App)
            }
            Surface(onClick = plugins, shape = RoundedCornerShape(18.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Mark(Symbol.Plugins, MaterialTheme.colorScheme.primary, 24)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("插件中心", fontWeight = FontWeight.SemiBold)
                        Secondary("发现、订阅和管理插件")
                    }
                    Mark(Symbol.Forward, MaterialTheme.colorScheme.onSurfaceVariant, 18)
                }
            }
            extra()
            Surface(onClick = license, shape = RoundedCornerShape(18.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Secondary("墨页  ·  0.1.0")
                    Spacer(Modifier.weight(1f))
                    Text("源代码与许可", color = MaterialTheme.colorScheme.primary)
                    Mark(Symbol.Forward, MaterialTheme.colorScheme.onSurfaceVariant, 18)
                }
            }
        }
    }
}
