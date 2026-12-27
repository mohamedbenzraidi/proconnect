package com.mohamedbenzraidi.proconnect.recommendation.dto;

import java.util.List;
import java.util.UUID;

public record ConnectionRecommendationDto(
        UUID userId,
        String firstName,
        String lastName,
        String headline,
        String avatarUrl,
        String location,
        double score,
        List<String> sharedSkills,
        List<String> reasons
) {
}
