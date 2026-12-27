package com.mohamedbenzraidi.proconnect.opportunity.dto;

import com.mohamedbenzraidi.proconnect.opportunity.EducationLevel;
import com.mohamedbenzraidi.proconnect.opportunity.Opportunity;
import com.mohamedbenzraidi.proconnect.opportunity.WorkArrangement;

import java.time.Instant;
import java.util.UUID;

public record OpportunityDto(
        UUID id,
        String title,
        String organization,
        String description,
        String location,
        String employmentType,
        String requiredSkills,
        Instant createdAt,
        Integer minExperienceMonths,
        EducationLevel requiredEducationLevel,
        String requiredFieldOfStudy,
        WorkArrangement workArrangement,
        String preferredSkills,
        Instant expiresAt,
        Instant closedAt,
        UUID recruiterId
) {
    public static OpportunityDto fromEntity(Opportunity entity) {
        return new OpportunityDto(
                entity.getId(),
                entity.getTitle(),
                entity.getOrganization(),
                entity.getDescription(),
                entity.getLocation(),
                entity.getEmploymentType(),
                entity.getRequiredSkills(),
                entity.getCreatedAt(),
                entity.getMinExperienceMonths(),
                entity.getRequiredEducationLevel(),
                entity.getRequiredFieldOfStudy(),
                entity.getWorkArrangement(),
                entity.getPreferredSkills(),
                entity.getExpiresAt(),
                entity.getClosedAt(),
                entity.getRecruiter().getId()
        );
    }

    public OpportunityDto(UUID id,
                          String title,
                          String organization,
                          String description,
                          String location,
                          String employmentType,
                          String requiredSkills,
                          Instant createdAt){
        this(
                id, title, organization, description,
                location, employmentType, requiredSkills,
                createdAt,
                null, null, null, null, null, null, null, null
        );
    }
}
