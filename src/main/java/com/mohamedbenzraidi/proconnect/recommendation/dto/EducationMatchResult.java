package com.mohamedbenzraidi.proconnect.recommendation.dto;

public record EducationMatchResult(
        Double score,
        Double levelScore,
        Double fieldScore,
        String matchedDegree,
        String matchedFieldOfStudy,
        Boolean inProgress
) {}
