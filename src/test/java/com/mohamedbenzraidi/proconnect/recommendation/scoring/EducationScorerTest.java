package com.mohamedbenzraidi.proconnect.recommendation.scoring;

import com.mohamedbenzraidi.proconnect.opportunity.EducationLevel;
import com.mohamedbenzraidi.proconnect.profile.dto.EducationDto;
import com.mohamedbenzraidi.proconnect.recommendation.dto.EducationMatchResult;
import com.mohamedbenzraidi.proconnect.recommendation.util.EducationNormalizer;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EducationScorerTest {

    private final EducationScorer scorer =
            new EducationScorer(new EducationNormalizer());

    private final LocalDate referenceDate =
            LocalDate.of(2026, 1, 1);

    private EducationDto education(
            String degree,
            String field,
            String endDate
    ) {

        return new EducationDto(
                UUID.randomUUID().toString(),
                "Demo Engineering School",
                degree,
                field,
                "2022-09-01",
                endDate
        );
    }

    @Test
    void shouldReturnFullMatch() {

        EducationMatchResult result = scorer.score(
                List.of(
                        education(
                                "Master",
                                "Software Engineering",
                                "2025-06-30"
                        )
                ),
                EducationLevel.MASTER,
                "Software Engineering",
                "CDI",
                referenceDate
        );

        assertEquals(100.0, result.score(), 0.01);
    }

    @Test
    void shouldNormalizeFrenchQualifications() {

        EducationMatchResult result = scorer.score(
                List.of(
                        education(
                                "Diplôme d'ingénieur",
                                "Génie Logiciel",
                                "2025-06-30"
                        )
                ),
                EducationLevel.ENGINEERING_DEGREE,
                "Software Engineering",
                "CDI",
                referenceDate
        );

        assertEquals(100.0, result.score(), 0.01);
    }

    @Test
    void shouldMatchRelatedFields() {

        EducationMatchResult result = scorer.score(
                List.of(
                        education(
                                "Master",
                                "Computer Science",
                                "2025-06-30"
                        )
                ),
                EducationLevel.MASTER,
                "Software Engineering",
                "CDI",
                referenceDate
        );

        assertEquals(100.0, result.levelScore(), 0.01);
        assertEquals(70.0, result.fieldScore(), 0.01);
        assertEquals(88.0, result.score(), 0.01);
    }

    @Test
    void shouldSupportStudentsApplyingForInternships() {

        EducationMatchResult result = scorer.score(
                List.of(
                        education(
                                "Engineering Degree",
                                "Computer Engineering",
                                "2027-06-30"
                        )
                ),
                EducationLevel.ENGINEERING_DEGREE,
                "Computer Engineering",
                "STAGE",
                referenceDate
        );

        assertEquals(100.0, result.score(), 0.01);
        assertEquals(Boolean.TRUE, result.inProgress());
    }

    @Test
    void shouldAdjustIncompleteDegreeForPermanentJobs() {

        EducationMatchResult result = scorer.score(
                List.of(
                        education(
                                "Master",
                                "Software Engineering",
                                "2027-06-30"
                        )
                ),
                EducationLevel.MASTER,
                "Software Engineering",
                "CDI",
                referenceDate
        );

        assertEquals(75.0, result.levelScore(), 0.01);
        assertEquals(85.0, result.score(), 0.01);
    }

    @Test
    void shouldChooseBestQualification() {

        EducationMatchResult result = scorer.score(
                List.of(
                        education(
                                "Master",
                                "Mechanical Engineering",
                                "2025-06-30"
                        ),
                        education(
                                "Bachelor",
                                "Software Engineering",
                                "2025-06-30"
                        )
                ),
                EducationLevel.MASTER,
                "Software Engineering",
                "CDI",
                referenceDate
        );

        assertEquals(85.0, result.score(), 0.01);
        assertEquals("Bachelor", result.matchedDegree());
    }

    @Test
    void shouldHandleMissingEducation() {

        EducationMatchResult result = scorer.score(
                List.of(),
                EducationLevel.MASTER,
                "Software Engineering",
                "CDI",
                referenceDate
        );

        assertEquals(0.0, result.score(), 0.01);
    }

    @Test
    void shouldHandleUnspecifiedRequirements() {

        EducationMatchResult result = scorer.score(
                List.of(),
                null,
                null,
                "STAGE",
                referenceDate
        );

        assertNull(result.score());
    }

    @Test
    void shouldEvaluateOnlySpecifiedField() {

        EducationMatchResult result = scorer.score(
                List.of(
                        education(
                                "Bachelor",
                                "Software Engineering",
                                "2025-06-30"
                        )
                ),
                null,
                "Software Engineering",
                "CDI",
                referenceDate
        );

        assertEquals(100.0, result.score(), 0.01);
        assertNull(result.levelScore());
    }

    @Test
    void shouldEvaluateOnlySpecifiedDegree() {

        EducationMatchResult result = scorer.score(
                List.of(
                        education(
                                "Bachelor",
                                "Computer Science",
                                "2025-06-30"
                        )
                ),
                EducationLevel.MASTER,
                null,
                "CDI",
                referenceDate
        );

        assertEquals(75.0, result.score(), 0.01);
        assertNull(result.fieldScore());
    }

    @Test
    void shouldTreatAMonthAsFinishedOnlyOnItsLastDay() {
        EducationDto studies = studies("2022-09", "2026-01");

        assertEquals(true, level(studies, LocalDate.of(2026, 1, 30)).inProgress());
        assertEquals(false, level(studies, LocalDate.of(2026, 1, 31)).inProgress());
    }

    @Test
    void shouldTreatAMonthAsStartedOnItsFirstDay() {
        EducationDto studies = studies("2026-02", "2028-06");

        assertNull(level(studies, LocalDate.of(2026, 1, 31)).matchedDegree());
        assertEquals("Master", level(studies, LocalDate.of(2026, 2, 1)).matchedDegree());
    }

    @Test
    void shouldAcceptMonthAndFullEducationDatesTogether() {
        assertEquals(100.0, level(studies("2022-09-01", "2025-06"), referenceDate).score(), 0.01);
        assertEquals(100.0, level(studies("2022-09", "2025-06-30"), referenceDate).score(), 0.01);
    }

    @Test
    void shouldNotTrustMalformedEducationMonths() {
        for (EducationDto studies : List.of(studies("2022-13", "2025-06"), studies("2022-09", "06/2025"),
                studies("2025-06", "2022-09"))) {
            EducationMatchResult result = level(studies, referenceDate);

            assertNull(result.inProgress());
            assertEquals(50.0, result.score(), 0.01);
        }
    }

    private EducationDto studies(String start, String end) {
        return new EducationDto(UUID.randomUUID().toString(), "Demo Engineering School", "Master",
                "Software Engineering", start, end);
    }

    private EducationMatchResult level(EducationDto studies, LocalDate asOf) {
        return scorer.score(List.of(studies), EducationLevel.MASTER, null, "CDI", asOf);
    }
}
