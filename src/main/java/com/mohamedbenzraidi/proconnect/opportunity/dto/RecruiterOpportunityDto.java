package com.mohamedbenzraidi.proconnect.opportunity.dto;

import com.mohamedbenzraidi.proconnect.opportunity.EducationLevel;
import com.mohamedbenzraidi.proconnect.opportunity.WorkArrangement;

import java.time.Instant;
import java.util.UUID;

/** Une offre vue par le recruteur qui l'a publiée, avec le nombre de candidatures. */
public record RecruiterOpportunityDto(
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
        UUID recruiterId,
        String recruiterName,
        long applicationCount,
        long pendingCount
) {
    public static RecruiterOpportunityDto of(OpportunityDto o, long applicationCount, long pendingCount) {
        return new RecruiterOpportunityDto(o.id(), o.title(), o.organization(), o.description(), o.location(),
                o.employmentType(), o.requiredSkills(), o.createdAt(), o.minExperienceMonths(),
                o.requiredEducationLevel(), o.requiredFieldOfStudy(), o.workArrangement(), o.preferredSkills(),
                o.expiresAt(), o.closedAt(), o.recruiterId(), o.recruiterName(), applicationCount, pendingCount);
    }
}
