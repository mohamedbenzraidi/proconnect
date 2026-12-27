package com.mohamedbenzraidi.proconnect.recommendation.dto;

import com.mohamedbenzraidi.proconnect.opportunity.dto.OpportunityDto;

public record SimilarOpportunityDto(
        OpportunityDto opportunity,
        double similarityScore,
        Double skillScore,
        Double semanticScore,
        RecommendationMode mode
) {
}
