package com.mohamedbenzraidi.proconnect.recommendation.dto;

import java.util.List;

public record RecommendationPageDto(
        List<OpportunityRecommendationDto> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean hasNext
) {}
