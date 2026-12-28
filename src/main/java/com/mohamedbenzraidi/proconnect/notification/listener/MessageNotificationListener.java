package com.mohamedbenzraidi.proconnect.notification.listener;

import com.mohamedbenzraidi.proconnect.messaging.event.MessageSentEvent;
import com.mohamedbenzraidi.proconnect.notification.NotificationService;
import com.mohamedbenzraidi.proconnect.notification.NotificationType;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class MessageNotificationListener {

    private final NotificationService notificationService;

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleMessageSent(MessageSentEvent event){
        notificationService.sendToUser(
                event.recipientEmail(),
                NotificationType.NEW_MESSAGE,
                event.senderName(),
                "Vous a envoyé un message.",
                Map.of(
                        "conversationId",
                        event.message().conversationId().toString(),
                        "senderId",
                        event.message().senderId().toString(),
                        "senderName",
                        event.senderName()
                )
        );
    }



}
