package com.mohamedbenzraidi.proconnect.recommendation.scoring;

import com.mohamedbenzraidi.proconnect.opportunity.WorkArrangement;
import com.mohamedbenzraidi.proconnect.opportunity.dto.OpportunityDto;
import com.mohamedbenzraidi.proconnect.recommendation.dto.CareerPreferenceDto;
import com.mohamedbenzraidi.proconnect.recommendation.dto.PreferenceMatchResult;
import com.mohamedbenzraidi.proconnect.recommendation.util.PreferenceNormalizer;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PreferenceScorerTest {

    private final PreferenceScorer scorer =
            new PreferenceScorer(
                    new PreferenceNormalizer()
            );

    private OpportunityDto opportunity(
            String title,
            String location,
            String employmentType,
            WorkArrangement arrangement
    ) {

        return new OpportunityDto(
                UUID.randomUUID(),
                title,
                "Demo Company",
                "Develop REST APIs using Java and cloud computing",
                location,
                employmentType,
                "Java, Spring Boot, Docker",
                Instant.now(),

                null,
                null,
                null,
                arrangement,
                null,
                null,
                null,
                null,
                null
        );
    }

    @Test
    void shouldReturnFullMatch() {

        CareerPreferenceDto preferences =
                new CareerPreferenceDto(
                        List.of("Casablanca"),
                        List.of("STAGE"),
                        List.of(WorkArrangement.HYBRID),
                        List.of("Backend Developer"),
                        List.of("Cloud Computing")
                );

        PreferenceMatchResult result = scorer.score(
                preferences,
                opportunity(
                        "Java Backend Developer Intern",
                        "Casablanca",
                        "STAGE",
                        WorkArrangement.HYBRID
                )
        );

        assertEquals(100.0, result.score(), 0.01);
    }

    @Test
    void shouldNormalizeLocationAliases() {

        CareerPreferenceDto preferences =
                new CareerPreferenceDto(
                        List.of("Casa"),
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of()
                );

        PreferenceMatchResult result = scorer.score(
                preferences,
                opportunity(
                        "Backend Developer",
                        "Casablanca",
                        "STAGE",
                        WorkArrangement.ON_SITE
                )
        );

        assertEquals(100.0, result.locationScore(), 0.01);
    }

    @Test
    void shouldHandleEmploymentTypeMismatch() {

        CareerPreferenceDto preferences =
                new CareerPreferenceDto(
                        List.of(),
                        List.of("STAGE"),
                        List.of(),
                        List.of(),
                        List.of()
                );

        PreferenceMatchResult result = scorer.score(
                preferences,
                opportunity(
                        "Backend Developer",
                        "Casablanca",
                        "CDI",
                        WorkArrangement.ON_SITE
                )
        );

        assertEquals(0.0, result.score(), 0.01);
    }

    @Test
    void shouldIgnoreLocationForRemoteOpportunities() {

        CareerPreferenceDto preferences =
                new CareerPreferenceDto(
                        List.of("Casablanca"),
                        List.of(),
                        List.of(WorkArrangement.REMOTE),
                        List.of(),
                        List.of()
                );

        PreferenceMatchResult result = scorer.score(
                preferences,
                opportunity(
                        "Backend Developer",
                        "Rabat",
                        "STAGE",
                        WorkArrangement.REMOTE
                )
        );

        assertNull(result.locationScore());
        assertEquals(100.0, result.score(), 0.01);
    }

    @Test
    void shouldRedistributeMissingWeights() {

        CareerPreferenceDto preferences =
                new CareerPreferenceDto(
                        List.of("Casablanca"),
                        List.of("STAGE"),
                        List.of(),
                        List.of(),
                        List.of()
                );

        PreferenceMatchResult result = scorer.score(
                preferences,
                opportunity(
                        "Backend Developer",
                        "Casablanca",
                        "CDI",
                        WorkArrangement.HYBRID
                )
        );

        assertEquals(100.0, result.locationScore(), 0.01);
        assertEquals(0.0, result.employmentTypeScore(), 0.01);
        assertEquals(50.0, result.score(), 0.01);
    }

    @Test
    void shouldHandlePartialTargetRoleMatch() {

        CareerPreferenceDto preferences =
                new CareerPreferenceDto(
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of("Backend Developer"),
                        List.of()
                );

        PreferenceMatchResult result = scorer.score(
                preferences,
                opportunity(
                        "Frontend Developer",
                        "Rabat",
                        "STAGE",
                        WorkArrangement.HYBRID
                )
        );

        assertEquals(50.0, result.targetRoleScore(), 0.01);
    }

    @Test
    void shouldUseBestMatchingTargetRole() {

        CareerPreferenceDto preferences =
                new CareerPreferenceDto(
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(
                                "Frontend Developer",
                                "Backend Developer"
                        ),
                        List.of()
                );

        PreferenceMatchResult result = scorer.score(
                preferences,
                opportunity(
                        "Junior Backend Developer",
                        "Rabat",
                        "STAGE",
                        WorkArrangement.HYBRID
                )
        );

        assertEquals(100.0, result.targetRoleScore(), 0.01);
    }

    @Test
    void shouldHandleMissingPreferences() {

        PreferenceMatchResult result = scorer.score(
                CareerPreferenceDto.empty(),
                opportunity(
                        "Backend Developer",
                        "Casablanca",
                        "STAGE",
                        WorkArrangement.HYBRID
                )
        );

        assertNull(result.score());
    }

    @Test
    void shouldHandleMissingWorkArrangement() {

        CareerPreferenceDto preferences =
                new CareerPreferenceDto(
                        List.of("Casablanca"),
                        List.of(),
                        List.of(WorkArrangement.HYBRID),
                        List.of(),
                        List.of()
                );

        PreferenceMatchResult result = scorer.score(
                preferences,
                opportunity(
                        "Backend Developer",
                        "Casablanca",
                        "STAGE",
                        null
                )
        );

        assertNull(result.workArrangementScore());
        assertEquals(100.0, result.score(), 0.01);
    }
}