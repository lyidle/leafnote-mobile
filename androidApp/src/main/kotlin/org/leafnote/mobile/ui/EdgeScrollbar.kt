package org.leafnote.mobile.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.*
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

@Composable
internal fun Modifier.edgeScrollbar(state: ScrollState) =
    edgeScrollbar(state) {
        Extent(state.value.toFloat(), state.maxValue.toFloat())
    }

@Composable
internal fun Modifier.edgeScrollbar(state: LazyListState) =
    edgeScrollbar(state) { height ->
        val layout = state.layoutInfo
        val visible = layout.visibleItemsInfo
        val mean = visible.sumOf { it.size }.toFloat() / visible.size.coerceAtLeast(1)
        val step = mean + layout.mainAxisItemSpacing
        Extent(
            state.firstVisibleItemIndex * step + state.firstVisibleItemScrollOffset,
            layout.totalItemsCount * step +
                layout.beforeContentPadding +
                layout.afterContentPadding - layout.mainAxisItemSpacing - height,
        )
    }

@Composable
internal fun Modifier.edgeScrollbar(state: LazyStaggeredGridState, columns: Int) =
    edgeScrollbar(state) { height ->
        val layout = state.layoutInfo
        val visible = layout.visibleItemsInfo
        val mean = visible.sumOf { it.size.height }.toFloat() / visible.size.coerceAtLeast(1)
        val step = (mean + layout.mainAxisItemSpacing) / columns
        Extent(
            state.firstVisibleItemIndex * step + state.firstVisibleItemScrollOffset,
            layout.totalItemsCount * step +
                layout.beforeContentPadding +
                layout.afterContentPadding - layout.mainAxisItemSpacing - height,
        )
    }

private class Extent(val offset: Float, val range: Float)

private class Thumb(val top: Float, val length: Float, val scale: Float)

// Read scroll position at draw time. Variable-height cells only require visible measurements.
@Composable
private fun Modifier.edgeScrollbar(state: ScrollableState, measure: (Float) -> Extent): Modifier {
    val color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.48f)
    val latest = rememberUpdatedState(measure)
    fun thumb(height: Float, minimum: Float): Thumb? {
        if (height < minimum + 1f || (!state.canScrollForward && !state.canScrollBackward))
            return null
        val extent = latest.value(height)
        val range = extent.range.coerceAtLeast(1f)
        val length = (height * height / (height + range)).coerceIn(minimum, height - 1f)
        val fraction =
            when {
                !state.canScrollBackward -> 0f
                !state.canScrollForward -> 1f
                else -> (extent.offset / range).coerceIn(0f, 1f)
            }
        val travel = height - length
        return Thumb(travel * fraction, length, range / travel)
    }

    return drawWithContent {
            drawContent()
            val bar = thumb(size.height, 32.dp.toPx()) ?: return@drawWithContent
            val width = 4.dp.toPx()
            drawRoundRect(
                color,
                Offset(size.width - width - 2.dp.toPx(), bar.top),
                Size(width, bar.length),
                CornerRadius(width / 2),
            )
        }
        .pointerInput(state) {
            awaitEachGesture {
                val down = awaitFirstDown(pass = PointerEventPass.Initial)
                if (down.position.x < size.width - 16.dp.toPx()) return@awaitEachGesture
                val bar = thumb(size.height.toFloat(), 32.dp.toPx()) ?: return@awaitEachGesture
                if (down.position.y !in bar.top..(bar.top + bar.length)) return@awaitEachGesture
                down.consume()
                var y = down.position.y
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.find { it.id == down.id } ?: break
                    if (change.isConsumed) break
                    change.consume()
                    if (!change.pressed) break
                    state.dispatchRawDelta((change.position.y - y) * bar.scale)
                    y = change.position.y
                }
            }
        }
}
