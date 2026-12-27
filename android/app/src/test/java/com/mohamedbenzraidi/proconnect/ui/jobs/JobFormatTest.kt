package com.mohamedbenzraidi.proconnect.ui.jobs

import com.mohamedbenzraidi.proconnect.data.remote.OpportunityDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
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
}
