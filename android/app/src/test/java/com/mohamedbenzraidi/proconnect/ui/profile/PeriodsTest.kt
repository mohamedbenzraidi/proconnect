package com.mohamedbenzraidi.proconnect.ui.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PeriodsTest {

    @Test
    fun storedMonthIsDisplayedInFrench() {
        assertEquals("sept. 2024", displayMonth("2024-09"))
        assertEquals("janv. 2024", displayMonth("2024-01"))
        assertEquals("déc. 2024", displayMonth("2024-12-15"))
    }

    @Test
    fun unknownFormatIsDisplayedAsIs() {
        assertEquals("été 2024", displayMonth("été 2024"))
        assertEquals("2024-13", displayMonth("2024-13"))
        assertNull(displayMonth(null))
        assertNull(displayMonth("  "))
    }

    @Test
    fun periodDependsOnTheKnownDates() {
        assertEquals("sept. 2023 – juin 2024", displayPeriod("2023-09", "2024-06", false))
        assertEquals("depuis sept. 2023", displayPeriod("2023-09", null, false))
        assertEquals("jusqu'à juin 2024", displayPeriod(null, "2024-06", false))
        assertNull(displayPeriod(null, "", false))
    }

    @Test
    fun currentPeriodIgnoresTheEndDate() {
        assertEquals("sept. 2023 – aujourd'hui", displayPeriod("2023-09", "2024-06", true))
        assertEquals("jusqu'à aujourd'hui", displayPeriod(null, null, true))
    }

    @Test
    fun typedMonthIsStoredAndEditedBack() {
        assertEquals("2024-09", parseTypedMonth(" 09/2024 ").getOrThrow())
        assertEquals("09/2024", toTypedMonth("2024-09"))
        assertEquals("09/2024", toTypedMonth("2024-09-15"))
        assertEquals("", toTypedMonth(null))
        assertEquals("été 2024", toTypedMonth("été 2024"))
    }

    @Test
    fun emptyTypedMonthMeansNoDate() {
        assertTrue(parseTypedMonth("  ").isSuccess)
        assertNull(parseTypedMonth("  ").getOrThrow())
    }

    @Test
    fun wrongTypedMonthIsRefusedWithAnExample() {
        for (value in listOf("13/2024", "00/2024", "9/2024", "2024-09", "09/24", "09/2024x")) {
            val result = parseTypedMonth(value)
            assertTrue(value, result.isFailure)
            assertEquals("Format attendu : MM/AAAA, par exemple 09/2024.", result.exceptionOrNull()?.message)
        }
    }

    @Test
    fun orderIsCheckedOnlyWhenBothDatesAreKnown() {
        assertTrue(isBefore("2023-12", "2024-01"))
        assertTrue(isBefore("2024-01", "2024-01"))
        assertFalse(isBefore("2024-02", "2024-01"))
        assertTrue(isBefore(null, "2024-01"))
        assertTrue(isBefore("2024-01", null))
    }
}
