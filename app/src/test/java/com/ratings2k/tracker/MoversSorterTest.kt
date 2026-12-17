package com.ratings2k.tracker

import com.ratings2k.tracker.domain.Mover
import com.ratings2k.tracker.domain.MoversSort
import com.ratings2k.tracker.domain.MoversSorter
import com.ratings2k.tracker.domain.Tier
import com.ratings2k.tracker.domain.tierOf
import org.junit.Assert.assertEquals
import org.junit.Test

class MoversSorterTest {

    private fun m(name: String, old: Int, new: Int) = Mover(name, name, "TM", listOf("PG"), old, new)

    private fun names(list: List<Mover>, mode: MoversSort) = MoversSorter.sort(list, mode).map { it.name }

    @Test fun `by rating - Luka 98 to 97 comes before Steph 95 to 96`() {
        val list = listOf(m("Steph", 95, 96), m("Luka", 98, 97))
        assertEquals(listOf("Luka", "Steph"), names(list, MoversSort.BY_RATING))
    }

    @Test fun `by rating - same new rating, risers before fallers`() {
        val list = listOf(m("Faller", 91, 90), m("Riser", 89, 90))
        assertEquals(listOf("Riser", "Faller"), names(list, MoversSort.BY_RATING))
    }

    @Test fun `by rating - among risers bigger gain first, among fallers smaller drop first`() {
        val list = listOf(
            m("RiserSmall", 89, 90), m("FallBig", 93, 90), m("RiserBig", 86, 90), m("FallSmall", 91, 90),
        )
        assertEquals(listOf("RiserBig", "RiserSmall", "FallSmall", "FallBig"), names(list, MoversSort.BY_RATING))
    }

    @Test fun `by change - Cade plus 4 to 86 before Wemby plus 1 to 98`() {
        val list = listOf(m("Wemby", 97, 98), m("Cade", 82, 86))
        assertEquals(listOf("Cade", "Wemby"), names(list, MoversSort.BY_CHANGE))
    }

    @Test fun `by change - a drop of 4 beats everyone who changed by 1 to 3`() {
        val list = listOf(m("Wemby", 97, 98), m("Up3", 80, 83), m("Down4", 84, 80), m("Down2", 92, 90))
        assertEquals(listOf("Down4", "Up3", "Down2", "Wemby"), names(list, MoversSort.BY_CHANGE))
    }

    @Test fun `by change - tie on size, higher new rating first, then riser before faller`() {
        val list = listOf(m("Low", 70, 72), m("HighFall", 90, 88), m("HighRise", 86, 88))
        assertEquals(listOf("HighRise", "HighFall", "Low"), names(list, MoversSort.BY_CHANGE))
    }

    @Test fun `unchanged players are dropped and ranking covers everyone`() {
        val list = listOf(m("Same", 80, 80), m("A", 80, 81), m("B", 75, 70))
        assertEquals(listOf("A", "B"), names(list, MoversSort.BY_RATING))
        assertEquals(listOf("B", "A"), names(list, MoversSort.BY_CHANGE))
    }

    @Test fun `tiers`() {
        assertEquals(Tier.ELITE, tierOf(90))
        assertEquals(Tier.GREEN, tierOf(89))
        assertEquals(Tier.GREEN, tierOf(80))
        assertEquals(Tier.BLUE, tierOf(70))
        assertEquals(Tier.GRAY, tierOf(69))
    }
}
