package com.mohamedbenzraidi.proconnect.recommendation.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

import static org.junit.jupiter.api.Assertions.*;

class ProfileDatesTest {

    @Test
    void monthStartsOnItsFirstDayAndEndsOnItsLast() {
        assertEquals(LocalDate.of(2025, 4, 1), ProfileDates.parseStart("2025-04"));
        assertEquals(LocalDate.of(2025, 4, 30), ProfileDates.parseEnd("2025-04"));
        assertEquals(LocalDate.of(2025, 12, 31), ProfileDates.parseEnd("2025-12"));
    }

    @Test
    void februaryFollowsLeapYears() {
        assertEquals(LocalDate.of(2024, 2, 29), ProfileDates.parseEnd("2024-02"));
        assertEquals(LocalDate.of(2025, 2, 28), ProfileDates.parseEnd("2025-02"));
    }

    @Test
    void fullDatesAreKept() {
        assertEquals(LocalDate.of(2025, 4, 15), ProfileDates.parseStart("2025-04-15"));
        assertEquals(LocalDate.of(2025, 4, 15), ProfileDates.parseEnd("2025-04-15"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "2025", "2025-13", "2025-00", "2025/04", "04/2025", "2025-4", "2025-02-30", " 2025-04", "avril 2025"})
    void malformedDatesAreReportedAsParseErrors(String value) {
        assertThrows(DateTimeParseException.class, () -> ProfileDates.parseStart(value));
        assertThrows(DateTimeParseException.class, () -> ProfileDates.parseEnd(value));
    }
}
