package com.mohamedbenzraidi.proconnect.profile;

import com.mohamedbenzraidi.proconnect.profile.dto.EducationDto;
import com.mohamedbenzraidi.proconnect.profile.dto.ExperienceDto;
import com.mohamedbenzraidi.proconnect.profile.dto.ProfileDto;
import com.mohamedbenzraidi.proconnect.profile.dto.SkillDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/profile")
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService profileService;

    @GetMapping("/me")
    public ResponseEntity<ProfileDto> getMyProfile(Authentication authentication) {
        return ResponseEntity.ok(profileService.getProfileByEmail(authentication.getName()));
    }

    @GetMapping("/{userId}")
    public ResponseEntity<ProfileDto> getProfile(@PathVariable UUID userId) {
        return ResponseEntity.ok(profileService.getProfileByUserId(userId));
    }

    @PutMapping("/me")
    public ResponseEntity<ProfileDto> updateProfile(@Valid @RequestBody ProfileDto dto, Authentication authentication) {
        return ResponseEntity.ok(profileService.updateProfile(authentication.getName(), dto));
    }

    @PostMapping("/skills")
    public ResponseEntity<ProfileDto> addSkill(@Valid @RequestBody SkillDto skillDto, Authentication authentication) {
        return ResponseEntity.ok(profileService.addSkill(authentication.getName(), skillDto));
    }

    @PostMapping("/experiences")
    public ResponseEntity<ProfileDto> addExperience(@Valid @RequestBody ExperienceDto expDto, Authentication authentication) {
        return ResponseEntity.ok(profileService.addExperience(authentication.getName(), expDto));
    }
    @PostMapping("/education")
    public ResponseEntity<ProfileDto> addEducation(@Valid @RequestBody EducationDto eduDto, Authentication authentication) {
        return ResponseEntity.ok(profileService.addEducation(authentication.getName(),eduDto));
    }

    @PutMapping("/experiences/{id}")
    public ResponseEntity<ProfileDto> updateExperience(@PathVariable String id, @Valid @RequestBody ExperienceDto expDto, Authentication authentication) {
        return ResponseEntity.ok(profileService.updateExperience(authentication.getName(), id, expDto));
    }

    @PutMapping("/education/{id}")
    public ResponseEntity<ProfileDto> updateEducation(@PathVariable String id, @Valid @RequestBody EducationDto eduDto, Authentication authentication) {
        return ResponseEntity.ok(profileService.updateEducation(authentication.getName(), id, eduDto));
    }

    @DeleteMapping("/skills/{id}")
    public ResponseEntity<ProfileDto> removeSkill(@PathVariable String id, Authentication authentication) {
        return ResponseEntity.ok(profileService.removeSkill(authentication.getName(), id));
    }

    @DeleteMapping("/experiences/{id}")
    public ResponseEntity<ProfileDto> removeExperience(@PathVariable String id, Authentication authentication) {
        return ResponseEntity.ok(profileService.removeExperience(authentication.getName(), id));
    }

    @DeleteMapping("/education/{id}")
    public ResponseEntity<ProfileDto> removeEducation(@PathVariable String id, Authentication authentication) {
        return ResponseEntity.ok(profileService.removeEducation(authentication.getName(), id));
    }
}
