package com.mohamedbenzraidi.proconnect.messaging.event;

import com.mohamedbenzraidi.proconnect.messaging.dto.MessageDto;

public record MessageSentEvent(
        String senderEmail,
        String senderName,
        String recipientEmail,
        MessageDto message
) {
}
