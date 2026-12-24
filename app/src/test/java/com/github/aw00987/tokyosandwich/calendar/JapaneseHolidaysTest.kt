package com.github.aw00987.tokyosandwich.calendar

import com.github.aw00987.tokyosandwich.calendar.data.JapaneseHolidays
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class JapaneseHolidaysTest {
    private fun days(year: Int) =
        JapaneseHolidays.of(year).map { "${it.date.monthValue}/${it.date.dayOfMonth}" }

    // The lists the Cabinet Office publishes for these years.
    @Test
    fun officialYears() {
        assertEquals(
            listOf(
                "1/1", "1/12", "2/11", "2/23", "3/20", "4/29", "5/3", "5/4", "5/5", "5/6", "7/20",
                "8/11", "9/21", "9/22", "9/23", "10/12", "11/3", "11/23",
            ),
            days(2026),
        )
        assertEquals(
            listOf(
                "1/1", "1/11", "2/11", "2/23", "3/21", "3/22", "4/29", "5/3", "5/4", "5/5", "7/19",
                "8/11", "9/20", "9/23", "10/11", "11/3", "11/23",
            ),
            days(2027),
        )
    }

    @Test
    fun substituteAndBetween() {
        assertEquals("振替休日", JapaneseHolidays.on(LocalDate.of(2026, 5, 6))?.name)
        assertEquals("国民の休日", JapaneseHolidays.on(LocalDate.of(2026, 9, 22))?.name)
        assertNull(JapaneseHolidays.on(LocalDate.of(2026, 12, 24)))
    }

    @Test
    fun upcomingCrossesTheYear() {
        val next = JapaneseHolidays.upcoming(LocalDate.of(2026, 12, 24), 3)
        assertEquals(listOf("元日", "成人の日", "建国記念の日"), next.map { it.holiday.name })
        assertEquals(listOf(8, 18, 49), next.map { it.daysLeft })
        assertEquals(listOf(3, 3, 1), next.map { it.daysOff })
    }

    @Test
    fun todayCounts() {
        assertEquals(0, JapaneseHolidays.upcoming(LocalDate.of(2027, 1, 1), 1).single().daysLeft)
    }
}
