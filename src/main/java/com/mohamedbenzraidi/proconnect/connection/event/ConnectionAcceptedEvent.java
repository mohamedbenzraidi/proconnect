package com.mohamedbenzraidi.proconnect.connection.event;

import java.util.UUID;

public record ConnectionAcceptedEvent(
        String recipientEmail,
        String acceptedByName,
        UUID connectionId
) {
}
