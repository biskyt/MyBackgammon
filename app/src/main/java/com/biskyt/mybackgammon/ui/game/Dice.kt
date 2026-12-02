package com.biskyt.mybackgammon.ui.game

import android.os.SystemClock
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.util.lerp
import com.biskyt.mybackgammon.core.Phase
import com.biskyt.mybackgammon.core.Rules
import com.biskyt.mybackgammon.core.Side
import com.biskyt.mybackgammon.ui.theme.BoardTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/*
 * The dice are cubes drawn in 3D. Each one rolls over its edges from the player's side, and stops with the roll on
 * top. The roll is made first: the animation is only a picture of it.
 *
 * The space has x to the right, y up the screen and z out of the board, toward the eye.
 */

/** A point or a direction in space. */
internal data class Vec(val x: Float, val y: Float, val z: Float) {
    operator fun unaryMinus() = Vec(-x, -y, -z)

    infix fun dot(o: Vec): Float = x * o.x + y * o.y + z * o.z
}

/** A turn in space, as a 3 by 3 matrix, row by row. */
internal class Spin(private val m: FloatArray) {
    operator fun times(v: Vec) = Vec(
        m[0] * v.x + m[1] * v.y + m[2] * v.z,
        m[3] * v.x + m[4] * v.y + m[5] * v.z,
        m[6] * v.x + m[7] * v.y + m[8] * v.z,
    )

    /** The turn back: for a turn, the transpose is the inverse. */
    fun back() = Spin(FloatArray(9) { i -> m[i % 3 * 3 + i / 3] })

    /**
     * How high the middle of a cube with sides of 1, turned by this, is above a cube that lies flat, in sides: 0 flat on
     * a face, and about 0.2 on an edge. The lowest corner is on the board.
     */
    fun height(): Float = (abs(m[6]) + abs(m[7]) + abs(m[8]) - 1f) / 2f

    /** This turn after [o]. */
    operator fun times(o: Spin) = Spin(
        FloatArray(9) { i ->
            val r = i / 3 * 3
            val c = i % 3
            m[r] * o.m[c] + m[r + 1] * o.m[3 + c] + m[r + 2] * o.m[6 + c]
        },
    )

    companion object {
        /** A turn of [a] radians round the x axis: a positive turn takes y toward z. */
        fun x(a: Float) = Spin(floatArrayOf(1f, 0f, 0f, 0f, cos(a), -sin(a), 0f, sin(a), cos(a)))

        /** A turn of [a] radians round the y axis: a positive turn takes z toward x. */
        fun y(a: Float) = Spin(floatArrayOf(cos(a), 0f, sin(a), 0f, 1f, 0f, -sin(a), 0f, cos(a)))

        /** A turn of [a] radians round the z axis, in the board's plane. */
        fun z(a: Float) = Spin(floatArrayOf(cos(a), -sin(a), 0f, sin(a), cos(a), 0f, 0f, 0f, 1f))
    }
}

private val X = Vec(1f, 0f, 0f)
private val Y = Vec(0f, 1f, 0f)
private val Z = Vec(0f, 0f, 1f)

private const val QUARTER = (PI / 2).toFloat()

/**
 * A face of the die: its [value], the way it faces, and its own two axes, along which its spots are drawn. [rest] is
 * the turn that puts it on top.
 */
private class DieFace(val value: Int, val normal: Vec, val across: Vec, val down: Vec, val rest: Spin)

/** The faces of a real die: opposite faces add up to 7. */
private val FACES = listOf(
    DieFace(1, Z, X, -Y, Spin.z(0f)),
    DieFace(6, -Z, X, Y, Spin.x(PI.toFloat())),
    DieFace(2, X, -Z, -Y, Spin.y(-QUARTER)),
    DieFace(5, -X, Z, -Y, Spin.y(QUARTER)),
    DieFace(3, Y, X, Z, Spin.x(QUARTER)),
    DieFace(4, -Y, X, -Z, Spin.x(-QUARTER)),
)

/** How long the dice roll, in milliseconds. */
internal const val ROLL_MS = 1100

/** How long the two dice of a double take to split into four, after they stop, in milliseconds. */
internal const val SPLIT_MS = 550

/** How long the picture of a roll lasts: a double splits after its roll. */
internal fun rollMs(double: Boolean): Int = if (double) ROLL_MS + SPLIT_MS else ROLL_MS

/** How long ago, in milliseconds, the roll made at [rolledAt] was made: long ago for none (a loaded match). */
internal fun sinceRoll(rolledAt: Long?): Long = rolledAt?.let { SystemClock.uptimeMillis() - it } ?: Long.MAX_VALUE

/** How long until the dice of a roll of [dice], made at [rolledAt], stop: 0 when they have stopped. */
internal fun untilDiceStop(rolledAt: Long?, dice: List<Int>): Long = (rollMs(Rules.isDouble(dice)) - sinceRoll(rolledAt)).coerceAtLeast(0L)

/**
 * How one die rolls. It moves toward [heading] (in radians from straight up the screen, clockwise), over [roll] quarter
 * turns, and stops at a small angle, [twist], as real dice do. It starts at [start] of the roll's time and stops at
 * [stop], so the dice do not move together.
 */
internal class DieMotion(val heading: Float, val roll: Float, val twist: Float, val start: Float, val stop: Float) {
    /** The way the die moves across the board: up the screen is +y. */
    val direction = Vec(sin(heading), cos(heading), 0f)

    /** How far this die has rolled at [tumble] of the whole roll: 0 before it starts, 1 when it has stopped. */
    fun progress(tumble: Float): Float = ((tumble - start) / (stop - start)).coerceIn(0f, 1f)
}

/**
 * A motion for each of the two dice that roll (a double's two as well), new for each roll ([seed]). This is only a
 * picture: it has no effect on the roll, which `SecureDice` made before. The dice move toward each other, so their
 * paths do not cross.
 */
internal fun dieMotions(seed: Long): List<DieMotion> {
    val random = Random(seed)
    fun between(from: Float, to: Float) = random.between(from, to)
    return List(2) { i ->
        // The left die moves up and to the right, the right die up and to the left.
        val inward = if (i == 0) 1f else -1f
        DieMotion(
            heading = inward * between(0.4f, 1f) * MAX_HEADING,
            roll = between(2.8f, 4.6f),
            twist = between(-0.14f, 0.14f),
            start = between(0f, 0.12f),
            stop = between(0.8f, 1f),
        )
    }
}

/** A number from [from] to [to], at random. */
internal fun Random.between(from: Float, to: Float): Float = from + nextFloat() * (to - from)

/** The largest angle from straight up at which a die rolls in, in radians (about 26°). */
private const val MAX_HEADING = 0.45f

/** How far a die travels for each quarter turn that it rolls, in sides: less than 1, as it slides a little. */
private const val TRAVEL = 0.35f

/**
 * Where this die is at [tumble], from where it stops, in sides: back along its direction, on
 * the screen, where y goes down.
 */
internal fun DieMotion.offset(tumble: Float): Offset {
    val back = (1f - progress(tumble)) * roll * TRAVEL
    return Offset(-direction.x * back, direction.y * back)
}

/**
 * The turn of a die that rolls with [motion] at [tumble] of a roll of [face]. The die rolls toward its heading over its
 * edges. At its stop it lies with [face] on top.
 */
internal fun diePose(face: Int, motion: DieMotion, tumble: Float): Spin {
    val left = 1f - motion.progress(tumble)
    // A cube that rolls toward +y turns about -x, so its angle goes from its start down to 0. For another heading, the
    // same roll is turned round the z axis to that heading.
    return Spin.z(-motion.heading) * Spin.x(left * motion.roll * QUARTER) *
        Spin.z(motion.heading + motion.twist * (1f + 3f * left)) *
        restOf(face)
}

/** The turn that puts [face] on top. */
private fun restOf(face: Int): Spin = FACES.first { it.value == face }.rest

/** The value on top of a die turned by [pose]. */
internal fun topFace(pose: Spin): Int = FACES.maxBy { (pose * it.normal).z }.value

/**
 * The view of a die: nearly from above, as the board is drawn, so a die at rest shows its top face and only a thin
 * edge of two sides (the owner, 2026-12-01).
 */
private val VIEW = Spin.x(-0.1f) * Spin.y(-0.07f)

/** Where the light comes from on the screen: the top left, in front. */
private val LIGHT = Vec(-0.45f, 0.55f, 0.7f).let { v -> sqrt(v dot v).let { Vec(v.x / it, v.y / it, v.z / it) } }

/** The light for Black's dice, which are turned round on the screen: it still comes from the screen's top left. */
private val LIGHT_TURNED = Vec(-LIGHT.x, -LIGHT.y, LIGHT.z)

/**
 * A roll on its way, [ms] after it was made, and the motion of each of the two dice that roll. A double rolls two dice
 * too, which then split into four.
 */
internal class Rolling(val ms: Float, val motions: List<DieMotion>) {
    /** How far the roll has gone, from 0 to 1: fast at first, then slower as the dice stop. */
    val tumble: Float = LinearOutSlowInEasing.transform((ms / ROLL_MS).coerceIn(0f, 1f))

    /** How far a double's two dice have split into four, from 0 to 1. */
    val split: Float = FastOutSlowInEasing.transform(((ms - ROLL_MS) / SPLIT_MS).coerceIn(0f, 1f))
}

/**
 * Where a die shows, from the middle of the dice, and its size, both in [BoardLayout.die] units, and its turn. It stands
 * for the dice of the roll at [shows]: two of them for each of a double's dice before they split.
 */
internal class DiePlace(val at: Offset, val size: Float, val pose: Spin, val shows: List<Int>)

/** The size of the two dice that roll, and of the four of a double after the split, in [BoardLayout.die] units. */
private const val PAIR = 0.95f
private const val QUAD = 0.7f

/** The space between two dice at rest, in sides: two dice have more, as each one arrives at an angle. */
internal const val PAIR_GAP = 1f
private const val QUAD_GAP = 0.6f

/**
 * Where the dice of a roll of [faces] show while [rolling]. Two dice roll and stop. For a double, each of them then
 * splits into two, which slide apart into a row of four with a small hop, as if each die tipped over to one side.
 */
internal fun dicePlaces(faces: List<Int>, rolling: Rolling): List<DiePlace> {
    val double = faces.size == 4
    val pair = List(2) { i ->
        val motion = rolling.motions[i]
        val rest = Offset((i - 0.5f) * PAIR * (1f + PAIR_GAP), 0f)
        // Before the split, each of a double's two dice stands for two of the four.
        val shows = if (double) listOf(2 * i, 2 * i + 1) else listOf(i)
        DiePlace(rest + motion.offset(rolling.tumble) * PAIR, PAIR, diePose(faces[i], motion, rolling.tumble), shows)
    }
    val split = rolling.split
    if (!double || split <= 0f) return pair
    return List(4) { i ->
        val parent = pair[i / 2]
        val rest = Offset((i - 1.5f) * QUAD * (1f + QUAD_GAP), 0f)
        // The left half tips to the left and the right half to the right, and both come down flat at the end.
        val tip = (if (i % 2 == 0) -1f else 1f) * sin(PI.toFloat() * split) * SPLIT_TIP
        DiePlace(
            at = lerp(parent.at, rest, split),
            size = lerp(PAIR, QUAD, split),
            pose = Spin.y(tip) * parent.pose,
            shows = listOf(i),
        )
    }
}

/** How far each half of a split die tips to its side at the height of its hop, in radians. */
private const val SPLIT_TIP = 0.45f

/** The dice in the half of the board on the mover's side. The dice already used are dim. */
internal fun DrawScope.drawDice(l: BoardLayout, theme: BoardTheme, turn: Side, moving: Phase.Moving, rolling: Rolling) {
    val used = moving.made.map { it.die }.toMutableList()
    val dimmed = moving.faces.map { used.remove(it) }
    val centre = l.diceCentre(turn)
    rotate(turn.facing, centre) {
        for (place in dicePlaces(moving.faces, rolling)) {
            val at = centre + place.at * l.die
            val side = place.size * l.die
            // A used die is dim as a whole, in a layer of its own: else its faces show through its spots.
            val dim = place.shows.all { dimmed[it] }
            if (dim) drawContext.canvas.saveLayer(Rect(at, side * 1.6f), DIM)
            drawDie(at, side, place.pose, turn == Side.BLACK, theme)
            if (dim) drawContext.canvas.restore()
        }
    }
}

/**
 * The opening roll: each player's one die, in their own half of the board and facing them. It rolls in as a die of
 * a turn does ([rolls], one motion each), and then rests. The higher die then rolls again with the other one, as the
 * first roll of the game.
 */
internal fun DrawScope.drawOpeningDice(l: BoardLayout, theme: BoardTheme, opening: Phase.Opening, rolls: Map<Side, Rolling>) {
    val dieSize = l.die * PAIR
    for (side in Side.entries) {
        val face = opening.of(side) ?: continue
        val rolling = rolls.getValue(side)
        val motion = rolling.motions.first()
        val centre = l.diceCentre(side)
        rotate(side.facing, centre) {
            val at = centre + motion.offset(rolling.tumble) * dieSize
            drawDie(at, dieSize, diePose(face, motion, rolling.tumble), side == Side.BLACK, theme)
        }
    }
}

/** The paint of a used die's layer, made when first used: it needs Android, which the plain tests do not have. */
private val DIM by lazy { Paint().apply { alpha = 0.4f } }

/**
 * One die, its middle at [centre], turned by [pose]. A die that is [turned] round on the screen (Black's) keeps its
 * light and shadow the same way on the screen as White's.
 */
private fun DrawScope.drawDie(centre: Offset, side: Float, pose: Spin, turned: Boolean, theme: BoardTheme) {
    // The shadow stays on the board: a die off the board is higher on the screen, and a little larger.
    val lift = pose.height()
    val shadowAt = centre + Offset(side * 0.18f, side * 0.3f) * (if (turned) -1f else 1f)
    val shadow = side * (0.85f + lift * 0.6f)
    drawCircle(Brush.radialGradient(listOf(theme.shadow, Color.Transparent), shadowAt, shadow), shadow, shadowAt)
    val h = side / 2 * (1f + lift * 0.3f)
    val at = centre - Offset(0f, lift * side)
    val turn = VIEW * pose
    val brushes = brushesFor(theme)
    val light = if (turned) LIGHT_TURNED else LIGHT
    val shown = FACES.mapNotNull { face ->
        val n = turn * face.normal
        if (n.z <= 0f) return@mapNotNull null
        val across = turn * face.across
        val down = turn * face.down
        // The face's own square (-1 to 1 both ways) on the screen: the screen's y goes down, and the eye looks along z.
        val origin = at + Offset(n.x * h, -n.y * h)
        val matrix = Matrix().apply {
            values[Matrix.ScaleX] = across.x * h
            values[Matrix.SkewY] = -across.y * h
            values[Matrix.SkewX] = down.x * h
            values[Matrix.ScaleY] = -down.y * h
            values[Matrix.TranslateX] = origin.x
            values[Matrix.TranslateY] = origin.y
        }
        Triple(face, matrix, n dot light)
    }
    // First the rounded edges where the faces meet: each face a little larger, in the edge's colour, so that no board
    // shows between two faces. Then the faces over them.
    for ((_, matrix, _) in shown) {
        withTransform({ transform(matrix) }) {
            drawRoundRect(brushes.edge, Offset(-EDGE, -EDGE), Size(EDGE * 2, EDGE * 2), CornerRadius(FACE_CORNER))
        }
    }
    for ((face, matrix, lit) in shown) withTransform({ transform(matrix) }) { drawFace(face.value, lit, brushes) }
}

/**
 * The brushes of a die's face in its own square: they do not change while the dice roll. [spot] is for a spot with its
 * middle at the square's middle, and [edge] is the colour where two faces meet.
 */
private class FaceBrushes(val face: Brush, val spot: Brush, val edge: Color)

private val brushes = mutableMapOf<BoardTheme, FaceBrushes>()

private fun brushesFor(theme: BoardTheme) = brushes.getOrPut(theme) {
    FaceBrushes(
        face = theme.die.diagonal(Offset(-1f, -1f), Offset(1f, 1f)),
        spot = Brush.radialGradient(listOf(Color.Black, theme.diePip), Offset(-0.06f, -0.06f), SPOT * 1.4f),
        edge = lerp(theme.die.end, Color.Black, 0.3f),
    )
}

/** A face, in its own square from -1 to 1. [light] is how much the face turns to the light (-1 to 1). */
private fun DrawScope.drawFace(value: Int, light: Float, brushes: FaceBrushes) {
    val corner = CornerRadius(FACE_CORNER)
    val square = Size(2f, 2f)
    val topLeft = Offset(-1f, -1f)
    drawRoundRect(brushes.face, topLeft, square, corner)
    // A face turned from the light is darker.
    drawRoundRect(Color.Black, topLeft, square, corner, alpha = (1f - light.coerceIn(0f, 1f)) * 0.55f)
    // The rounded edge catches the light.
    drawRoundRect(
        Color.White,
        Offset(-0.95f, -0.95f),
        Size(1.9f, 1.9f),
        CornerRadius(FACE_CORNER - 0.05f),
        alpha = 0.5f,
        style = Stroke(0.1f)
    )
    for (spot in PIPS.getValue(value)) {
        val c = Offset((spot % 3 - 1) * SPOT_PLACE, (spot / 3 - 1) * SPOT_PLACE)
        // Each spot is sunk into the face: in shadow at its top left, with a light lip at its bottom right.
        translate(c.x, c.y) {
            drawCircle(brushes.spot, SPOT, Offset.Zero)
            drawCircle(Color.White, SPOT, Offset(0.025f, 0.035f), alpha = 0.45f, style = Stroke(0.035f))
        }
    }
}

/** How round a face's corners are, in the face's square from -1 to 1. */
private const val FACE_CORNER = 0.3f

/** How far each face's edge goes past the face, in its square, to fill the seams between the faces. */
private const val EDGE = 1.07f

/** Where the spots are (their middles at a quarter of the face from each edge) and their radius. */
private const val SPOT_PLACE = 0.52f
private const val SPOT = 0.18f

/** The spots of each face, as cells 0 to 8 of a 3 by 3 grid. */
private val PIPS = mapOf(
    1 to listOf(4),
    2 to listOf(0, 8),
    3 to listOf(0, 4, 8),
    4 to listOf(0, 2, 6, 8),
    5 to listOf(0, 2, 4, 6, 8),
    6 to listOf(0, 2, 3, 5, 6, 8),
)
