package com.biskyt.mybackgammon.core

import kotlinx.serialization.Serializable

/** What one player did in a game. [faces] counts each face of the dice they rolled, 1 to 6 at index 0 to 5. */
@Serializable
data class SideStats(
    val rolls: Int = 0,
    val doubles: Int = 0,
    /** The pips that doubles gave: a 6-6 gives 24. */
    val doublePips: Int = 0,
    val pipsRolled: Int = 0,
    val faces: List<Int> = List(SecureDice.FACES) { 0 },
    val hits: Int = 0,
    val turns: Int = 0,
    /** The doubles that the player could not use in full: no move at all, or fewer than four moves. */
    val doublesNotUsed: Int = 0,
) {
    /** These stats after a roll of [dice]. A double counts its pips four times, as the player moves them four times. */
    fun rolled(dice: List<Int>): SideStats {
        val toPlay = Rules.diceToPlay(dice)
        val double = Rules.isDouble(dice)
        val pips = toPlay.sum()
        return copy(
            rolls = rolls + 1,
            doubles = doubles + if (double) 1 else 0,
            doublePips = doublePips + if (double) pips else 0,
            pipsRolled = pipsRolled + pips,
            faces = faces.mapIndexed { i, n -> n + dice.count { it == i + 1 } },
        )
    }

    /** The pips rolled for each roll, on average (0 with no rolls). */
    val pipsPerRoll: Double get() = if (rolls == 0) 0.0 else pipsRolled.toDouble() / rolls

    /** The share of the dice that showed [face] (1 to 6), in whole per cent (0 with no rolls). */
    fun facePercent(face: Int): Int = faces.sum().let { all -> if (all == 0) 0 else faces[face - 1] * 100 / all }

    operator fun plus(o: SideStats) = SideStats(
        rolls + o.rolls,
        doubles + o.doubles,
        doublePips + o.doublePips,
        pipsRolled + o.pipsRolled,
        faces.zip(o.faces) { a, b -> a + b },
        hits + o.hits,
        turns + o.turns,
        doublesNotUsed + o.doublesNotUsed,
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
