package com.mohamedbenzraidi.proconnect.ai;

import com.mohamedbenzraidi.proconnect.ai.dto.AiChatRequest;
import com.mohamedbenzraidi.proconnect.ai.dto.AiChatResponse;
import com.mohamedbenzraidi.proconnect.ai.dto.JobMatchResponse;
import com.mohamedbenzraidi.proconnect.ai.dto.ProfileAnalysisResponse;
import com.mohamedbenzraidi.proconnect.common.exception.ApiException;
import com.mohamedbenzraidi.proconnect.opportunity.Opportunity;
import com.mohamedbenzraidi.proconnect.opportunity.OpportunityRepository;
import com.mohamedbenzraidi.proconnect.profile.Profile;
import com.mohamedbenzraidi.proconnect.profile.ProfileRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AiService {
    private final AiClient aiClient;
    private final ProfileRepository profileRepository;
    private final OpportunityRepository opportunityRepository;

    public AiService(AiClient aiClient, ProfileRepository profileRepository, OpportunityRepository opportunityRepository) {
        this.aiClient = aiClient;
        this.profileRepository = profileRepository;
        this.opportunityRepository = opportunityRepository;
    }

    @Transactional(readOnly = true)
    public ProfileAnalysisResponse analyzeProfile(String userEmail){
        Profile profile = profileRepository.findByUserEmail(userEmail)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Profil introuvable"));

        String prompt = """
            Tu es un expert en recrutement et en orientation professionnelle.
            Analyse le profil suivant et retourne un JSON avec les champs:
            - profileScore (nombre de 0 à 100)
            - strengths (liste de points forts)
            - improvements (liste d'améliorations concrètes)
            - suggestedHeadline (un titre accrocheur amélioré)
            - missingSkills (compétences tendance recommandées)
            Profil du candidat:
            - Titre: %s
            - Bio: %s
            - Compétences: %s
            - Expériences: %s
            - Éducation: %s
            """.formatted(
                profile.getHeadline(),
                profile.getBio(),
                profile.getSkills(),
                profile.getExperiences(),
                profile.getEducation()
        );

        return aiClient.generateJson(prompt, ProfileAnalysisResponse.class);
    }

    @Transactional(readOnly = true)
    public JobMatchResponse matchOpportunity(UUID opportunityId, String userEmail){
        Profile profile = profileRepository.findByUserEmail(userEmail)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Profil introuvable"));

        Opportunity opportunity = opportunityRepository.findById(opportunityId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Opportunité introuvable"));


        String prompt = """
            Tu es un algorithme de matching RH.
            Compare le profil du candidat avec l'offre d'emploi/stage et retourne un JSON avec:
            - matchPercentage (entier de 0 à 100)
            - summary (résumé synthétique de l'adéquation)
            - matchingSkills (compétences que le candidat possède pour l'offre)
            - missingSkills (compétences requises manquantes chez le candidat)
            - recommendation (conseil pour maximiser ses chances)
            Offre:
            - Titre: %s à %s
            - Type: %s
            - Compétences requises: %s
            - Description: %s
            Candidat:
            - Titre: %s
            - Compétences: %s
            - Expériences: %s
            """.formatted(
                opportunity.getTitle(), opportunity.getOrganization(), opportunity.getEmploymentType(),
                opportunity.getRequiredSkills(), opportunity.getDescription(),
                profile.getHeadline(), profile.getSkills(), profile.getExperiences()
        );

        return aiClient.generateJson(prompt, JobMatchResponse.class);
    }

    public AiChatResponse careerChat(String userMessage){
        String prompt = """
            Tu es le coach de carrière IA de l'application ProConnect.
            Tu aides les étudiants et jeunes diplômés à réussir leurs entretiens, négocier et développer leurs carrières.
            Réponds de façon bienveillante, concise et professionnelle.
            Question de l'utilisateur: %s
            """.formatted(userMessage);

        String reply = aiClient.generateText(prompt);

        return new AiChatResponse(reply);
    }
}
