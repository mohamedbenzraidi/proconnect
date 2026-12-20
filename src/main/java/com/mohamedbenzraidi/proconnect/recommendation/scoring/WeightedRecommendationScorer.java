package com.mohamedbenzraidi.proconnect.recommendation.scoring;

import com.mohamedbenzraidi.proconnect.opportunity.dto.OpportunityDto;
import com.mohamedbenzraidi.proconnect.profile.Profile;
import com.mohamedbenzraidi.proconnect.profile.dto.SkillDto;
import com.mohamedbenzraidi.proconnect.recommendation.config.RecommendationProperties;
import com.mohamedbenzraidi.proconnect.recommendation.dto.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

@Component
@RequiredArgsConstructor
public class WeightedRecommendationScorer {

    private final SkillMatchingScorer skillMatchingScorer;
    private final ExperienceScorer experienceScorer;
    private final EducationScorer educationScorer;
    private final PreferenceScorer preferenceScorer;

    private final RecommendationProperties properties;

    public RecommendationScoreResult score(
            Profile profile,
            CareerPreferenceDto preferences,
            OpportunityDto opportunity,
            SemanticMatchResult semantic
    ){
        LocalDate asOf = LocalDate.now();

        List<String> userSkills =  extractSkills(profile);

        SkillMatchResult skillResult = skillMatchingScorer.score(
                userSkills,
                opportunity.requiredSkills(),
                opportunity.preferredSkills()
        );

        ExperienceMatchResult experienceResult = experienceScorer.score(
                profile == null ? List.of() : profile.getExperiences(),
                opportunity.minExperienceMonths(),
                asOf
        );

        EducationMatchResult educationResult = educationScorer.score(
                profile == null ? List.of() : profile.getEducation(),
                opportunity.requiredEducationLevel(),
                opportunity.requiredFieldOfStudy(),
                opportunity.employmentType(),
                asOf
        );

        PreferenceMatchResult preferenceResult = preferenceScorer.score(
                preferences,
                opportunity
        );

        return combine(
                skillResult,
                experienceResult,
                educationResult,
                preferenceResult,
                semantic
        );
    }

    public RecommendationScoreResult score(
            Profile profile,
            CareerPreferenceDto preferences,
            OpportunityDto opportunity
    ){
        return score(
                profile,
                preferences,
                opportunity,
                SemanticMatchResult.unavailable()
        );
    }

    public RecommendationScoreResult combine(
            SkillMatchResult skills,
            ExperienceMatchResult experience,
            EducationMatchResult education,
            PreferenceMatchResult preferences,
            SemanticMatchResult semantic
    ) {

        boolean useSemantic = semantic != null
                && semantic.score() != null
                && Double.isFinite(semantic.score())
                && properties.getSemantic() > 0;

        SemanticMatchResult effectiveSemantic = useSemantic ? semantic : SemanticMatchResult.unavailable();

        RecommendationMode mode = useSemantic ? RecommendationMode.HYBRID : RecommendationMode.RULE_BASED;


        Double[] scores = {
                skills.score(),
                experience.score(),
                education.score(),
                preferences.score(),
                effectiveSemantic.score()
        };

        int[] weights = {
                properties.getSkills(),
                properties.getExperience(),
                properties.getEducation(),
                properties.getPreferences(),
                useSemantic ? properties.getSemantic() : 0
        };

        double weightedSum = 0.0;
        int evaluatedWeight = 0;

        for(int i = 0; i < scores.length; i++){
            if(scores[i] == null || weights[i] == 0 || !Double.isFinite(scores[i])){
                continue;
            }

            double boundedScore = Math.max(
                    0.0,
                    Math.min(100.0, scores[i])
            );

            weightedSum += boundedScore * weights[i];

            evaluatedWeight += weights[i];
        }

        Double finalScore = evaluatedWeight == 0 ? null
                : Math.clamp(weightedSum / evaluatedWeight, 0.0, 100.0);

        int configuredWeight = useSemantic
                ? properties.hybridTotalWeight()
                : properties.totalWeight();


        double coveragePercentage = configuredWeight == 0
                ? 0.0
                : (evaluatedWeight * 100.0) / configuredWeight;

        return new RecommendationScoreResult(
                finalScore,
                coveragePercentage,
                skills,
                experience,
                education,
                preferences,
                effectiveSemantic,
                mode
        );
    }

    public RecommendationScoreResult combine(

            SkillMatchResult skills,

            ExperienceMatchResult experience,

            EducationMatchResult education,

            PreferenceMatchResult preferences
    ) {

        return combine(
                skills,
                experience,
                education,
                preferences,
                SemanticMatchResult.unavailable()
        );
    }

    private List<String> extractSkills(Profile profile) {
        if(profile == null || profile.getSkills() == null){
            return List.of();
        }

        return profile.getSkills()
                .stream()
                .filter(Objects::nonNull)
                .map(SkillDto::name)
                .filter(Objects::nonNull)
                .toList();
    }


}
