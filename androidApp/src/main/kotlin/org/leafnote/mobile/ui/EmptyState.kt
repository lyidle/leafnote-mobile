package org.leafnote.mobile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun EmptyState(icon: Symbol, title: String, hint: String, action: String, onClick: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val available = maxHeight
        val short = available < 320.dp
        val scroll = rememberScrollState()
        if (short && maxWidth >= 500.dp) {
            Row(
                Modifier.widthIn(max = 640.dp)
                    .fillMaxSize()
                    .edgeScrollbar(scroll)
                    .verticalScroll(scroll)
                    .padding(horizontal = 28.dp, vertical = 8.dp)
                    .heightIn(min = (available - 16.dp).coerceAtLeast(0.dp)),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EmptyBadge(icon, compact = true)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Secondary(hint)
                }
                Button(onClick) { Text(action) }
            }
        } else {
            Column(
                Modifier.fillMaxWidth()
                    .edgeScrollbar(scroll)
                    .verticalScroll(scroll)
                    .padding(horizontal = 20.dp, vertical = if (short) 8.dp else 64.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (short) 6.dp else 12.dp),
            ) {
                if (available >= 200.dp) EmptyBadge(icon, compact = short)
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Secondary(hint)
                Button(onClick) { Text(action) }
            }
        }
    }
}

@Composable
private fun EmptyBadge(icon: Symbol, compact: Boolean) {
    Box(
        Modifier.size(if (compact) 56.dp else 80.dp)
            .background(
                MaterialTheme.colorScheme.primaryContainer,
                RoundedCornerShape(if (compact) 18.dp else 25.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Mark(icon, MaterialTheme.colorScheme.primary, if (compact) 28 else 38)
    }
}
