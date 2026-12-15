package com.dynamicisland.gesture

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.dynamicisland.settings.IslandSettings
import kotlin.math.abs

/**
 * Gesture Controller: tap, long-press, horizontal swipe (switch activity), swipe-up (dismiss).
 * Each gesture can be switched off in settings. [onSwipeHorizontal] receives +1 (swipe left) or -1.
 */
@Composable
fun Modifier.islandGestures(
    settings: IslandSettings,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onSwipeHorizontal: (Int) -> Unit,
    onSwipeUp: () -> Unit
): Modifier {
    val tap by rememberUpdatedState(onTap)
    val longPress by rememberUpdatedState(onLongPress)
    val swipeH by rememberUpdatedState(onSwipeHorizontal)
    val swipeUp by rememberUpdatedState(onSwipeUp)
    val threshold = with(LocalDensity.current) { 36.dp.toPx() }

    return this
        .pointerInput(settings.tapToExpand, settings.longPress) {
            detectTapGestures(
                onTap = { if (settings.tapToExpand) tap() },
                onLongPress = { if (settings.longPress) longPress() }
            )
        }
        .pointerInput(settings.swipe) {
            if (!settings.swipe) return@pointerInput
            var dx = 0f
            var dy = 0f
            detectDragGestures(
                onDragStart = { dx = 0f; dy = 0f },
                onDragEnd = {
                    when {
                        abs(dx) > abs(dy) && abs(dx) > threshold -> swipeH(if (dx < 0) 1 else -1)
                        dy < -threshold && abs(dy) > abs(dx) -> swipeUp()
                    }
                },
                onDragCancel = { }
            ) { change, drag ->
                change.consume()
                dx += drag.x
                dy += drag.y
            }
        }
}
