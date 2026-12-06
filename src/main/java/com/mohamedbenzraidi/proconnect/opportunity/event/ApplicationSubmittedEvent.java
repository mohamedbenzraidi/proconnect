package com.mohamedbenzraidi.proconnect.opportunity.event;

import java.util.UUID;

public record ApplicationSubmittedEvent(
        String recruiterEmail,
        String opportunityTitle,
        UUID applicationId
) {
}
