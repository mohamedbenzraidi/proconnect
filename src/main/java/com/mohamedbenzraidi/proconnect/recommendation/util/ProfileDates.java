package com.mohamedbenzraidi.proconnect.recommendation.util;

import java.time.LocalDate;
import java.time.YearMonth;

/** Dates du profil : {@code AAAA-MM-JJ}, ou {@code AAAA-MM} comme les saisit l'app Android. */
public final class ProfileDates {

    private ProfileDates() {}

    /** Un mois seul commence le premier jour. */
    public static LocalDate parseStart(String value) {
        return isMonth(value) ? YearMonth.parse(value).atDay(1) : LocalDate.parse(value);
    }

    /** Un mois seul se termine le dernier jour. */
    public static LocalDate parseEnd(String value) {
        return isMonth(value) ? YearMonth.parse(value).atEndOfMonth() : LocalDate.parse(value);
    }

    private static boolean isMonth(String value) {
        return value.length() == 7;
    }
}
