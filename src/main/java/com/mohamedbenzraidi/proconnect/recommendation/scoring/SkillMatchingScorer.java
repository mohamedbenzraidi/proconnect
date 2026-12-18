package com.mohamedbenzraidi.proconnect.recommendation.scoring;

import com.mohamedbenzraidi.proconnect.recommendation.dto.SkillMatchResult;
import com.mohamedbenzraidi.proconnect.recommendation.util.SkillNormalizer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class SkillMatchingScorer {

    private static final double MAX_PREFERRED_BONUS = 5.0;
    private final SkillNormalizer skillNormalizer;

    public SkillMatchResult score(
            List<String> userSkills,
            String requiredSkills,
            String preferredSkills
    ){
        Set<String> normalizedUserSkills = skillNormalizer.normalizeAll(userSkills);

        Set<String> normalizedRequiredSkills = skillNormalizer.parseSkills(requiredSkills);

        Set<String> normalizedPreferredSkills = skillNormalizer.parseSkills(preferredSkills);

        normalizedPreferredSkills.removeAll(normalizedRequiredSkills);


        List<String> matchingSkills =
                normalizedRequiredSkills.stream()
                        .filter(normalizedUserSkills::contains)
                        .toList();

        List<String> missingSkills =
                normalizedRequiredSkills.stream()
                        .filter(skill ->
                                !normalizedUserSkills.contains(skill)
                        )
                        .toList();

        List<String> matchingPreferredSkills =
                normalizedPreferredSkills.stream()
                        .filter(normalizedUserSkills::contains)
                        .toList();

        List<String> missingPreferredSkills =
                normalizedPreferredSkills.stream()
                        .filter(skill ->
                                !normalizedUserSkills.contains(skill)
                        )
                        .toList();

        Double finalScore = null;

        double preferredScore = calculatePercentage(
                matchingPreferredSkills.size(),
                normalizedPreferredSkills.size()
        );

        if(!normalizedRequiredSkills.isEmpty()){
            double requiredScore = calculatePercentage(
                    matchingSkills.size(),
                    normalizedRequiredSkills.size()
            );

            double bonus = (preferredScore / 100.0) * MAX_PREFERRED_BONUS;

            finalScore = Math.min(100.0, requiredScore + bonus);
        } else if (!normalizedPreferredSkills.isEmpty()) {
            finalScore = preferredScore;
        }

        return new SkillMatchResult(
                finalScore,
                matchingSkills,
                missingSkills,
                matchingPreferredSkills,
                missingPreferredSkills
        );
    }

    private double calculatePercentage(int matchingCount, int totalCount){
        if(totalCount == 0){
            return 0.0;
        }

        return (matchingCount * 100.0) / totalCount;
    }




}
