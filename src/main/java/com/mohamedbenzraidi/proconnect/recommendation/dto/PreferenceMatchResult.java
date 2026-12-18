package com.mohamedbenzraidi.proconnect.recommendation.dto;

public record PreferenceMatchResult(
        Double score,
        Double locationScore,
        Double employmentTypeScore,
        Double workArrangementScore,
        Double targetRoleScore,
        Double interestScore
) {}
