package com.biskyt.mybackgammon.ui.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biskyt.mybackgammon.ui.theme.Fonts
import com.biskyt.mybackgammon.ui.theme.LocalBoardTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

/** The kinds of banner, with their sizes. */
enum class BannerKind(val titleSize: TextUnit, val padH: Dp, val padV: Dp) {
    /** The end of a game: "Toby wins a gammon!", with the points or the match score. It has a burst of gold sparks. */
    WIN(34.sp, 32.dp, 18.dp),

    /**
     * No move for a roll: "No moves available" (or "No more moves available" after some moves), with the roll. It
     * shakes from side to side, as a checker that cannot move does. It is smaller, as it fits in one half of the board.
     */
    NO_MOVE(26.sp, 24.dp, 14.dp),
}

/** A banner of [kind] that springs up over the board. [upsideDown] turns it to face the player at the top. */
@Composable
fun Banner(title: String, detail: String, upsideDown: Boolean, kind: BannerKind, modifier: Modifier = Modifier) {
    val win = kind == BannerKind.WIN
    val theme = LocalBoardTheme.current
    // Shown once: after a turn of the phone, or back from Stats, the banner is there at once, with no sparks.
    var shown by rememberSaveable { mutableStateOf(false) }
    val pop = remember { Animatable(if (shown) 1f else 0f) }
    val burst = remember { Animatable(if (shown) 1f else 0f) }
    val shake = remember { Animatable(1f) }
    val shakePx = with(LocalDensity.current) { 10.dp.toPx() }
    LaunchedEffect(Unit) {
        if (shown) return@LaunchedEffect
        shown = true
        launch { pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 220f)) }
        if (win) {
            launch { burst.animateTo(1f, tween(BURST_MS, easing = LinearOutSlowInEasing)) }
        } else {
            shake.snapTo(0f)
            shake.animateTo(1f, tween(SHAKE_MS, delayMillis = SHAKE_AFTER_MS, easing = LinearEasing))
        }
    }
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier
            .upsideDown(upsideDown)
            .graphicsLayer {
                val scale = 0.3f + 0.7f * pop.value
                scaleX = scale
                scaleY = scale
                alpha = (pop.value * 2f).coerceIn(0f, 1f)
                // The same shake as a checker that cannot move.
                translationX = wiggle(shake.value, REFUSAL_HALF_TURNS, shakePx)
            },
        contentAlignment = Alignment.Center,
    ) {
        // The sparks fly out from behind the banner and fade.
        if (win) {
            Canvas(Modifier.matchParentSize()) {
                val t = burst.value
                val reach = size.maxDimension * (0.35f + 0.55f * t)
                repeat(SPARKS) { k ->
                    val angle = 2 * PI.toFloat() * k / SPARKS + k % 3 * 0.15f
                    val at = center + Offset(cos(angle), sin(angle) * 0.6f) * reach
                    drawCircle(theme.pickedRing.copy(alpha = 1f - t), size.minDimension * 0.05f * (1f - t * 0.6f), at)
                }
            }
        }
        Column(
            Modifier
                .shadow(16.dp, shape)
                .background(theme.panel.vertical(), shape)
                .border(2.dp, if (win) theme.pickedRing else theme.accent, shape)
                .padding(horizontal = kind.padH, vertical = kind.padV),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                title,
                fontFamily = Fonts.serif,
                fontSize = kind.titleSize,
                color = if (win) theme.pickedRing else theme.text,
                textAlign = TextAlign.Center,
            )
            Text(detail, fontFamily = Fonts.sans, fontSize = 17.sp, color = theme.text, textAlign = TextAlign.Center)
        }
    }
}

private const val SPARKS = 18
private const val BURST_MS = 1_200

/** The no-move banner shakes once it has sprung up. */
private const val SHAKE_AFTER_MS = 250
private const val SHAKE_MS = 500
