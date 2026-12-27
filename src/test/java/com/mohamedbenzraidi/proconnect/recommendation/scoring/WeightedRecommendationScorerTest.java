package com.mohamedbenzraidi.proconnect.recommendation.scoring;

import com.mohamedbenzraidi.proconnect.recommendation.config.RecommendationProperties;
import com.mohamedbenzraidi.proconnect.recommendation.dto.*;
import com.mohamedbenzraidi.proconnect.recommendation.util.EducationNormalizer;
import com.mohamedbenzraidi.proconnect.recommendation.util.PreferenceNormalizer;
import com.mohamedbenzraidi.proconnect.recommendation.util.SkillNormalizer;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WeightedRecommendationScorerTest {

    private final RecommendationProperties properties =
            new RecommendationProperties();

    private final WeightedRecommendationScorer scorer =
            new WeightedRecommendationScorer(
                    new SkillMatchingScorer(new SkillNormalizer()),
                    new ExperienceScorer(),
                    new EducationScorer(new EducationNormalizer()),
                    new PreferenceScorer(new PreferenceNormalizer()),
                    properties
            );

    private RecommendationScoreResult calculate(
            Double skills,
            Double experience,
            Double education,
            Double preferences
    ) {

        return scorer.combine(

                new SkillMatchResult(
                        skills,
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of()
                ),

                new ExperienceMatchResult(
                        experience,
                        0,
                        null,
                        0,
                        0
                ),

                new EducationMatchResult(
                        education,
                        null,
                        null,
                        null,
                        null,
                        null
                ),

                new PreferenceMatchResult(
                        preferences,
                        null,
                        null,
                        null,
                        null,
                        null
                )
        );
    }

    @Test
    void shouldCalculateWeightedAverage() {

        RecommendationScoreResult result =
                calculate(80.0, 60.0, 100.0, 90.0);

        assertEquals(80.0, result.score(), 0.01);
        assertEquals(100.0, result.coveragePercentage(), 0.01);
    }

    @Test
    void shouldRedistributeUnavailableWeights() {

        RecommendationScoreResult result =
                calculate(80.0, null, 100.0, 90.0);

        assertEquals(85.0, result.score(), 0.01);
        assertEquals(80.0, result.coveragePercentage(), 0.01);
    }

    @Test
    void shouldIncludeActualZeroScores() {

        RecommendationScoreResult result =
                calculate(100.0, 0.0, null, null);

        assertEquals(72.727, result.score(), 0.01);
    }

    @Test
    void shouldReturnNullWhenAllScoresAreUnavailable() {

        RecommendationScoreResult result =
                calculate(null, null, null, null);

        assertNull(result.score());
        assertEquals(0.0, result.coveragePercentage(), 0.01);
    }

    @Test
    void shouldReturnMaximumScoreForFullMatch() {

        RecommendationScoreResult result =
                calculate(100.0, 100.0, 100.0, 100.0);

        assertEquals(100.0, result.score(), 0.01);
    }

    @Test
    void shouldSupportSingleAvailableCriterion() {

        RecommendationScoreResult result =
                calculate(90.0, null, null, null);

        assertEquals(90.0, result.score(), 0.01);
        assertEquals(53.333, result.coveragePercentage(), 0.01);
    }

    @Test
    void shouldIgnoreCriteriaWithZeroWeight() {

        properties.setExperience(0);

        RecommendationScoreResult result =
                calculate(100.0, 0.0, 100.0, 100.0);

        assertEquals(100.0, result.score(), 0.01);
        assertEquals(100.0, result.coveragePercentage(), 0.01);
    }

    @Test
    void shouldSupportCustomWeights() {

        properties.setSkills(70);
        properties.setExperience(30);
        properties.setEducation(0);
        properties.setPreferences(0);

        RecommendationScoreResult result =
                calculate(100.0, 50.0, null, null);

        assertEquals(85.0, result.score(), 0.01);
    }
}