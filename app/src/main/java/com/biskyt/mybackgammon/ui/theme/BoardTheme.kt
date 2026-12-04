package com.biskyt.mybackgammon.ui.theme

import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.biskyt.mybackgammon.R
import com.biskyt.mybackgammon.core.Side

/** The looks the player can choose. Each has light and dark checkers on a dark screen. */
enum class Look {
    /** Red and white points on a dark grey board. */
    CLASSIC,

    /** Navy and turquoise points on a cream board in a navy frame. */
    NAVY,

    /** A real wood board: a cherry frame, a light oak field and stained points, with boxwood and ebony checkers. */
    WOOD,
}

/** A gradient from [start] (the wide end of a point, or the light side of a surface) to [end]. */
data class Shade(val start: Color, val end: Color) {
    /** This shade from top to bottom. */
    fun vertical(): Brush = Brush.verticalGradient(listOf(start, end))

    /** This shade along a line, from [from] to [to]. */
    fun diagonal(from: Offset, to: Offset): Brush = Brush.linearGradient(listOf(start, end), from, to)
}

/** The colours of one look. The screen and the player panels are the same in every look: only the board changes. */
data class BoardTheme(
    val frame: Shade,
    val field: Shade,
    val bar: Shade,
    val pointA: Shade,
    val pointB: Shade,
    val pointLabel: Color,
    val accent: Color,
    val accentText: Color,
    val accentButton: Shade,
    val accentButtonEdge: Color,
    val die: Shade,
    val diePip: Color,
    val cubeText: Color,
    val shadow: Color,
    /** The ring and glow round a checker the player has picked up: gold, clear on every board and checker. */
    val pickedRing: Color,
    // A dark rim on the white checkers and a light one on the black, so each stands out on any point.
    val white: CheckerColours = CheckerColours(
        Color(0xFFFFFFFF),
        Color(0xFFEFEAE1),
        Color(0xFFB9B1A3),
        Color(0x99000000),
        Color(0xFFA39A89),
        Color(0x1E78684F),
    ),
    val black: CheckerColours = CheckerColours(
        Color(0xFF5A5A5A),
        Color(0xFF262626),
        Color(0xFF0B0B0B),
        Color(0x66FFFFFF),
        Color(0xFF1B1B1D),
        Color(0x0DFFFFFF),
    ),
    /** The wood pictures of the Wood look (see [WoodSkin]), or null for a look drawn in plain colours. */
    val skin: WoodSkin? = null,
) {
    // The parts that every look shares: the dark screen and panels, and the checkers.
    val screenCentre = Color(0xFF22262B)
    val screenEdge = Color(0xFF101215)
    val panel = Shade(Color(0xFF2E333A), Color(0xFF22262B))
    val text = Color(0xFFF1EEE8)
    val muted = Color(0xFFAEB4BC)
    val opponentPips = Color(0xFFC9CED5)

    /** A lead in pips: green when the player is ahead, red when behind. Both are clear on the dark panels. */
    val ahead = Color(0xFF8BD18F)
    val behind = Color(0xFFF08A7E)
    val button = Shade(Color(0xFF3A4048), Color(0xFF2C3138))

    /** The screen behind the board and the other pages: lighter in the middle. */
    val screen: Brush = Brush.radialGradient(listOf(screenCentre, screenEdge))

    fun checker(side: Side): CheckerColours = if (side == Side.WHITE) white else black

    companion object {
        val classic = BoardTheme(
            frame = Shade(Color(0xFF2B2F35), Color(0xFF1A1D21)),
            field = Shade(Color(0xFF50565E), Color(0xFF3A3F46)),
            bar = Shade(Color(0xFF2D3238), Color(0xFF1C1F23)),
            pointA = Shade(Color(0xFFC9402F), Color(0xFF8C2A20)),
            // Bone, darker than the white checkers, so they stand out on it.
            pointB = Shade(Color(0xFFD6C8B0), Color(0xFFA69479)),
            pointLabel = Color(0xFFD2D6DC),
            accent = Color(0xFFB83A2E),
            accentText = Color(0xFFE8796C),
            accentButton = Shade(Color(0xFFCF4536), Color(0xFFA3302A)),
            accentButtonEdge = Color(0xFF6A1C17),
            die = Shade(Color(0xFFFFFFFF), Color(0xFFE4DED3)),
            diePip = Color(0xFF111111),
            cubeText = Color(0xFF1A1A1A),
            shadow = Color(0xB3000000),
            pickedRing = Color(0xFFF5C542),
        )

        val navy = BoardTheme(
            frame = Shade(Color(0xFF2A4D7A), Color(0xFF172C48)),
            field = Shade(Color(0xFFFBF6EC), Color(0xFFEFE5D2)),
            bar = Shade(Color(0xFF2E5585), Color(0xFF1B3354)),
            pointA = Shade(Color(0xFF2C5282), Color(0xFF1A3150)),
            pointB = Shade(Color(0xFF45BDB7), Color(0xFF23807C)),
            pointLabel = Color(0xFF5C6675),
            accent = Color(0xFF1F8C88),
            accentText = Color(0xFF5FD3CD),
            accentButton = Shade(Color(0xFF1F8C88), Color(0xFF156462)),
            accentButtonEdge = Color(0xFF0E4644),
            die = Shade(Color(0xFFFFFFFF), Color(0xFFE4DED3)),
            diePip = Color(0xFF142844),
            cubeText = Color(0xFF1B3354),
            shadow = Color(0x73172C48),
            pickedRing = Color(0xFFF5C542),
        )

        /** The wood board's colours. Its frame, field and checker faces are pictures: see [WoodSkin]. */
        val wood = BoardTheme(
            frame = Shade(Color(0xFF9A5A44), Color(0xFF6E3B2B)),
            field = Shade(Color(0xFFE6CFA9), Color(0xFFD3B88C)),
            bar = Shade(Color(0xFF9A5A44), Color(0xFF6E3B2B)),
            // A red stain multiplied into the field's oak, and a pale one screened over it: both keep its grain.
            pointA = Shade(Color(0xFFAB5970), Color(0xFF9C4C63)),
            pointB = Shade(Color(0xFF6B6760), Color(0xFF5E5A53)),
            pointLabel = Color(0xFF6B4A30),
            accent = Color(0xFFB5562F),
            accentText = Color(0xFFE89A6E),
            accentButton = Shade(Color(0xFFC0623A), Color(0xFF96462A)),
            accentButtonEdge = Color(0xFF5E2A17),
            die = Shade(Color(0xFFFFFFFF), Color(0xFFE4DED3)),
            diePip = Color(0xFF2A1A10),
            cubeText = Color(0xFF2A2016),
            shadow = Color(0x99000000),
            pickedRing = Color(0xFFF5C542),
            white = CheckerColours(
                Color(0xFFF6E6C0),
                Color(0xFFE2C793),
                Color(0xFFB99263),
                Color(0x66704B1E),
                Color(0xFF8A6836),
                Color(0x215A3C14),
            ),
            black = CheckerColours(
                Color(0xFF4E3E34),
                Color(0xFF2B211B),
                Color(0xFF140E0A),
                Color(0x55FFEBD2),
                Color(0xFF1C140F),
                Color(0x0FFFE6C8),
            ),
        )

        /** The colours of [look]. The Wood look also needs its [WoodSkin]: [rememberBoardTheme] adds it. */
        fun of(look: Look): BoardTheme = when (look) {
            Look.CLASSIC -> classic
            Look.NAVY -> navy
            Look.WOOD -> wood
        }
    }
}

/**
 * A checker's colours: [light] where the light falls, [middle], [dark] at the far edge, its thin [rim], its side
 * ([edge], seen under the face) and the lathe rings turned into its face ([ring]).
 */
data class CheckerColours(val light: Color, val middle: Color, val dark: Color, val rim: Color, val edge: Color, val ring: Color) {
    /** The lower part of the side, in shadow. */
    val edgeShadow: Color = lerp(edge, Color.Black, 0.35f)

    /** The light's shine on the face: brighter on a light checker. */
    val shine: Color = Color.White.copy(alpha = if (light.luminance() > 0.5f) 0.5f else 0.22f)
}

val LocalBoardTheme = staticCompositionLocalOf { BoardTheme.classic }

/** The fonts, bundled with the app: a serif for names and numbers, and a sans serif for other text. */
object Fonts {
    val serif = FontFamily(Font(R.font.dm_serif_display))
    val sans = FontFamily(
        Font(R.font.source_sans_3_regular, FontWeight.Normal),
        Font(R.font.source_sans_3_semibold, FontWeight.SemiBold),
        Font(R.font.source_sans_3_bold, FontWeight.Bold),
    )
}

/** A filled button in the look's accent colour, with white text. */
@Composable
fun accentButtonColors(): ButtonColors =
    ButtonDefaults.buttonColors(containerColor = LocalBoardTheme.current.accent, contentColor = Color.White)

/** A switch in the look's accent: an accent track with a white thumb when on. */
@Composable
fun accentSwitchColors(): SwitchColors =
    SwitchDefaults.colors(checkedTrackColor = LocalBoardTheme.current.accent, checkedThumbColor = Color.White)
