package com.biskyt.mybackgammon.ui.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biskyt.mybackgammon.R
import com.biskyt.mybackgammon.core.Side
import com.biskyt.mybackgammon.ui.theme.BoardTheme
import com.biskyt.mybackgammon.ui.theme.Fonts
import com.biskyt.mybackgammon.ui.theme.LocalBoardTheme

/**
 * A button in a player's panel. The [primary] one has the accent colour. A button that [pulses] waits for the player to
 * answer, as Take does when the other player doubles.
 */
data class PanelButton(
    val label: String,
    val primary: Boolean = false,
    val enabled: Boolean = true,
    val pulses: Boolean = false,
    val onClick: () -> Unit,
)

/** What one player's panel shows. [scoreLabel] also says when the game is the Crawford game. */
data class PanelInfo(
    val side: Side,
    val name: String,
    val status: String,
    /** True for the player who must act now: their panel has the accent frame and their status the accent colour. */
    val active: Boolean,
    /** The player's pips left, or checkers left when [showMen]. */
    val count: Int,
    val opponentName: String,
    val opponentCount: Int,
    /** True when the panel shows the checkers left in place of the pips left. A tap on either count changes it. */
    val showMen: Boolean,
    /** "MATCH", or "MATCH · CRAWFORD" in the Crawford game. */
    val scoreLabel: String,
    val score: Int,
    /** What wins the match under the score, "of 5" or "best of 3", or null for a match with no limit. */
    val matchOf: String?,
    val buttons: List<PanelButton>,
    val onCount: () -> Unit,
) {
    /** The player's lead, beside the opponent's count: more than 0 when ahead (fewer left). */
    val lead: Int get() = opponentCount - count
}

/** The sizes of a panel: [compact] is for a short screen, as on a folded phone held sideways. */
class PanelSizes(compact: Boolean) {
    // About 40% lower than the first panels (the owner, 2026-11-30: a bigger board, panels up to 50% smaller).
    val height: Dp = if (compact) 48.dp else 70.dp
    val padH: Dp = if (compact) 12.dp else 18.dp
    val gap: Dp = if (compact) 14.dp else 20.dp
    val chip: Dp = if (compact) 20.dp else 28.dp
    val name: TextUnit = if (compact) 16.sp else 20.sp
    val status: TextUnit = if (compact) 12.sp else 14.sp
    val label: TextUnit = if (compact) 9.sp else 10.sp
    val pips: TextUnit = if (compact) 20.sp else 30.sp
    val opponentPips: TextUnit = if (compact) 15.sp else 20.sp
    val lead: TextUnit = if (compact) 12.sp else 15.sp
    val button: Dp = if (compact) 34.dp else 40.dp
}

/**
 * One player's panel: name and status, their own pips left (large), the opponent's pips left (smaller and lighter),
 * the match score, and the buttons for what they can do now. The top panel is turned to face the player across the
 * table.
 */
@Composable
fun PlayerPanel(info: PanelInfo, sizes: PanelSizes, onMenu: () -> Unit, modifier: Modifier = Modifier) {
    val theme = LocalBoardTheme.current
    val shape = RoundedCornerShape(16.dp)
    val active = info.active
    Row(
        modifier
            .fillMaxWidth()
            // At least this high: larger text (the system's font size) makes the panel higher, not cut off.
            .heightIn(min = sizes.height)
            .shadow(10.dp, shape)
            .clip(shape)
            .background(theme.panel.vertical())
            .border(if (active) 2.dp else 1.dp, if (active) theme.accent else Color.White.copy(alpha = 0.06f), shape)
            .padding(horizontal = sizes.padH),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(sizes.gap),
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Chip(info.side, sizes.chip, theme)
            Column {
                Text(
                    info.name,
                    fontFamily = Fonts.serif,
                    fontSize = sizes.name,
                    color = theme.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    info.status,
                    fontFamily = Fonts.sans,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = sizes.status,
                    color = if (active) theme.accentText else theme.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sizes.gap / 2)) {
            // A tap on either count changes both between pips left and checkers left.
            val countClick = Modifier.clickable(onClickLabel = stringResource(R.string.count_change), onClick = info.onCount)
            Figure(
                label = stringResource(if (info.showMen) R.string.men_left else R.string.pips_left),
                value = "${info.count}",
                valueSize = sizes.pips,
                sizes = sizes,
                modifier = countClick.widthIn(min = 72.dp),
            )
            Box(Modifier.width(1.dp).height(sizes.height * 0.55f).background(Color.White.copy(alpha = 0.12f)))
            Figure(
                label = info.opponentName.uppercase(),
                value = "${info.opponentCount}",
                valueSize = sizes.opponentPips,
                valueColour = theme.opponentPips,
                sizes = sizes,
                modifier = countClick.widthIn(min = 64.dp),
            ) { Lead(info.lead, sizes) }
        }
        Figure(
            label = info.scoreLabel,
            value = "${info.score}",
            valueSize = sizes.pips,
            sizes = sizes,
            modifier = Modifier.widthIn(min = 64.dp),
        ) {
            // "of 5" or "best of 3": what wins the match, less clear than the score.
            info.matchOf?.let { Small(it, theme.muted, sizes) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            MenuButton(sizes.button, theme, onMenu)
            info.buttons.forEach { PanelActionButton(it, sizes, theme) }
        }
    }
}

@Composable
private fun Figure(
    label: String,
    value: String,
    valueSize: TextUnit,
    sizes: PanelSizes,
    modifier: Modifier = Modifier,
    valueColour: Color = LocalBoardTheme.current.text,
    after: @Composable RowScope.() -> Unit = {},
) {
    val theme = LocalBoardTheme.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        // A long name is cut short, but the numbers under it always show in full.
        Text(
            label,
            modifier = Modifier.widthIn(max = 120.dp),
            fontFamily = Fonts.sans,
            fontWeight = FontWeight.Bold,
            fontSize = sizes.label,
            lineHeight = sizes.label,
            letterSpacing = 1.2.sp,
            color = theme.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                value,
                modifier = Modifier.alignByBaseline(),
                fontFamily = Fonts.serif,
                fontSize = valueSize,
                lineHeight = valueSize,
                color = valueColour,
                softWrap = false,
            )
            after()
        }
    }
}

/** The player's lead beside the opponent's count: green when ahead, red when behind. */
@Composable
private fun RowScope.Lead(lead: Int, sizes: PanelSizes) {
    val theme = LocalBoardTheme.current
    val colour = when {
        lead > 0 -> theme.ahead
        lead < 0 -> theme.behind
        else -> theme.muted
    }
    Small(leadText(lead), colour, sizes)
}

/** Small bold text beside a figure, on its baseline. */
@Composable
private fun RowScope.Small(text: String, colour: Color, sizes: PanelSizes) {
    Text(
        text,
        modifier = Modifier.alignByBaseline(),
        fontFamily = Fonts.sans,
        fontWeight = FontWeight.Bold,
        fontSize = sizes.lead,
        color = colour,
        softWrap = false,
    )
}

/** How much a button that waits for an answer grows at the top of its pulse. */
private const val BUTTON_PULSE = 0.08f

/** A lead in pips or checkers as the panel shows it: "+32", "−6" (with a minus sign) or "0". */
internal fun leadText(lead: Int): String = when {
    lead > 0 -> "+$lead"
    lead < 0 -> "\u2212${-lead}"
    else -> "0"
}

/** A checker of [side]'s colour, to show which colour the player has. */
@Composable
private fun Chip(side: Side, size: Dp, theme: BoardTheme) {
    Canvas(Modifier.size(size)) {
        // The checker's side and shadow show under it: the whole checker is CHIP_HEIGHT radii high, inside the chip.
        val r = this.size.minDimension / CHIP_HEIGHT
        drawChecker(Offset(this.size.width / 2, r), r, side, theme)
    }
}

/** How many radii high a checker is drawn, with its side and its shadow under it. */
private const val CHIP_HEIGHT = 2.24f

@Composable
private fun MenuButton(size: Dp, theme: BoardTheme, onClick: () -> Unit) {
    val label = stringResource(R.string.menu)
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier
            .size(size)
            .clip(shape)
            .background(theme.button.vertical())
            .border(1.dp, Color.White.copy(alpha = 0.08f), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        // Three bars of different heights: the menu holds the look, the stats and a new match.
        Canvas(Modifier.size(size * 0.46f)) {
            val stroke = 2.dp.toPx()
            val w = this.size.width
            val h = this.size.height
            listOf(0.15f to 0.55f, 0.5f to 0f, 0.85f to 0.3f).forEach { (x, top) ->
                drawLine(SolidColor(theme.text), Offset(w * x, h), Offset(w * x, h * top), stroke, StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun PanelActionButton(button: PanelButton, sizes: PanelSizes, theme: BoardTheme) {
    val shape = RoundedCornerShape(12.dp)
    val fill = if (button.primary) theme.accentButton else theme.button
    val pulse = rememberPulse(button.pulses)
    Box(
        Modifier
            .graphicsLayer {
                val scale = 1f + BUTTON_PULSE * pulse.value
                scaleX = scale
                scaleY = scale
            }
            .heightIn(min = sizes.button)
            .alpha(if (button.enabled) 1f else 0.4f)
            .shadow(if (button.primary) 4.dp else 1.dp, shape)
            .clip(shape)
            .background(fill.vertical())
            .border(1.dp, if (button.primary) theme.accentButtonEdge else Color.White.copy(alpha = 0.08f), shape)
            .clickable(enabled = button.enabled, role = Role.Button, onClick = button.onClick)
            .padding(horizontal = if (button.primary) 24.dp else 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            button.label,
            fontFamily = Fonts.sans,
            fontWeight = if (button.primary) FontWeight.Bold else FontWeight.SemiBold,
            fontSize = 17.sp,
            color = if (button.primary) Color.White else theme.text,
        )
    }
}
