package com.mohamedbenzraidi.proconnect.recommendation.dto;

public record ExperienceMatchResult(
        Double score,
        double totalExperienceMonths,
        Integer requiredExperienceMonths,
        long totalExperienceDays,
        int ignoredExperiences
) {}
