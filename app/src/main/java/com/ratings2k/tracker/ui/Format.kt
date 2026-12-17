package com.ratings2k.tracker.ui

import java.time.LocalDate

object Fmt {
    fun date(iso: String?): String {
        val d = parse(iso) ?: return "תאריך יעודכן"
        return "%02d.%02d.%d".format(d.dayOfMonth, d.monthValue, d.year)
    }

    fun shortDate(iso: String?): String {
        val d = parse(iso) ?: return iso ?: ""
        return "%d.%d".format(d.dayOfMonth, d.monthValue)
    }

    fun parse(iso: String?): LocalDate? = iso?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }

    /** Schedule labels from the source are English; show Hebrew names for the known events. */
    fun eventName(label: String): String {
        val l = label.lowercase()
        return when {
            "launch" in l -> "רייטינג השקה"
            "all-star" in l -> "סוף שבוע האולסטאר"
            "playoffs" in l -> "פלייאוף, סיבוב ראשון"
            "semifinal" in l -> "חצי גמר אזורי"
            "conference finals" in l -> "גמר אזורי"
            "finals" in l -> "גמר ה-NBA"
            else -> "עדכון רייטינג"
        }
    }

    fun daysUntil(iso: String?): Long? = parse(iso)?.let {
        java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), it)
    }
}
