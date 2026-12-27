package com.mohamedbenzraidi.proconnect.recommendation.dto;

public record RecommendationScoreResult(
        Double score,
        double coveragePercentage,
        SkillMatchResult skills,
        ExperienceMatchResult experience,
        EducationMatchResult education,
        PreferenceMatchResult preferences,
        SemanticMatchResult semantic,
        RecommendationMode mode
) {
    public RecommendationScoreResult(
            Double score,
            double coveragePercentage,
            SkillMatchResult skills,
            ExperienceMatchResult experience,
            EducationMatchResult education,
            PreferenceMatchResult preferences
    ){
        this(
                score,
                coveragePercentage,
                skills,
                experience,
                education,
                preferences,
                SemanticMatchResult.unavailable(),
                RecommendationMode.RULE_BASED
        );
    }



}