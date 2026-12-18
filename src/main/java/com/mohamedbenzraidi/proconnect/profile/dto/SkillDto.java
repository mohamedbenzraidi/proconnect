package com.mohamedbenzraidi.proconnect.profile.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SkillDto(
        String id,
        @NotBlank @Size(max = 100) String name
) {}