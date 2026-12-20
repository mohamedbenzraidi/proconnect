package com.mohamedbenzraidi.proconnect.recommendation.scoring;

import com.mohamedbenzraidi.proconnect.recommendation.dto.SemanticMatchResult;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SemanticSimilarityScorerTest {

    @Test
    void shouldReturnFullSemanticMatch() {

        SemanticMatchResult result =
                SemanticSimilarityScorer
                        .normalizeSimilarity(1.0);

        assertEquals(100.0, result.score(), 0.01);
    }

    @Test
    void shouldNormalizePartialSimilarity() {

        SemanticMatchResult result =
                SemanticSimilarityScorer
                        .normalizeSimilarity(0.85);

        assertEquals(85.0, result.score(), 0.01);

        assertEquals(
                0.85,
                result.cosineSimilarity(),
                0.01
        );
    }

    @Test
    void shouldReturnZeroForOrthogonalVectors() {

        SemanticMatchResult result =
                SemanticSimilarityScorer
                        .normalizeSimilarity(0.0);

        assertEquals(0.0, result.score(), 0.01);
    }

    @Test
    void shouldClampNegativeSimilarity() {

        SemanticMatchResult result =
                SemanticSimilarityScorer
                        .normalizeSimilarity(-0.5);

        assertEquals(0.0, result.score(), 0.01);
    }

    @Test
    void shouldPreventScoresAboveOneHundred() {

        SemanticMatchResult result =
                SemanticSimilarityScorer
                        .normalizeSimilarity(1.000000001);

        assertEquals(100.0, result.score(), 0.01);
    }

    @Test
    void shouldHandleMissingSimilarity() {

        SemanticMatchResult result =
                SemanticSimilarityScorer
                        .normalizeSimilarity(null);

        assertNull(result.score());

        assertNull(result.cosineSimilarity());
    }

    @Test
    void shouldHandleInvalidSimilarity() {

        SemanticMatchResult result =
                SemanticSimilarityScorer
                        .normalizeSimilarity(Double.NaN);

        assertNull(result.score());
    }

    @Test
    void shouldHandleInfiniteSimilarity() {

        SemanticMatchResult result =
                SemanticSimilarityScorer
                        .normalizeSimilarity(
                                Double.POSITIVE_INFINITY
                        );

        assertNull(result.score());
    }
}