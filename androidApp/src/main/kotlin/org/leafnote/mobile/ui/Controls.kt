package org.leafnote.mobile.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import org.leafnote.mobile.R

@Composable
fun TitleBar(
    title: String,
    back: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(start = if (back == null) 18.dp else 4.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (back != null) Action(Symbol.Back, "返回", onClick = back)
        else {
            Image(painterResource(R.drawable.ic_app), null, Modifier.size(34.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(
            title,
            Modifier.weight(1f),
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleLarge,
        )
        actions()
    }
}

@Composable
fun Segments(values: List<String>, selected: Int, onChange: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    BoxWithConstraints(
        Modifier.fillMaxWidth()
            .height(48.dp)
            .border(1.dp, colors.outlineVariant, shape)
            .padding(4.dp)
            .selectableGroup()
    ) {
        val width = maxWidth / values.size
        val position by
            animateDpAsState(
                width * selected,
                tween(230, easing = FastOutSlowInEasing),
                label = "选中背景",
            )
        Box(
            Modifier.offset { IntOffset(position.roundToPx(), 0) }
                .width(width)
                .fillMaxHeight()
                .background(colors.primary, RoundedCornerShape(11.dp))
        )
        Row(Modifier.fillMaxSize()) {
            values.forEachIndexed { index, label ->
                val active = selected == index
                val color by
                    animateColorAsState(
                        if (active) colors.onPrimary else colors.onSurfaceVariant,
                        tween(180),
                        label = "文字颜色",
                    )
                Box(
                    Modifier.weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(11.dp))
                        .selectable(
                            active,
                            role = Role.Tab,
                            onClick = { if (!active) onChange(index) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        color = color,
                        fontWeight = FontWeight.Medium,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun FilterField(query: String, hint: String, changed: (String) -> Unit) {
    OutlinedTextField(
        query,
        changed,
        Modifier.fillMaxWidth(),
        singleLine = true,
        placeholder = { Text(hint) },
        shape = RoundedCornerShape(16.dp),
        leadingIcon = { Mark(Symbol.Search) },
        trailingIcon = { if (query.isNotEmpty()) Action(Symbol.Close, "清空") { changed("") } },
        colors =
            OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
            ),
    )
}

@Composable
fun Secondary(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
fun EmptyState(icon: Symbol, title: String, hint: String, action: String, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(20.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.height(32.dp))
        Box(
            Modifier.size(80.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(25.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Mark(icon, MaterialTheme.colorScheme.primary, 38)
        }
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Secondary(hint)
        Button(onClick) { Text(action) }
    }
}
