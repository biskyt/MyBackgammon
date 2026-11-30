package com.biskyt.mybackgammon.core

import kotlinx.serialization.Serializable

/** What one player did in a game. [faces] counts each face of the dice they rolled, 1 to 6 at index 0 to 5. */
@Serializable
data class SideStats(
    val rolls: Int = 0,
    val doubles: Int = 0,
    val pipsRolled: Int = 0,
    val faces: List<Int> = List(SecureDice.FACES) { 0 },
    val hits: Int = 0,
    val turns: Int = 0,
) {
    /** These stats after a roll of [dice]. A double counts its pips four times, as the player moves them four times. */
    fun rolled(dice: List<Int>): SideStats {
        val toPlay = Rules.diceToPlay(dice)
        return copy(
            rolls = rolls + 1,
            doubles = doubles + if (toPlay.size > dice.size) 1 else 0,
            pipsRolled = pipsRolled + toPlay.sum(),
            faces = faces.mapIndexed { i, n -> n + dice.count { it == i + 1 } },
        )
    }

    operator fun plus(o: SideStats) = SideStats(
        rolls + o.rolls,
        doubles + o.doubles,
        pipsRolled + o.pipsRolled,
        faces.zip(o.faces) { a, b -> a + b },
        hits + o.hits,
        turns + o.turns,
    )
}

/** Both players' stats for a game, a match or all matches. */
@Serializable
data class Stats(val white: SideStats = SideStats(), val black: SideStats = SideStats()) {
    operator fun get(side: Side): SideStats = if (side == Side.WHITE) white else black

    fun with(side: Side, change: (SideStats) -> SideStats): Stats =
        if (side == Side.WHITE) copy(white = change(white)) else copy(black = change(black))

    operator fun plus(o: Stats) = Stats(white + o.white, black + o.black)
}
