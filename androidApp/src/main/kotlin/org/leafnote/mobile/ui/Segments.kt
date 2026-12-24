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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

// Keep equal widths when they fit. Share spare width between the labels otherwise.
// Draw the indicator from the same boundaries as the touch targets.
internal fun segmentEdges(width: Int, preferred: List<Int>): List<Float> {
    require(preferred.isNotEmpty() && preferred.all { it > 0 })
    val count = preferred.size
    if (preferred.max() * count <= width) return List(count + 1) { it.toFloat() / count }
    val total = preferred.sum()
    val share = (width - total).coerceAtLeast(0).toFloat() / count
    val available = maxOf(width, total)
    return preferred.runningFold(0f) { left, size -> left + (size + share) / available }
}

@Composable
fun Segments(
    values: List<String>,
    selected: Int,
    enabled: Boolean = true,
    onChange: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val labelStyle = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium)
    val text = rememberTextMeasurer()
    val density = LocalDensity.current
    val textWidths =
        remember(values, labelStyle, text) {
            values.map { text.measure(it, style = labelStyle, maxLines = 1).size.width + 2 }
        }
    BoxWithConstraints(
        Modifier.fillMaxWidth()
            .border(1.dp, colors.outlineVariant, RoundedCornerShape(16.dp))
            .padding(5.dp)
    ) {
        val width = constraints.maxWidth
        val padding =
            with(density) {
                if (textWidths.sum() + 2 * 7.dp.roundToPx() * values.size <= width) 7.dp else 4.dp
            }
        val edges =
            remember(textWidths, density, width) {
                with(density) {
                    val widths = textWidths.map {
                        maxOf(48.dp.roundToPx(), it + 2 * padding.roundToPx())
                    }
                    segmentEdges(width, widths)
                }
            }
        val current = selected.coerceIn(values.indices)
        val bounds by
            animateOffsetAsState(
                Offset(edges[current], edges[current + 1]),
                tween(230, easing = FastOutSlowInEasing),
                label = "选中背景",
            )
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup().drawBehind {
                if (selected !in values.indices) return@drawBehind
                val start = if (layoutDirection == LayoutDirection.Ltr) bounds.x else 1f - bounds.y
                drawRoundRect(
                    colors.primary,
                    Offset(size.width * start, 0f),
                    Size(size.width * (bounds.y - bounds.x), size.height),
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
                val feedback by
                    animateColorAsState(
                        when {
                            pressed -> ink.copy(alpha = 0.24f)
                            hovered -> ink.copy(alpha = 0.15f)
                            else -> Color.Transparent
                        },
                        tween(100),
                        label = "分段反馈",
                    )
                val color by
                    animateColorAsState(
                        if (active) colors.onPrimary
                        else if (hovered) colors.primary else colors.onSurfaceVariant,
                        tween(180),
                        label = "文字颜色",
                    )
                Box(
                    Modifier.weight(edges[index + 1] - edges[index])
                        .fillMaxHeight()
                        .heightIn(min = 48.dp)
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
                        .padding(horizontal = padding, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        color = color,
                        style = labelStyle,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
