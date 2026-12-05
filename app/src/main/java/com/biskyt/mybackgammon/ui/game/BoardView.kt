package com.biskyt.mybackgammon.ui.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.biskyt.mybackgammon.R
import com.biskyt.mybackgammon.core.Board
import com.biskyt.mybackgammon.core.Game
import com.biskyt.mybackgammon.core.Phase
import com.biskyt.mybackgammon.core.Rules
import com.biskyt.mybackgammon.core.Side
import com.biskyt.mybackgammon.ui.OpeningDice
import com.biskyt.mybackgammon.ui.Play
import com.biskyt.mybackgammon.ui.Refusal
import com.biskyt.mybackgammon.ui.theme.BoardTheme
import com.biskyt.mybackgammon.ui.theme.Fonts
import com.biskyt.mybackgammon.ui.theme.LocalBoardTheme
import com.biskyt.mybackgammon.ui.theme.WoodSkin
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** The test tag of the board. */
const val BOARD_TAG = "board"

/**
 * The turn, in degrees, that makes text on the board face [this] side's player. The board is drawn with White at the
 * bottom (GameScreen turns the whole board round when White sits at the top).
 */
internal val Side.facing: Float get() = if (this == Side.WHITE) 0f else 180f

/** Turns this element round when [on], to face the player at the top of the screen. */
fun Modifier.upsideDown(on: Boolean): Modifier = if (on) rotate(180f) else this

/**
 * The board, drawn with depth: a raised frame, sunken playing fields and trays, shaded points, and checkers, dice and
 * cube with shadows. No point shows where a checker can go. The [picked] checker is lifted, with a pulsing gold ring.
 * A new roll's dice tumble before they settle. The Undo button is in the middle of the tray, for both players.
 *
 * The frame, the fields and the points are drawn from a cache, which changes only with the size, the look, the
 * direction and the turn: a drag draws again only the checkers, the cube and the dice.
 */
@Composable
fun BoardView(
    game: Game,
    showCube: Boolean,
    picked: Target?,
    rolledAt: Long?,
    opening: OpeningDice?,
    gameKey: Any,
    bottom: Side,
    clockwise: Boolean,
    canUndo: Boolean,
    play: Play?,
    refused: Refusal?,
    onTap: (Target) -> Unit,
    onDragStart: (Target) -> Unit,
    onDrop: (Target?) -> Boolean,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val theme = LocalBoardTheme.current
    val measurer = rememberTextMeasurer()
    var dragAt by remember { mutableStateOf<Offset?>(null) }
    val tap by rememberUpdatedState(onTap)
    val dragStart by rememberUpdatedState(onDragStart)
    val drop by rememberUpdatedState(onDrop)
    val description = stringResource(R.string.board_description)
    // No one has the turn in the opening roll: the point numbers face the player at the bottom.
    val turn = if (game.phase is Phase.Opening) bottom else game.turn
    val rollClock = rememberRollClock(rolledAt, (game.phase as? Phase.Moving)?.dice)
    val pulse = rememberPulse(picked != null)
    // One layout for the taps, the landings and the Undo button, made again only when the size or the direction changes.
    var boardSize by remember { mutableStateOf(IntSize.Zero) }
    val layout = remember(boardSize, clockwise) { BoardLayout(boardSize.width.toFloat(), boardSize.height.toFloat(), clockwise) }
    val current by rememberUpdatedState(layout)
    // Where a drag let go of a checker that then moved: its landing starts from the finger.
    val letGo = remember { arrayOfNulls<Offset>(1) }
    val flying = rememberLanding(game, gameKey, play, layout, boardSize != IntSize.Zero, letGo)
    val density = LocalDensity.current
    val refusedShake = rememberRefusal(refused, with(density) { REFUSAL_SHAKE.toPx() })
    val shakePx = with(density) { STOMP_SHAKE.toPx() }
    Box(
        modifier
            .testTag(BOARD_TAG)
            .graphicsLayer { translationX = flying.shake(shakePx) }
            .semantics { contentDescription = description }
            .shadow(16.dp, RoundedCornerShape(14.dp))
            .onSizeChanged { boardSize = it }
            .pointerInput(Unit) { detectTapGestures { at -> current.targetAt(at)?.let(tap) } }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { at ->
                        current.targetAt(at)?.let(dragStart)
                        dragAt = at
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        dragAt = dragAt?.plus(amount)
                    },
                    onDragEnd = {
                        val at = dragAt
                        if (drop(at?.let { current.targetAt(it) })) letGo[0] = at
                        dragAt = null
                    },
                    onDragCancel = {
                        drop(null)
                        dragAt = null
                    },
                )
            }
            .drawWithCache {
                val painted = paintBoard(BoardLayout(size.width, size.height, clockwise), theme, turn, measurer)
                onDrawBehind { drawBoard(painted, theme, turn) }
            },
    ) {
        Canvas(OwnLayer) {
            val l = BoardLayout(size.width, size.height, clockwise)
            drawCheckers(l, theme, game, picked, Effects(flying.landing.flights, refused?.target, refusedShake.value))
            if (showCube) drawCube(l, theme, game, bottom, measurer)
        }
        // The dice in a layer of their own: their tumble draws only this layer again. The first turn's dice show where
        // the opening roll left them, until the first move.
        (game.phase as? Phase.Moving)?.takeIf { opening == null }?.let { moving ->
            // Each roll's dice move their own way: the seed is new for each roll, in each match.
            val seed = rolledAt ?: 0L
            val motions = remember(seed) { dieMotions(seed) }
            Canvas(OwnLayer) {
                drawDice(BoardLayout(size.width, size.height, clockwise), theme, turn, moving, Rolling(rollClock.value, motions))
            }
        }
        // The opening roll's dice, each with its own roll clock, in a layer of their own as they roll.
        opening?.let { shown ->
            val rolls = Side.entries.associateWith { side ->
                val at = shown.rolledAt[side]
                val clock = rememberRollClock(at, shown.dice.of(side)?.let(::listOf))
                val motions = remember(at) { dieMotions(at ?: 0L) }
                clock to motions
            }
            Canvas(OwnLayer) {
                val rolling = rolls.mapValues { (_, it) -> Rolling(it.first.value, it.second) }
                drawOpeningDice(BoardLayout(size.width, size.height, clockwise), theme, shown.dice, rolling)
            }
        }
        // The flying checkers in a layer of their own: the animation draws only this layer again.
        if (flying.landing.flights.isNotEmpty()) {
            Canvas(OwnLayer) {
                drawFlights(BoardLayout(size.width, size.height, clockwise), theme, flying, picked?.let { Pick(turn, it) })
            }
        }
        // The picked checker in a layer of its own: its pulse and a drag draw only this layer again.
        if (picked != null) {
            Canvas(OwnLayer) {
                val l = BoardLayout(size.width, size.height, clockwise)
                val at = dragAt ?: liftedFrom(l, game, picked)
                if (at != null) drawLifted(l, theme, turn, at, pulse.value)
            }
        }
        if (boardSize != IntSize.Zero) {
            val slot = layout.undoButton
            val size = with(LocalDensity.current) { slot.size.toDpSize() }
            UndoButton(canUndo, onUndo, Modifier.offset { IntOffset(slot.left.roundToInt(), slot.top.roundToInt()) }.size(size))
        }
    }
}

/**
 * How long ago, in milliseconds, the roll made at [rolledAt] (see `UiState.rolledAt`) was made, up to the end of its
 * picture ([rollMs]); then [AT_REST_MS]. A rebuild of the screen (a turn of the phone) goes on from where the roll
 * is, and a new double does not show its four dice at rest for a frame before it rolls.
 */
@Composable
private fun rememberRollClock(rolledAt: Long?, dice: List<Int>?): State<Float> {
    val ms = dice?.let { rollMs(Rules.isDouble(it)) } ?: 0
    val clock = remember(rolledAt) { Animatable(since(rolledAt).coerceAtMost(AT_REST_MS.toLong()).toFloat()) }
    LaunchedEffect(rolledAt) {
        val left = ms - clock.value
        if (left > 0) clock.animateTo(ms.toFloat(), tween(left.toInt(), easing = LinearEasing))
        // At rest past any roll's time: an older double that Undo brings back shows its four dice.
        clock.snapTo(AT_REST_MS)
    }
    return clock.asState()
}

/** The landing in progress ([Landing.flights] empty when none is), and its clock in milliseconds. */
private class Flying(val landing: Landing, val clock: State<Float>)

/** The shake of a refused tap: a side-to-side wiggle in pixels that dies away in 0.4 s, from each new [refused]. */
@Composable
private fun rememberRefusal(refused: Refusal?, px: Float): State<Float> {
    val shake = remember { Animatable(1f) }
    // The last refusal shaken, kept over a rebuild of the screen (a turn of the phone), so it does not shake again.
    // The ids start from the time the view model was made, so an id saved before the app restarted is not used again.
    var shaken by rememberSaveable { mutableLongStateOf(refused?.id ?: 0L) }
    LaunchedEffect(refused) {
        if (refused == null || refused.id == shaken) return@LaunchedEffect
        shaken = refused.id
        shake.snapTo(0f)
        shake.animateTo(1f, tween(REFUSAL_MS, easing = LinearEasing))
    }
    return remember(px) { derivedStateOf { wiggle(shake.value, REFUSAL_HALF_TURNS, px) } }
}

/** A side-to-side jolt at [t] (0 to 1) of its time: [halfTurns] swings that die away, up to [px] pixels. */
internal fun wiggle(t: Float, halfTurns: Int, px: Float): Float = px * sin(t * PI.toFloat() * halfTurns) * (1f - t)

internal const val REFUSAL_HALF_TURNS = 6
private const val STOMP_HALF_TURNS = 7

/** How far the shakes move: a refused checker, and the board after a stomp. */
private val REFUSAL_SHAKE = 6.dp
private val STOMP_SHAKE = 5.dp

private const val REFUSAL_MS = 400

/**
 * The landing animation: each time the board changes by a play (or an undo), the checkers that moved fly from where
 * they were to where they landed (see [landing]). A new game or match ([gameKey] changed) does not fly. [letGo] holds
 * where a drag let go of the checker that moved: its flight starts from there.
 */
@Composable
private fun rememberLanding(game: Game, gameKey: Any, play: Play?, layout: BoardLayout, ready: Boolean, letGo: Array<Offset?>,): Flying {
    val clock = remember { Animatable(0f) }
    val shown = remember { arrayOf(game.board to gameKey) }
    var current by remember { mutableStateOf(Landing(emptyList())) }
    LaunchedEffect(game.board, gameKey) {
        val (before, beforeKey) = shown[0]
        shown[0] = game.board to gameKey
        val finger = letGo[0].also { letGo[0] = null }
        if (!ready || beforeKey != gameKey) return@LaunchedEffect
        val next = landing(before, game.board, layout, play, finger)
        if (next.flights.isEmpty()) return@LaunchedEffect
        current = next
        try {
            clock.snapTo(0f)
            clock.animateTo(next.length.toFloat(), tween(next.length, easing = LinearEasing))
        } finally {
            // Also when a newer change cuts the landing short: no checker stays in the air.
            current = Landing(emptyList())
        }
    }
    return Flying(current, clock.asState())
}

/**
 * The flying checkers at the clock's time: each goes from point to point along its path, lifted in the middle of each
 * step. A step that comes down on a blot speeds up into it (a stomp). One going to the tray shrinks towards its slab.
 * The checker that the player has picked up again is drawn lifted instead.
 */
private fun DrawScope.drawFlights(l: BoardLayout, theme: BoardTheme, flying: Flying, picked: Pick?) {
    val now = flying.clock.value
    val landing = flying.landing
    for (f in landing.flights) {
        if (picked != null && f.side == picked.side && f.target == picked.target) continue
        val steps = f.path.size - 1
        val along = ((now - f.start) / (STEP_MS * steps)).coerceIn(0f, 1f) * steps
        val step = along.toInt().coerceAtMost(steps - 1)
        val stomping = step in f.stomps
        val u = along - step
        val eased = if (stomping) u * u else FastOutSlowInEasing.transform(u)
        val lift = sin(PI.toFloat() * u) * if (stomping) 0.32f else 0.18f
        var r = l.checker / 2 * (1f + lift)
        // A checker borne off gets smaller only on its last step, into the tray.
        if (f.target == Target.Off && step == steps - 1) r *= 1f - 0.6f * u
        drawChecker(lerp(f.path[step], f.path[step + 1], eased), r, f.side, theme)
    }
    // Each stomp: a shock ring and a burst of dust from where the checker came down.
    for (stomp in landing.stomps) {
        val t = (now - stomp.time) / STOMP_MS
        if (t < 0f || t > 1f) continue
        val r = l.checker / 2
        drawCircle(theme.pickedRing.copy(alpha = 0.7f * (1f - t)), r * (1f + 1.6f * t), stomp.at, style = Stroke(r * 0.18f * (1f - t) + 1f))
        repeat(DUST) { k ->
            val angle = 2 * PI.toFloat() * k / DUST
            val at = stomp.at + Offset(cos(angle), sin(angle)) * (r * (1.1f + 1.4f * t))
            drawCircle(Color.White.copy(alpha = 0.6f * (1f - t)), r * 0.09f * (1f - t), at)
        }
    }
}

/** The specks of dust a stomp throws out. */
private const val DUST = 10

/** The board's shake after a stomp: a quick side-to-side jolt that dies away, in pixels. */
private fun Flying.shake(px: Float): Float {
    val now = clock.value
    for (stomp in landing.stomps) {
        val t = (now - stomp.time) / STOMP_MS
        if (t in 0f..1f) return wiggle(t, STOMP_HALF_TURNS, px)
    }
    return 0f
}

/** The checker that the player picked up: [side]'s top checker at [target]. */
private class Pick(val side: Side, val target: Target)

/** A roll clock long past the end of any roll's picture: the dice at rest. */
private const val AT_REST_MS = 60_000f

/**
 * A beat from 0 to 1 and back while [on], and 0 at other times: for a picked-up checker, a double's banner and the
 * Take button.
 */
@Composable
internal fun rememberPulse(on: Boolean): State<Float> {
    if (!on) return remember { mutableFloatStateOf(0f) }
    val beat = rememberInfiniteTransition(label = "pulse")
    return beat.animateFloat(0f, 1f, infiniteRepeatable(tween(PULSE_MS), RepeatMode.Reverse), label = "pulse")
}

private const val PULSE_MS = 700

/** A round Undo button with a turning-back arrow, for both players: it reads the same from either side. */
@Composable
private fun UndoButton(enabled: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val theme = LocalBoardTheme.current
    val label = stringResource(R.string.button_undo)
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(
            Modifier
                .fillMaxSize(0.92f)
                .aspectRatio(1f)
                .alpha(if (enabled) 1f else 0.35f)
                .shadow(6.dp, CircleShape)
                .clip(CircleShape)
                .background(theme.button.vertical())
                .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = label },
        ) {
            val r = size.minDimension * 0.26f
            val stroke = Stroke(size.minDimension * 0.07f, cap = StrokeCap.Round)
            drawArc(theme.text, 200f, 250f, false, center - Offset(r, r), Size(2 * r, 2 * r), style = stroke)
            // The arrow head at the arc's start, pointing back the way the arc came.
            val start = center + Offset(r * cos(Math.toRadians(200.0)).toFloat(), r * sin(Math.toRadians(200.0)).toFloat())
            val head = size.minDimension * 0.12f
            drawLine(theme.text, start, start + Offset(0f, -head), stroke.width, StrokeCap.Round)
            drawLine(theme.text, start, start + Offset(head, -head * 0.1f), stroke.width, StrokeCap.Round)
        }
    }
}

/**
 * The parts of the board that a move does not change: each point's shape and shading, its number, and the wood's
 * brushes for the Wood look.
 */
private class PaintedBoard(
    val layout: BoardLayout,
    val points: List<PaintedPoint>,
    val labels: List<Pair<TextLayoutResult, Offset>>,
    val wood: WoodBrushes?,
)

/** A point's shape and its paint. On a wood board, a point is a stain mixed into the wood under it by [blend]. */
private class PaintedPoint(val path: Path, val brush: Brush, val blend: BlendMode)

private fun CacheDrawScope.paintBoard(l: BoardLayout, theme: BoardTheme, turn: Side, measurer: TextMeasurer): PaintedBoard {
    val style = TextStyle(
        fontFamily = Fonts.sans,
        fontWeight = FontWeight.SemiBold,
        fontSize = (l.labelHeight * 0.62f).toSp(),
        color = theme.pointLabel,
    )
    val points = (1..Board.POINTS).map { point ->
        val (a, b, tip) = l.triangle(point)
        val odd = point % 2 == 1
        val shade = if (odd) theme.pointA else theme.pointB
        val path = Path().apply {
            moveTo(a.x, a.y)
            lineTo(b.x, b.y)
            lineTo(tip.x, tip.y)
            close()
        }
        // On wood, [BoardTheme.pointA] is multiplied into the field and [BoardTheme.pointB] screened over it, so the
        // grain shows through both.
        val blend = when {
            theme.skin == null -> BlendMode.SrcOver
            odd -> BlendMode.Multiply
            else -> BlendMode.Screen
        }
        PaintedPoint(path, Brush.linearGradient(listOf(shade.start, shade.end), start = Offset(tip.x, a.y), end = tip), blend)
    }
    // Each player reads the numbers from their own side on their turn: Black's 1-point is White's 24-point.
    val labels = (1..Board.POINTS).map { point -> measurer.measure("${turn.distanceHome(point)}", style) to l.labelCentre(point) }
    return PaintedBoard(l, points, labels, theme.skin?.let { woodBrushes(it, l) })
}

private fun DrawScope.drawBoard(painted: PaintedBoard, theme: BoardTheme, turn: Side) {
    val l = painted.layout
    val wood = painted.wood
    if (wood != null) drawWoodFrame(l, wood) else drawPlainFrame(l, theme)
    painted.points.forEach { drawPath(it.path, it.brush, blendMode = it.blend) }
    if (wood != null) drawLacquer(l)
    painted.labels.forEach { (text, centre) -> drawCentred(text, centre, turn.facing) }
}

/** The board of a plain look without its points: the frame, the fields and trays sunk into it, and the bar. */
private fun DrawScope.drawPlainFrame(l: BoardLayout, theme: BoardTheme) {
    val corner = CornerRadius(14.dp.toPx())
    drawRoundRect(theme.frame.vertical(), cornerRadius = corner)
    drawRoundRect(Color.White.copy(alpha = 0.12f), Offset(0f, 1.dp.toPx()), Size(size.width, 2.dp.toPx()), corner)
    for (r in listOf(l.outerField, l.homeField, l.trayHalf(Side.BLACK), l.trayHalf(Side.WHITE))) drawSunken(r, theme.fieldLight(r))
    val bar = Brush.horizontalGradient(listOf(theme.bar.end, theme.bar.start, theme.bar.end), l.bar.left, l.bar.right)
    drawRoundRect(bar, l.bar.topLeft, l.bar.size, CornerRadius(6.dp.toPx()))
}

/** A field or tray of a plain look: its colour, lit in the middle. */
private fun BoardTheme.fieldLight(r: Rect): Brush =
    Brush.radialGradient(listOf(field.start, field.end), r.center, maxOf(r.width, r.height) * 0.7f)

/** Draws [text] with its middle at [centre], turned by [degrees]. */
private fun DrawScope.drawCentred(text: TextLayoutResult, centre: Offset, degrees: Float) {
    rotate(degrees, centre) { drawText(text, topLeft = centre - Offset(text.size.width / 2f, text.size.height / 2f)) }
}

/**
 * A field or tray, sunk into the frame: filled with [fill], with a shadow inside its top edge ([shadow] its darkest)
 * and its sides.
 */
internal fun DrawScope.drawSunken(r: Rect, fill: Brush, shadow: Float = 0.45f, corner: Float = 8.dp.toPx()) {
    drawRoundRect(fill, r.topLeft, r.size, CornerRadius(corner))
    clipRect(r.left, r.top, r.right, r.bottom) {
        val depth = minOf(r.height * 0.06f, 18.dp.toPx())
        val dark = Color.Black.copy(alpha = shadow)
        val side = Color.Black.copy(alpha = shadow * 0.4f)
        drawRect(Brush.verticalGradient(listOf(dark, Color.Transparent), r.top, r.top + depth), r.topLeft, Size(r.width, depth))
        drawRect(
            Brush.horizontalGradient(listOf(side, Color.Transparent), r.left, r.left + depth / 2),
            r.topLeft,
            Size(depth / 2, r.height)
        )
        drawRect(
            Brush.horizontalGradient(listOf(Color.Transparent, side), r.right - depth / 2, r.right),
            Offset(r.right - depth / 2, r.top),
            Size(depth / 2, r.height),
        )
    }
    drawRoundRect(Color.White.copy(alpha = 0.07f), Offset(r.left, r.bottom - 1.dp.toPx()), Size(r.width, 1.dp.toPx()))
}

/**
 * What changes how the checkers in place are drawn: [flying] are not in their new place yet, and the top checker at
 * [refused] (a tap on a checker that cannot move) is pushed sideways by [shake] pixels.
 */
private class Effects(val flying: List<Flight>, val refused: Target?, val shake: Float)

private fun DrawScope.drawCheckers(l: BoardLayout, theme: BoardTheme, game: Game, picked: Target?, effects: Effects) {
    // The checkers still flying are not on their new place yet: [drawFlights] draws them.
    fun arriving(side: Side, target: Target) = effects.flying.count { it.side == side && it.target == target }

    // The top checker of a refused tap shakes from side to side.
    fun nudge(target: Target, side: Side, i: Int, shown: Int) =
        if (target == effects.refused && side == game.turn && i == shown - 1) Offset(effects.shake, 0f) else Offset.Zero
    val board = game.board
    val radius = l.checker / 2
    for (point in 1..Board.POINTS) {
        val side = if (board.points[point - 1] > 0) Side.WHITE else Side.BLACK
        val count = board.count(side, point)
        // The picked checker (the top one) is drawn lifted, in its own layer: see [drawLifted]. It can be the one
        // still flying there, so it is left out once.
        val shown = count - maxOf(arriving(side, Target.Point(point)), if (picked == Target.Point(point)) 1 else 0)
        for (i in 0 until shown) {
            drawChecker(l.checkerCentre(point, i, count) + nudge(Target.Point(point), side, i, shown), radius, side, theme)
        }
    }
    for (side in Side.entries) {
        val count = board.bar(side)
        val shown = count - maxOf(arriving(side, Target.Bar), if (picked == Target.Bar && side == game.turn) 1 else 0)
        for (i in 0 until shown) drawChecker(l.barCentre(side, i) + nudge(Target.Bar, side, i, shown), radius, side, theme)
        val c = theme.checker(side)
        for (i in 0 until board.off(side) - arriving(side, Target.Off)) {
            val slab = l.offSlab(side, i)
            val brush = Brush.verticalGradient(listOf(c.light, c.middle, c.dark), slab.top, slab.bottom)
            drawRoundRect(brush, slab.topLeft, slab.size, CornerRadius(slab.height / 2))
        }
    }
}

/** Where the picked checker is on the board (the top of its point, or of the bar), or null when it is gone. */
private fun liftedFrom(l: BoardLayout, game: Game, picked: Target): Offset? {
    val board = game.board
    return when (picked) {
        is Target.Point -> board.count(game.turn, picked.number).takeIf { it > 0 }?.let { l.centre(picked, game.turn, it - 1, it) }
        Target.Bar -> board.bar(game.turn).takeIf { it > 0 }?.let { l.centre(picked, game.turn, it - 1, it) }
        Target.Off -> null
    }
}

/** The picked checker, lifted at [centre]: a soft gold glow that swells with the [pulse], and a gold ring. */
private fun DrawScope.drawLifted(l: BoardLayout, theme: BoardTheme, side: Side, centre: Offset, pulse: Float) {
    val radius = l.checker / 2
    drawCircle(theme.pickedRing.copy(alpha = 0.18f + 0.22f * pulse), radius * (1.35f + 0.2f * pulse), centre)
    drawChecker(centre, radius * 1.08f, side, theme, lift = pulse)
}

/**
 * One checker of [side], turned on a lathe: a shadow under it, its side showing under the face, a face lit from the
 * top left (wood in the Wood look, a plain colour in the others) with fine rings, a sunk centre, a rounded edge and a
 * thin rim. A lifted one ([lift] is the pulse of its ring, 0 to 1) floats higher, with a gold ring.
 */
internal fun DrawScope.drawChecker(centre: Offset, radius: Float, side: Side, theme: BoardTheme, lift: Float? = null) {
    val c = theme.checker(side)
    val lifted = lift != null
    val shadow = theme.shadow.copy(alpha = if (lifted) 0.55f else 0.6f)
    drawCircle(shadow, radius * if (lifted) 1.06f else 1f, centre + Offset(0f, radius * if (lifted) 0.4f else SHADOW_DROP))
    // The side: the checker stands up from the board.
    drawCircle(c.edgeShadow, radius, centre + Offset(0f, radius * EDGE))
    drawCircle(c.edge, radius, centre + Offset(0f, radius * EDGE / 2))
    val skin = theme.skin
    if (skin != null) {
        // The grain moves with the checker.
        translate(centre.x, centre.y) {
            scale(radius / WoodSkin.FACE_RADIUS, Offset.Zero) { drawCircle(skin.face(side), WoodSkin.FACE_RADIUS, Offset.Zero) }
        }
    } else {
        val light = centre + Offset(-radius * 0.3f, -radius * 0.4f)
        drawCircle(
            Brush.radialGradient(0f to c.light, 0.45f to c.middle, 1f to c.dark, center = light, radius = radius * 1.6f),
            radius,
            centre
        )
    }
    LATHE_RINGS.forEach { drawCircle(c.ring, radius * it, centre, style = Stroke(radius * 0.035f)) }
    val shine = Brush.radialGradient(listOf(c.shine, Color.Transparent), centre + Offset(-radius * 0.28f, -radius * 0.44f), radius * 0.9f)
    drawCircle(shine, radius, centre)
    // The sunk centre: its top edge in shadow, its bottom edge catching the light.
    val sunk = radius * 0.66f
    val box = Size(2 * sunk, 2 * sunk)
    drawArc(Color.Black.copy(alpha = 0.35f), 190f, 160f, false, centre - Offset(sunk, sunk), box, style = Stroke(radius * 0.07f))
    drawArc(
        Color.White.copy(alpha = 0.3f),
        20f,
        140f,
        false,
        centre - Offset(sunk, sunk - radius * 0.03f),
        box,
        style = Stroke(
            radius * 0.04f
        )
    )
    // The rounded edge: light along the top, dark along the bottom.
    val roll = Brush.verticalGradient(
        listOf(Color.White.copy(alpha = 0.45f), Color.Transparent, Color.Black.copy(alpha = 0.3f)),
        centre.y - radius,
        centre.y + radius,
    )
    drawCircle(roll, radius * 0.96f, centre, style = Stroke(radius * 0.08f))
    drawCircle(c.rim, radius - 0.75.dp.toPx(), centre, style = Stroke(1.5.dp.toPx()))
    if (lift != null) drawCircle(theme.pickedRing, radius + (2 + 2 * lift).dp.toPx(), centre, style = Stroke((3 + 1.5f * lift).dp.toPx()))
}

/**
 * A canvas over the board in a graphics layer of its own: when its animation draws it again, the board under it is
 * not drawn again.
 */
private val OwnLayer = Modifier.fillMaxSize().graphicsLayer { }

/** How far a checker's side shows under its face, as a part of its radius. */
private const val EDGE = 0.16f

/** How far a checker's shadow falls under it at rest, as a part of its radius. A stack leaves room for it. */
internal const val SHADOW_DROP = 0.24f

/** The rings turned into a checker's face, as parts of its radius. */
private val LATHE_RINGS = listOf(0.22f, 0.36f, 0.5f, 0.8f, 0.9f)

private fun DrawScope.drawCube(l: BoardLayout, theme: BoardTheme, game: Game, bottom: Side, measurer: TextMeasurer) {
    val side = l.checker * 0.82f
    val centre = l.cubeCentre(game.cube.owner)
    drawBlock(centre - Offset(side / 2, side / 2), side, theme)
    // A cube in the middle shows 64, its highest face, as on a real board.
    val label = if (game.cube.owner == null && game.cube.value == 1) "64" else "${game.cube.value}"
    val text = measurer.measure(label, TextStyle(fontFamily = Fonts.serif, fontSize = (side * 0.45f).toSp(), color = theme.cubeText))
    // The number faces the player who owns the cube. In the middle, it faces the player at the bottom.
    drawCentred(text, centre, (game.cube.owner ?: bottom).facing)
}

/**
 * The cube without its number: a rounded ivory block with a soft shadow and a bevel (light on the top left, dark on
 * the bottom right).
 */
private fun DrawScope.drawBlock(topLeft: Offset, side: Float, theme: BoardTheme) {
    val corner = CornerRadius(side * 0.22f)
    val size = Size(side, side)
    drawRoundRect(theme.shadow, topLeft + Offset(side * 0.04f, side * 0.12f), size, corner, alpha = 0.8f)
    drawRoundRect(theme.die.diagonal(topLeft, topLeft + Offset(side, side)), topLeft, size, corner)
    val edge = side * 0.035f
    val bevel = Brush.linearGradient(
        listOf(Color.White.copy(alpha = 0.9f), Color.Transparent, Color.Black.copy(alpha = 0.25f)),
        topLeft,
        topLeft + Offset(side, side),
    )
    drawRoundRect(bevel, topLeft + Offset(edge / 2, edge / 2), Size(side - edge, side - edge), corner, style = Stroke(edge))
}
