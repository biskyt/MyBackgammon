package com.biskyt.mybackgammon.ui.game

import androidx.compose.animation.core.Animatable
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biskyt.mybackgammon.ui.theme.Fonts
import com.biskyt.mybackgammon.ui.theme.LocalBoardTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

/**
 * The end of a game: a banner that springs up over the middle of the board, with a burst of gold sparks. [title] says
 * who won ("Toby wins a gammon!"), and [detail] gives the points or the match score. [upsideDown] turns it to face the
 * winner when they sit at the top.
 */
@Composable
fun WinBanner(title: String, detail: String, upsideDown: Boolean, modifier: Modifier = Modifier) {
    val theme = LocalBoardTheme.current
    // Shown once: after a turn of the phone, or back from Stats, the banner is there at once, with no sparks.
    var shown by rememberSaveable { mutableStateOf(false) }
    val pop = remember { Animatable(if (shown) 1f else 0f) }
    val burst = remember { Animatable(if (shown) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (shown) return@LaunchedEffect
        shown = true
        launch { pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 220f)) }
        launch { burst.animateTo(1f, tween(BURST_MS, easing = LinearOutSlowInEasing)) }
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
            },
        contentAlignment = Alignment.Center,
    ) {
        // The sparks fly out from behind the banner and fade.
        Canvas(Modifier.matchParentSize()) {
            val t = burst.value
            val reach = size.maxDimension * (0.35f + 0.55f * t)
            repeat(SPARKS) { k ->
                val angle = 2 * PI.toFloat() * k / SPARKS + k % 3 * 0.15f
                val at = center + Offset(cos(angle), sin(angle) * 0.6f) * reach
                drawCircle(theme.pickedRing.copy(alpha = 1f - t), size.minDimension * 0.05f * (1f - t * 0.6f), at)
            }
        }
        Column(
            Modifier
                .shadow(16.dp, shape)
                .background(theme.panel.vertical(), shape)
                .border(2.dp, theme.pickedRing, shape)
                .padding(horizontal = 32.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(title, fontFamily = Fonts.serif, fontSize = 34.sp, color = theme.pickedRing, textAlign = TextAlign.Center)
            Text(detail, fontFamily = Fonts.sans, fontSize = 17.sp, color = theme.text, textAlign = TextAlign.Center)
        }
    }
}

private const val SPARKS = 18
private const val BURST_MS = 1_200
