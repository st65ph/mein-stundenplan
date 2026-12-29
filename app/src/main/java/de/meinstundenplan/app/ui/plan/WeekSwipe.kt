package de.meinstundenplan.app.ui.plan

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs

internal enum class WeekSwipeDirection { PREVIOUS, NEXT }

// Only change week when the gesture begins at the corresponding scroll edge.
// This leaves the regular horizontal grid scroll available on narrow screens.
internal fun weekSwipeDirection(dx: Float, dy: Float, minimum: Float, startScroll: Int, maxScroll: Int): WeekSwipeDirection? {
    if (abs(dx) < minimum || abs(dx) <= abs(dy) * 1.4f) return null
    return when {
        dx > 0 && startScroll <= 0 -> WeekSwipeDirection.PREVIOUS
        dx < 0 && startScroll >= maxScroll -> WeekSwipeDirection.NEXT
        else -> null
    }
}

@Composable
internal fun Modifier.weekSwipeNavigation(scrollState: ScrollState, onPrevious: () -> Unit, onNext: () -> Unit): Modifier {
    val latestPrevious by rememberUpdatedState(onPrevious)
    val latestNext by rememberUpdatedState(onNext)
    val threshold = with(LocalDensity.current) { 72.dp.toPx() }
    return pointerInput(scrollState, threshold) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val startScroll = scrollState.value
            val maxScroll = scrollState.maxValue
            var last = down.position
            var multiplePointers = false
            var released = false
            do {
                val event = awaitPointerEvent(PointerEventPass.Final)
                if (event.changes.count { it.pressed } > 1) multiplePointers = true
                val pointer = event.changes.firstOrNull { it.id == down.id }
                if (pointer == null) break
                last = pointer.position
                if (!pointer.pressed) released = true
            } while (!released)
            if (released && !multiplePointers) {
                val movement = last - down.position
                when (weekSwipeDirection(movement.x, movement.y, threshold, startScroll, maxScroll)) {
                    WeekSwipeDirection.PREVIOUS -> latestPrevious()
                    WeekSwipeDirection.NEXT -> latestNext()
                    null -> Unit
                }
            }
        }
    }
}
