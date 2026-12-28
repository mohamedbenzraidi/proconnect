package com.mohamedbenzraidi.proconnect.notification.listener;

import com.mohamedbenzraidi.proconnect.notification.NotificationService;
import com.mohamedbenzraidi.proconnect.notification.NotificationType;
import com.mohamedbenzraidi.proconnect.opportunity.event.ApplicationStatusChangedEvent;
import com.mohamedbenzraidi.proconnect.opportunity.event.ApplicationSubmittedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class ApplicationNotificationListener {

    private final NotificationService notificationService;

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleApplicationSubmitted(ApplicationSubmittedEvent event){
        notificationService.sendToUser(
                event.recruiterEmail(),
                NotificationType.NEW_APPLICATION,
                "Nouvelle candidature",
                "Pour votre offre « " + event.opportunityTitle() + " ».",
                Map.of(
                        "applicationId",
                        event.applicationId().toString(),
                        "opportunityId",
                        event.opportunityId().toString()
                )
        );
    }

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleApplicationStatusChanged(ApplicationStatusChangedEvent event){

        NotificationType type = event.accepted()
                ? NotificationType.APPLICATION_ACCEPTED
                : NotificationType.APPLICATION_REJECTED;
        String title = event.accepted() ? "Candidature acceptée" : "Réponse à votre candidature";
        String body = event.accepted()
                ? "Votre candidature à « " + event.opportunityTitle() + " » est acceptée."
                : "Votre candidature à « " + event.opportunityTitle() + " » n'a pas été retenue.";



        notificationService.sendToUser(
                event.applicantEmail(),
                type,
                title,
                body,
                Map.of(
                        "applicationId",
                        event.applicationId().toString(),
                        "opportunityId",
                        event.opportunityId().toString()
                )
        );
    }
}
