package com.mohamedbenzraidi.proconnect.opportunity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateOpportunityRequest(
        @NotBlank @Size(max = 255) String title,
        @NotBlank @Size(max = 255) String organization,
        @NotBlank @Size(max = 1000) String description,
        @NotBlank @Size(max = 255) String location,
        @NotBlank @Size(max = 255) String employmentType,
        @Size(max = 255) String requiredSkills
) {}