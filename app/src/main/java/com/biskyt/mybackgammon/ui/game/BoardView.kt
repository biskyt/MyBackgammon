package com.biskyt.mybackgammon.ui.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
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

/** The test tag of the board. */
const val BOARD_TAG = "board"

/** The turn, in degrees, that makes text face [this] side's player: White sits at the bottom, Black at the top. */
val Side.facing: Float get() = if (this == Side.WHITE) 0f else 180f

/**
 * The board, drawn with depth: a raised frame, sunken playing fields and trays, shaded points, and checkers, dice and
 * cube with shadows. No point shows where a checker can go. The [picked] checker is lifted, with a ring.
 *
 * The frame, the fields and the points are drawn from a cache, which changes only with the size, the look and the
 * turn: a drag draws again only the checkers, the cube and the dice.
 */
@Composable
fun BoardView(
    game: Game,
    picked: Target?,
    onTap: (Target) -> Unit,
    onDragStart: (Target) -> Unit,
    onDrop: (Target?) -> Unit,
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
    Box(
        modifier
            .testTag(BOARD_TAG)
            .semantics { contentDescription = description }
            .shadow(16.dp, RoundedCornerShape(14.dp))
            .pointerInput(Unit) { detectTapGestures { at -> layoutOf(size).targetAt(at)?.let(tap) } }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { at ->
                        layoutOf(size).targetAt(at)?.let(dragStart)
                        dragAt = at
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        dragAt = dragAt?.plus(amount)
                    },
                    onDragEnd = {
                        drop(dragAt?.let { layoutOf(size).targetAt(it) })
                        dragAt = null
                    },
                    onDragCancel = {
                        drop(null)
                        dragAt = null
                    },
                )
            }
            .drawWithCache {
                val painted = paintBoard(BoardLayout(size.width, size.height), theme, turn, measurer)
                onDrawBehind { drawBoard(painted, theme, turn) }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val l = BoardLayout(size.width, size.height)
            drawCheckers(l, theme, game, picked, dragAt.takeIf { picked != null })
            drawCube(l, theme, game, measurer)
            (game.phase as? Phase.Moving)?.let { drawDice(l, theme, turn, it) }
        }
    }
}

private fun layoutOf(size: IntSize) = BoardLayout(size.width.toFloat(), size.height.toFloat())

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
    drawSunken(l.leftField, theme)
    drawSunken(l.rightField, theme)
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

private fun DrawScope.drawCheckers(l: BoardLayout, theme: BoardTheme, game: Game, picked: Target?, dragAt: Offset?) {
    val board = game.board
    val radius = l.checker / 2
    var liftedAt: Offset? = null
    for (point in 1..Board.POINTS) {
        val side = if (board.points[point - 1] > 0) Side.WHITE else Side.BLACK
        val count = board.count(side, point)
        val pickedHere = picked == Target.Point(point)
        for (i in 0 until count) {
            val centre = l.checkerCentre(point, i, count)
            if (pickedHere && i == count - 1) liftedAt = centre else drawChecker(centre, radius, theme.checker(side), theme)
        }
    }
    for (side in Side.entries) {
        val count = board.bar(side)
        for (i in 0 until count) {
            val centre = l.barCentre(side, i)
            val lifted = picked == Target.Bar && side == game.turn && i == count - 1
            if (lifted) liftedAt = centre else drawChecker(centre, radius, theme.checker(side), theme)
        }
        val c = theme.checker(side)
        for (i in 0 until board.off(side)) {
            val slab = l.offSlab(side, i)
            val brush = Brush.verticalGradient(listOf(c.light, c.middle, c.dark), slab.top, slab.bottom)
            drawRoundRect(brush, slab.topLeft, slab.size, CornerRadius(slab.height / 2))
        }
    }
    liftedAt?.let { drawChecker(dragAt ?: it, radius * 1.08f, theme.checker(game.turn), theme, lifted = true) }
}

/** One checker: a shadow under it, a face lit from the top left, a ring, and a thin rim. A lifted one floats higher. */
internal fun DrawScope.drawChecker(centre: Offset, radius: Float, c: CheckerColours, theme: BoardTheme, lifted: Boolean = false) {
    val drop = radius * if (lifted) 0.35f else 0.12f
    drawCircle(theme.shadow.copy(alpha = if (lifted) 0.55f else 0.6f), radius * if (lifted) 1.06f else 1f, centre + Offset(0f, drop))
    val light = centre + Offset(-radius * 0.3f, -radius * 0.4f)
    drawCircle(Brush.radialGradient(0f to c.light, 0.45f to c.middle, 1f to c.dark, center = light, radius = radius * 1.6f), radius, centre)
    drawCircle(c.rim, radius * 0.6f, centre, style = Stroke(radius * 0.06f))
    drawCircle(c.rim, radius, centre, style = Stroke(1.dp.toPx()))
    if (lifted) drawCircle(theme.pickedRing, radius + 2.dp.toPx(), centre, style = Stroke(3.dp.toPx()))
}

private fun DrawScope.drawCube(l: BoardLayout, theme: BoardTheme, game: Game, measurer: TextMeasurer) {
    val side = l.checker * 0.82f
    val centre = l.cubeCentre(game.cube.owner)
    drawBlock(centre - Offset(side / 2, side / 2), side, theme, alpha = 1f)
    // A cube in the middle shows 64, its highest face, as on a real board.
    val label = if (game.cube.owner == null && game.cube.value == 1) "64" else "${game.cube.value}"
    val text = measurer.measure(label, TextStyle(fontFamily = Fonts.serif, fontSize = (side * 0.45f).toSp(), color = theme.cubeText))
    // The number faces the player who owns the cube. In the middle, it faces White.
    drawCentred(text, centre, (game.cube.owner ?: Side.WHITE).facing)
}

/** The dice in the half of the board on the mover's side. The dice already used are dim. */
private fun DrawScope.drawDice(l: BoardLayout, theme: BoardTheme, turn: Side, moving: Phase.Moving) {
    val faces = moving.faces
    val used = moving.made.map { it.die }.toMutableList()
    val size = if (faces.size == 4) l.die * 0.8f else l.die
    val gap = size * 0.3f
    val total = faces.size * size + (faces.size - 1) * gap
    val centre = l.diceCentre(turn)
    rotate(turn.facing, centre) {
        faces.forEachIndexed { i, face ->
            val alpha = if (used.remove(face)) 0.35f else 1f
            val topLeft = Offset(centre.x - total / 2 + i * (size + gap), centre.y - size / 2)
            // Each die lies at a slight angle, as dice do on a real board.
            rotate(if (i % 2 == 0) -6f else 4f, topLeft + Offset(size / 2, size / 2)) {
                drawBlock(topLeft, size, theme, alpha)
                val cell = size / 3
                for (spot in PIPS.getValue(face)) {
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
