package com.mohamedbenzraidi.proconnect.recommendation.controller;

import com.mohamedbenzraidi.proconnect.recommendation.dto.OpportunityRecommendationDto;
import com.mohamedbenzraidi.proconnect.recommendation.dto.RecommendationPageDto;
import com.mohamedbenzraidi.proconnect.recommendation.service.OpportunityRecommendationService;
import com.mohamedbenzraidi.proconnect.user.User;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/recommendations")
@RequiredArgsConstructor
public class RecommendationController {

    private final OpportunityRecommendationService recommendationService;

    @GetMapping("/opportunities")
    public ResponseEntity<RecommendationPageDto> getRecommendations(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ){
        return ResponseEntity.ok(
                recommendationService.getRecommendations(user, page, size)
        );
    }

    @GetMapping("/opportunities/{id}/match")
    public ResponseEntity<OpportunityRecommendationDto> getMatch(
            @AuthenticationPrincipal User user,
            @PathVariable UUID id
    ){
        return ResponseEntity.ok(recommendationService.getMatch(user, id));
    }



}
