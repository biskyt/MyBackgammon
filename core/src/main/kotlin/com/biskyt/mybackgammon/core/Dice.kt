package com.biskyt.mybackgammon.core

import java.security.SecureRandom

/** Rolls one die. */
fun interface DiceRoller {
    /** A number from 1 to 6. */
    fun roll(): Int
}

/**
 * Fully random dice. [SecureRandom] takes its seed from the operating system, and `nextInt(6)` gives each face the
 * same chance (it has no modulo bias). Nothing about a game changes the rolls.
 */
class SecureDice(private val random: SecureRandom = SecureRandom()) : DiceRoller {
    override fun roll(): Int = random.nextInt(FACES) + 1

    companion object {
        const val FACES = 6
    }
}
