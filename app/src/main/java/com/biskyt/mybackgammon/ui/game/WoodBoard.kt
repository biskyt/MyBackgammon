package com.biskyt.mybackgammon.ui.game

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp
import com.biskyt.mybackgammon.core.Side
import com.biskyt.mybackgammon.ui.theme.WoodSkin
import com.biskyt.mybackgammon.ui.theme.pictureBrush

/** The wood board's brushes for one size of the board: the frame's grain across and up and down, and the field. */
internal class WoodBrushes(val across: Brush, val upright: Brush, val field: Brush)

/** The brushes of [skin] for the board [l]: each picture is a little taller than the board, also when turned. */
internal fun woodBrushes(skin: WoodSkin, l: BoardLayout): WoodBrushes {
    val tall = l.height * WOOD_SCALE
    return WoodBrushes(
        across = pictureBrush(skin.frame, tall / skin.frame.height),
        upright = pictureBrush(skin.frame, tall / skin.frame.width, turned = true),
        field = pictureBrush(skin.field, tall / skin.field.height),
    )
}

/**
 * The wood board without its points: a cherry frame with mitred corners and a raised, rounded edge, the bar with a
 * seam where the board folds and two brass hinges, the oak fields sunk into the frame, and the trays.
 */
internal fun DrawScope.drawWoodFrame(l: BoardLayout, wood: WoodBrushes) {
    val w = size.width
    val h = size.height
    val corner = CornerRadius(14.dp.toPx())
    clipPath(Path().apply { addRoundRect(RoundRect(Rect(0f, 0f, w, h), corner)) }) {
        // The rails along the top and the bottom have their grain across. The side rails, mitred at the corners, the
        // bar and the tray's rail have their grain up and down.
        drawRect(wood.across)
        val rail = l.outerField.top
        drawPath(Path().apply { mitre(0f, rail, h) }, wood.upright)
        drawPath(Path().apply { mitre(w, w - rail, h) }, wood.upright)
        val fields = listOf(l.outerField, l.homeField).sortedBy { it.left }
        val bar = Rect(fields[0].right, rail, fields[1].left, h - rail)
        val trayRail = if (l.clockwise) Rect(rail, rail, l.homeField.left, h - rail) else Rect(l.homeField.right, rail, w - rail, h - rail)
        for (post in listOf(bar, trayRail)) {
            drawRect(wood.upright, post.topLeft, post.size)
            drawRect(roundedAcross(post), post.topLeft, post.size)
        }
        // The raised edge: light along the top rail's outer edge.
        drawRect(
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.28f), Color.Transparent), 0f, rail * 0.4f),
            size = Size(
                w,
                rail * 0.4f
            )
        )
        drawRoundRect(
            Color.White.copy(alpha = 0.22f),
            Offset(0.75f, 0.75f),
            Size(w - 1.5f, h - 1.5f),
            corner,
            style = Stroke(1.5.dp.toPx())
        )
        // The seam where the board folds, down the middle of the bar.
        val seam = l.bar.center.x
        drawLine(Color.Black.copy(alpha = 0.55f), Offset(seam, 0f), Offset(seam, h), 1.5.dp.toPx())
        drawLine(Color.White.copy(alpha = 0.18f), Offset(seam + 1.5.dp.toPx(), 0f), Offset(seam + 1.5.dp.toPx(), h), 1.dp.toPx())
    }
    drawHinge(l.bar, top = true)
    drawHinge(l.bar, top = false)
    val fieldCorner = 4.dp.toPx()
    drawSunken(l.outerField, wood.field, FIELD_SHADOW, fieldCorner)
    drawSunken(l.homeField, wood.field, FIELD_SHADOW, fieldCorner)
    for (side in Side.entries) {
        val tray = l.trayHalf(side)
        drawSunken(tray, wood.upright, TRAY_SHADOW, fieldCorner)
        // The trays are darker than the frame: the wood inside them is in shadow.
        drawRoundRect(SolidColor(TRAY_DARK), tray.topLeft, tray.size, CornerRadius(fieldCorner))
    }
}

/** A side rail from the board's edge at [edge] to the field's edge at [inner], mitred at both corners. */
private fun Path.mitre(edge: Float, inner: Float, h: Float) {
    val rail = kotlin.math.abs(inner - edge)
    moveTo(edge, 0f)
    lineTo(inner, rail)
    lineTo(inner, h - rail)
    lineTo(edge, h)
    close()
}

/** The rounded top of a post of the frame: dark at both edges, with the light on its left. */
private fun roundedAcross(r: Rect): Brush = Brush.horizontalGradient(
    0f to Color.Black.copy(alpha = 0.35f),
    0.15f to Color.White.copy(alpha = 0.2f),
    0.45f to Color.Transparent,
    0.7f to Color.Transparent,
    1f to Color.Black.copy(alpha = 0.4f),
    startX = r.left,
    endX = r.right,
)

/** A brass hinge on the bar, a fifth of the way along from the [top] or the bottom. */
private fun DrawScope.drawHinge(bar: Rect, top: Boolean) {
    val hingeW = bar.width * 0.36f
    val hingeH = bar.height * 0.11f
    val left = bar.center.x - hingeW / 2
    val y = if (top) bar.top + bar.height * 0.2f else bar.bottom - bar.height * 0.2f - hingeH
    val corner = CornerRadius(hingeW * 0.14f)
    drawRoundRect(Color.Black.copy(alpha = 0.45f), Offset(left, y + 2.dp.toPx()), Size(hingeW, hingeH), corner)
    drawRoundRect(Brush.horizontalGradient(BRASS, left, left + hingeW), Offset(left, y), Size(hingeW, hingeH), corner)
    // The knuckles of the hinge.
    for (k in 1..2) {
        val at = y + hingeH * k / 3
        drawLine(KNUCKLE, Offset(left, at), Offset(left + hingeW, at), 1.5.dp.toPx())
    }
}

/** The lacquer's sheen over the fields: a soft light across them, from the top left. */
internal fun DrawScope.drawLacquer(l: BoardLayout) {
    for (field in listOf(l.outerField, l.homeField)) {
        val sheen = Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.14f),
            0.35f to Color.Transparent,
            0.55f to Color.White.copy(alpha = 0.06f),
            0.72f to Color.Transparent,
            start = field.topLeft,
            end = field.bottomRight,
        )
        drawRect(sheen, field.topLeft, field.size)
    }
}

/** How much taller than the board each wood picture is drawn. */
private const val WOOD_SCALE = 1.1f
private const val FIELD_SHADOW = 0.5f
private const val TRAY_SHADOW = 0.6f
private val TRAY_DARK = Color(0x73280C04)
private val BRASS = listOf(Color(0xFF6D4F1B), Color(0xFFE9CD7D), Color(0xFFB48C3C), Color(0xFFF2D98F), Color(0xFF6A4C19))
private val KNUCKLE = Color(0x99281905)
