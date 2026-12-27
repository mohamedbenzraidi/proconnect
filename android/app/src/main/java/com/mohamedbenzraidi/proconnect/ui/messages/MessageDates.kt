package com.mohamedbenzraidi.proconnect.ui.messages

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val hour = DateTimeFormatter.ofPattern("HH:mm", Locale.FRENCH)
private val weekday = DateTimeFormatter.ofPattern("EEEE", Locale.FRENCH)
private val dayMonth = DateTimeFormatter.ofPattern("d MMMM", Locale.FRENCH)
private val dayMonthYear = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH)

internal fun localTime(instant: String?): ZonedDateTime? =
    instant?.let { runCatching { Instant.parse(it).atZone(ZoneId.systemDefault()) }.getOrNull() }

/** « 14:32 ». */
fun hourLabel(instant: String): String = localTime(instant)?.format(hour).orEmpty()

/** Séparateur de jour : « Aujourd'hui », « Hier », « Lundi », puis « 12 décembre ». */
fun dayLabel(day: LocalDate, today: LocalDate = LocalDate.now()): String {
    val days = ChronoUnit.DAYS.between(day, today)
    return when {
        days <= 0L -> "Aujourd'hui"
        days == 1L -> "Hier"
        days < 7L -> day.format(weekday)
        day.year == today.year -> day.format(dayMonth)
        else -> day.format(dayMonthYear)
    }.replaceFirstChar { it.titlecase(Locale.FRENCH) }
}

/** Dans la liste des conversations : l'heure pour aujourd'hui, le jour sinon. */
fun conversationTime(instant: String?, today: LocalDate = LocalDate.now()): String? {
    val time = localTime(instant) ?: return null
    return if (time.toLocalDate() == today) time.format(hour) else dayLabel(time.toLocalDate(), today)
}
