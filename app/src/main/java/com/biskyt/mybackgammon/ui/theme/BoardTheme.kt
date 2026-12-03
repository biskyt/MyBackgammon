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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.biskyt.mybackgammon.R
import com.biskyt.mybackgammon.core.Side

/** The looks the player can choose. Both have black and white checkers on a dark screen. */
enum class Look {
    /** Red and white points on a dark grey board. */
    CLASSIC,

    /** Navy and turquoise points on a cream board in a navy frame. */
    NAVY,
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

    // A dark rim on the white checkers and a light one on the black, so each stands out on any point.
    val white = CheckerColours(Color(0xFFFFFFFF), Color(0xFFEFEAE1), Color(0xFFB9B1A3), Color(0x99000000))
    val black = CheckerColours(Color(0xFF5A5A5A), Color(0xFF262626), Color(0xFF0B0B0B), Color(0x66FFFFFF))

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

        fun of(look: Look): BoardTheme = if (look == Look.CLASSIC) classic else navy
    }
}

/** A checker's shading: [light] where the light falls, [middle], [dark] at the far edge, and its thin [rim]. */
data class CheckerColours(val light: Color, val middle: Color, val dark: Color, val rim: Color)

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
