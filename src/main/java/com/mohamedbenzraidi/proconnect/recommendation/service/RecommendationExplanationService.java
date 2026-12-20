package com.mohamedbenzraidi.proconnect.recommendation.service;

import com.mohamedbenzraidi.proconnect.recommendation.dto.*;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class RecommendationExplanationService {

    public List<String> generateReasons(RecommendationScoreResult result){
        List<String> reasons = new ArrayList<>();

        SkillMatchResult skills = result.skills();

        if(!skills.matchingSkills().isEmpty()){
            reasons.add(
                    "Compétences correspondantes : "
                            + String.join(
                            ", ",
                            skills.matchingSkills()
                    )
            );
        }

        if(!skills.matchingPreferredSkills().isEmpty()){
            reasons.add(
                    "Compétences supplémentaires appréciées : "
                            + String.join(
                            ", ",
                            skills.matchingPreferredSkills()
                    )
            );
        }

        if(!skills.missingSkills().isEmpty()){
            reasons.add(
                    "Compétences à développer : "
                            + String.join(
                            ", ",
                            skills.missingSkills()
                    )
            );
        }

        ExperienceMatchResult experience = result.experience();

        if (experience.score() != null && experience.requiredExperienceMonths() != null) {
            if (experience.requiredExperienceMonths() == 0) {
                reasons.add("Aucune expérience préalable exigée");
            } else if (experience.score() >= 100.0) {
                reasons.add("Vous répondez aux exigences d'expérience");
            } else if (experience.score() > 0) {
                reasons.add("Vous remplissez partiellement les exigences d'expérience");
            } else {
                reasons.add("Votre profil ne présente pas d'expérience pour cette exigence");
            }
        }

        EducationMatchResult education =
                result.education();

        if (education.score() != null
                && education.score() >= 80.0) {

            reasons.add(
                    "Votre formation correspond aux critères recherchés"
            );
        }

        PreferenceMatchResult preferences = result.preferences();

        if (isFullMatch(preferences.locationScore())){
            reasons.add(
                    "Correspond à votre localisation préférée"
            );
        }

        if (isFullMatch(preferences.employmentTypeScore())) {

            reasons.add(
                    "Correspond au type d'emploi recherché"
            );
        }

        if (isFullMatch(preferences.workArrangementScore())) {

            reasons.add(
                    "Correspond à votre mode de travail préféré"
            );
        }

        if (isFullMatch(preferences.targetRoleScore())) {

            reasons.add(
                    "Correspond à votre objectif professionnel"
            );
        }

        if (isFullMatch(preferences.interestScore())) {

            reasons.add(
                    "Correspond à vos centres d'intérêt professionnels"
            );
        }

        if(result.score() == null){
            reasons.add(
                    "Informations insuffisantes pour évaluer cette opportunité"
            );
        } else if (reasons.isEmpty()) {
            reasons.add(
                    "Consultez le détail des critères de compatibilité"
            );
        }

        SemanticMatchResult semantic = result.semantic();

        if(result.mode() == RecommendationMode.HYBRID && semantic != null && semantic.score() != null && semantic.score() >= 80.0){
            reasons.add(
                    "Votre profil présente une forte similarité "
                            + "sémantique avec cette opportunité"
            );
        }

        return List.copyOf(reasons);
    }

    private boolean isFullMatch(Double score){
        return score != null && score >= 99.99;
    }



}
