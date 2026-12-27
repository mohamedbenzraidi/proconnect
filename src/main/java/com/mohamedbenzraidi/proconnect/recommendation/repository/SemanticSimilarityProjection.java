package com.mohamedbenzraidi.proconnect.recommendation.repository;

import java.util.UUID;

public interface SemanticSimilarityProjection {
    UUID getOpportunityId();

    String getContentHash();

    Double getCosineSimilarity();
}
