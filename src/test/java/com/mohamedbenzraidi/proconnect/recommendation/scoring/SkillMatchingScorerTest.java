package com.mohamedbenzraidi.proconnect.recommendation.scoring;

import com.mohamedbenzraidi.proconnect.recommendation.dto.SkillMatchResult;
import com.mohamedbenzraidi.proconnect.recommendation.util.SkillNormalizer;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SkillMatchingScorerTest {

    private final SkillMatchingScorer scorer =
            new SkillMatchingScorer(new SkillNormalizer());

    @Test
    void shouldReturnFullMatch() {

        SkillMatchResult result = scorer.score(
                List.of("Java", "Spring Boot"),
                "Java, Spring Boot",
                null
        );

        assertEquals(100.0, result.score(), 0.01);
        assertTrue(result.missingSkills().isEmpty());
    }

    @Test
    void shouldReturnPartialMatch() {

        SkillMatchResult result = scorer.score(
                List.of("Java", "Spring Boot"),
                "Java, Spring Boot, Docker, Kubernetes",
                null
        );

        assertEquals(50.0, result.score(), 0.01);
        assertEquals(2, result.matchingSkills().size());
        assertEquals(2, result.missingSkills().size());
    }

    @Test
    void shouldNormalizeAliases() {

        SkillMatchResult result = scorer.score(
                List.of("SpringBoot", "Postgres", "K8s"),
                "Spring Boot, PostgreSQL, Kubernetes",
                null
        );

        assertEquals(100.0, result.score(), 0.01);
    }

    @Test
    void shouldNotMatchJavaWithJavascript() {

        SkillMatchResult result = scorer.score(
                List.of("JavaScript"),
                "Java",
                null
        );

        assertEquals(0.0, result.score(), 0.01);
    }

    @Test
    void shouldRewardPreferredSkills() {

        SkillMatchResult result = scorer.score(
                List.of("Java", "Docker"),
                "Java, Spring Boot",
                "Docker"
        );

        assertEquals(55.0, result.score(), 0.01);
    }

    @Test
    void shouldNeverExceedOneHundred() {

        SkillMatchResult result = scorer.score(
                List.of("Java", "Docker"),
                "Java",
                "Docker"
        );

        assertEquals(100.0, result.score(), 0.01);
    }

    @Test
    void shouldHandleDuplicateSkills() {

        SkillMatchResult result = scorer.score(
                List.of("Docker", "docker", "DOCKER"),
                "Docker, Java",
                null
        );

        assertEquals(50.0, result.score(), 0.01);
    }

    @Test
    void shouldHandleEmptyProfile() {

        SkillMatchResult result = scorer.score(
                List.of(),
                "Java, Docker",
                null
        );

        assertEquals(0.0, result.score(), 0.01);
    }

    @Test
    void shouldHandleMissingRequirements() {

        SkillMatchResult result = scorer.score(
                List.of("Java"),
                null,
                null
        );

        assertNull(result.score());
    }

    @Test
    void shouldUsePreferredSkillsWhenRequiredAreAbsent() {

        SkillMatchResult result = scorer.score(
                List.of("Docker"),
                null,
                "Docker, Kubernetes"
        );

        assertEquals(50.0, result.score(), 0.01);
    }

    @Test
    void shouldNotRewardRequiredSkillsTwice() {

        SkillMatchResult result = scorer.score(
                List.of("Java"),
                "Java, Docker",
                "Java"
        );

        assertEquals(50.0, result.score(), 0.01);
    }
}