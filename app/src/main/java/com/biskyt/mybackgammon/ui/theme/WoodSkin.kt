package com.biskyt.mybackgammon.ui.theme

import android.graphics.Matrix
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.res.imageResource
import com.biskyt.mybackgammon.R
import com.biskyt.mybackgammon.core.Side

/**
 * The pictures of the Wood look, bundled with the app (`res/drawable-nodpi`, licences in `assets/licences`): the
 * frame's cherry with its grain across ([frame], turned for the parts with the grain up and down), the field's oak
 * with its grain along the points ([field]), and the boxwood and ebony of the checkers.
 */
class WoodSkin(
    val frame: ImageBitmap,
    val field: ImageBitmap,
    private val boxwood: ImageBitmap,
    private val ebony: ImageBitmap,
) {
    // The picture is 1.7 checkers wide, so each face shows a part of the grain, as a turned piece does.
    private val faces = mapOf(
        Side.WHITE to pictureBrush(boxwood, FACE_WIDTH * 2 * FACE_RADIUS / boxwood.width),
        Side.BLACK to pictureBrush(ebony, FACE_WIDTH * 2 * FACE_RADIUS / ebony.width),
    )

    /**
     * The wood of [side]'s checker face, for a checker of [FACE_RADIUS] with its middle at (0, 0). Draw the face with
     * the canvas moved to the checker's centre and scaled to its size, so the grain moves and grows with the checker.
     */
    fun face(side: Side): Brush = faces.getValue(side)

    companion object {
        /** The radius of the checker that [face] fits. */
        const val FACE_RADIUS = 100f
        private const val FACE_WIDTH = 1.7f
    }
}

/**
 * A brush that paints [image] made [scale] times larger, with its middle at (0, 0). A [turned] picture is turned a
 * quarter turn. Past its edges the picture is mirrored, so the wood has no seams.
 */
fun pictureBrush(image: ImageBitmap, scale: Float, turned: Boolean = false): Brush {
    val shader = ImageShader(image, TileMode.Mirror, TileMode.Mirror)
    shader.setLocalMatrix(
        Matrix().apply {
            setScale(scale, scale)
            postTranslate(-image.width * scale / 2, -image.height * scale / 2)
            if (turned) postRotate(QUARTER_TURN)
        },
    )
    return ShaderBrush(shader)
}

/** The board theme of [look], with the Wood look's pictures, which are loaded only when that look is chosen. */
@Composable
fun rememberBoardTheme(look: Look): BoardTheme {
    val skin = if (look == Look.WOOD) rememberWoodSkin() else null
    return remember(look, skin) { BoardTheme.of(look).copy(skin = skin) }
}

/** The Wood look's pictures, loaded once. */
@Composable
private fun rememberWoodSkin(): WoodSkin {
    val frame = ImageBitmap.imageResource(R.drawable.wood_frame)
    val field = ImageBitmap.imageResource(R.drawable.wood_field)
    val boxwood = ImageBitmap.imageResource(R.drawable.wood_boxwood)
    val ebony = ImageBitmap.imageResource(R.drawable.wood_ebony)
    return remember(frame, field, boxwood, ebony) { WoodSkin(frame, field, boxwood, ebony) }
}

private const val QUARTER_TURN = 90f
