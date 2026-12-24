package com.github.aw00987.tokyosandwich.calendar.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** A Japanese public holiday. [name] is its official Japanese name, the same in every language of the app. */
data class Holiday(val date: LocalDate, val name: String)

/** A coming [holiday], how many [daysLeft] until it (0: today), and the [daysOff] in a row around it. */
data class UpcomingHoliday(val holiday: Holiday, val daysLeft: Int, val daysOff: Int)

/**
 * Japan's public holidays, worked out from the holiday law (国民の祝日に関する法律) as it stands since 2022, so the app
 * needs no list to download. The days of the equinoxes come from the usual approximation, which holds until 2099; the
 * government fixes them officially each February for the next year.
 */
object JapaneseHolidays {
    private const val SUBSTITUTE = "振替休日"
    private const val BETWEEN = "国民の休日"

    /** The holidays of [year], in order. */
    fun of(year: Int): List<Holiday> {
        val named = sortedMapOf(
            LocalDate.of(year, 1, 1) to "元日",
            monday(year, 1, 2) to "成人の日",
            LocalDate.of(year, 2, 11) to "建国記念の日",
            LocalDate.of(year, 2, 23) to "天皇誕生日",
            LocalDate.of(year, 3, equinoxDay(year, 20.8431)) to "春分の日",
            LocalDate.of(year, 4, 29) to "昭和の日",
            LocalDate.of(year, 5, 3) to "憲法記念日",
            LocalDate.of(year, 5, 4) to "みどりの日",
            LocalDate.of(year, 5, 5) to "こどもの日",
            monday(year, 7, 3) to "海の日",
            LocalDate.of(year, 8, 11) to "山の日",
            monday(year, 9, 3) to "敬老の日",
            LocalDate.of(year, 9, equinoxDay(year, 23.2488)) to "秋分の日",
            monday(year, 10, 2) to "スポーツの日",
            LocalDate.of(year, 11, 3) to "文化の日",
            LocalDate.of(year, 11, 23) to "勤労感謝の日",
        )
        val extra = mutableMapOf<LocalDate, String>()
        for (date in named.keys) {
            // A holiday on a Sunday moves to the next day that is not a holiday itself.
            if (date.dayOfWeek == DayOfWeek.SUNDAY) {
                extra[generateSequence(date.plusDays(1)) { it.plusDays(1) }.first { it !in named }] =
                    SUBSTITUTE
            }
            // A day between two holidays is one too.
            val next = date.plusDays(1)
            if (next !in named && date.plusDays(2) in named && next.dayOfWeek != DayOfWeek.SUNDAY) {
                extra.putIfAbsent(next, BETWEEN)
            }
        }
        return (named + extra).map { (date, name) -> Holiday(date, name) }.sortedBy { it.date }
    }

    /** The holiday on [date], or null. */
    fun on(date: LocalDate): Holiday? = of(date.year).firstOrNull { it.date == date }

    /** The next [count] holidays from [today] on, today's included. */
    fun upcoming(today: LocalDate, count: Int): List<UpcomingHoliday> =
        generateSequence(today.year) { it + 1 }
            .flatMap { of(it) }
            .filter { it.date >= today }
            .take(count)
            .map {
                UpcomingHoliday(
                    it,
                    (it.date.toEpochDay() - today.toEpochDay()).toInt(),
                    daysOffAround(it.date),
                )
            }
            .toList()

    /** How many weekend days and holidays in a row [date] is part of. */
    private fun daysOffAround(date: LocalDate): Int {
        val before = generateSequence(date.minusDays(1)) { it.minusDays(1) }.takeWhile(::isDayOff)
        val after = generateSequence(date.plusDays(1)) { it.plusDays(1) }.takeWhile(::isDayOff)
        return before.count() + 1 + after.count()
    }

    private fun isDayOff(date: LocalDate): Boolean =
        date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY || on(date) != null

    private fun monday(year: Int, month: Int, nth: Int): LocalDate =
        LocalDate.of(year, month, 1)
            .with(TemporalAdjusters.dayOfWeekInMonth(nth, DayOfWeek.MONDAY))

    private fun equinoxDay(year: Int, base: Double): Int =
        (base + 0.242194 * (year - 1980) - (year - 1980) / 4).toInt()
}
