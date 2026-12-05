package com.mohamedbenzraidi.proconnect.opportunity.dto;

import com.mohamedbenzraidi.proconnect.opportunity.Application;
import com.mohamedbenzraidi.proconnect.opportunity.ApplicationStatus;

import java.time.Instant;
import java.util.UUID;

public record ApplicationDTO(
        UUID id,
        UUID opportunityId,
        String opportunityTitle,
        String organization,
        UUID applicantId,
        String applicantName,
        String applicantEmail,
        ApplicationStatus status,
        Instant appliedAt
) {
    public static ApplicationDTO fromEntity(Application application){
        return new ApplicationDTO(
                application.getId(),
                application.getOpportunity().getId(),
                application.getOpportunity().getTitle(),
                application.getOpportunity().getOrganization(),
                application.getApplicant().getId(),
                application.getApplicant().getFirstName() + " " + application.getApplicant().getLastName(),
                application.getApplicant().getEmail(),
                application.getStatus(),
                application.getAppliedAt()
        );
    }
}
