package com.mohamedbenzraidi.proconnect.recommendation.dto;

public record RecommendationScoreResult(
        Double score,
        double coveragePercentage,
        SkillMatchResult skills,
        ExperienceMatchResult experience,
        EducationMatchResult education,
        PreferenceMatchResult preferences
) {}