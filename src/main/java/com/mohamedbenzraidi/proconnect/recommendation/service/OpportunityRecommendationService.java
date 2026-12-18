package com.mohamedbenzraidi.proconnect.recommendation.service;

import com.mohamedbenzraidi.proconnect.common.exception.ApiException;
import com.mohamedbenzraidi.proconnect.opportunity.Opportunity;
import com.mohamedbenzraidi.proconnect.opportunity.OpportunityRepository;
import com.mohamedbenzraidi.proconnect.opportunity.dto.OpportunityDto;
import com.mohamedbenzraidi.proconnect.profile.Profile;
import com.mohamedbenzraidi.proconnect.profile.ProfileRepository;
import com.mohamedbenzraidi.proconnect.recommendation.dto.CareerPreferenceDto;
import com.mohamedbenzraidi.proconnect.recommendation.dto.OpportunityRecommendationDto;
import com.mohamedbenzraidi.proconnect.recommendation.dto.RecommendationPageDto;
import com.mohamedbenzraidi.proconnect.recommendation.dto.RecommendationScoreResult;
import com.mohamedbenzraidi.proconnect.recommendation.scoring.WeightedRecommendationScorer;
import com.mohamedbenzraidi.proconnect.user.User;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OpportunityRecommendationService {

    private final ProfileRepository profileRepository;
    private final OpportunityRepository opportunityRepository;
    private final CareerPreferenceService careerPreferenceService;
    private final WeightedRecommendationScorer recommendationScorer;
    private final RecommendationExplanationService explanationService;

    private static final int MAX_PAGE_SIZE = 50;

    public RecommendationPageDto getRecommendations(User user, int page, int size){
        validatePagination(page, size);

        Profile profile = profileRepository.findByUserEmail(user.getEmail())
                .orElse(null);

        CareerPreferenceDto preferences = careerPreferenceService.getPreferences(user);

        List<Opportunity> opportunities = opportunityRepository.findEligibleOpportunities(
                user.getId(),
                Instant.now()
        );

        List<OpportunityRecommendationDto> recommendations = opportunities.stream()
                .map(opportunity -> buildRecommendation(profile, preferences, opportunity))
                .sorted(recommendationComparator())
                .toList();

        return paginate(recommendations, page, size);
    }


    /**
     * A user may revisit compatibility after applying or after a listing closes.
     * Only discovery filters for eligibility. A match does not grant permission to apply.
     */
    public OpportunityRecommendationDto getMatch(User user, UUID opportunityId){
        Opportunity opportunity = opportunityRepository.findById(opportunityId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "Opportunité introuvable"
                ));

        Profile profile = profileRepository.findByUserEmail(user.getEmail())
                .orElse(null);

        CareerPreferenceDto preferences = careerPreferenceService.getPreferences(user);

        return buildRecommendation(profile, preferences, opportunity);
    }

    private OpportunityRecommendationDto buildRecommendation(Profile profile, CareerPreferenceDto preferences, Opportunity opportunity){
        OpportunityDto opportunityDto = OpportunityDto.fromEntity(opportunity);

        RecommendationScoreResult match = recommendationScorer.score(profile, preferences, opportunityDto);

        List<String> reasons = explanationService.generateReasons(match);

        return new OpportunityRecommendationDto(
                opportunityDto,
                match,
                reasons
        );
    }

    private Comparator<OpportunityRecommendationDto> recommendationComparator() {

        return Comparator

                .comparing(
                        (OpportunityRecommendationDto recommendation) ->
                                recommendation.match().score(),

                        Comparator.nullsLast(
                                Comparator.reverseOrder()
                        )
                )

                .thenComparing(
                        recommendation ->
                                recommendation.match()
                                        .coveragePercentage(),

                        Comparator.reverseOrder()
                )

                .thenComparing(
                        recommendation ->
                                recommendation.opportunity().createdAt(),

                        Comparator.nullsLast(
                                Comparator.reverseOrder()
                        )
                )

                .thenComparing(
                        recommendation ->
                                recommendation.opportunity().id()
                );
    }

    private RecommendationPageDto paginate(
            List<OpportunityRecommendationDto> recommendations,
            int page,
            int size
    ){
        int totalElements = recommendations.size();

        long offset = (long) page * size;

        int fromIndex = (int) Math.min(offset, totalElements);

        int toIndex = (int) Math.min(offset + size, totalElements);

        List<OpportunityRecommendationDto> items = List.copyOf(
                recommendations.subList(fromIndex, toIndex)
        );

        int totalPages = (int) Math.ceil(
                (double) totalElements / size
        );

        boolean hasNext = (long) page + 1 < totalPages;

        return new RecommendationPageDto(
                items,
                page,
                size,
                totalElements,
                totalPages,
                hasNext
        );
    }


    private void validatePagination(int page, int size) {
        if(page < 0){
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Le numéro de page doit être positif ou nul"
            );
        }

        if(size < 1 || size > MAX_PAGE_SIZE){
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "La taille de page doit être comprise entre 1 et 50"
            );
        }
    }


}
