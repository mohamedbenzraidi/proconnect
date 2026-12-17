package com.mohamedbenzraidi.proconnect.opportunity.dto;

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
        UUID recruiterId,
        Instant createdAt,
        long applicationCount,
        long pendingCount
) {
    public static RecruiterOpportunityDto of(OpportunityDto o, long applicationCount, long pendingCount) {
        return new RecruiterOpportunityDto(o.id(), o.title(), o.organization(), o.description(), o.location(),
                o.employmentType(), o.requiredSkills(), o.recruiterId(), o.createdAt(),
                applicationCount, pendingCount);
    }
}
