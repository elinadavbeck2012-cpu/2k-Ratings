package com.ratings2k.tracker.domain

enum class Tier { ELITE, GREEN, BLUE, GRAY }

fun tierOf(rating: Int): Tier = when {
    rating >= 90 -> Tier.ELITE
    rating >= 80 -> Tier.GREEN
    rating >= 70 -> Tier.BLUE
    else -> Tier.GRAY
}
