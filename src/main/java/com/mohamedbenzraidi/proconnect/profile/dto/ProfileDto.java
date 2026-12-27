package com.mohamedbenzraidi.proconnect.profile.dto;

import com.mohamedbenzraidi.proconnect.user.Role;

import java.util.List;

import jakarta.validation.constraints.Size;

public record ProfileDto(
        String id,
        String userId,
        String firstName,
        String lastName,
        String email,
        Role role,
        @Size(max = 255) String headline,
        @Size(max = 5000) String bio,
        @Size(max = 255) String location,
        @Size(max = 255) String avatarUrl,
        List<SkillDto> skills,
        List<ExperienceDto> experiences,
        List<EducationDto> education
) {
    public ProfileDto {
        if (skills == null) skills = List.of();
        if (experiences == null) experiences = List.of();
        if (education == null) education = List.of();
    }
}