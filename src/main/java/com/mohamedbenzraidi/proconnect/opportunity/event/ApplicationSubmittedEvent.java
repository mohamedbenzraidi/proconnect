package com.mohamedbenzraidi.proconnect.opportunity.event;

import java.util.UUID;

public record ApplicationSubmittedEvent(
        String recruiterEmail,
        UUID opportunityId,
        String opportunityTitle,
        UUID applicationId
) {
}
