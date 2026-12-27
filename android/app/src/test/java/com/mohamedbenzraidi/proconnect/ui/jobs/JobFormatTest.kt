package com.mohamedbenzraidi.proconnect.ui.jobs

import com.mohamedbenzraidi.proconnect.data.remote.OpportunityDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class JobFormatTest {

    private val today = LocalDate.of(2026, 12, 20)

    private fun relative(day: LocalDate) =
        relativeDay(day.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toString(), today)

    private val offer = OpportunityDto(
        id = "o-1", title = "Développeur Android", organization = "Société Générale", description = "Compose",
        location = "Fès", employmentType = "STAGE", requiredSkills = "Kotlin, SQL",
    )

    @Test
    fun contractLabelsIgnoreCaseAndKeepUnknownTypes() {
        assertEquals("Stage", contractLabel("stage"))
        assertEquals("CDI", contractLabel("CDI"))
        assertEquals("Freelance", contractLabel("FREELANCE"))
        assertEquals("Alternance", contractLabel("ALTERNANCE"))
    }

    @Test
    fun skillsAreSplitAndCleaned() {
        assertEquals(listOf("Kotlin", "SQL", "Git"), skillList(" Kotlin, SQL ;Git,, "))
        assertEquals(emptyList<String>(), skillList(null))
        assertEquals(emptyList<String>(), skillList(" , "))
    }

    @Test
    fun recentDaysAreRelative() {
        assertEquals("aujourd'hui", relative(today))
        assertEquals("hier", relative(today.minusDays(1)))
        assertEquals("il y a 2 jours", relative(today.minusDays(2)))
        assertEquals("il y a 6 jours", relative(today.minusDays(6)))
    }

    @Test
    fun olderDaysAreDatedWithTheYearOnlyWhenItDiffers() {
        assertEquals("le 13 déc.", relative(today.minusDays(7)))
        assertEquals("le 31 déc. 2025", relative(LocalDate.of(2025, 12, 31)))
    }

    @Test
    fun aClockAheadStillShowsToday() = assertEquals("aujourd'hui", relative(today.plusDays(1)))

    @Test
    fun unreadableDateIsHidden() {
        assertNull(relativeDay(null, today))
        assertNull(relativeDay("hier", today))
    }

    @Test
    fun searchIgnoresCaseAndAccents() {
        assertTrue(offer.matches("DEVELOPPEUR"))
        assertTrue(offer.matches("fes"))
        assertTrue(offer.matches("générale"))
        assertTrue(offer.matches("kotlin"))
    }

    @Test
    fun searchNeedsEveryWordInAnyField() {
        assertTrue(offer.matches("  sql   android "))
        assertFalse(offer.matches("android rabat"))
        assertTrue(offer.matches("   "))
        assertFalse(offer.copy(requiredSkills = null).matches("kotlin"))
    }

    @Test
    fun statusLabels() {
        assertEquals("Acceptée", statusLabel("ACCEPTED"))
        assertEquals("Refusée", statusLabel("REJECTED"))
        assertEquals("En attente", statusLabel("PENDING"))
    }

    @Test
    fun applicantCountsAgreeInNumber() {
        assertEquals("Aucune candidature pour l'instant", applicantCountLabel(0, 0))
        assertEquals("1 candidature, traitée", applicantCountLabel(1, 0))
        assertEquals("3 candidatures, toutes traitées", applicantCountLabel(3, 0))
        assertEquals("1 candidature, dont 1 à traiter", applicantCountLabel(1, 1))
        assertEquals("3 candidatures, dont 2 à traiter", applicantCountLabel(3, 2))
    }

    @Test
    fun arrangementsAndEducationLevelsAllHaveALabel() {
        assertEquals(listOf("Sur site", "Hybride", "À distance"), WORK_ARRANGEMENTS.map(::arrangementLabel))
        assertEquals(
            listOf("Baccalauréat", "Bac +2", "Licence", "Master", "Diplôme d'ingénieur", "Doctorat"),
            EDUCATION_LEVELS.map(::educationLabel),
        )
        assertEquals("AUTRE", arrangementLabel("AUTRE"))
        assertEquals("AUTRE", educationLabel("AUTRE"))
    }

    @Test
    fun monthsAreGroupedInYears() {
        val labels = mapOf(0 to "Aucune exigée", 1 to "1 mois", 11 to "11 mois", 12 to "1 an", 18 to "1 an et 6 mois",
            24 to "2 ans", 25 to "2 ans et 1 mois")
        for ((months, label) in labels) assertEquals(label, monthsLabel(months))
    }

    @Test
    fun deadlineLastsUntilTheEndOfTheTypedDay() {
        val deadline = parseDeadline(" 31/01/2027 ")!!

        assertEquals(LocalDate.of(2027, 1, 31).atTime(23, 59, 59), deadline.atZone(ZoneId.systemDefault()).toLocalDateTime())
        assertEquals("31/01/2027", typedDeadline(deadline.toString()))
        assertEquals("31 janv. 2027", deadlineLabel(deadline.toString()))
    }

    @Test
    fun impossibleDeadlinesAreRefused() {
        for (text in listOf("", "31/02/2027", "29/02/2027", "1/2/2027", "2027-01-31", "31/01/27", "demain")) {
            assertNull(text, parseDeadline(text))
        }
        assertEquals("29/02/2028", typedDeadline(parseDeadline("29/02/2028").toString()))
    }

    @Test
    fun missingOrUnreadableDeadlineIsEmpty() {
        for (value in listOf(null, "bientôt")) {
            assertEquals("", typedDeadline(value))
            assertNull(deadlineLabel(value))
        }
    }

    @Test
    fun offerIsOpenUntilItExpiresOrCloses() {
        val now = Instant.parse("2026-12-20T12:00:00Z")

        assertTrue(offer.isOpen(now))
        assertTrue(offer.copy(expiresAt = "2026-12-20T12:00:01Z").isOpen(now))
        assertFalse(offer.copy(expiresAt = "2026-12-20T12:00:00Z").isOpen(now))
        assertFalse(offer.copy(expiresAt = "2027-01-01T00:00:00Z", closedAt = "2026-12-01T00:00:00Z").isOpen(now))
        assertTrue("une date illisible ne bloque pas l'offre", offer.copy(expiresAt = "bientôt").isOpen(now))
    }
}
