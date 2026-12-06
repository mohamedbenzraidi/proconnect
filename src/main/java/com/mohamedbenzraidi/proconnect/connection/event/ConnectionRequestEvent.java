package com.mohamedbenzraidi.proconnect.connection.event;

import java.util.UUID;

public record ConnectionRequestEvent(
        String recipientEmail,
        String requesterName,
        UUID connectionId
) {
}
