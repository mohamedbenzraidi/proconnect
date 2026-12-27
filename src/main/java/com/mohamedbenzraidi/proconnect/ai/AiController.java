package com.mohamedbenzraidi.proconnect.ai;

import com.mohamedbenzraidi.proconnect.ai.dto.AiChatRequest;
import com.mohamedbenzraidi.proconnect.ai.dto.AiChatResponse;
import com.mohamedbenzraidi.proconnect.ai.dto.JobMatchResponse;
import com.mohamedbenzraidi.proconnect.ai.dto.ProfileAnalysisResponse;
import com.mohamedbenzraidi.proconnect.user.User;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/ai")
public class AiController {
    private final AiService aiService;


    public AiController(AiService aiService) {
        this.aiService = aiService;
    }

    @PostMapping("/analyze-profile")
    public ResponseEntity<ProfileAnalysisResponse> analyzeProfile(Principal principal){
        return ResponseEntity.ok(aiService.analyzeProfile(principal.getName()));
    }

    @GetMapping("/match/{id}")
    public ResponseEntity<JobMatchResponse> matchOpportunity(@PathVariable UUID id, Principal principal){
        return ResponseEntity.ok(aiService.matchOpportunity(id, principal.getName()));
    }

    @PostMapping("/chat")
    public ResponseEntity<AiChatResponse> chat(@Valid @RequestBody AiChatRequest request, @AuthenticationPrincipal User currentUser){
        return ResponseEntity.ok(aiService.careerChat(currentUser, request.message(), request.history()));
    }
}
