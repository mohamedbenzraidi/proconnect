package com.mohamedbenzraidi.proconnect.recommendation.scoring;

import com.mohamedbenzraidi.proconnect.opportunity.WorkArrangement;
import com.mohamedbenzraidi.proconnect.opportunity.dto.OpportunityDto;
import com.mohamedbenzraidi.proconnect.recommendation.dto.CareerPreferenceDto;
import com.mohamedbenzraidi.proconnect.recommendation.dto.PreferenceMatchResult;
import com.mohamedbenzraidi.proconnect.recommendation.util.PreferenceNormalizer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class PreferenceScorer {
    private static final int LOCATION_WEIGHT = 25;
    private static final int EMPLOYMENT_TYPE_WEIGHT = 25;
    private static final int WORK_ARRANGEMENT_WEIGHT = 20;
    private static final int TARGET_ROLE_WEIGHT = 20;
    private static final int INTEREST_WEIGHT = 10;

    private final PreferenceNormalizer normalizer;

    public PreferenceMatchResult score(
            CareerPreferenceDto preferences,
            OpportunityDto opportunity
    ){
        if(preferences == null){
            preferences = CareerPreferenceDto.empty();
        }

        Double locationScore = calculateLocationScore(
                preferences.preferredLocations(),
                opportunity.location(),
                opportunity.workArrangement()
        );

        Double employmentTypeScore = calculateEmploymentTypeScore(
                preferences.preferredEmploymentTypes(),
                opportunity.employmentType()
        );

        Double workArrangementScore = calculateWorkArrangementScore(
                preferences.preferredWorkArrangements(),
                opportunity.workArrangement()
        );

        Double targetRoleScore = calculateTextMatch(
                preferences.targetRoles(),
                opportunity.title()
        );

        String opportunityContent = String.join(
                " ",
                safeString(opportunity.title()),
                safeString(opportunity.description()),
                safeString(opportunity.requiredSkills()),
                safeString(opportunity.preferredSkills())
        );

        Double interestScore = calculateTextMatch(
                preferences.areasOfInterest(),
                opportunityContent
        );

        Double finalScore = combineScores(
                locationScore,
                employmentTypeScore,
                workArrangementScore,
                targetRoleScore,
                interestScore
        );

        return new PreferenceMatchResult(
                finalScore,
                locationScore,
                employmentTypeScore,
                workArrangementScore,
                targetRoleScore,
                interestScore
        );
    }

    private Double calculateLocationScore(
            List<String> preferredLocations,
            String opportunityLocation,
            WorkArrangement arrangement
    ){
        if(preferredLocations == null || preferredLocations.isEmpty()){
            return null;
        }

        if(arrangement == WorkArrangement.REMOTE){
            return null;
        }

        if(opportunityLocation == null || opportunityLocation.isBlank()){
            return null;
        }

        String normalizedLocation = normalizer.normalizedLocation(opportunityLocation);

        boolean matches = preferredLocations.stream()
                .map((normalizer::normalizedLocation))
                .anyMatch(normalizedLocation::equals);

        return matches ? 100.0 : 0.0;
    }

    private Double calculateEmploymentTypeScore(List<String> preferredTypes, String employmentType){
        if(preferredTypes == null || preferredTypes.isEmpty() || employmentType == null || employmentType.isBlank()){
            return null;
        }

        String normalizedEmploymentType = normalizer.normalize(employmentType);

        boolean matches = preferredTypes.stream()
                .map((normalizer::normalize))
                .anyMatch(normalizedEmploymentType::equals);

        return matches ? 100.0 : 0.0;
    }

    private Double calculateWorkArrangementScore(
            List<WorkArrangement> preferredArrangements,
            WorkArrangement opportunityArrangement
    ){
        if (preferredArrangements == null || preferredArrangements.isEmpty() || opportunityArrangement == null) {
            return null;
        }

        return preferredArrangements.contains(opportunityArrangement)
                ? 100.0
                : 0.0;
    }

    private Double calculateTextMatch(
            List<String> preferences,
            String opportunityText
    ){
        if (preferences == null || preferences.isEmpty()) {
            return null;
        }

        Set<String> opportunityTokens = normalizer.tokenize(opportunityText);

        if (opportunityTokens.isEmpty()) {
            return null;
        }

        Double bestScore = null;

        for(String preference : preferences){
            Set<String> preferenceTokens = normalizer.tokenize(preference);

            if(preferenceTokens.isEmpty()){
                continue;
            }

            long matchingTokens = preferenceTokens.stream()
                    .filter(opportunityTokens::contains)
                    .count();

            double score = (matchingTokens * 100.0) / preferenceTokens.size();

            if(bestScore == null || score > bestScore){
                bestScore = score;
            }
        }

        return bestScore;
    }

    private Double combineScores(
            Double locationScore,
            Double employmentTypeScore,
            Double workArrangementScore,
            Double targetRoleScore,
            Double interestScore
    ){
        Double[] scores = {
                locationScore,
                employmentTypeScore,
                workArrangementScore,
                targetRoleScore,
                interestScore
        };

        int[] weights = {
                LOCATION_WEIGHT,
                EMPLOYMENT_TYPE_WEIGHT,
                WORK_ARRANGEMENT_WEIGHT,
                TARGET_ROLE_WEIGHT,
                INTEREST_WEIGHT
        };

        double weightedSum = 0.0;
        int totalWeight = 0;

        for(int i = 0; i < scores.length; i++){
            if(scores[i] != null){
                weightedSum += scores[i] * weights[i];
                totalWeight += weights[i];
            }
        }

        if (totalWeight == 0) {
            return null;
        }

        return Math.clamp(weightedSum / totalWeight, 0.0, 100.0);
    }

    private String safeString(String value){
        return value == null ? "" : value;
    }






}
