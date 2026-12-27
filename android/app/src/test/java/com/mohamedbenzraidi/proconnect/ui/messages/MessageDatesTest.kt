package com.mohamedbenzraidi.proconnect.ui.messages

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class MessageDatesTest {

    private val today = LocalDate.of(2026, 12, 20) // dimanche

    private fun at(day: LocalDate, hour: Int, minute: Int) =
        day.atTime(hour, minute).atZone(ZoneId.systemDefault()).toInstant().toString()

    @Test
    fun hourUsesTheLocalTimeZone() {
        assertEquals("09:05", hourLabel(at(today, 9, 5)))
        assertEquals("23:59", hourLabel(at(today, 23, 59)))
        assertEquals("", hourLabel("bientôt"))
    }

    @Test
    fun daysAreNamedThenDated() {
        assertEquals("Aujourd'hui", dayLabel(today, today))
        assertEquals("Hier", dayLabel(today.minusDays(1), today))
        assertEquals("Vendredi", dayLabel(today.minusDays(2), today))
        assertEquals("Lundi", dayLabel(today.minusDays(6), today))
        assertEquals("13 décembre", dayLabel(today.minusDays(7), today))
        assertEquals("31 décembre 2025", dayLabel(LocalDate.of(2025, 12, 31), today))
    }

    @Test
    fun yesterdayStaysYesterdayAcrossTheNewYear() =
        assertEquals("Hier", dayLabel(LocalDate.of(2025, 12, 31), LocalDate.of(2026, 1, 1)))

    @Test
    fun aClockAheadStillShowsToday() = assertEquals("Aujourd'hui", dayLabel(today.plusDays(1), today))

    @Test
    fun conversationShowsTheHourOnlyForToday() {
        assertEquals("00:00", conversationTime(at(today, 0, 0), today))
        assertEquals("Hier", conversationTime(at(today.minusDays(1), 23, 59), today))
        assertEquals("13 décembre", conversationTime(at(today.minusDays(7), 12, 0), today))
        assertNull(conversationTime(null, today))
        assertNull(conversationTime("bientôt", today))
    }
}
