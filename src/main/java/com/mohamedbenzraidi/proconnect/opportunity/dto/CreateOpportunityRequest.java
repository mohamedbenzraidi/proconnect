package com.mohamedbenzraidi.proconnect.opportunity.dto;

import com.mohamedbenzraidi.proconnect.opportunity.EducationLevel;
import com.mohamedbenzraidi.proconnect.opportunity.WorkArrangement;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record CreateOpportunityRequest(
        @NotBlank @Size(max = 255) String title,
        @NotBlank @Size(max = 255) String organization,
        @NotBlank @Size(max = 1000) String description,
        @NotBlank @Size(max = 255) String location,
        @NotBlank @Size(max = 255) String employmentType,
        @Size(max = 255) String requiredSkills,
        @PositiveOrZero Integer minExperienceMonths,
        EducationLevel requiredEducationLevel,
        @Size(max = 255) String requiredFieldOfStudy,
        WorkArrangement workArrangement,
        @Size(max = 1000) String preferredSkills,
        @Future Instant expiresAt
) {
    public CreateOpportunityRequest(
            String title,
            String organization,
            String description,
            String location,
            String employmentType,
            String requiredSkills
    ) {
        this(
                title, organization, description,
                location, employmentType, requiredSkills,
                null, null, null, null, null, null
        );
    }
}
