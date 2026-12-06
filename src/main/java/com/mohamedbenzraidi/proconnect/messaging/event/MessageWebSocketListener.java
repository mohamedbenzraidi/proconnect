package com.mohamedbenzraidi.proconnect.messaging.event;

import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class MessageWebSocketListener {
    private final SimpMessagingTemplate messagingTemplate;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleMessageSent(MessageSentEvent event){
        messagingTemplate.convertAndSendToUser(
                event.recipientEmail(),
                "/queue/messages",
                event.message()
        );

        messagingTemplate.convertAndSendToUser(
                event.senderEmail(),
                "/queue/messages",
                event.message()
        );
    }
}
