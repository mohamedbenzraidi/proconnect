package com.mohamedbenzraidi.proconnect.recommendation.dto;

import com.mohamedbenzraidi.proconnect.opportunity.dto.OpportunityDto;

import java.util.List;

public record OpportunityRecommendationDto(
        OpportunityDto opportunity,
        RecommendationScoreResult match,
        List<String> reasons
) {
}
