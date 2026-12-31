package com.wasimaster.wmkeyboard.ime.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.wasimaster.wmkeyboard.core.ui.stringResource
import com.wasimaster.wmkeyboard.ime.R
import com.wasimaster.wmkeyboard.ime.StrictModeFeedback
import com.wasimaster.wmkeyboard.ime.StrictModePulse
import com.wasimaster.wmkeyboard.ime.StrictModeSpaceIndicator
import com.wasimaster.wmkeyboard.ime.strictModeAppliesToField
import com.wasimaster.wmkeyboard.ime.strictModeSpaceOutlineActive
import kotlinx.coroutines.delay

/**
 * Active strict-mode blocked-space pulse, or null while idle or inside a
 * static keyboard preview. Subscribes only its caller.
 */
@Composable
internal fun strictModePulse(): StrictModePulse? {
    if (LocalKeyboardPreviewHost.current) return null
    return StrictModeFeedback.pulse.value
}

/**
 * Brief horizontal shake on the spacebar when Strict Mode blocks Space on a
 * manually typed word. Skipped when [reduceMotion] is enabled.
 */
internal fun Modifier.strictModeSpacebarShake(
    pulse: StrictModePulse?,
    reduceMotion: Boolean,
): Modifier = composed {
    val offsetDp = remember { Animatable(0f) }
    LaunchedEffect(pulse?.seq, reduceMotion) {
        if (pulse == null || reduceMotion) {
            offsetDp.snapTo(0f)
            return@LaunchedEffect
        }
        offsetDp.snapTo(0f)
        val steps = floatArrayOf(6f, -6f, 4f, -4f, 2f, 0f)
        for (target in steps) {
            offsetDp.animateTo(target, tween(durationMillis = 42, easing = LinearEasing))
        }
    }
    graphicsLayer {
        translationX = offsetDp.value.dp.toPx()
    }
}

/**
 * Draws a brief accent border and soft wash around the suggestion strip when
 * Strict Mode blocks Space, directing the user's eye to the suggestions.
 */
internal fun Modifier.strictModeStripPulse(reduceMotion: Boolean): Modifier = composed {
    val pulse = strictModePulse()
    val accent = MaterialTheme.colorScheme.primary
    val glow = remember { Animatable(0f) }
    LaunchedEffect(pulse?.seq, reduceMotion) {
        if (pulse == null) {
            glow.snapTo(0f)
            return@LaunchedEffect
        }
        if (reduceMotion) {
            glow.snapTo(1f)
            delay(450L)
            glow.snapTo(0f)
        } else {
            glow.snapTo(0f)
            glow.animateTo(1f, tween(durationMillis = 90, easing = FastOutSlowInEasing))
            glow.animateTo(0f, tween(durationMillis = 550, easing = FastOutSlowInEasing))
        }
    }
    drawWithContent {
        drawContent()
        val strength = glow.value
        if (strength > 0.005f) {
            val inset = 2.dp.toPx()
            val stroke = 1.5.dp.toPx()
            val corner = 10.dp.toPx()
            val topLeft = Offset(inset, inset)
            val rectSize = Size(
                (size.width - inset * 2).coerceAtLeast(0f),
                (size.height - inset * 2).coerceAtLeast(0f),
            )
            drawRoundRect(
                color = accent.copy(alpha = 0.14f * strength),
                topLeft = topLeft,
                size = rectSize,
                cornerRadius = CornerRadius(corner, corner),
            )
            drawRoundRect(
                color = accent.copy(alpha = 0.75f * strength),
                topLeft = topLeft,
                size = rectSize,
                cornerRadius = CornerRadius(corner, corner),
                style = Stroke(width = stroke),
            )
        }
    }
}

/**
 * Red outline drawn around the spacebar while Strict Mode is active and
 * pressing Space is currently blocked. Scoped to its own composable so
 * toggling it recomposes only this overlay, never the spacebar key or the
 * key grid.
 */
@Composable
internal fun BoxScope.StrictModeSpaceOutline(shape: Shape) {
    val live = LocalLiveUiState.current
    if (live == null || LocalKeyboardPreviewHost.current) return
    val blocked = remember(live) {
        derivedStateOf {
            val state = live.value
            if (!strictModeAppliesToField(state)) return@derivedStateOf false
            strictModeSpaceOutlineActive(
                state = state,
                appTypedWord = StrictModeSpaceIndicator.appTypedWord.value,
                captureTypedWord = StrictModeSpaceIndicator.captureTypedWord.value,
            )
        }
    }.value
    if (!blocked) return
    val width = 2.dp
    val color = MaterialTheme.colorScheme.error
    val borderModifier = if (shape is HexFaceShape) {
        Modifier.hexFaceBorder(width, color, shape)
    } else {
        Modifier.border(width, color, shape)
    }
    Box(modifier = Modifier.matchParentSize().then(borderModifier))
}

/** Hint text flashed on the spacebar while Strict Mode is nudging the user. */
@Composable
internal fun StrictModeSpacebarHint(accentColor: Color, fontScale: Float) {
    SpacebarCorrectionLabel(
        word = stringResource(R.string.ime_key_space_strict_hint),
        contentColor = accentColor,
        fontScale = fontScale,
    )
}
