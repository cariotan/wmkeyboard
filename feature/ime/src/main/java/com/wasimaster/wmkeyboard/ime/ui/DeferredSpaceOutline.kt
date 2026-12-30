package com.wasimaster.wmkeyboard.ime.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.wasimaster.wmkeyboard.ime.DeferredSpaceIndicator

/**
 * Accent outline drawn around the spacebar while a deferred space is waiting
 * for the next key. Scoped to its own composable so toggling
 * [DeferredSpaceIndicator.active] recomposes only this overlay, never the
 * spacebar key or the key grid.
 */
@Composable
internal fun BoxScope.DeferredSpaceOutline(shape: Shape, color: Color) {
    if (LocalLiveUiState.current == null || !DeferredSpaceIndicator.active.value) return
    val width = 2.dp
    val borderModifier = if (shape is HexFaceShape) {
        Modifier.hexFaceBorder(width, color, shape)
    } else {
        Modifier.border(width, color, shape)
    }
    Box(modifier = Modifier.matchParentSize().then(borderModifier))
}
