package com.mohamedbenzraidi.proconnect.recommendation.scoring;

import com.mohamedbenzraidi.proconnect.profile.dto.ExperienceDto;
import com.mohamedbenzraidi.proconnect.recommendation.dto.ExperienceMatchResult;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ExperienceScorerTest {

    private final ExperienceScorer scorer =
            new ExperienceScorer();

    private final LocalDate referenceDate =
            LocalDate.of(2025, 6, 30);

    private ExperienceDto experience(
            String start,
            String end,
            boolean current
    ) {
        return new ExperienceDto(
                UUID.randomUUID().toString(),
                "Demo Company",
                "Backend Developer",
                start,
                end,
                current,
                "Developed REST APIs"
        );
    }

    @Test
    void shouldCalculateExperienceDuration() {

        ExperienceMatchResult result = scorer.score(
                List.of(
                        experience(
                                "2025-01-01",
                                "2025-03-31",
                                false
                        )
                ),
                6,
                referenceDate
        );

        assertEquals(90, result.totalExperienceDays());
        assertEquals(3.0, result.totalExperienceMonths(), 0.01);
        assertEquals(50.0, result.score(), 0.01);
    }

    @Test
    void shouldMergeOverlappingExperiences() {

        ExperienceMatchResult result = scorer.score(
                List.of(
                        experience(
                                "2025-01-01",
                                "2025-03-31",
                                false
                        ),
                        experience(
                                "2025-02-01",
                                "2025-04-30",
                                false
                        )
                ),
                8,
                referenceDate
        );

        assertEquals(120, result.totalExperienceDays());
        assertEquals(4.0, result.totalExperienceMonths(), 0.01);
        assertEquals(50.0, result.score(), 0.01);
    }

    @Test
    void shouldHandleCurrentExperience() {

        ExperienceMatchResult result = scorer.score(
                List.of(
                        experience(
                                "2025-01-01",
                                null,
                                true
                        )
                ),
                6,
                LocalDate.of(2025, 3, 31)
        );

        assertEquals(90, result.totalExperienceDays());
        assertEquals(50.0, result.score(), 0.01);
    }

    @Test
    void shouldNotExceedMaximumScore() {

        ExperienceMatchResult result = scorer.score(
                List.of(
                        experience(
                                "2020-01-01",
                                "2024-12-31",
                                false
                        )
                ),
                12,
                referenceDate
        );

        assertEquals(100.0, result.score(), 0.01);
    }

    @Test
    void shouldHandleNoExperience() {

        ExperienceMatchResult result = scorer.score(
                List.of(),
                12,
                referenceDate
        );

        assertEquals(0.0, result.score(), 0.01);
    }

    @Test
    void shouldHandleZeroRequiredExperience() {

        ExperienceMatchResult result = scorer.score(
                List.of(),
                0,
                referenceDate
        );

        assertEquals(100.0, result.score(), 0.01);
    }

    @Test
    void shouldHandleUnspecifiedRequirements() {

        ExperienceMatchResult result = scorer.score(
                List.of(),
                null,
                referenceDate
        );

        assertNull(result.score());
    }

    @Test
    void shouldIgnoreInvalidDates() {

        ExperienceMatchResult result = scorer.score(
                List.of(
                        experience(
                                "invalid-date",
                                "2025-03-31",
                                false
                        )
                ),
                6,
                referenceDate
        );

        assertEquals(0.0, result.score(), 0.01);
        assertEquals(1, result.ignoredExperiences());
    }

    @Test
    void shouldIgnoreFutureExperience() {

        ExperienceMatchResult result = scorer.score(
                List.of(
                        experience(
                                "2030-01-01",
                                "2030-12-31",
                                false
                        )
                ),
                12,
                referenceDate
        );

        assertEquals(0, result.totalExperienceDays());
        assertEquals(0.0, result.score(), 0.01);
    }

    @Test
    void shouldNotCountDuplicateExperiencePeriods() {

        ExperienceMatchResult result = scorer.score(
                List.of(
                        experience(
                                "2025-01-01",
                                "2025-03-31",
                                false
                        ),
                        experience(
                                "2025-01-01",
                                "2025-03-31",
                                false
                        )
                ),
                6,
                referenceDate
        );

        assertEquals(90, result.totalExperienceDays());
        assertEquals(50.0, result.score(), 0.01);
    }
}