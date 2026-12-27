package com.mohamedbenzraidi.proconnect.recommendation.controller;

import com.mohamedbenzraidi.proconnect.recommendation.dto.CareerPreferenceDto;
import com.mohamedbenzraidi.proconnect.recommendation.dto.CareerPreferenceRequest;
import com.mohamedbenzraidi.proconnect.recommendation.service.CareerPreferenceService;
import com.mohamedbenzraidi.proconnect.user.User;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/preferences")
@RequiredArgsConstructor
public class CareerPreferenceController {

    private final CareerPreferenceService preferenceService;

    @GetMapping("/me")
    public ResponseEntity<CareerPreferenceDto> getPreferences(@AuthenticationPrincipal User user){
        return ResponseEntity.ok(preferenceService.getPreferences(user));
    }

    @PutMapping("/me")
    public ResponseEntity<CareerPreferenceDto> updatePreferences(@AuthenticationPrincipal User user, @Valid @RequestBody CareerPreferenceRequest request){
        return ResponseEntity.ok(preferenceService.updatePreferences(user, request));
    }


}
