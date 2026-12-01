package com.biskyt.mybackgammon.ui.game

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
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
import com.biskyt.mybackgammon.core.Phase
import com.biskyt.mybackgammon.core.Side
import com.biskyt.mybackgammon.ui.theme.BoardTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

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

/**
 * How one die rolls: the quarter turns it rolls over, the small angle it stops at (as real dice do), and how far to one
 * side of its place it starts, in sides.
 */
private class DieMotion(val roll: Float, val twist: Float, val drift: Float)

/** Two dice start apart, to each side. */
private val TWO = listOf(DieMotion(3.4f, -0.1f, -0.5f), DieMotion(4.2f, 0.07f, 0.5f))

/** The four dice of a double are near to each other and to the edges of the field, so they move to the side less. */
private val FOUR = listOf(
    DieMotion(3.4f, -0.1f, 0.1f),
    DieMotion(4.0f, 0.07f, 0.05f),
    DieMotion(3.7f, 0.05f, -0.05f),
    DieMotion(3.1f, -0.06f, -0.1f),
)

private fun motion(index: Int, count: Int): DieMotion = (if (count == 4) FOUR else TWO)[index % count]

/** How far a die turns about its other axis for each side that it moves to the side, in quarter turns. */
private const val SIDEWAYS_TURNS = 1.4f

/**
 * The turn of die [index] of [count] at [tumble] of a roll of [face]. The die rolls forward (up the screen) over its
 * edges, and turns the way that it moves to the side. At 1 it stops with [face] on top.
 */
internal fun diePose(face: Int, index: Int, count: Int, tumble: Float): Spin {
    val left = 1f - tumble
    val m = motion(index, count)
    // A cube that rolls toward +y turns about -x, and one that moves toward +x (its drift goes from negative to 0)
    // turns about +y: so each angle goes from its start to 0.
    return Spin.x(left * m.roll * QUARTER) *
        Spin.y(left * m.drift * SIDEWAYS_TURNS * QUARTER) *
        Spin.z(m.twist * (1f + 3f * left)) *
        FACES.first { it.value == face }.rest
}

/** The value on top of a die turned by [pose]. */
internal fun topFace(pose: Spin): Int = FACES.maxBy { (pose * it.normal).z }.value

/** The view of a die at rest: a little from the player's side and from the right, so that two of its sides show. */
private val VIEW = Spin.x(-0.28f) * Spin.y(-0.2f)

/** Where the light comes from on the screen: the top left, in front. */
private val LIGHT = Vec(-0.45f, 0.55f, 0.7f).let { v -> sqrt(v dot v).let { Vec(v.x / it, v.y / it, v.z / it) } }

/** The light for Black's dice, which are turned round on the screen: it still comes from the screen's top left. */
private val LIGHT_TURNED = Vec(-LIGHT.x, -LIGHT.y, LIGHT.z)

/** The dice in the half of the board on the mover's side. The dice already used are dim. */
internal fun DrawScope.drawDice(l: BoardLayout, theme: BoardTheme, turn: Side, moving: Phase.Moving, tumble: Float) {
    val faces = moving.faces
    val used = moving.made.map { it.die }.toMutableList()
    // The size of the cube: its sides show too, so it is smaller than the space that the board keeps for a die.
    val side = (if (faces.size == 4) l.die * 0.8f else l.die) * 0.9f
    val gap = side * 0.7f
    val total = faces.size * side + (faces.size - 1) * gap
    val centre = l.diceCentre(turn)
    val left = 1f - tumble
    rotate(turn.facing, centre) {
        faces.forEachIndexed { i, face ->
            val rest = Offset(centre.x - total / 2 + side / 2 + i * (side + gap), centre.y)
            // The die comes from the player's side (down the screen) and from a little to one side.
            val motion = motion(i, faces.size)
            val at = rest + Offset(motion.drift * side * left, left * motion.roll * side * 0.45f)
            // A used die is dim as a whole, in a layer of its own: else its faces show through its spots.
            val dim = used.remove(face)
            if (dim) drawContext.canvas.saveLayer(Rect(at, side * 1.6f), DIM)
            drawDie(at, side, diePose(face, i, faces.size, tumble), turn == Side.BLACK, theme)
            if (dim) drawContext.canvas.restore()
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
