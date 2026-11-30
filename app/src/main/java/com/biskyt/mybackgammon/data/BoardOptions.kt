package com.biskyt.mybackgammon.data

import com.biskyt.mybackgammon.core.Side
import com.biskyt.mybackgammon.ui.theme.Look

/**
 * How the board looks and sits. [whiteClockwise]: White plays clockwise (seen from White's side, home at the left),
 * not anticlockwise (home at the right, the default). [top]: the player at the top of the screen (Black by default);
 * their panel, the menu they open and the text on their side of the board face them.
 */
data class BoardOptions(val look: Look = Look.CLASSIC, val whiteClockwise: Boolean = false, val top: Side = Side.BLACK)
