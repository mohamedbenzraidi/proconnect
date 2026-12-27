package com.mohamedbenzraidi.proconnect.recommendation.dto;

import com.mohamedbenzraidi.proconnect.opportunity.WorkArrangement;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CareerPreferenceRequest(
        @NotNull @Size(max = 20)
        List<@NotBlank @Size(max = 100) String> preferredLocations,

        @NotNull @Size(max = 10)
        List<@Pattern(
                regexp = "STAGE|CDI|FREELANCE"
        ) @NotNull String> preferredEmploymentTypes,

        @NotNull @Size(max = 3)
        List<@NotNull WorkArrangement> preferredWorkArrangements,

        @NotNull @Size(max = 20)
        List<@NotBlank @Size(max = 100) String> targetRoles,

        @NotNull @Size(max = 30)
        List<@NotBlank @Size(max = 100) String> areasOfInterest
) {}
