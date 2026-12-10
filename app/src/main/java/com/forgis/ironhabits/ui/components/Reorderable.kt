package com.forgis.ironhabits.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.forgis.ironhabits.ui.haptics.HapticEvent
import com.forgis.ironhabits.ui.haptics.LocalHaptics

/**
 * Long-press-and-drag reordering for a `LazyColumn`, without extra dependencies.
 *
 * The dragged item follows the finger through a translation computed against its *current* layout
 * slot, so swaps (which move the slot) never make it jump. Swaps only happen among the keys of the
 * group the drag started in, which lets one list hold several independently ordered sections.
 */
@Stable
class ReorderableListState(val listState: LazyListState) {

    /** Lazy key of the item being dragged, or `null`. */
    var draggingKey: Any? by mutableStateOf(null)
        private set

    private var startTop = 0
    private var distance by mutableFloatStateOf(0f)
    private var layoutAtLastMove: LazyListLayoutInfo? = null

    /** Vertical offset to draw the dragged item at, relative to its layout slot. */
    internal val displacement: Float
        get() {
            val item = itemInfo(draggingKey ?: return 0f) ?: return 0f
            return startTop + distance - item.offset
        }

    internal fun start(key: Any): Boolean {
        val item = itemInfo(key) ?: return false
        draggingKey = key
        startTop = item.offset
        distance = 0f
        layoutAtLastMove = null
        return true
    }

    internal fun dragBy(delta: Float, groupKeys: List<Any>, onMove: (from: Int, to: Int) -> Unit) {
        val key = draggingKey ?: return
        distance += delta
        val layout = listState.layoutInfo
        // Wait for the previous swap to be laid out; stale slots would swap it straight back.
        if (layout === layoutAtLastMove) return
        val current = layout.visibleItemsInfo.firstOrNull { it.key == key } ?: return
        val top = startTop + distance
        val center = top + current.size / 2f

        val target = layout.visibleItemsInfo.firstOrNull { other ->
            other.key != key && other.key in groupKeys && run {
                val otherCenter = other.offset + other.size / 2f
                (other.offset > current.offset && center > otherCenter) ||
                    (other.offset < current.offset && center < otherCenter)
            }
        }
        if (target != null) {
            val from = groupKeys.indexOf(key)
            val to = groupKeys.indexOf(target.key)
            if (from >= 0 && to >= 0) {
                // LazyColumn keeps the first visible item anchored by key; pin the scroll position
                // instead so moving that item does not scroll the whole list.
                val first = listState.firstVisibleItemIndex
                if (current.index == first || target.index == first) {
                    listState.requestScrollToItem(first, listState.firstVisibleItemScrollOffset)
                }
                layoutAtLastMove = layout
                onMove(from, to)
            }
        }
        autoScroll(layout, top, current.size)
    }

    /** Scrolls when the dragged item is pushed past the viewport edges. */
    private fun autoScroll(layout: LazyListLayoutInfo, top: Float, size: Int) {
        val overTop = top - layout.viewportStartOffset
        val overBottom = top + size - layout.viewportEndOffset
        val delta = when {
            overTop < 0 -> overTop
            overBottom > 0 -> overBottom
            else -> return
        }
        listState.dispatchRawDelta(delta.coerceIn(-MAX_SCROLL_STEP, MAX_SCROLL_STEP))
    }

    internal fun end() {
        draggingKey = null
        distance = 0f
        layoutAtLastMove = null
    }

    private fun itemInfo(key: Any): LazyListItemInfo? =
        listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }

    private companion object {
        const val MAX_SCROLL_STEP = 40f
    }
}

@Composable
fun rememberReorderableListState(listState: LazyListState): ReorderableListState =
    remember(listState) { ReorderableListState(listState) }

/**
 * Root modifier of a reorderable lazy item: placement animation for the others, lifted and
 * finger-following for the dragged one. Replaces `Modifier.animateItem()`.
 */
@Composable
fun LazyItemScope.reorderableItem(state: ReorderableListState, key: Any): Modifier {
    val dragging = state.draggingKey == key
    return Modifier
        .then(if (dragging) Modifier.animateItem(placementSpec = null) else Modifier.animateItem())
        .zIndex(if (dragging) 1f else 0f)
        .then(
            if (dragging) {
                Modifier.graphicsLayer {
                    translationY = state.displacement
                    shadowElevation = 8.dp.toPx()
                    scaleX = 1.02f
                    scaleY = 1.02f
                }
            } else {
                Modifier
            },
        )
}

/**
 * Starts a drag on long press over this element. [groupKeys] are the lazy keys of the section the
 * item belongs to, in their current order; [onMove] reorders that section and [onDrop] persists it.
 *
 * Events are consumed on the initial pass once the drag starts, so clickable children (and this
 * element's own `clickable`) neither fire nor scroll the list.
 */
@Composable
fun Modifier.longPressToReorder(
    state: ReorderableListState,
    key: Any,
    groupKeys: List<Any>,
    onMove: (from: Int, to: Int) -> Unit,
    onDrop: () -> Unit,
): Modifier {
    val haptics = LocalHaptics.current
    val keys by rememberUpdatedState(groupKeys)
    val move by rememberUpdatedState(onMove)
    val drop by rememberUpdatedState(onDrop)
    return pointerInput(state, key) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val press = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
            if (!state.start(key)) return@awaitEachGesture
            haptics.perform(HapticEvent.SELECTION)
            press.consume()
            var moved = false
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == press.id } ?: break
                    if (change.changedToUpIgnoreConsumed()) {
                        change.consume()
                        break
                    }
                    val dy = change.positionChangeIgnoreConsumed().y
                    change.consume()
                    if (dy != 0f) {
                        state.dragBy(dy, keys) { from, to ->
                            moved = true
                            move(from, to)
                        }
                    }
                }
            } finally {
                state.end()
                if (moved) drop()
            }
        }
    }
}

/** Moves the element at [from] to [to], returning a new list. */
fun <T> List<T>.moved(from: Int, to: Int): List<T> =
    toMutableList().apply { add(to, removeAt(from)) }
