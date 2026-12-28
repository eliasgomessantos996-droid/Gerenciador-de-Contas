package com.gerenciadordecontas.domain

import androidx.compose.runtime.Immutable

/** One attack: the button, its name in the game and what it does. */
@Immutable
data class Move(
    val key: String,
    val name: String,
    /** Mastery needed to use it; null when it comes with the fruit. */
    val mastery: Int?,
    val text: String,
)

/** The attacks of one form of the fruit, such as the normal one, the awakened one or a transformation. */
@Immutable
data class MoveSet(
    val form: String,
    /** Fragments to awaken all of them; null when there is nothing to awaken. */
    val fragments: Int?,
    val moves: List<Move>,
)

@Immutable
data class Moves(
    /** What the fruit does on its own, without any button. */
    val passive: String?,
    val sets: List<MoveSet>,
)

/**
 * Reads `res/raw/moves.txt`, by fruit id. Each fruit has a line `# id`, maybe one with `* what it does on its own`,
 * and then its forms: `= name of the form|fragments`, followed by its attacks as `button|mastery|name|text`.
 */
fun parseMoves(text: String): Map<String, Moves> = text.trim().split("\n\n").associate { block ->
    val lines = block.lines()
    val sets = mutableListOf<Pair<List<String>, MutableList<Move>>>()
    var passive: String? = null
    for (line in lines.drop(1)) {
        when (line[0]) {
            '*' -> passive = line.drop(2)
            '=' -> sets += line.drop(2).split("|") to mutableListOf()
            else -> {
                val (key, mastery, name, description) = line.split("|", limit = 4)
                sets.last().second += Move(key, name, mastery.toIntOrNull(), description)
            }
        }
    }
    lines.first().removePrefix("# ") to Moves(passive, sets.map { (head, moves) -> MoveSet(head[0], head.getOrNull(1)?.toInt(), moves) })
}
