package com.ratings2k.tracker.domain

import kotlin.math.abs

/** One player whose overall rating changed in an update. */
data class Mover(
    val playerId: String,
    val name: String,
    val team: String,
    val positions: List<String>,
    val oldRating: Int,
    val newRating: Int,
) {
    val change: Int get() = newRating - oldRating
    val isRiser: Boolean get() = change > 0
}

enum class MoversSort { BY_RATING, BY_CHANGE }

object MoversSorter {

    /**
     * BY_RATING (default): higher new rating first, whether the player rose or fell.
     * Tie on new rating: risers before fallers; among risers bigger gain first;
     * among fallers smaller drop first.
     */
    val byRating: Comparator<Mover> = Comparator { a, b ->
        if (a.newRating != b.newRating) return@Comparator b.newRating - a.newRating
        if (a.isRiser != b.isRiser) return@Comparator if (a.isRiser) -1 else 1
        if (a.isRiser) {
            b.change - a.change               // bigger gain first
        } else {
            abs(a.change) - abs(b.change)     // smaller drop first
        }.let { if (it != 0) it else a.name.compareTo(b.name) }
    }

    /**
     * BY_CHANGE: absolute change, largest first, up or down.
     * Tie on change size: higher new rating first; same new rating: riser before faller.
     */
    val byChange: Comparator<Mover> = Comparator { a, b ->
        val size = abs(b.change) - abs(a.change)
        if (size != 0) return@Comparator size
        if (a.newRating != b.newRating) return@Comparator b.newRating - a.newRating
        if (a.isRiser != b.isRiser) return@Comparator if (a.isRiser) -1 else 1
        a.name.compareTo(b.name)
    }

    fun sort(movers: List<Mover>, mode: MoversSort): List<Mover> =
        movers.filter { it.change != 0 }
            .sortedWith(if (mode == MoversSort.BY_RATING) byRating else byChange)
}
