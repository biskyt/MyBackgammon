package com.biskyt.mybackgammon.ui.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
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
import com.biskyt.mybackgammon.core.Side
import com.biskyt.mybackgammon.ui.theme.BoardTheme
import com.biskyt.mybackgammon.ui.theme.CheckerColours
import com.biskyt.mybackgammon.ui.theme.Fonts
import com.biskyt.mybackgammon.ui.theme.LocalBoardTheme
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
private val Side.facing: Float get() = if (this == Side.WHITE) 0f else 180f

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
    picked: Target?,
    games: Int,
    gameKey: Any,
    bottom: Side,
    clockwise: Boolean,
    canUndo: Boolean,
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
    val turn = game.turn
    val tumble = rememberTumble(game, games)
    val pulse = rememberPulse(picked != null)
    // One layout for the taps, the landings and the Undo button, made again only when the size or the direction changes.
    var boardSize by remember { mutableStateOf(IntSize.Zero) }
    val layout = remember(boardSize, clockwise) { BoardLayout(boardSize.width.toFloat(), boardSize.height.toFloat(), clockwise) }
    val current by rememberUpdatedState(layout)
    // Where a drag let go of a checker that then moved: its landing starts from the finger.
    val letGo = remember { arrayOfNulls<Offset>(1) }
    val landing = rememberLanding(game, gameKey, layout, boardSize != IntSize.Zero, letGo)
    Box(
        modifier
            .testTag(BOARD_TAG)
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
        Canvas(Modifier.fillMaxSize()) {
            val l = BoardLayout(size.width, size.height, clockwise)
            drawCheckers(l, theme, game, picked, landing.flights)
            drawCube(l, theme, game, bottom, measurer)
            (game.phase as? Phase.Moving)?.let { drawDice(l, theme, turn, it, tumble.value) }
        }
        // The flying checkers in a layer of their own: the animation draws only this layer again.
        if (landing.flights.isNotEmpty()) {
            Canvas(Modifier.fillMaxSize()) {
                drawFlights(BoardLayout(size.width, size.height, clockwise), theme, landing, picked?.let { Pick(turn, it) })
            }
        }
        // The picked checker in a layer of its own: its pulse and a drag draw only this layer again.
        if (picked != null) {
            Canvas(Modifier.fillMaxSize()) {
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
 * How far a new roll's tumble has gone: 0 at the roll, 1 when the dice have settled. Only a newer roll than any seen
 * tumbles, and not an older roll that Undo brings back. [games] is the number of
 * finished games, so the count of rolls grows across games too.
 */
@Composable
private fun rememberTumble(game: Game, games: Int): State<Float> {
    val roll = games.toLong() * ROLLS_A_GAME + game.stats.white.rolls + game.stats.black.rolls
    val tumble = remember { Animatable(1f) }
    // A roll with no move made yet still tumbles when the board first shows it (the opening roll of a new match).
    val newest = remember { longArrayOf(if ((game.phase as? Phase.Moving)?.made?.isEmpty() == true) roll - 1 else roll) }
    LaunchedEffect(roll) {
        if (roll > newest[0] && game.phase is Phase.Moving) {
            newest[0] = roll
            tumble.snapTo(0f)
            tumble.animateTo(1f, tween(TUMBLE_MS, easing = LinearOutSlowInEasing))
        }
    }
    return tumble.asState()
}

/** The checkers flying to where they land, and how far they have gone (0 to 1). */
private class Landing(val flights: List<Flight>, val progress: State<Float>)

/**
 * The landing animation: each time the board changes by a play (or an undo), the checkers that moved fly from where
 * they were to where they landed. A new game or match ([gameKey] changed) does not fly. [letGo] holds where a drag let
 * go of the checker that moved: the flight that lands nearest it starts from there.
 */
@Composable
private fun rememberLanding(game: Game, gameKey: Any, layout: BoardLayout, ready: Boolean, letGo: Array<Offset?>): Landing {
    val progress = remember { Animatable(1f) }
    val shown = remember { arrayOf(game.board to gameKey) }
    var flying by remember { mutableStateOf(emptyList<Flight>()) }
    LaunchedEffect(game.board, gameKey) {
        val (before, beforeKey) = shown[0]
        shown[0] = game.board to gameKey
        val finger = letGo[0].also { letGo[0] = null }
        if (!ready || beforeKey != gameKey) return@LaunchedEffect
        var list = flights(before, game.board, layout)
        if (finger != null && list.isNotEmpty()) {
            val dragged = list.minBy { (it.to - finger).getDistance() }
            list = list.map { if (it === dragged) it.copy(from = finger) else it }
        }
        if (list.isEmpty()) return@LaunchedEffect
        flying = list
        try {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(LANDING_MS, easing = FastOutSlowInEasing))
        } finally {
            // Also when a newer change cuts the flight short: no checker stays in the air.
            flying = emptyList()
        }
    }
    return Landing(flying, progress.asState())
}

private const val LANDING_MS = 320

/**
 * The flying checkers: each goes along a straight line, lifted most in the middle, and settles as it lands. One going
 * to the tray shrinks towards its slab. The checker that the player has picked up again is drawn lifted instead.
 */
private fun DrawScope.drawFlights(l: BoardLayout, theme: BoardTheme, landing: Landing, picked: Pick?) {
    val p = landing.progress.value
    val radius = l.checker / 2 * (1f + 0.18f * sin(PI.toFloat() * p))
    for (f in landing.flights) {
        if (picked != null && f.side == picked.side && f.target == picked.target) continue
        val r = if (f.target == Target.Off) radius * (1f - 0.6f * p) else radius
        drawChecker(lerp(f.from, f.to, p), r, theme.checker(f.side), theme)
    }
}

/** The checker that the player picked up: [side]'s top checker at [target]. */
private class Pick(val side: Side, val target: Target)

/** More rolls than any one game has, to keep the count of rolls growing from game to game. */
private const val ROLLS_A_GAME = 100_000L

private const val TUMBLE_MS = 700

/** A beat from 0 to 1 and back, while a checker is picked up; 0 when none is. */
@Composable
private fun rememberPulse(on: Boolean): State<Float> {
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

/** The parts of the board that a move does not change: each point's shape and shading, and its number. */
private class PaintedBoard(
    val layout: BoardLayout,
    val points: List<Pair<Path, Brush>>,
    val labels: List<Pair<TextLayoutResult, Offset>>,
)

private fun CacheDrawScope.paintBoard(l: BoardLayout, theme: BoardTheme, turn: Side, measurer: TextMeasurer): PaintedBoard {
    val style = TextStyle(
        fontFamily = Fonts.sans,
        fontWeight = FontWeight.SemiBold,
        fontSize = (l.labelHeight * 0.62f).toSp(),
        color = theme.pointLabel,
    )
    val points = (1..Board.POINTS).map { point ->
        val (a, b, tip) = l.triangle(point)
        val shade = if (point % 2 == 1) theme.pointA else theme.pointB
        val path = Path().apply {
            moveTo(a.x, a.y)
            lineTo(b.x, b.y)
            lineTo(tip.x, tip.y)
            close()
        }
        path to Brush.linearGradient(listOf(shade.start, shade.end), start = Offset(tip.x, a.y), end = tip)
    }
    // Each player reads the numbers from their own side on their turn: Black's 1-point is White's 24-point.
    val labels = (1..Board.POINTS).map { point -> measurer.measure("${turn.distanceHome(point)}", style) to l.labelCentre(point) }
    return PaintedBoard(l, points, labels)
}

private fun DrawScope.drawBoard(painted: PaintedBoard, theme: BoardTheme, turn: Side) {
    val l = painted.layout
    val corner = CornerRadius(14.dp.toPx())
    drawRoundRect(theme.frame.vertical(), cornerRadius = corner)
    drawRoundRect(Color.White.copy(alpha = 0.12f), Offset(0f, 1.dp.toPx()), Size(size.width, 2.dp.toPx()), corner)
    drawSunken(l.outerField, theme)
    drawSunken(l.homeField, theme)
    drawSunken(l.trayHalf(Side.BLACK), theme)
    drawSunken(l.trayHalf(Side.WHITE), theme)
    drawRoundRect(
        Brush.horizontalGradient(listOf(theme.bar.end, theme.bar.start, theme.bar.end), l.bar.left, l.bar.right),
        l.bar.topLeft,
        l.bar.size,
        CornerRadius(6.dp.toPx()),
    )
    painted.points.forEach { (path, brush) -> drawPath(path, brush) }
    painted.labels.forEach { (text, centre) -> drawCentred(text, centre, turn.facing) }
}

/** Draws [text] with its middle at [centre], turned by [degrees]. */
private fun DrawScope.drawCentred(text: TextLayoutResult, centre: Offset, degrees: Float) {
    rotate(degrees, centre) { drawText(text, topLeft = centre - Offset(text.size.width / 2f, text.size.height / 2f)) }
}

/** A field or tray, sunk into the frame: lit in the middle, with a shadow inside its top edge. */
private fun DrawScope.drawSunken(r: Rect, theme: BoardTheme) {
    val light = Brush.radialGradient(listOf(theme.field.start, theme.field.end), r.center, maxOf(r.width, r.height) * 0.7f)
    drawRoundRect(light, r.topLeft, r.size, CornerRadius(8.dp.toPx()))
    clipRect(r.left, r.top, r.right, r.bottom) {
        val depth = minOf(r.height * 0.06f, 18.dp.toPx())
        val dark = Color.Black.copy(alpha = 0.45f)
        val side = Color.Black.copy(alpha = 0.18f)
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

private fun DrawScope.drawCheckers(l: BoardLayout, theme: BoardTheme, game: Game, picked: Target?, flying: List<Flight>) {
    // The checkers still flying are not on their new place yet: [drawFlights] draws them.
    fun arriving(side: Side, target: Target) = flying.count { it.side == side && it.target == target }
    val board = game.board
    val radius = l.checker / 2
    for (point in 1..Board.POINTS) {
        val side = if (board.points[point - 1] > 0) Side.WHITE else Side.BLACK
        val count = board.count(side, point)
        // The picked checker (the top one) is drawn lifted, in its own layer: see [drawLifted]. It can be the one
        // still flying there, so it is left out once.
        val shown = count - maxOf(arriving(side, Target.Point(point)), if (picked == Target.Point(point)) 1 else 0)
        for (i in 0 until shown) drawChecker(l.checkerCentre(point, i, count), radius, theme.checker(side), theme)
    }
    for (side in Side.entries) {
        val count = board.bar(side)
        val shown = count - maxOf(arriving(side, Target.Bar), if (picked == Target.Bar && side == game.turn) 1 else 0)
        for (i in 0 until shown) drawChecker(l.barCentre(side, i), radius, theme.checker(side), theme)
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
    drawChecker(centre, radius * 1.08f, theme.checker(side), theme, lift = pulse)
}

/**
 * One checker: a shadow under it, a face lit from the top left, a ring, and a thin rim. A lifted one ([lift] is the
 * pulse of its ring, 0 to 1) floats higher, with a gold ring.
 */
internal fun DrawScope.drawChecker(centre: Offset, radius: Float, c: CheckerColours, theme: BoardTheme, lift: Float? = null,) {
    val lifted = lift != null
    val shadow = theme.shadow.copy(alpha = if (lifted) 0.55f else 0.6f)
    drawCircle(shadow, radius * if (lifted) 1.06f else 1f, centre + Offset(0f, radius * if (lifted) 0.35f else 0.12f))
    val light = centre + Offset(-radius * 0.3f, -radius * 0.4f)
    drawCircle(Brush.radialGradient(0f to c.light, 0.45f to c.middle, 1f to c.dark, center = light, radius = radius * 1.6f), radius, centre)
    drawCircle(c.rim, radius * 0.6f, centre, style = Stroke(radius * 0.06f))
    drawCircle(c.rim, radius, centre, style = Stroke(1.dp.toPx()))
    if (lift != null) drawCircle(theme.pickedRing, radius + (2 + 2 * lift).dp.toPx(), centre, style = Stroke((3 + 1.5f * lift).dp.toPx()))
}

private fun DrawScope.drawCube(l: BoardLayout, theme: BoardTheme, game: Game, bottom: Side, measurer: TextMeasurer) {
    val side = l.checker * 0.82f
    val centre = l.cubeCentre(game.cube.owner)
    drawBlock(centre - Offset(side / 2, side / 2), side, theme, alpha = 1f)
    // A cube in the middle shows 64, its highest face, as on a real board.
    val label = if (game.cube.owner == null && game.cube.value == 1) "64" else "${game.cube.value}"
    val text = measurer.measure(label, TextStyle(fontFamily = Fonts.serif, fontSize = (side * 0.45f).toSp(), color = theme.cubeText))
    // The number faces the player who owns the cube. In the middle, it faces the player at the bottom.
    drawCentred(text, centre, (game.cube.owner ?: bottom).facing)
}

/** The dice in the half of the board on the mover's side. The dice already used are dim. */
private fun DrawScope.drawDice(l: BoardLayout, theme: BoardTheme, turn: Side, moving: Phase.Moving, tumble: Float) {
    val faces = moving.faces
    val used = moving.made.map { it.die }.toMutableList()
    val size = if (faces.size == 4) l.die * 0.8f else l.die
    val gap = size * 0.3f
    val total = faces.size * size + (faces.size - 1) * gap
    val centre = l.diceCentre(turn)
    rotate(turn.facing, centre) {
        faces.forEachIndexed { i, face ->
            val alpha = if (used.remove(face)) 0.35f else 1f
            val home = Offset(centre.x - total / 2 + i * (size + gap), centre.y - size / 2)
            // While the dice tumble they roll in from the player's side, turn, and show other faces. This is only a
            // picture: the roll was made before it starts.
            val left = 1f - tumble
            val topLeft = home + Offset(0f, size * 2.2f * left * left)
            val shown = if (tumble < 1f) (face + i + (tumble * TUMBLE_FACES).toInt()) % 6 + 1 else face
            val turnBy = (if (i % 2 == 0) -6f else 4f) + left * if (i % 2 == 0) 540f else -420f
            rotate(turnBy, topLeft + Offset(size / 2, size / 2)) {
                drawBlock(topLeft, size, theme, alpha)
                val cell = size / 3
                for (spot in PIPS.getValue(shown)) {
                    drawCircle(
                        theme.diePip,
                        size * 0.09f,
                        topLeft + Offset(cell * (spot % 3 + 0.5f), cell * (spot / 3 + 0.5f)),
                        alpha = alpha
                    )
                }
            }
        }
    }
}

/** How many other faces a die shows while it tumbles. */
private const val TUMBLE_FACES = 9

/** A die or the cube without its marks: a shaded rounded block with a shadow and a darker bottom edge. */
private fun DrawScope.drawBlock(topLeft: Offset, side: Float, theme: BoardTheme, alpha: Float) {
    val corner = CornerRadius(side * 0.18f)
    val size = Size(side, side)
    drawRoundRect(theme.shadow, topLeft + Offset(0f, side * 0.14f), size, corner, alpha = alpha)
    drawRoundRect(
        Brush.linearGradient(listOf(theme.die.start, theme.die.end), topLeft, topLeft + Offset(side, side)),
        topLeft,
        size,
        corner,
        alpha = alpha
    )
    drawRoundRect(Color.Black.copy(alpha = 0.12f), topLeft + Offset(0f, side * 0.94f), Size(side, side * 0.06f), corner, alpha = alpha)
}

/** The spots of each face, as cells 0 to 8 of a 3 by 3 grid. */
private val PIPS = mapOf(
    1 to listOf(4),
    2 to listOf(0, 8),
    3 to listOf(0, 4, 8),
    4 to listOf(0, 2, 6, 8),
    5 to listOf(0, 2, 4, 6, 8),
    6 to listOf(0, 2, 3, 5, 6, 8),
)
