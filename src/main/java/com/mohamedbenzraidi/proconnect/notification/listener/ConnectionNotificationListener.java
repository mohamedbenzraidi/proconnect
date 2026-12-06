package com.mohamedbenzraidi.proconnect.notification.listener;

import com.mohamedbenzraidi.proconnect.connection.event.ConnectionAcceptedEvent;
import com.mohamedbenzraidi.proconnect.connection.event.ConnectionRequestEvent;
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
public class ConnectionNotificationListener {

    private final NotificationService notificationService;

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleConnectionRequest(ConnectionRequestEvent event){
        notificationService.sendToUser(
                event.recipientEmail(),
                NotificationType.CONNECTION_REQUEST,
                "New connection request",
                "Someone wants to connect with you.",
                Map.of(
                        "connectionId",
                        event.connectionId().toString()
                )
        );
    }

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleConnectionAccepted(ConnectionAcceptedEvent event){
        notificationService.sendToUser(
                event.recipientEmail(),
                NotificationType.CONNECTION_ACCEPTED,
                "Connection accepted",
                "Your connection request has been accepted.",
                Map.of(
                        "connectionId",
                        event.connectionId().toString()
                )
        );
    }
}
