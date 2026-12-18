package com.mohamedbenzraidi.proconnect.profile.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EducationDto(
        String id,
        @NotBlank @Size(max = 255) String institution,
        @NotBlank @Size(max = 255) String degree,
        @Size(max = 255) String fieldOfStudy,
        @Size(max = 32) String startDate,
        @Size(max = 32) String endDate
) {}