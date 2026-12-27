package com.mohamedbenzraidi.proconnect.ui.jobs

import com.mohamedbenzraidi.proconnect.data.remote.OpportunityDto
import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Types de contrat connus du backend, dans l'ordre affiché. */
val CONTRACT_TYPES = listOf("STAGE", "CDI", "FREELANCE")

fun contractLabel(type: String): String = when (type.uppercase()) {
    "STAGE" -> "Stage"
    "CDI" -> "CDI"
    "FREELANCE" -> "Freelance"
    else -> type.lowercase().replaceFirstChar { it.titlecase(Locale.FRENCH) }
}

/** « Kotlin, SQL » → ["Kotlin", "SQL"]. */
fun skillList(requiredSkills: String?): List<String> =
    requiredSkills.orEmpty().split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }

private val dayMonth = DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH)
private val dayMonthYear = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH)

/** « aujourd'hui », « hier », « il y a 3 jours », puis « le 12 déc. ». `null` si la date est illisible. */
fun relativeDay(instant: String?, today: LocalDate = LocalDate.now()): String? {
    val day = instant?.let { runCatching { Instant.parse(it).atZone(ZoneId.systemDefault()).toLocalDate() }.getOrNull() }
        ?: return null
    val days = ChronoUnit.DAYS.between(day, today)
    return when {
        days <= 0L -> "aujourd'hui"
        days == 1L -> "hier"
        days < 7L -> "il y a $days jours"
        day.year == today.year -> "le ${day.format(dayMonth)}"
        else -> "le ${day.format(dayMonthYear)}"
    }
}

private fun fold(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase(Locale.ROOT)

/** Recherche sans tenir compte des majuscules ni des accents, dans le poste, l'entreprise, la ville et les compétences. */
fun OpportunityDto.matches(query: String): Boolean {
    val words = fold(query).split(' ').filter { it.isNotBlank() }
    if (words.isEmpty()) return true
    val haystack = fold(listOf(title, organization, location, requiredSkills.orEmpty()).joinToString(" "))
    return words.all { it in haystack }
}

fun statusLabel(status: String): String = when (status) {
    "ACCEPTED" -> "Acceptée"
    "REJECTED" -> "Refusée"
    else -> "En attente"
}

fun applicantCountLabel(total: Long, pending: Long): String = when {
    total == 0L -> "Aucune candidature pour l'instant"
    pending == 0L -> if (total == 1L) "1 candidature, traitée" else "$total candidatures, toutes traitées"
    else -> (if (total == 1L) "1 candidature" else "$total candidatures") + ", dont $pending à traiter"
}

/** Modes de travail connus du backend, dans l'ordre affiché. */
val WORK_ARRANGEMENTS = listOf("ON_SITE", "HYBRID", "REMOTE")

fun arrangementLabel(arrangement: String): String = when (arrangement) {
    "ON_SITE" -> "Sur site"
    "HYBRID" -> "Hybride"
    "REMOTE" -> "À distance"
    else -> arrangement
}

/** Niveaux d'études connus du backend, du moins au plus élevé. */
val EDUCATION_LEVELS = listOf("HIGH_SCHOOL", "ASSOCIATE", "BACHELOR", "MASTER", "ENGINEERING_DEGREE", "DOCTORATE")

fun educationLabel(level: String): String = when (level) {
    "HIGH_SCHOOL" -> "Baccalauréat"
    "ASSOCIATE" -> "Bac +2"
    "BACHELOR" -> "Licence"
    "MASTER" -> "Master"
    "ENGINEERING_DEGREE" -> "Diplôme d'ingénieur"
    "DOCTORATE" -> "Doctorat"
    else -> level
}

/** 6 → « 6 mois », 24 → « 2 ans », 18 → « 1 an et 6 mois ». */
fun monthsLabel(months: Int): String {
    if (months == 0) return "Aucune exigée"
    val years = months / 12
    val rest = months % 12
    val yearsPart = if (years == 0) null else if (years == 1) "1 an" else "$years ans"
    return listOfNotNull(yearsPart, "$rest mois".takeIf { rest > 0 }).joinToString(" et ")
}

private val typedDay = DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT)

/** Date limite saisie « JJ/MM/AAAA » → fin de cette journée, au format du backend. `null` si illisible. */
fun parseDeadline(text: String): Instant? =
    runCatching { LocalDate.parse(text.trim(), typedDay).atTime(23, 59, 59).atZone(ZoneId.systemDefault()).toInstant() }.getOrNull()

fun typedDeadline(instant: String?): String = localDay(instant)?.format(typedDay).orEmpty()

/** « 31 janv. 2027 ». */
fun deadlineLabel(instant: String?): String? = localDay(instant)?.format(dayMonthYear)

private fun localDay(instant: String?): LocalDate? =
    instant?.let { runCatching { Instant.parse(it).atZone(ZoneId.systemDefault()).toLocalDate() }.getOrNull() }

/** Même règle que le backend : une offre fermée ou dont la date limite est passée ne reçoit plus de candidature. */
fun OpportunityDto.isOpen(now: Instant = Instant.now()): Boolean =
    closedAt == null && (expiresAt == null || runCatching { Instant.parse(expiresAt).isAfter(now) }.getOrDefault(true))
