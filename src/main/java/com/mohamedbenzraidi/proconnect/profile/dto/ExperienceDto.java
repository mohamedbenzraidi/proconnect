package com.mohamedbenzraidi.proconnect.profile.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ExperienceDto(
        String id,
        @NotBlank @Size(max = 255) String company,
        @NotBlank @Size(max = 255) String position,
        @Size(max = 32) String startDate,
        @Size(max = 32) String endDate,
        Boolean isCurrent,
        @Size(max = 5000) String description
) {
    public ExperienceDto {
        if (isCurrent == null) isCurrent = false;
    }
}