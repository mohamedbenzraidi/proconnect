package com.mohamedbenzraidi.proconnect.opportunity.event;

import java.util.UUID;

public record ApplicationStatusChangedEvent(
        String applicantEmail,
        String opportunityTitle,
        UUID applicationId,
        boolean accepted
) {
}
