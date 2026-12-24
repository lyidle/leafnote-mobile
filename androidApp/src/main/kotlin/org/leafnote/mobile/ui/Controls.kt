package org.leafnote.mobile.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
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
fun Segments(
    values: List<String>,
    selected: Int,
    enabled: Boolean = true,
    onChange: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val position by animateFloatAsState(
        selected.coerceAtLeast(0).toFloat(),
        tween(230, easing = FastOutSlowInEasing),
        label = "选中背景",
    )
    Row(
        Modifier.fillMaxWidth()
            .border(1.dp, colors.outlineVariant, RoundedCornerShape(16.dp))
            .padding(5.dp)
            .height(IntrinsicSize.Min)
            .selectableGroup()
            .drawBehind {
                if (selected < 0) return@drawBehind
                val width = size.width / values.size
                val index = if (layoutDirection == LayoutDirection.Ltr) position else values.lastIndex - position
                drawRoundRect(
                    colors.primary,
                    Offset(width * index, 0f),
                    Size(width, size.height),
                    CornerRadius(11.dp.toPx()),
                )
            }
    ) {
        values.forEachIndexed { index, label ->
            val active = selected == index
            val interactions = remember { MutableInteractionSource() }
            val hovered by interactions.collectIsHoveredAsState()
            val pressed by interactions.collectIsPressedAsState()
            val ink = if (active) colors.onPrimary else colors.primary
            val feedback by animateColorAsState(
                when {
                    pressed -> ink.copy(alpha = 0.24f)
                    hovered -> ink.copy(alpha = 0.15f)
                    else -> Color.Transparent
                },
                tween(100),
                label = "分段反馈",
            )
            val color by animateColorAsState(
                if (active) colors.onPrimary else if (hovered) colors.primary else colors.onSurfaceVariant,
                tween(180),
                label = "文字颜色",
            )
            Box(
                Modifier.weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(feedback)
                    .selectable(
                        selected = active,
                        interactionSource = interactions,
                        indication = LocalIndication.current,
                        enabled = enabled,
                        role = Role.Tab,
                        onClick = { if (!active) onChange(index) },
                    )
                    .padding(horizontal = 7.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = color,
                    fontWeight = FontWeight.Medium,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                )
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
