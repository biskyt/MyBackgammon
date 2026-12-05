package com.biskyt.mybackgammon.ui.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.biskyt.mybackgammon.core.Board
import com.biskyt.mybackgammon.core.Side

/** A place on the board that the player can tap: a point (1 to 24), the bar, or the bear-off tray. */
sealed interface Target {
    data class Point(val number: Int) : Target

    data object Bar : Target

    data object Off : Target

    companion object {
        /** The place of board number [n] for [side]'s moves: its bar, its off, or a point. */
        fun of(side: Side, n: Int): Target = when (n) {
            side.barPoint -> Bar
            side.offPoint -> Off
            else -> Point(n)
        }
    }

    /** This place in the board numbers that [side]'s moves use: its bar and its off are numbers of their own. */
    fun numberFor(side: Side): Int = when (this) {
        is Point -> number
        Bar -> side.barPoint
        Off -> side.offPoint
    }
}

/**
 * Where everything on the board goes, for a board of [width] by [height] pixels. White plays from the bottom and Black
 * from the top. Anticlockwise (the default), the home boards (points 1 to 6, and 19 to 24) and the tray are on the
 * right. With [clockwise], White plays clockwise: the board is a mirror image, with the home boards and the tray on
 * the left. The drawing and the tap targets both use this, so they always agree.
 */
class BoardLayout(val width: Float, val height: Float, val clockwise: Boolean = false) {
    private val pad = minOf(width, height) * 0.025f
    private val gap = pad * 0.7f
    private val barWidth = width * 0.06f
    private val trayWidth = width * 0.055f
    private val fieldWidth = (width - 2 * pad - barWidth - trayWidth - 3 * gap) / 2

    // From the left edge, anticlockwise: the outer field, the bar, the home field and the tray. Clockwise mirrors it.
    private fun across(left: Float, w: Float, top: Float = pad, bottom: Float = height - pad) =
        if (clockwise) Rect(width - left - w, top, width - left, bottom) else Rect(left, top, left + w, bottom)

    val frame = Rect(0f, 0f, width, height)

    /** The field with points 7 to 18. */
    val outerField = across(pad, fieldWidth)
    val bar = across(pad + fieldWidth + gap, barWidth)

    /** The field with the home boards: points 1 to 6 and 19 to 24. */
    val homeField = across(pad + fieldWidth + gap + barWidth + gap, fieldWidth)
    val tray = across(width - pad - trayWidth, trayWidth)

    private val fieldInset = fieldWidth * 0.01f
    val pointWidth = (fieldWidth - 2 * fieldInset) / 6
    private val middleGap = outerField.height * 0.06f
    private val rowHeight = (outerField.height - middleGap) / 2

    /** The band at the outer end of each point that holds its number. */
    val labelHeight = minOf(pointWidth * 0.32f, outerField.height * 0.05f)

    /** A checker's diameter: five fit along a point. */
    val checker = minOf(pointWidth * 0.9f, (rowHeight - labelHeight) / 5f)

    /** The distance between the centres of two checkers in a stack: a diameter, and room for the shadow under each. */
    val stackStep = checker * (1 + SHADOW_DROP / 2)

    /** True for the points along the top edge (13 to 24). */
    fun isTop(point: Int): Boolean = point >= 13

    /** The column of [point] (1 to 24): its full width, from its board edge to the middle of the board. */
    fun column(point: Int): Rect {
        // The place from the left of its field, anticlockwise: 13 to 18 and 19 to 24 along the top, 12 to 7 and 6 to 1
        // along the bottom. Clockwise counts from the right.
        val (field, place) = when (point) {
            in 13..18 -> outerField to point - 13
            in 19..24 -> homeField to point - 19
            in 7..12 -> outerField to 12 - point
            else -> homeField to 6 - point
        }
        val index = if (clockwise) 5 - place else place
        val left = field.left + fieldInset + index * pointWidth
        return if (isTop(point)) {
            Rect(left, field.top, left + pointWidth, field.top + rowHeight)
        } else {
            Rect(left, field.bottom - rowHeight, left + pointWidth, field.bottom)
        }
    }

    /** The triangle of [point]: its wide end on the board edge (after the number band) and its tip towards the middle. */
    fun triangle(point: Int): Triple<Offset, Offset, Offset> {
        val c = column(point)
        val inset = pointWidth * 0.04f
        val length = (rowHeight - labelHeight) * 0.92f
        return if (isTop(point)) {
            val base = c.top + labelHeight
            Triple(Offset(c.left + inset, base), Offset(c.right - inset, base), Offset(c.center.x, base + length))
        } else {
            val base = c.bottom - labelHeight
            Triple(Offset(c.left + inset, base), Offset(c.right - inset, base), Offset(c.center.x, base - length))
        }
    }

    /** Where the number of [point] goes. */
    fun labelCentre(point: Int): Offset {
        val c = column(point)
        return Offset(c.center.x, if (isTop(point)) c.top + labelHeight / 2 else c.bottom - labelHeight / 2)
    }

    /**
     * The centre of checker [index] (0 at the board edge) of the [count] on [point]. The checkers stand apart, so the
     * side and the shadow under each one stay clear of the next. When the point has no room for that, they close up.
     */
    fun checkerCentre(point: Int, index: Int, count: Int): Offset {
        val c = column(point)
        val room = rowHeight - labelHeight - checker
        val step = if (count > 1) minOf(stackStep, room / (count - 1)) else 0f
        val along = labelHeight + checker / 2 + index * step
        return Offset(c.center.x, if (isTop(point)) c.top + along else c.bottom - along)
    }

    /** The centre of checker [index] of [side]'s checkers on the bar: White's below the middle, Black's above it. */
    fun barCentre(side: Side, index: Int): Offset {
        val away = checker * 1.1f + index * checker
        return Offset(bar.center.x, if (side == Side.WHITE) bar.center.y + away else bar.center.y - away)
    }

    /** The cube's centre: the middle of the bar, or the end of the bar next to the player who owns it. */
    fun cubeCentre(owner: Side?): Offset = when (owner) {
        null -> bar.center
        Side.WHITE -> Offset(bar.center.x, bar.bottom - checker * 0.75f)
        Side.BLACK -> Offset(bar.center.x, bar.top + checker * 0.75f)
    }

    /** The Undo button's place: the middle of the tray, where both players reach it. */
    val undoButton: Rect = Rect(tray.left, tray.center.y - tray.width * 0.6f, tray.right, tray.center.y + tray.width * 0.6f)

    /** The part of the tray that holds [side]'s checkers borne off: Black's at the top, White's at the bottom. */
    fun trayHalf(side: Side): Rect {
        val half = (tray.height - undoButton.height) / 2 - gap
        return if (side ==
            Side.BLACK
        ) {
            Rect(tray.left, tray.top, tray.right, tray.top + half)
        } else {
            Rect(tray.left, tray.bottom - half, tray.right, tray.bottom)
        }
    }

    /** One borne-off checker, seen from the side, as a slab in [side]'s tray half (index 0 at the board edge). */
    fun offSlab(side: Side, index: Int): Rect {
        val half = trayHalf(side)
        val slab = (half.height - 2 * gap) / Board.CHECKERS
        val inset = half.width * 0.14f
        return if (side == Side.BLACK) {
            val top = half.top + gap + index * slab
            Rect(half.left + inset, top, half.right - inset, top + slab * 0.86f)
        } else {
            val bottom = half.bottom - gap - index * slab
            Rect(half.left + inset, bottom - slab * 0.86f, half.right - inset, bottom)
        }
    }

    /** The centre of [side]'s checker [index] of [count] at [target]: on a point, on the bar, or (a slab) in the tray. */
    fun centre(target: Target, side: Side, index: Int, count: Int): Offset = when (target) {
        is Target.Point -> checkerCentre(target.number, index, count)
        Target.Bar -> barCentre(side, index)
        Target.Off -> offSlab(side, index).center
    }

    /** Where the dice go for [side]'s roll: the middle of the home field for White, of the outer field for Black. */
    fun diceCentre(side: Side): Offset = if (side == Side.WHITE) homeField.center else outerField.center

    /** True when [side]'s dice are in the right half of the board, as it is drawn (White at the bottom). */
    fun diceOnRight(side: Side): Boolean = diceCentre(side).x > width / 2

    /** The die's size. */
    val die: Float get() = checker * 1.35f

    /** The place under [at], or null when it is on none (the frame or the middle of a field between the rows). */
    fun targetAt(at: Offset): Target? = when {
        bar.contains(at) -> Target.Bar
        undoButton.contains(at) -> null
        tray.inflate(gap).contains(at) -> Target.Off
        else -> (1..Board.POINTS).firstOrNull { column(it).contains(at) }?.let { Target.Point(it) }
    }
}
