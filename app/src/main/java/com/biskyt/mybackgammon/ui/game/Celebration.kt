package com.biskyt.mybackgammon.ui.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import com.biskyt.mybackgammon.core.GameResult
import com.biskyt.mybackgammon.core.WinKind
import com.biskyt.mybackgammon.ui.theme.LocalBoardTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/*
 * The celebration of a gammon, a backgammon or a match won, over the whole board, behind the win banner: confetti that
 * falls toward the winner, and for a backgammon or a match also bursts of fireworks. A single win has none: its
 * banner's sparks are enough. It plays only when the game ends.
 */

/** How a win is celebrated: confetti for a gammon, more and fireworks for a backgammon, the most for a match. */
enum class Celebration(val confetti: Int, val fireworks: Int, val ms: Int) {
    GAMMON(confetti = 70, fireworks = 0, ms = 3_500),
    BACKGAMMON(confetti = 120, fireworks = 5, ms = 5_000),
    MATCH(confetti = 160, fireworks = 8, ms = 6_000),
    ;

    companion object {
        /**
         * The celebration of [result]: a match won ([matchWon]) has the most, whatever the game's result. Else null for
         * a single win or a dropped double, and in a match of games ([inGames]), where a gammon counts no more.
         */
        fun of(result: GameResult, matchWon: Boolean = false, inGames: Boolean = false): Celebration? = when {
            matchWon -> MATCH
            result.dropped || inGames -> null
            result.kind == WinKind.GAMMON -> GAMMON
            result.kind == WinKind.BACKGAMMON -> BACKGAMMON
            else -> null
        }
    }
}

/**
 * One piece of confetti, in the board's own square from 0 to 1. It starts at [x] above the top, after [delay] (part
 * of the time), falls [speed] heights in all the time, sways [sway] wide, and turns [spin] times round.
 */
internal class Confetto(
    val x: Float,
    val delay: Float,
    val speed: Float,
    val sway: Float,
    val spin: Float,
    val tint: Int,
)

/** Where this piece is at [t] of the celebration (0 to 1), in the board's square from 0 to 1 (y goes down). */
internal fun Confetto.at(t: Float): Offset {
    val fall = ((t - delay) * speed).coerceAtLeast(0f)
    return Offset(x + sway * sin(fall * 2 * PI.toFloat() * SWAY_CYCLES), -CONFETTO_START + fall)
}

/** How many times a piece sways from side to side while it falls one board height. */
private const val SWAY_CYCLES = 1.5f

/** The confetti of a celebration, the same each time for one [seed]. */
internal fun confetti(seed: Long, count: Int): List<Confetto> {
    val random = Random(seed)
    fun between(from: Float, to: Float) = random.between(from, to)
    return List(count) {
        Confetto(
            x = random.nextFloat(),
            delay = between(0f, 0.35f),
            // Fast enough that every piece has left the board by the end.
            speed = between(1.8f, 2.6f),
            sway = between(0.01f, 0.04f),
            spin = between(1f, 4f),
            tint = random.nextInt(Int.MAX_VALUE),
        )
    }
}

/** How far above the board the confetti starts, in board heights. */
private const val CONFETTO_START = 0.05f

/** One firework: where it bursts (in the board's square), and when (part of the time). */
internal class Firework(val at: Offset, val time: Float)

/** The fireworks of a celebration: one after the other, each in a new place away from the edges, all over by the end. */
internal fun fireworks(seed: Long, count: Int): List<Firework> {
    val random = Random(seed + 1)
    val gap = (1f - FIREWORK_FIRST - FIREWORK_LIFE) / count.coerceAtLeast(1)
    return List(count) { i ->
        val at =
            Offset(random.between(FIREWORK_X.start, FIREWORK_X.endInclusive), random.between(FIREWORK_Y.start, FIREWORK_Y.endInclusive))
        Firework(at, time = FIREWORK_FIRST + i * gap)
    }
}

/** The celebration's tag, for tests. */
const val CELEBRATION_TAG = "celebration"

/** Where the fireworks burst, in the board's square: away from the edges and from the player's panel. */
internal val FIREWORK_X = 0.15f..0.85f
internal val FIREWORK_Y = 0.15f..0.75f

/** When the first firework bursts, as part of the celebration's time. */
private const val FIREWORK_FIRST = 0.05f

/** How long a firework's sparks fly and fade, as part of the celebration's time, and how many sparks it has. */
internal const val FIREWORK_LIFE = 0.3f
private const val FIREWORK_SPARKS = 24

/**
 * The celebration of the game that ended at [endedAt] (`UiState.endedAt`), over the board, falling toward the winner
 * ([upsideDown] when they sit at the top). It is timed from that end, as the dice are from their roll: after a turn of
 * the phone, or back from Stats, it goes on from where it was, or shows nothing once it is over.
 */
@Composable
fun CelebrationLayer(celebration: Celebration, endedAt: Long, upsideDown: Boolean, modifier: Modifier = Modifier) {
    val theme = LocalBoardTheme.current
    val clock = remember(endedAt) { Animatable((since(endedAt).toFloat() / celebration.ms).coerceAtMost(1f)) }
    LaunchedEffect(endedAt) {
        val left = (1f - clock.value) * celebration.ms
        if (left > 0) clock.animateTo(1f, tween(left.toInt(), easing = LinearEasing))
    }
    val pieces = remember(endedAt) { confetti(endedAt, celebration.confetti) }
    val bursts = remember(endedAt) { fireworks(endedAt, celebration.fireworks) }
    // Gold and the look's two accent colours: each shows on the dark board and on the cream one.
    val tints = listOf(theme.pickedRing, theme.accent, theme.accentText)
    // Only over the board: the confetti above its top edge does not show over the player's panel.
    // A layer of its own: each frame draws only the confetti again.
    Canvas(modifier.testTag(CELEBRATION_TAG).upsideDown(upsideDown).clipToBounds().graphicsLayer()) {
        val t = clock.value
        if (t >= 1f) return@Canvas
        val unit = size.minDimension
        for (piece in pieces) {
            val p = piece.at(t)
            // Not yet falling, or below the board.
            if (t < piece.delay || p.y > 1f) continue
            val centre = Offset(p.x * size.width, p.y * size.height)
            // A paper rectangle that turns as it falls: it looks thinner as it turns edge on.
            val turns = piece.spin * t
            val w = unit * 0.014f * (0.3f + 0.7f * abs(cos(turns * 2 * PI.toFloat())))
            val h = unit * 0.022f
            rotate(turns * 360f, centre) {
                drawRect(tints[piece.tint % tints.size], centre - Offset(w / 2, h / 2), Size(w, h))
            }
        }
        for (burst in bursts) {
            val life = (t - burst.time) / FIREWORK_LIFE
            if (life < 0f || life > 1f) continue
            val centre = Offset(burst.at.x * size.width, burst.at.y * size.height)
            val reach = unit * 0.16f * LinearOutSlowInEasing.transform(life)
            repeat(FIREWORK_SPARKS) { k ->
                val angle = 2 * PI.toFloat() * k / FIREWORK_SPARKS
                // The sparks fly out, then drop a little as they fade.
                val at = centre + Offset(cos(angle), sin(angle)) * reach + Offset(0f, unit * 0.05f * life * life)
                drawCircle(tints[k % tints.size].copy(alpha = 1f - life), unit * 0.008f * (1f - life * 0.5f), at)
            }
        }
    }
}
